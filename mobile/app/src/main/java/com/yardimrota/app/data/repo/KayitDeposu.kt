package com.yardimrota.app.data.repo

import com.yardimrota.app.OlcumKaydi
import com.google.gson.Gson
import com.yardimrota.app.data.local.BekleyenKayit
import com.yardimrota.app.data.local.BekleyenKayitDao
import com.yardimrota.app.data.local.KayitTuru
import com.yardimrota.app.data.remote.IhtiyacIstegi
import com.yardimrota.app.data.remote.Miktarlar
import com.yardimrota.app.data.remote.NoktaGuvenligiIstegi
import com.yardimrota.app.data.remote.TeslimatIstegi
import com.yardimrota.app.data.remote.YolKapanmasiIstegi
import kotlinx.coroutines.flow.Flow
import java.time.OffsetDateTime
import java.util.UUID

/**
 * "Önce yerele yaz, sonra gönder" kuralı: ekranlar sunucuya doğrudan POST atmaz, buraya kaydeder.
 * Kayıt internet olmasa da başarılı olur; [senkronuTetikle] bağlantı gelince gönderimi başlatır.
 */
class KayitDeposu(
    private val dao: BekleyenKayitDao,
    private val senkronuTetikle: () -> Unit,
    private val gson: Gson = Gson(),
    private val yeniKimlik: () -> String = { UUID.randomUUID().toString() },
    private val simdi: () -> String = { OffsetDateTime.now().toString() },
    /** Haritada işaretlenen kapanma ayrıca telsizle yayınlanır (#96); kayıt yine sunucuya gider. */
    private val telsizeYayinla: (List<Double>) -> Unit = {},
    /** Güvenlik bildirimi de telsizle yayınlanır (#109): (nokta, güvenli). */
    private val guvenligiYayinla: (String, Boolean) -> Unit = { _, _ -> }
) {
    val bekleyenSayisi: Flow<Int> = dao.sayiAkisi()
    val hataliKayitlar: Flow<List<BekleyenKayit>> = dao.hataliAkisi()

    suspend fun ihtiyacKaydet(
        senaryoId: String, noktaId: String, kisi: Int, oncelik: String, talep: Miktarlar,
        aciliyet: com.yardimrota.app.data.remote.AciliyetCevaplari? = null
    ): String {
        val id = yeniKimlik()
        ekle(id, KayitTuru.IHTIYAC, IhtiyacIstegi(id, senaryoId, noktaId, kisi, oncelik, talep, simdi(), aciliyet))
        OlcumKaydi.olay(OlcumKaydi.IHTIYAC_KAYDEDILDI, "id=$id nokta=$noktaId")
        return id
    }

    suspend fun yolKapanmasiKaydet(senaryoId: String, a: String, b: String): String {
        val id = yeniKimlik()
        ekle(id, KayitTuru.YOL_KAPANMASI, YolKapanmasiIstegi(id, senaryoId, a, b, simdi()))
        OlcumKaydi.olay(OlcumKaydi.YOL_KAPANMASI_KAYDEDILDI, "id=$id yol=$a-$b")
        return id
    }

    /** Sokak ağlı senaryo: haritada işaretlenen kapalı yer [enlem, boylam]. */
    suspend fun yolKapanmasiKaydet(senaryoId: String, konum: List<Double>): String {
        val id = yeniKimlik()
        ekle(id, KayitTuru.YOL_KAPANMASI, YolKapanmasiIstegi(id, senaryoId, zaman = simdi(), konum = konum))
        OlcumKaydi.olay(OlcumKaydi.YOL_KAPANMASI_KAYDEDILDI, "id=$id konum=${konum.joinToString(",")}")
        telsizeYayinla(konum)
        return id
    }

    /** Sokak yoğun ([yogun] true) ya da yoğunluk bitti (#121). */
    suspend fun yolYogunluguKaydet(senaryoId: String, konum: List<Double>, yogun: Boolean): String {
        val id = yeniKimlik()
        ekle(id, KayitTuru.YOL_YOGUNLUGU, com.yardimrota.app.data.remote.YolYogunluguIstegi(id, senaryoId, konum, yogun, simdi()))
        return id
    }

    /** Nokta güvensiz ([guvenli] false) ya da yeniden güvenli (#109). */
    suspend fun noktaGuvenligiKaydet(senaryoId: String, noktaId: String, guvenli: Boolean): String {
        val id = yeniKimlik()
        ekle(id, KayitTuru.NOKTA_GUVENLIGI, NoktaGuvenligiIstegi(id, senaryoId, noktaId, guvenli, simdi()))
        guvenligiYayinla(noktaId, guvenli)
        return id
    }

    suspend fun teslimatKaydet(planId: String, aracId: String, noktaId: String, teslimEdilen: Miktarlar): String {
        val id = yeniKimlik()
        ekle(id, KayitTuru.TESLIMAT, TeslimatIstegi(id, planId, aracId, noktaId, teslimEdilen, simdi()))
        return id
    }

    private suspend fun ekle(id: String, tur: KayitTuru, govde: Any) {
        dao.ekle(BekleyenKayit(id, tur, gson.toJson(govde)))
        senkronuTetikle()
    }
}
