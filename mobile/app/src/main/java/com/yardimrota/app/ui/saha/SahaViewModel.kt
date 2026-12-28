package com.yardimrota.app.ui.saha

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.data.remote.DepoDto
import com.yardimrota.app.data.remote.IhtiyacNoktasiDto
import com.yardimrota.app.data.remote.Miktarlar
import com.yardimrota.app.data.repo.KayitDeposu
import com.yardimrota.app.data.repo.OnbellekliVeri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Saha ekranlarının durumu. Ekran yalnızca bunu okur. */
data class SahaDurumu(
    val yukleniyor: Boolean = true,
    val noktalar: List<IhtiyacNoktasiDto> = emptyList(),
    /** Haritada gösterilir. */
    val depolar: List<DepoDto> = emptyList(),
    /** Kapalı yerler: sunucudaki (senaryo) + bu cihazdan bildirilip henüz senaryoya yansımamış olanlar. */
    val kapaliYerler: List<List<Double>> = emptyList(),
    val yuklemeHatasi: String? = null,
    /** Dolu ise internet yok, noktalar bu zamanda (ms) alınmış önbellekten geliyor. Ekran uyarı gösterir. */
    val onbellekZamani: Long? = null,
    /** Son kaydetme denemesinin sonucu; ekran gösterdikten sonra mesajGosterildi() çağırır. */
    val mesaj: String? = null,
    /** Güvensiz bildirilen noktalar (#109): sunucunun listesi ve bu telefonun bildirimleri. */
    val guvensizNoktalar: Set<String> = emptySet(),
    /** Yoğun bildirilen yerler (#121). */
    val yogunYerler: List<List<Double>> = emptyList()
)

val ONCELIKLER = listOf("kritik", "yuksek", "normal")

/**
 * Meryem için kullanım:
 * ```
 * val vm: SahaViewModel = viewModel(factory = SahaViewModel.Fabrika)
 * val durum by vm.durum.collectAsState()
 * vm.ihtiyacKaydet("N01", kisi = 120, oncelik = "kritik", talep = Miktarlar(suL = 360.0))
 * ```
 */
