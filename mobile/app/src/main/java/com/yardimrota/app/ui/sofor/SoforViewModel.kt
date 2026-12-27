package com.yardimrota.app.ui.sofor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yardimrota.app.OlcumKaydi
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.data.remote.Miktarlar
import com.yardimrota.app.data.remote.RotaDto
import com.yardimrota.app.data.remote.SenaryoDto
import com.yardimrota.app.data.repo.KayitDeposu
import com.yardimrota.app.data.repo.OnbellekliVeri
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SoforDurumu(
    val yukleniyor: Boolean = true,
    val planId: String? = null,
    val planSurumu: Int = 0,
    val araclar: List<String> = emptyList(),
    val seciliArac: String? = null,
    val rota: RotaDto? = null,
    /** Bu cihazda "teslim edildi" denen duraklar (sunucuya gitmemiş olsa da). Önbellekte kalıcı (#60). */
    val teslimEdilenler: Set<String> = emptySet(),
    val hata: String? = null,
    /** Dolu ise internet yok, rota bu zamanda (ms) alınmış önbellekten geliyor. Ekran uyarı gösterir. */
    val onbellekZamani: Long? = null,
    /** Durak adları ve depo konumu için. Yüklenemezse ekran nokta kimliklerini gösterir. */
    val senaryo: SenaryoDto? = null
) {
    fun noktaAdi(id: String): String =
        senaryo?.ihtiyacNoktalari?.firstOrNull { it.id == id }?.ad
            ?: senaryo?.depolar?.firstOrNull { it.id == id }?.ad ?: id

    /** Seçili aracın deposu; bilinmiyorsa senaryonun ilk deposu. Haritada çizginin başlangıcı. */
    val depoKonumu: List<Double>?
        get() {
            val s = senaryo ?: return null
            val depoId = s.araclar.firstOrNull { it.id == seciliArac }?.depo
            return (s.depolar.firstOrNull { it.id == depoId } ?: s.depolar.firstOrNull())?.konum
        }

    val kapaliYerler: List<List<Double>> get() = senaryo?.kapaliYerler.orEmpty()
}

/**
 * Meryem için kullanım:
 * ```
 * val vm: SoforViewModel = viewModel(factory = SoforViewModel.Fabrika)
 * val durum by vm.durum.collectAsState()
 * vm.aracSec("A1")                 // rota yüklenir, durum.rota dolar
 * vm.teslimEt("N01", durak.yuk)    // teslimEdilenler'e eklenir, kuyruğa yazılır
 * ```
 * Araç seçiliyken plan sürümü 5 sn'de bir kontrol edilir; değişirse rota yeniden çekilir (docs/07).
 * 5 sn: T3 hedefi "yol kapanmasından şoför ekranına ≤ 10 sn" (karar: PR #25).
 */
class SoforViewModel(
    private val veri: OnbellekliVeri,
    private val kayitDeposu: KayitDeposu,
    private val senaryoId: String,
    private val kontrolAraligiMs: Long = 5_000
) : ViewModel() {

    private val _durum = MutableStateFlow(SoforDurumu())
    val durum: StateFlow<SoforDurumu> = _durum.asStateFlow()
    private var izleme: Job? = null

    init {
        planiYukle()
        viewModelScope.launch { senaryoyuYukle() }
    }

    /** Adlar, depo konumu ve kapalı yollar için. Yol kapanınca rota sürümü artar, o zaman yeniden çağrılır. */
    private suspend fun senaryoyuYukle() {
        try {
            val s = veri.senaryo(senaryoId).veri
            _durum.update { it.copy(senaryo = s) }
        } catch (_: Exception) {
            // Adlar olmadan da rota gösterilir.
        }
    }

    fun planiYukle() {
        _durum.update { it.copy(yukleniyor = true, hata = null) }
        viewModelScope.launch {
            try {
                val sonuc = veri.aktifPlan(senaryoId)
                val plan = sonuc.veri
                _durum.update {
                    it.copy(
                        yukleniyor = false, planId = plan.planId, planSurumu = plan.surum, araclar = plan.aracIdleri,
                        onbellekZamani = sonuc.zaman.takeIf { sonuc.onbellekten }
                    )
                }
                _durum.value.seciliArac?.let { rotayiYukle(it) }
            } catch (e: Exception) {
                _durum.update { it.copy(yukleniyor = false, hata = "Plan yüklenemedi: ${e.message}") }
            }
        }
    }

    fun aracSec(aracId: String) {
        _durum.update { it.copy(seciliArac = aracId, rota = null) }
        viewModelScope.launch { rotayiYukle(aracId) }
        izleme?.cancel()
        izleme = viewModelScope.launch {
            while (isActive) {
                delay(kontrolAraligiMs)
                surumuKontrolEt()
            }
        }
    }

    fun teslimEt(noktaId: String, teslimEdilen: Miktarlar): String? {
        val d = _durum.value
        val planId = d.planId ?: return "Plan yüklenmedi"
        val arac = d.seciliArac ?: return "Araç seçilmedi"
        if (d.rota?.duraklar?.none { it.noktaId == noktaId } != false) return "Durak bu rotada yok"
        if (noktaId in d.teslimEdilenler) return "Bu durak zaten teslim edildi"
        if (teslimEdilen.negatifVarMi()) return "Miktarlar negatif olamaz"
        _durum.update { it.copy(teslimEdilenler = it.teslimEdilenler + noktaId) }
        viewModelScope.launch {
            kayitDeposu.teslimatKaydet(planId, arac, noktaId, teslimEdilen)
            veri.teslimEkle(planId, arac, noktaId)
        }
        return null
    }

    internal suspend fun surumuKontrolEt() {
        try {
            val sonuc = veri.aktifPlan(senaryoId)
            if (sonuc.onbellekten) {               // çevrimdışı: eldeki rota ile devam, ekran uyarı gösterir
                _durum.update { it.copy(onbellekZamani = it.onbellekZamani ?: sonuc.zaman) }
                return
            }
            _durum.update { it.copy(onbellekZamani = null) }
            val plan = sonuc.veri
            if (plan.surum != _durum.value.planSurumu || plan.planId != _durum.value.planId) {
                _durum.update { it.copy(planId = plan.planId, planSurumu = plan.surum, araclar = plan.aracIdleri) }
                senaryoyuYukle()
                _durum.value.seciliArac?.let {
                    if (rotayiYukle(it)) {
                        OlcumKaydi.olay(OlcumKaydi.YENI_ROTA_EKRANDA, "plan=${plan.planId} surum=${plan.surum} arac=$it")
                    }
                }
            }
        } catch (_: Exception) {
            // Çevrimdışı: eldeki rota ile devam edilir.
        }
    }

    /** Rota ekrana geldiyse true. */
    private suspend fun rotayiYukle(aracId: String): Boolean {
        val planId = _durum.value.planId ?: return false
        try {
            val sonuc = veri.rota(planId, aracId)
            val teslimler = veri.teslimler(planId, aracId)
            _durum.update {
                it.copy(rota = sonuc.veri, hata = null, onbellekZamani = sonuc.zaman.takeIf { sonuc.onbellekten },
                    teslimEdilenler = teslimler)
            }
            return !sonuc.onbellekten
        } catch (e: Exception) {
            _durum.update { it.copy(hata = "Rota yüklenemedi: ${e.message}") }
            return false
        }
    }

    companion object {
        val Fabrika = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as YardimRotaApp
                SoforViewModel(app.veri, app.kayitDeposu, app.senaryoId)
            }
        }
    }
}
