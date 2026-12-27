package com.yardimrota.app.ui.sofor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.Miktarlar
import com.yardimrota.app.data.remote.RotaDto
import com.yardimrota.app.data.repo.KayitDeposu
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
    /** Bu cihazda "teslim edildi" denen duraklar (sunucuya gitmemiş olsa da). */
    val teslimEdilenler: Set<String> = emptySet(),
    val hata: String? = null
)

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
    private val api: ApiServisi,
    private val kayitDeposu: KayitDeposu,
    private val senaryoId: String,
    private val kontrolAraligiMs: Long = 5_000
) : ViewModel() {

    private val _durum = MutableStateFlow(SoforDurumu())
    val durum: StateFlow<SoforDurumu> = _durum.asStateFlow()
    private var izleme: Job? = null

    init { planiYukle() }

    fun planiYukle() {
        _durum.update { it.copy(yukleniyor = true, hata = null) }
        viewModelScope.launch {
            try {
                val plan = api.aktifPlan(senaryoId)
                _durum.update {
                    it.copy(yukleniyor = false, planId = plan.planId, planSurumu = plan.surum, araclar = plan.aracIdleri)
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
        viewModelScope.launch { kayitDeposu.teslimatKaydet(planId, arac, noktaId, teslimEdilen) }
        return null
    }

    internal suspend fun surumuKontrolEt() {
        try {
            val plan = api.aktifPlan(senaryoId)
            if (plan.surum != _durum.value.planSurumu || plan.planId != _durum.value.planId) {
                _durum.update { it.copy(planId = plan.planId, planSurumu = plan.surum, araclar = plan.aracIdleri) }
                _durum.value.seciliArac?.let { rotayiYukle(it) }
            }
        } catch (_: Exception) {
            // Çevrimdışı: eldeki rota ile devam edilir.
        }
    }

    private suspend fun rotayiYukle(aracId: String) {
        val planId = _durum.value.planId ?: return
        try {
            val rota = api.rota(planId, aracId)
            _durum.update { it.copy(rota = rota, hata = null) }
        } catch (e: Exception) {
            // TODO (İP-4a): son rotayı Room'da önbelleğe al
            _durum.update { it.copy(hata = "Rota yüklenemedi: ${e.message}") }
        }
    }

    companion object {
        val Fabrika = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as YardimRotaApp
                SoforViewModel(app.api, app.kayitDeposu, app.senaryoId)
            }
        }
    }
}