class SahaViewModel(
    private val veri: OnbellekliVeri,
    private val kayitDeposu: KayitDeposu,
    private val senaryoId: String
) : ViewModel() {

    private val _durum = MutableStateFlow(SahaDurumu())
    val durum: StateFlow<SahaDurumu> = _durum.asStateFlow()

    /**
     * Bu cihazda girilen ihtiyaçlar (nokta id → yeni hali). Kayıt kuyrukta beklerken ya da
     * önbellekten yüklenirken liste eski değeri göstermesin diye sunucu verisinin üstüne yazılır.
     */
    private val yerelIhtiyaclar = mutableMapOf<String, IhtiyacNoktasiDto>()

    init { noktalariYukle() }

    fun noktalariYukle() {
        _durum.update { it.copy(yukleniyor = true, yuklemeHatasi = null) }
        viewModelScope.launch {
            try {
                val sonuc = veri.senaryo(senaryoId)
                _durum.update {
                    it.copy(
                        yukleniyor = false,
                        // Hiç bildirim gelmeyenler önce: "sorunsuz" değil, kontrol edilecek (#110). Sıra yalnızca yüklemede değişir.
                        noktalar = sonuc.veri.ihtiyacNoktalari.map { n -> yerelIhtiyaclar[n.id] ?: n }
                            .sortedBy { n -> n.sonBildirim != null },
                        depolar = sonuc.veri.depolar,
                        kapaliYerler = (sonuc.veri.kapaliYerler + it.kapaliYerler).distinct(),
                        yogunYerler = (sonuc.veri.yogunSokaklar.orEmpty() + it.yogunYerler).distinct(),
                        onbellekZamani = sonuc.zaman.takeIf { sonuc.onbellekten },
                        guvensizNoktalar = (sonuc.veri.guvensizNoktalar.orEmpty().toSet() +
                            yerelGuvenlik.filterValues { g -> !g }.keys) - yerelGuvenlik.filterValues { g -> g }.keys
                    )
                }
            } catch (e: Exception) {
                _durum.update { it.copy(yukleniyor = false, yuklemeHatasi = "Noktalar yüklenemedi: ${e.message}") }
            }
        }
    }

    /** Doğrulama hatası varsa mesajını döner, kaydetmez. Başarılıysa null döner. */
    fun ihtiyacKaydet(
        noktaId: String, kisi: Int, oncelikSecilen: String, talep: Miktarlar,
        aciliyet: com.yardimrota.app.data.remote.AciliyetCevaplari? = null
    ): String? {
        // Cevaplar varsa öncelik onlardan hesaplanır (#110); sunucu da aynısını hesaplar.
        val oncelik = aciliyet?.let { com.yardimrota.app.aciliyet.AciliyetHesabi.hesapla(kisi, it).oncelik } ?: oncelikSecilen
        val hata = when {
            _durum.value.noktalar.none { it.id == noktaId } -> "Nokta bulunamadı"
            kisi < 0 -> "Kişi sayısı negatif olamaz"
            oncelik !in ONCELIKLER -> "Geçersiz öncelik"
            talep.negatifVarMi() -> "Miktarlar negatif olamaz"
            talep.bosMu() -> "En az bir malzeme miktarı girin"
            aciliyet != null && (aciliyet.suSaat < 0 || (aciliyet.sonYardimSaat ?: 0.0) < 0) -> "Saatler negatif olamaz"
            aciliyet != null && (aciliyet.ilacYarali < 0 || aciliyet.hassas < 0) -> "Kişi sayısı negatif olamaz"
            aciliyet != null && (aciliyet.ilacYarali > kisi || aciliyet.hassas > kisi) ->
                "Hasta, yaralı ya da bebek-yaşlı-engelli sayısı toplam kişiden fazla olamaz"
            else -> null
        }
        if (hata != null) return hata
        viewModelScope.launch {
            kayitDeposu.ihtiyacKaydet(senaryoId, noktaId, kisi, oncelik, talep, aciliyet)
            _durum.update { d ->
                d.copy(
                    noktalar = d.noktalar.map { n ->
                        if (n.id != noktaId) n
                        else n.copy(kisi = kisi, oncelik = oncelik, talep = talep, aciliyet = aciliyet ?: n.aciliyet,
                            sonBildirim = java.time.OffsetDateTime.now().toString()).also { yerelIhtiyaclar[noktaId] = it }
                    },
                    mesaj = "Kaydedildi. İnternet gelince gönderilecek."
                )
            }
        }
        return null
    }

    /** Haritada dokunulan kapalı yer [enlem, boylam] (K9). Sunucu en yakın sokağı iki kavşak arasında kapatır. */
    fun yolKapanmasiBildir(konum: List<Double>): String? {
        if (konum.size != 2 || konum[0] !in -90.0..90.0 || konum[1] !in -180.0..180.0) return "Geçersiz konum"
        viewModelScope.launch {
            kayitDeposu.yolKapanmasiKaydet(senaryoId, konum)
            _durum.update { it.copy(kapaliYerler = it.kapaliYerler + listOf(konum),
                mesaj = "Kapalı yol bildirildi. İnternet gelince gönderilecek.") }
        }
        return null
    }

    /**
     * Haritada dokunulan yoğun yer (#121): [yogun] true yoğun, false yoğunluk bitti. Sokak kapanmaz, yavaş sayılır.
     * "Bitti" denince bu telefonda o yere 100 m'den yakın yoğun işaretleri kalkar; sunucu sokağı kendisi bulur.
     */
    fun yolYogunluguBildir(konum: List<Double>, yogun: Boolean): String? {
        if (konum.size != 2 || konum[0] !in -90.0..90.0 || konum[1] !in -180.0..180.0) return "Geçersiz konum"
        viewModelScope.launch {
            kayitDeposu.yolYogunluguKaydet(senaryoId, konum, yogun)
            _durum.update {
                it.copy(
                    yogunYerler = if (yogun) it.yogunYerler + listOf(konum)
                    else it.yogunYerler.filter { y -> com.yardimrota.app.rota.kusUcusuKm(y[0], y[1], konum[0], konum[1]) > 0.1 },
                    mesaj = if (yogun) "Yoğun yol bildirildi. İnternet gelince gönderilecek."
                    else "Yoğunluğun bittiği bildirildi. İnternet gelince gönderilecek."
                )
            }
        }
        return null
    }

    private val yerelGuvenlik = HashMap<String, Boolean>()

    /** Nokta güvensiz ([guvenli] false) ya da yeniden güvenli (#109). Kuyruğa yazılır, telsizle de yayınlanır. */
    fun guvenlikBildir(noktaId: String, guvenli: Boolean) {
        yerelGuvenlik[noktaId] = guvenli
        viewModelScope.launch {
            kayitDeposu.noktaGuvenligiKaydet(senaryoId, noktaId, guvenli)
            _durum.update {
                it.copy(
                    guvensizNoktalar = if (guvenli) it.guvensizNoktalar - noktaId else it.guvensizNoktalar + noktaId,
                    mesaj = if (guvenli) "Nokta yeniden güvenli bildirildi." else "Nokta güvensiz bildirildi. Araçlar oraya gönderilmeyecek."
                )
            }
        }
    }

    fun mesajGosterildi() = _durum.update { it.copy(mesaj = null) }

    companion object {
        val Fabrika = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as YardimRotaApp
                app.telsiziHazirla("saha")
                SahaViewModel(app.veri, app.kayitDeposu, app.senaryoId)
            }
        }
    }
}
