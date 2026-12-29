package com.yardimrota.app.sync

import com.google.gson.Gson
import com.yardimrota.app.OlcumKaydi
import com.yardimrota.app.data.local.BekleyenKayitDao
import com.yardimrota.app.data.local.KayitTuru
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.HataCevirici
import com.yardimrota.app.data.remote.IhtiyacIstegi
import com.yardimrota.app.data.remote.NoktaGuvenligiIstegi
import com.yardimrota.app.data.remote.YolYogunluguIstegi
import com.yardimrota.app.data.remote.TeslimatIstegi
import com.yardimrota.app.data.remote.YolKapanmasiIstegi
import retrofit2.Response
import java.io.IOException

data class SenkronSonucu(val gonderilen: Int, val hatali: Int, val bekleyen: Int) {
    val tekrarDenenmeli: Boolean get() = bekleyen > 0
}

/**
 * Bekleyen kayıtları sırayla sunucuya gönderir. Kurallar docs/07 "Mobil kayıtların yanıt kuralları":
 * 2xx → sil · 4xx → kalıcı hata, tekrar yok · 5xx / ağ hatası → beklet, sonra tekrar dene.
 * Android'den bağımsızdır; birim testlerle sınanır, WorkManager yalnızca çağırır.
 */
class Senkronizator(
    private val dao: BekleyenKayitDao,
    private val api: ApiServisi,
    private val gson: Gson = Gson(),
    /** Sunucu oturumu geçersiz ya da gerekli saydı; ekranda "yeniden giriş yapın" uyarısı için. */
    private val oturumSorunu: () -> Unit = {}
) {
    suspend fun calistir(): SenkronSonucu {
        var gonderilen = 0
        var hatali = 0
        var bekleyen = 0
        for (kayit in dao.gonderilecekler()) {
            val yanit: Response<Unit> = try {
                when (kayit.tur) {
                    KayitTuru.IHTIYAC -> api.ihtiyacGonder(gson.fromJson(kayit.govdeJson, IhtiyacIstegi::class.java))
                    KayitTuru.YOL_KAPANMASI -> api.yolKapanmasiGonder(gson.fromJson(kayit.govdeJson, YolKapanmasiIstegi::class.java))
                    KayitTuru.TESLIMAT -> api.teslimatGonder(gson.fromJson(kayit.govdeJson, TeslimatIstegi::class.java))
                    KayitTuru.YOL_YOGUNLUGU ->
                        api.yolYogunluguGonder(gson.fromJson(kayit.govdeJson, YolYogunluguIstegi::class.java))
                    KayitTuru.NOKTA_GUVENLIGI ->
                        api.noktaGuvenligiGonder(gson.fromJson(kayit.govdeJson, NoktaGuvenligiIstegi::class.java))
                }
            } catch (e: IOException) {
                // Ağ yok: bu turda kalanları denemenin anlamı yok, hepsi beklemede kalır.
                dao.denemeArttir(kayit.cihazKayitId)
                return SenkronSonucu(gonderilen, hatali, bekleyen + kalanSayisi(kayit.cihazKayitId))
            }
            when (yanit.code()) {
                in 200..299 -> {
                    dao.sil(kayit.cihazKayitId); gonderilen++
                    val olay = when (kayit.tur) {
                        KayitTuru.YOL_KAPANMASI -> OlcumKaydi.YOL_KAPANMASI_ILETILDI
                        KayitTuru.IHTIYAC -> OlcumKaydi.IHTIYAC_ILETILDI
                        KayitTuru.TESLIMAT, KayitTuru.NOKTA_GUVENLIGI, KayitTuru.YOL_YOGUNLUGU -> null
                    }
                    olay?.let { OlcumKaydi.olay(it, "id=${kayit.cihazKayitId} http=${yanit.code()}") }
                }
                in 400..499 -> {
                    val govde = yanit.errorBody()?.string()
                    val kod = HataCevirici.kod(govde)
                    if (kod in BEKLETILEN_HATALAR) {
                        if (kod != "hesap_onaysiz") oturumSorunu()
                        // Hesap onaylanınca ya da yeniden giriş yapılınca gönderilir; kayıt kaybolmaz (#98).
                        dao.denemeArttir(kayit.cihazKayitId); bekleyen++
                        continue
                    }
                    val mesaj = HataCevirici.kullaniciMesaji(yanit.code(), govde)
                    dao.hataliIsaretle(kayit.cihazKayitId, mesaj)
                    OlcumKaydi.olay(OlcumKaydi.KAYIT_REDDEDILDI, "id=${kayit.cihazKayitId} tur=${kayit.tur} http=${yanit.code()}")
                    hatali++
                }
                else -> { dao.denemeArttir(kayit.cihazKayitId); bekleyen++ }
            }
        }
        return SenkronSonucu(gonderilen, hatali, bekleyen)
    }

    companion object {
        /** Kalıcı değil, kullanıcının durumuna bağlı hatalar: kayıt hatalı sayılmaz, bekler. */
        val BEKLETILEN_HATALAR = setOf("hesap_onaysiz", "oturum_gecersiz", "oturum_gerekli")
    }

    private suspend fun kalanSayisi(buKayitId: String): Int {
        val liste = dao.gonderilecekler()
        val sira = liste.indexOfFirst { it.cihazKayitId == buKayitId }
        return if (sira < 0) 0 else liste.size - sira
    }
}
