package com.yardimrota.app.ui.herkes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.data.remote.SenaryoDto
import com.yardimrota.app.data.repo.OnbellekliVeri
import com.yardimrota.app.rota.Hedef
import com.yardimrota.app.rota.SokakAgi
import com.yardimrota.app.rota.YakinYerler
import com.yardimrota.app.rota.YerRotasi
import com.yardimrota.app.rota.YerTuru
import com.yardimrota.app.telsiz.TelsizKapanmasi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HerkesDurumu(
    val yukleniyor: Boolean = true,
    /** Senaryo ya da sokak ağı yoksa ekranın göstereceği açıklama. */
    val hata: String? = null,
    /** Dolu ise internet yok; bilgiler bu zamandan (ms). */
    val onbellekZamani: Long? = null,
    /** Haritada "buradayım" diye işaretlenen yer. Telefondan çıkmaz. */
    val konum: List<Double>? = null,
    val hesaplaniyor: Boolean = false,
    /** Her tür için en yakın yer (hastane, karakol, toplanma alanı, dağıtım noktası, şehir çıkışı). */
    val sonuclar: List<YerRotasi> = emptyList(),
    /** Konum seçildi ama açık yoldan hiçbir yere ulaşılamıyor ya da konum haritanın dışında. */
    val ulasilamadi: Boolean = false,
    val secili: YerTuru? = null,
    val kapaliYerler: List<List<Double>> = emptyList(),
    /** Yardım araçlarının rotaları; haritada ince çizgiyle gösterilir, rota bunlardan kaçınır. */
    val koridorlar: List<List<List<Double>>> = emptyList(),
    val hedefler: List<Hedef> = emptyList()
) {
    val seciliRota: YerRotasi? get() = sonuclar.firstOrNull { it.hedef.tur == secili } ?: sonuclar.firstOrNull()
}

/**
 * Girişsiz herkese açık ekran (#97). Kullanım:
 * ```
 * val vm: HerkesViewModel = viewModel(factory = HerkesViewModel.Fabrika)
 * vm.konumSec(enlem, boylam)   // haritaya dokununca; durum.sonuclar dolar
 * vm.sec(YerTuru.HASTANE)      // o rotayı haritada çiz
 * ```
 * Senaryo, plan ve rotalar önbellekten de gelir; sokak ağı telefonda. Hesap internetsiz çalışır.
 */
class HerkesViewModel(
    private val veri: OnbellekliVeri,
    private val senaryoId: String,
    private val sokakAgi: suspend () -> SokakAgi?,
    private val telsizKapanmalari: Flow<List<TelsizKapanmasi>> = emptyFlow(),
    private val hesapDispatcher: CoroutineDispatcher = Dispatchers.Default
) : ViewModel() {

    private val _durum = MutableStateFlow(HerkesDurumu())
    val durum: StateFlow<HerkesDurumu> = _durum.asStateFlow()
    private var hesap: YakinYerler? = null
    private var telsizden: List<List<Double>> = emptyList()
    private var hesapIsi: Job? = null

    init {
        viewModelScope.launch { yukle() }
        viewModelScope.launch {
            telsizKapanmalari.collect { liste ->
                telsizden = liste.map { it.konum }
                if (_durum.value.hedefler.isNotEmpty()) hazirla()
            }
        }
    }

    fun yenile() { viewModelScope.launch { yukle() } }

    private var senaryo: SenaryoDto? = null

    private suspend fun yukle() {
        _durum.update { it.copy(yukleniyor = true, hata = null) }
        val sonuc = try {
            veri.senaryo(senaryoId)
        } catch (e: Exception) {
            _durum.update { it.copy(yukleniyor = false, hata = "Bilgiler yüklenemedi. İnternete bağlanınca yeniden deneyin.") }
            return
        }
        val s = sonuc.veri
        if (s.yolAgi != "sokak") {
            _durum.update { it.copy(yukleniyor = false, hata = "Bu senaryoda sokak haritası yok.") }
            return
        }
        senaryo = s
        val koridorlar = try {
            val plan = veri.aktifPlan(senaryoId).veri
            plan.aracIdleri.flatMap { arac ->
                runCatching { veri.rota(plan.planId, arac).veri.duraklar.mapNotNull { it.yolCizgisi } }.getOrDefault(emptyList())
            }
        } catch (_: Exception) {
            emptyList()  // plan yoksa koridor da yok
        }
        _durum.update {
            it.copy(onbellekZamani = sonuc.zaman.takeIf { sonuc.onbellekten }, koridorlar = koridorlar, hedefler = hedefler(s))
        }
        hazirla()
    }

    /** Senaryo, kapanmalar ya da koridorlar değişince hesap yeniden kurulur. */
    private suspend fun hazirla() {
        val s = senaryo ?: return
        val ag = sokakAgi()
        if (ag == null) {
            _durum.update { it.copy(yukleniyor = false, hata = "Sokak haritası henüz indirilmedi. İnternete bir kez bağlanın.") }
            return
        }
        val d = _durum.value
        val kapali = s.kapaliYerler + telsizden
        hesap = withContext(hesapDispatcher) { YakinYerler(ag, d.hedefler, kapali, d.koridorlar) }
        _durum.update { it.copy(yukleniyor = false, hata = null, kapaliYerler = kapali) }
        _durum.value.konum?.let { konumSec(it[0], it[1]) }
    }

    /** Haritaya dokunulan yer "buradayım" olur; en yakın yerler açık yollardan hesaplanır. */
    fun konumSec(enlem: Double, boylam: Double) {
        val h = hesap
        _durum.update { it.copy(konum = listOf(enlem, boylam), hesaplaniyor = h != null) }
        if (h == null) return
        hesapIsi?.cancel()
        hesapIsi = viewModelScope.launch {
            val sonuclar = withContext(hesapDispatcher) { h.enYakinlar(enlem, boylam) }
            _durum.update { it.copy(sonuclar = sonuclar, hesaplaniyor = false, ulasilamadi = sonuclar.isEmpty()) }
        }
    }

    fun sec(tur: YerTuru) = _durum.update { it.copy(secili = tur) }

    companion object {
        fun hedefler(s: SenaryoDto): List<Hedef> =
            s.onemliYerler.orEmpty().mapNotNull { y ->
                val tur = when (y.tur) { "hastane" -> YerTuru.HASTANE; "karakol" -> YerTuru.KARAKOL; else -> null }
                tur?.let { Hedef(y.id, y.ad, it, y.konum, durumBilinmiyor = y.durum != "acik") }
            } + s.ihtiyacNoktalari
                // Güvensiz bildirilen toplanma alanı önerilmez (Kübra'nın #114 incelemesi)
                .filter { it.id !in s.guvensizNoktalar.orEmpty() }
                .map { Hedef(it.id, it.ad, YerTuru.TOPLANMA, it.konum) } +
                s.depolar.map { Hedef(it.id, it.ad, YerTuru.DAGITIM, it.konum) } +
                s.sehirCikislari.orEmpty().map { Hedef(it.id, it.ad, YerTuru.CIKIS, it.konum) }

        val Fabrika = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as YardimRotaApp
                HerkesViewModel(app.veri, app.senaryoId, { app.sokakAgi.ag() }, app.telsiz.kapanmalar)
            }
        }
    }
}
