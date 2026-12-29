package com.yardimrota.app.data

import com.yardimrota.app.data.oturum.OturumDeposu
import com.yardimrota.app.data.remote.GirisIstegi
import com.yardimrota.app.data.remote.HesapAcmaIstegi
import com.yardimrota.app.data.remote.SahteApiServisi
import com.yardimrota.app.data.remote.SahteHesaplar
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Gösterim hesapları ve telefonda açılan hesaplar (#135): giriş denetlenir, açılan hesap kalıcı. */
class SahteHesaplarTest {
    @get:Rule val klasor = TemporaryFolder()
    private val demo = SahteHesaplar.oku(File(File("../..").canonicalFile, "data/demo/hesaplar.json").readText())

    @Test
    fun demo_dosyasinda_her_rol_var_kullanici_adlari_tekil() {
        assertEquals(setOf("saha", "sofor", "koordinator"), demo.map { it.rol }.toSet())
        assertEquals(demo.size, demo.map { it.kullaniciAdi }.toSet().size)
        assertTrue(demo.all { it.parola.length >= 8 })
        assertTrue(demo.filter { it.rol == "sofor" }.all { it.plaka != null && it.aracTuru != null && it.kapasiteKg != null })
        assertTrue(demo.any { !it.onayli })  // koordinatörün onaylayacağı hesap var
    }

    @Test
    fun yanlis_parola_ve_bilinmeyen_ad_reddedilir() = runTest {
        val api = SahteApiServisi(0, SahteHesaplar(demo))
        assertEquals(201, api.girisYap(GirisIstegi("ali.yilmaz", "sofor2026")).code())
        val yanlis = api.girisYap(GirisIstegi("ali.yilmaz", "yanlis-parola"))
        assertEquals(401, yanlis.code())
        assertTrue("giris_hatali" in yanlis.errorBody()!!.string())
        assertEquals(401, api.girisYap(GirisIstegi("kimse.yok", "sofor2026")).code())

        // Ekranda görünen uyarı
        class Bellek : OturumDeposu.Ayarlar {
            val h = HashMap<String, String>()
            override fun oku(anahtar: String) = h[anahtar]
            override fun yaz(degerler: Map<String, String?>) = degerler.forEach { (k, v) -> if (v == null) h.remove(k) else h[k] = v }
        }
        assertEquals("Kullanıcı adı ya da parola yanlış", OturumDeposu(Bellek(), { api }).girisYap("ali.yilmaz", "yanlis"))
    }

    @Test
    fun acilan_hesap_onaysiz_baslar_dosyada_kalir_koordinator_onaylar() = runTest {
        val dosya = File(klasor.root, "hesaplar.json")
        val api = SahteApiServisi(0, SahteHesaplar(demo, dosya))
        val istek = HesapAcmaIstegi("deniz.acar", "parola2026", "saha", "Deniz Acar", "Mahalle Afet Gönüllüleri",
            gorevBolgesi = "Bölge 1")
        assertEquals(201, api.hesapAc(istek).code())
        assertEquals(409, api.hesapAc(istek).code())  // aynı ad ikinci kez açılmaz

        val yeniden = SahteApiServisi(0, SahteHesaplar(demo, dosya))  // uygulama kapanıp açıldı
        val giris = yeniden.girisYap(GirisIstegi("deniz.acar", "parola2026")).body()
        assertNotNull(giris)
        assertFalse(giris!!.hesap.onayli)
        val bekleyen = yeniden.hesaplar("bekliyor").body()!!.single { it.kullaniciAdi == "deniz.acar" }
        assertTrue(yeniden.hesapOnayla(bekleyen.hesapId).body()!!.onayli)
        assertTrue(yeniden.ben().body()!!.onayli)  // onay bekleme ekranı "Yeniden dene" ile açılır
        assertTrue(SahteHesaplar(demo, dosya).giris("deniz.acar", "parola2026")!!.onayli)
        assertNull(SahteHesaplar(demo, dosya).giris("deniz.acar", "yanlis"))
    }

    @Test
    fun gosterimde_sokak_agi_gomulu_dosyadan_gelir_ikinci_kez_inmez() = runTest {
        val gz = File(File("../..").canonicalFile, "backend/app/planlama/veri/sokak_agi.json.gz")
        val api = SahteApiServisi(0, sokakAgiAc = { java.util.zip.GZIPInputStream(gz.inputStream()) })
        val depo = com.yardimrota.app.rota.SokakAgiDeposu(api, klasor.newFolder("ag"))
        assertTrue(depo.guncelle())
        assertNotNull(depo.ag())
        assertFalse(depo.guncelle())  // ETag aynı: yeniden indirilmez
        assertEquals(404, SahteApiServisi(0).sokakAgi(null).code())  // testlerdeki sahte sunucuda ağ yok
    }

    @Test
    fun gosterimde_ornek_rota_sokaklardan_gecer() = runTest {
        val gz = File(File("../..").canonicalFile, "backend/app/planlama/veri/sokak_agi.json.gz")
        val api = SahteApiServisi(0, sokakAgiAc = { java.util.zip.GZIPInputStream(gz.inputStream()) })
        val rota = api.rota("p-sahte", "A1")
        assertTrue(rota.duraklar.all { (it.yolCizgisi?.size ?: 0) > 2 })  // düz çizgi değil
        assertEquals("N01", rota.duraklar.first().noktaId)  // kritik nokta önce
        assertTrue(SahteApiServisi(0).rota("p-sahte", "A1").duraklar.all { it.yolCizgisi == null })  // testlerde eski örnek
    }
}
