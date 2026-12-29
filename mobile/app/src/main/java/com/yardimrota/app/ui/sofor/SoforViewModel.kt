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
import com.yardimrota.app.rota.CevrimdisiRota
import com.yardimrota.app.rota.SokakAgi
import com.yardimrota.app.rota.kusUcusuKm
import com.yardimrota.app.telsiz.TelsizKapanmasi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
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
    val senaryo: SenaryoDto? = null,
    /**
     * Rotayı telsizle gelen kapanmalarla telefon yeniledi (#96); sunucu henüz bilmiyor. Ekran "Telsizle güncellendi"
     * gibi bir uyarı gösterebilir. Sunucunun yeni sürümü gelince false olur.
     */
    val telsizleYenilendi: Boolean = false,
    /** Telsizle gelen, sunucunun henüz bilmediği kapanmalar; haritada kapalı yer olarak çizilir. */
    val telsizKapaliYerler: List<List<Double>> = emptyList(),
    /** Güvensiz bildirilen noktalar (sunucu, bu telefon, telsiz); ekranda işaretlenir. */
    val guvensizNoktalar: Set<String> = emptySet()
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

    val kapaliYerler: List<List<Double>> get() = senaryo?.kapaliYerler.orEmpty() + telsizKapaliYerler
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
    private val kontrolAraligiMs: Long = 5_000,
    /** Telsizle gelen kapanmalar (TelsizMerkezi.kapanmalar). */
    private val telsizKapanmalari: Flow<List<TelsizKapanmasi>> = emptyFlow(),
    /** Telsizle gelen nokta güvenliği (TelsizMerkezi.guvenlikler). */
    private val telsizGuvenlikleri: Flow<Map<String, com.yardimrota.app.telsiz.TelsizGuvenligi>> = emptyFlow(),
    /** Telefondaki sokak ağı; indirilmediyse null ve rota telefonda yenilenmez. */
    private val sokakAgi: suspend () -> SokakAgi? = { null },
    private val hesapDispatcher: kotlinx.coroutines.CoroutineDispatcher = Dispatchers.Default,
    private val saat: () -> Long = System::currentTimeMillis
) : ViewModel() {

    private val _durum = MutableStateFlow(SoforDurumu())
    val durum: StateFlow<SoforDurumu> = _durum.asStateFlow()
    private var izleme: Job? = null
    private var telsizdenGelen: List<List<Double>> = emptyList()
    /**
     * Bu telefonun ve telsizin son güvenlik bildirimi, nokta başına en yenisi (Kübra'nın #114 incelemesi):
     * - zamanlar karşılaştırılır: telsizle gelen eski mesaj şoförün daha yeni bildirimini ezmez;
     * - bu telefonun bildirimi ([GuvenlikBildirimi.kayitId] dolu) yalnızca sunucuya ulaşana kadar geçerlidir;
     *   ulaşınca [GuvenlikBildirimi.sunucuda] işaretlenir ve sunucunun listesi (`guvensiz_noktalar`) geçerli olur.
     *   Silinmez: zamanı, ondan eski telsiz mesajlarının yeniden uygulanmasını engeller.
     */
    private var yerelGuvenlik: Map<String, GuvenlikBildirimi> = emptyMap()
    /** Güvensiz olduğu için rotadan çıkarılan duraklar (yükleriyle); güvenli olunca geri eklenir. */
    private val bekleyenDuraklar = LinkedHashMap<String, com.yardimrota.app.data.remote.DurakDto>()
    private val telsizKilidi = Mutex()

    init {
        planiYukle()
        viewModelScope.launch { senaryoyuYukle() }
        viewModelScope.launch {
            telsizGuvenlikleri.collect { harita ->
                telsizKilidi.withLock {
                    yerelGuvenlik = yerelGuvenlik + harita.mapNotNull { (nokta, t) ->
                        val zamanMs = t.zamanSn * 1000
                        if ((yerelGuvenlik[nokta]?.zamanMs ?: Long.MIN_VALUE) >= zamanMs) null
                        else nokta to GuvenlikBildirimi(t.guvenli, zamanMs)
                    }
                }
                telsizUygula()
            }
        }
        viewModelScope.launch {
            telsizKapanmalari.collect { liste ->
                telsizdenGelen = liste.map { it.konum }
                telsizUygula()
            }
        }
    }

    /**
     * Telsizle gelen ama ekrandaki rotada hesaba katılmamış kapanmaları uygular: rota telefonda yeniden hesaplanır
     * (#95). Sunucudan yeni rota gelince yeniden çağrılır; sunucu kapanmayı öğrenmişse bir şey yapmaz.
     */
    private suspend fun telsizUygula() = telsizKilidi.withLock {
        kapanmalariUygula()
        guvenligiUygula()
    }

    private suspend fun kapanmalariUygula() {
        val d = _durum.value
        val s = d.senaryo ?: return
        val rota = d.rota ?: return
        if (s.yolAgi != "sokak") return
        val bilinen = s.kapaliYerler + d.telsizKapaliYerler
        val eksik = telsizdenGelen.filter { k -> bilinen.none { kusUcusuKm(it[0], it[1], k[0], k[1]) < 0.015 } }
        if (eksik.isEmpty()) return
        val ag = sokakAgi() ?: return
        val yeni = withContext(hesapDispatcher) {
            runCatching { CevrimdisiRota.yenile(ag, s, rota, bilinen, eksik, d.teslimEdilenler) }.getOrNull()
        }
        _durum.update {
            if (it.rota !== rota) return@update it  // bu arada sunucudan rota geldi; sonraki çağrı uygular
            it.copy(rota = yeni ?: it.rota, telsizKapaliYerler = it.telsizKapaliYerler + eksik,
                telsizleYenilendi = it.telsizleYenilendi || yeni != null)
        }
        if (yeni != null) {
            OlcumKaydi.olay(OlcumKaydi.YENI_ROTA_EKRANDA, "plan=${rota.planId} kaynak=telsiz arac=${rota.aracId}")
        }
    }

    /**
     * Güvensiz bildirilen noktalar (#109): sunucunun listesi, bu telefonun bildirimi ve telsizle gelenler.
     * Rotadaki güvensiz durak telefonda çıkarılır; yeniden güvenli olunca bekleyen durak geri eklenir.
     */
    private suspend fun guvenligiUygula() {
        val ulasan = yerelGuvenlik.filterValues { b ->
            !b.sunucuda && b.kayitId != null && !kayitDeposu.bekliyorMu(b.kayitId)
        }
        if (ulasan.isNotEmpty()) {
            yerelGuvenlik = yerelGuvenlik + ulasan.mapValues { it.value.copy(sunucuda = true) }
            senaryoyuYukle()  // sunucu bildirimi işledi: güncel listesi geçerli
        }
        val d = _durum.value
        val s = d.senaryo ?: return
        val gecerli = yerelGuvenlik.filterValues { !it.sunucuda }
        val guvenli = gecerli.filterValues { it.guvenli }.keys
        val guvensiz = (s.guvensizNoktalar.orEmpty().toSet() + gecerli.filterValues { !it.guvenli }.keys) - guvenli
        if (guvensiz != d.guvensizNoktalar) _durum.update { it.copy(guvensizNoktalar = guvensiz) }
        val rota = d.rota ?: return
        if (s.yolAgi != "sokak") return
        val cikar = rota.duraklar.map { it.noktaId }.filter { it in guvensiz && it !in d.teslimEdilenler }.toSet()
        val ekle = bekleyenDuraklar.values.filter { it.noktaId !in guvensiz }
        if (cikar.isEmpty() && ekle.isEmpty()) return
        val ag = sokakAgi() ?: return
        val yeni = withContext(hesapDispatcher) {
            runCatching {
                CevrimdisiRota.duraklariDegistir(ag, s, rota, s.kapaliYerler + d.telsizKapaliYerler, d.teslimEdilenler, cikar, ekle)
            }.getOrNull()
        } ?: return
        var uygulandi = false
        _durum.update {
            if (it.rota !== rota) return@update it
            uygulandi = true
            it.copy(rota = yeni, telsizleYenilendi = true)
        }
        if (!uygulandi) return
        rota.duraklar.filter { it.noktaId in cikar }.forEach { bekleyenDuraklar[it.noktaId] = it }
        ekle.forEach { bekleyenDuraklar.remove(it.noktaId) }
        OlcumKaydi.olay(OlcumKaydi.YENI_ROTA_EKRANDA, "plan=${rota.planId} kaynak=guvenlik arac=${rota.aracId}")
    }

    /** Şoför durağı güvensiz ([guvenli] false) ya da yeniden güvenli bildirir. Kuyruğa yazılır, telsizle yayınlanır. */
    fun guvenlikBildir(noktaId: String, guvenli: Boolean) {
        val zaman = saat()
        viewModelScope.launch {
            val id = kayitDeposu.noktaGuvenligiKaydet(senaryoId, noktaId, guvenli)
            telsizKilidi.withLock { yerelGuvenlik = yerelGuvenlik + (noktaId to GuvenlikBildirimi(guvenli, zaman, id)) }
            telsizUygula()
        }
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
                    teslimEdilenler = teslimler, telsizleYenilendi = false, telsizKapaliYerler = emptyList())
            }
            bekleyenDuraklar.clear()  // sunucunun rotası güvensiz noktaları zaten çıkarmış olur
            telsizUygula()  // sunucunun bilmediği telsiz kapanmaları yeni rotaya da uygulanır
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
                app.telsiziHazirla("sofor")
                SoforViewModel(app.veri, app.kayitDeposu, app.senaryoId,
                    telsizKapanmalari = app.telsiz.kapanmalar, telsizGuvenlikleri = app.telsiz.guvenlikler,
                    sokakAgi = { app.sokakAgi.ag() })
            }
        }
    }
}

/**
 * Bir noktanın güvenlik bildirimi. [kayitId]: bu telefonun kuyruktaki kaydı; telsizle gelende null.
 * [sunucuda]: kayıt sunucuya ulaştı; artık sunucunun listesi geçerli.
 */
internal data class GuvenlikBildirimi(
    val guvenli: Boolean, val zamanMs: Long, val kayitId: String? = null, val sunucuda: Boolean = false
)
