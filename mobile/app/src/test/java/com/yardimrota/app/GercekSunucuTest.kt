package com.yardimrota.app

import com.yardimrota.app.data.remote.AgIstemcisi
import com.yardimrota.app.data.remote.Miktarlar
import com.yardimrota.app.data.repo.KayitDeposu
import com.yardimrota.app.sync.SenkronSonucu
import com.yardimrota.app.sync.Senkronizator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Uygulamanın Retrofit istemcisini ve Senkronizator'ünü GERÇEK sunucuya karşı çalıştırır.
 * Normal koşuda atlanır. Çalıştırmak için (backend/README.md 2. ve 3. adımlar yapılmış olmalı):
 *
 *   YARDIMROTA_SUNUCU=http://127.0.0.1:8000/ ./gradlew testDebugUnitTest --tests '*GercekSunucuTest*'
 *
 * Senaryo "ornek" yüklenmiş ve optimize plan üretilmiş olmalı. Test yol kapanması gönderdiği için
 * her koşudan önce senaryoyu yeniden yükleyip planı yeniden üretin.
 */
class GercekSunucuTest {

    private val adres: String? = System.getenv("YARDIMROTA_SUNUCU")

    @Test
    fun mobil_akisi_gercek_sunucuyla_calisir() = runTest {
        assumeTrue("YARDIMROTA_SUNUCU verilmedi, atlanıyor", adres != null)
        val api = AgIstemcisi.olustur(adres!!)

        // Okuma uçları: alan adları Gson'la doğru çözülüyor mu?
        val senaryo = api.senaryo("ornek")
        assertEquals(3, senaryo.ihtiyacNoktalari.size)
        assertEquals("kritik", senaryo.ihtiyacNoktalari.first { it.id == "N01" }.oncelik)
        val plan = api.aktifPlan("ornek")
        assertTrue(plan.aracIdleri.isNotEmpty())
        val arac = plan.aracIdleri.first()
        val rota = api.rota(plan.planId, arac)
        assertTrue(rota.duraklar.isNotEmpty())
        assertTrue(rota.duraklar.first().yuk.suL > 0)
        val durak = rota.duraklar.first()

        // Yazma uçları: telefondaki kuyruktan gerçek sunucuya
        val dao = SahteDao()
        val depo = KayitDeposu(dao, senkronuTetikle = {})
        depo.ihtiyacKaydet("ornek", "N01", 130, "kritik", Miktarlar(suL = 390.0, gidaKoli = 26.0))
        depo.teslimatKaydet(plan.planId, arac, durak.noktaId, durak.yuk)
        depo.yolKapanmasiKaydet("ornek", "N02", "N03")
        val kopya = dao.kayitlar.value.toList()

        val ilk = Senkronizator(dao, api).calistir()
        assertEquals(SenkronSonucu(gonderilen = 3, hatali = 0, bekleyen = 0), ilk)

        // Yanıt telefona ulaşmadan bağlantı koptu: aynı kayıtlar tekrar gider → 200 zaten_islendi
        kopya.forEach { dao.ekle(it) }
        val tekrar = Senkronizator(dao, api).calistir()
        assertEquals(SenkronSonucu(gonderilen = 3, hatali = 0, bekleyen = 0), tekrar)

        // Yol kapanması plan sürümünü artırmalı (docs/07 "Rota güncellemesi")
        assertTrue(api.aktifPlan("ornek").surum > plan.surum)

        // Geçersiz kayıt: 4xx → kalıcı hata, tekrar denenmez
        depo.ihtiyacKaydet("ornek", "N99", 5, "normal", Miktarlar(suL = 10.0))
        val hatali = Senkronizator(dao, api).calistir()
        assertEquals(1, hatali.hatali)
        assertNotNull(dao.kayitlar.value.single().kaliciHata)
    }
}
