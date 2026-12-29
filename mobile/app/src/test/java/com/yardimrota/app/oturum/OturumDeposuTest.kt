package com.yardimrota.app.oturum

import com.yardimrota.app.SahteDao
import com.yardimrota.app.data.local.KayitTuru
import com.yardimrota.app.data.oturum.OturumDeposu
import com.yardimrota.app.data.remote.HesapAcmaIstegi
import com.yardimrota.app.data.remote.SahteApiServisi
import com.yardimrota.app.data.repo.KayitDeposu
import com.yardimrota.app.data.remote.Miktarlar
import com.yardimrota.app.sync.Senkronizator
import com.yardimrota.app.ui.giris.GirisViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Response

/** Oturum (#98): giriş saklanır, onaysız hesabın kaydı kaybolmaz, rol uymazsa ekran açılmaz. */
@OptIn(ExperimentalCoroutinesApi::class)
class OturumDeposuTest {
    private val dispatcher = StandardTestDispatcher()
    private class Bellek : OturumDeposu.Ayarlar {
        val harita = HashMap<String, String>()
        override fun oku(anahtar: String) = harita[anahtar]
        override fun yaz(degerler: Map<String, String?>) = degerler.forEach { (k, v) -> if (v == null) harita.remove(k) else harita[k] = v }
    }

    @Before fun kur() = Dispatchers.setMain(dispatcher)
    @After fun bitir() = Dispatchers.resetMain()

    private val sofor = HesapAcmaIstegi("sofor.ali", "gizli-parola", "sofor", "Ali (temsili)", "Kurum A (temsili)",
        plaka = "00 TMS 01", aracTuru = "kamyon", kapasiteKg = 3000.0)

    @Test
    fun hesap_acilinca_oturum_saklanir_yeniden_acilinca_kalir_cikista_silinir() = runTest(dispatcher) {
        val bellek = Bellek()
        val api = SahteApiServisi(gecikmeMs = 0)
        val o = OturumDeposu(bellek, { api })
        assertNull(o.hesapAc(sofor))
        assertEquals("sahte-belirtec", o.belirtec)
        assertEquals("sofor.ali", OturumDeposu(bellek, { api }).hesap.value?.kullaniciAdi)  // uygulama yeniden açıldı
        assertEquals("Kullanıcı adı ya da parola yanlış", o.girisYap("sofor.ali", "yanlis-parola"))
        o.cik()
        assertNull(OturumDeposu(bellek, { api }).hesap.value)
    }

    @Test
    fun rol_uymazsa_ekran_acilmaz_dogrulama_mesaji_doner() = runTest(dispatcher) {
        val api = SahteApiServisi(gecikmeMs = 0)
        val o = OturumDeposu(Bellek(), { api })
        o.hesapAc(sofor)
        val vm = GirisViewModel(o, "saha")
        assertFalse(vm.hazir())
        vm.girisYap("sofor.ali", "gizli-parola")
        advanceUntilIdle()
        assertEquals("Bu hesap şoför hesabı", vm.durum.value.hata)
        val s = GirisViewModel(o, "sofor")
        assertTrue(s.hazir())
        s.hesapAc("A", "kisa", "", "")
        assertEquals("Kullanıcı adı 3–32 karakter: küçük harf, rakam, nokta, tire", s.durum.value.hata)
        s.hesapAc("sofor.veli", "gizli-parola", "Veli", "Kurum", plaka = "00 TMS 02", aracTuru = "kamyon", kapasiteKg = "0")
        assertEquals("Kapasite 1–40.000 kg olmalı", s.durum.value.hata)
    }

    @Test
    fun onay_bekleyen_hesabin_kaydi_hatali_sayilmaz_bekler() = runTest(dispatcher) {
        val dao = SahteDao()
        val api = object : com.yardimrota.app.data.remote.ApiServisi by SahteApiServisi(gecikmeMs = 0) {
            override suspend fun ihtiyacGonder(istek: com.yardimrota.app.data.remote.IhtiyacIstegi): Response<Unit> =
                Response.error(403, """{"hata":"hesap_onaysiz","mesaj":"onay bekliyor"}""".toResponseBody("application/json".toMediaType()))
        }
        KayitDeposu(dao, {}).ihtiyacKaydet("ornek", "N01", 10, "kritik", Miktarlar(suL = 30.0))
        val sonuc = Senkronizator(dao, api).calistir()
        assertEquals(0, sonuc.hatali)
        assertEquals(1, sonuc.bekleyen)
        assertEquals(KayitTuru.IHTIYAC, dao.kayitlar.value.single().tur)
    }

    @Test
    fun giris_ve_onaydan_sonra_gonderim_hemen_baslar() = runTest(dispatcher) {
        // Kübra'nın #126 incelemesi, 2. madde: bekletilen kayıtlar uzayan tekrar aralığını beklemez
        var tetiklenen = 0
        var onayli = false
        val api = object : com.yardimrota.app.data.remote.ApiServisi by SahteApiServisi(gecikmeMs = 0) {
            override suspend fun ben() = Response.success(
                com.yardimrota.app.data.remote.HesapDto(2, "saha.ayse", "saha", onayli = onayli, ad = "Ayşe (temsili)",
                    kurulus = "Kurum A (temsili)"))
        }
        val o = OturumDeposu(Bellek(), { api }, gonderimeHazir = { tetiklenen++ })
        assertNull(o.girisYap("saha.ayse", "gizliparola2"))
        assertEquals(1, tetiklenen)

        o.cik()
        o.hesapAc(HesapAcmaIstegi("saha.yeni", "gizli-parola", "saha", "Yeni (temsili)", "Kurum A (temsili)", gorevBolgesi = "B1"))
        val acilista = tetiklenen
        o.onayiYenile()  // henüz onaysız
        assertEquals(acilista, tetiklenen)
        onayli = true
        o.onayiYenile()  // koordinatör onayladı
        assertEquals(acilista + 1, tetiklenen)
        o.onayiYenile()  // zaten onaylıydı: yeniden tetiklenmez
        assertEquals(acilista + 1, tetiklenen)
    }

    @Test
    fun oturum_gecersizse_uyari_cikar_onaysiz_hesapta_cikmaz() = runTest(dispatcher) {
        // Kübra'nın #126 incelemesi: oturum geçersizken kişi yeniden giriş yapması gerektiğini görmeli
        var kod = "hesap_onaysiz"
        val dao = SahteDao()
        val api = object : com.yardimrota.app.data.remote.ApiServisi by SahteApiServisi(gecikmeMs = 0) {
            override suspend fun ihtiyacGonder(istek: com.yardimrota.app.data.remote.IhtiyacIstegi): Response<Unit> =
                Response.error(if (kod == "hesap_onaysiz") 403 else 401,
                    """{"hata":"$kod","mesaj":"-"}""".toResponseBody("application/json".toMediaType()))
        }
        val o = OturumDeposu(Bellek(), { api })
        KayitDeposu(dao, {}).ihtiyacKaydet("ornek", "N01", 10, "kritik", Miktarlar(suL = 30.0))
        Senkronizator(dao, api, oturumSorunu = o::oturumGecersiz).calistir()
        assertFalse(o.yenidenGirisGerekli.value)

        kod = "oturum_gecersiz"
        val sonuc = Senkronizator(dao, api, oturumSorunu = o::oturumGecersiz).calistir()
        assertTrue(o.yenidenGirisGerekli.value)
        assertEquals(1, sonuc.bekleyen)  // kayıt kaybolmadı
        o.girisYap("saha.ayse", "gizliparola2")
        assertFalse(o.yenidenGirisGerekli.value)
    }
}
