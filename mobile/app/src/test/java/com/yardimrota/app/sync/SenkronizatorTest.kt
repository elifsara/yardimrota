package com.yardimrota.app.sync

import com.yardimrota.app.SahteDao
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.IhtiyacIstegi
import com.yardimrota.app.data.remote.Miktarlar
import com.yardimrota.app.data.remote.SahteApiServisi
import com.yardimrota.app.data.remote.TeslimatIstegi
import com.yardimrota.app.data.remote.YolKapanmasiIstegi
import com.yardimrota.app.data.repo.KayitDeposu
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException

class SenkronizatorTest {

    private val dao = SahteDao()
    private var sayac = 0
    private val depo = KayitDeposu(dao, senkronuTetikle = {}, yeniKimlik = { "k${++sayac}" }, simdi = { "2027-02-01T10:00:00+03:00" })

    private suspend fun ucKayitEkle() {
        depo.ihtiyacKaydet("ornek", "N01", 120, "kritik", Miktarlar(suL = 360.0))
        depo.yolKapanmasiKaydet("ornek", "N02", "N03")
        depo.teslimatKaydet("p-sahte", "A1", "N01", Miktarlar(suL = 360.0))
    }

    @Test
    fun basarili_gonderimde_kayitlar_silinir() = runTest {
        ucKayitEkle()
        val api = SahteApiServisi(gecikmeMs = 0)
        val sonuc = Senkronizator(dao, api).calistir()
        assertEquals(SenkronSonucu(gonderilen = 3, hatali = 0, bekleyen = 0), sonuc)
        assertTrue(dao.kayitlar.value.isEmpty())
        assertEquals(setOf("k1", "k2", "k3"), api.alinanKayitlar.keys)
    }

    /** T4'ün mobil tarafı: aynı kayıt iki kez gitse de sunucuda bir kez durur. */
    @Test
    fun ayni_kayit_tekrar_gonderilirse_sunucuda_tek_kalir() = runTest {
        ucKayitEkle()
        val api = SahteApiServisi(gecikmeMs = 0)
        val kopya = dao.kayitlar.value.toList()
        Senkronizator(dao, api).calistir()
        kopya.forEach { dao.ekle(it) }          // ör. yanıt gelmeden bağlantı koptu, kayıt yeniden kuyrukta
        val ikinci = Senkronizator(dao, api).calistir()
        assertEquals(3, ikinci.gonderilen)       // 200 zaten_islendi da başarı sayılır
        assertEquals(3, api.alinanKayitlar.size)
        assertTrue(dao.kayitlar.value.isEmpty())
    }

    @Test
    fun ag_yoksa_kayitlar_bekler_ve_tekrar_denenir() = runTest {
        ucKayitEkle()
        val sonuc = Senkronizator(dao, CevapVerenApi { throw IOException("ağ yok") }).calistir()
        assertTrue(sonuc.tekrarDenenmeli)
        assertEquals(3, sonuc.bekleyen)
        assertEquals(3, dao.kayitlar.value.size)
        assertEquals(1, dao.kayitlar.value.first().denemeSayisi)
    }

    @Test
    fun dort_yuz_hatasi_kalici_isaretlenir_bes_yuz_beklemede_kalir() = runTest {
        depo.ihtiyacKaydet("ornek", "N99", 10, "normal", Miktarlar(suL = 30.0))   // k1 → 404
        depo.yolKapanmasiKaydet("ornek", "N01", "N02")                           // k2 → 500
        val api = CevapVerenApi { id ->
            if (id == "k1") Response.error(404, """{"hata":"nokta_bulunamadi","mesaj":"N99 senaryoda yok"}""".toResponseBody())
            else Response.error(500, "".toResponseBody())
        }
        val sonuc = Senkronizator(dao, api).calistir()
        assertEquals(SenkronSonucu(gonderilen = 0, hatali = 1, bekleyen = 1), sonuc)
        val k1 = dao.kayitlar.value.first { it.cihazKayitId == "k1" }
        assertNotNull(k1.kaliciHata)
        assertEquals("Nokta bulunamadı (N99 senaryoda yok)", k1.kaliciHata)
        assertEquals(listOf("k2"), dao.gonderilecekler().map { it.cihazKayitId })
    }

    /** Her kayıt için verilen yanıtı döndüren API. */
    private class CevapVerenApi(val cevap: (String) -> Response<Unit>) : ApiServisi by SahteApiServisi(0) {
        override suspend fun ihtiyacGonder(istek: IhtiyacIstegi) = cevap(istek.cihazKayitId)
        override suspend fun yolKapanmasiGonder(istek: YolKapanmasiIstegi) = cevap(istek.cihazKayitId)
        override suspend fun teslimatGonder(istek: TeslimatIstegi) = cevap(istek.cihazKayitId)
    }
}
