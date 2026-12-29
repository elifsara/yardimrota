package com.yardimrota.app.ui

import com.yardimrota.app.SahteDao
import com.yardimrota.app.data.local.KayitTuru
import com.yardimrota.app.data.remote.Miktarlar
import com.yardimrota.app.data.remote.SahteApiServisi
import com.yardimrota.app.data.repo.KayitDeposu
import com.yardimrota.app.data.repo.OnbellekliVeri
import com.yardimrota.app.data.SahteOnbellekDao
import com.yardimrota.app.ui.saha.SahaViewModel
import com.yardimrota.app.ui.sofor.SoforViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val dao = SahteDao()
    private var tetiklenme = 0
    private val depo = KayitDeposu(dao, senkronuTetikle = { tetiklenme++ })
    private val api = SahteApiServisi(gecikmeMs = 0)
    private val veri = OnbellekliVeri(api, SahteOnbellekDao())

    @Before fun kur() = Dispatchers.setMain(dispatcher)
    @After fun temizle() = Dispatchers.resetMain()

    @Test
    fun saha_noktalari_yukler_ve_gecerli_ihtiyaci_kuyruga_yazar() = runTest(dispatcher) {
        val vm = SahaViewModel(veri, depo, "ornek")
        advanceUntilIdle()
        assertEquals(3, vm.durum.value.noktalar.size)

        assertNull(vm.ihtiyacKaydet("N01", 120, "kritik", Miktarlar(suL = 360.0)))
        advanceUntilIdle()
        assertEquals(KayitTuru.IHTIYAC, dao.kayitlar.value.single().tur)
        assertEquals(1, tetiklenme)
        assertTrue(vm.durum.value.mesaj!!.startsWith("Kaydedildi"))
    }

    @Test
    fun saha_hic_bildirim_gelmeyenler_once_kaydedince_son_bildirim_dolar() = runTest(dispatcher) {
        val vm = SahaViewModel(veri, depo, "ornek")
        advanceUntilIdle()
        // Sahte senaryoda yalnızca N02'den bildirim gelmiş; ötekiler kontrol edilecek, listenin başında.
        assertEquals(listOf("N01", "N03", "N02"), vm.durum.value.noktalar.map { it.id })
        assertNull(vm.ihtiyacKaydet("N01", 40, "kritik", Miktarlar(suL = 120.0)))
        advanceUntilIdle()
        assertTrue(vm.durum.value.noktalar.single { it.id == "N01" }.sonBildirim != null)
        assertEquals("N01", vm.durum.value.noktalar.first().id)  // kaydedince liste zıplamaz
    }

    @Test
    fun saha_yogun_yol_kuyruga_yazilir_bitince_isaret_kalkar() = runTest(dispatcher) {
        val vm = SahaViewModel(veri, depo, "ornek")
        advanceUntilIdle()
        assertNull(vm.yolYogunluguBildir(listOf(38.6800, 39.2300), yogun = true))
        advanceUntilIdle()
        assertEquals(listOf(listOf(38.6800, 39.2300)), vm.durum.value.yogunYerler)
        assertNull(vm.yolYogunluguBildir(listOf(38.6801, 39.2301), yogun = false))  // aynı sokakta, 100 m'den yakın
        advanceUntilIdle()
        assertTrue(vm.durum.value.yogunYerler.isEmpty())
        assertEquals(listOf(KayitTuru.YOL_YOGUNLUGU, KayitTuru.YOL_YOGUNLUGU), dao.kayitlar.value.map { it.tur })
        assertEquals("Geçersiz konum", vm.yolYogunluguBildir(listOf(99.0, 0.0), yogun = true))
    }

    @Test
    fun saha_cevaplardan_oncelik_hesaplanir() = runTest(dispatcher) {
        val vm = SahaViewModel(veri, depo, "ornek")
        advanceUntilIdle()
        val c = com.yardimrota.app.data.remote.AciliyetCevaplari(3.0, 0, 0, "bina", false, 2.0)
        assertNull(vm.ihtiyacKaydet("N01", 40, "normal", Miktarlar(suL = 120.0), c))
        advanceUntilIdle()
        assertEquals("kritik", vm.durum.value.noktalar.single { it.id == "N01" }.oncelik)
        val istek = com.google.gson.Gson().fromJson(dao.kayitlar.value.single().govdeJson,
            com.yardimrota.app.data.remote.IhtiyacIstegi::class.java)
        assertEquals("kritik", istek.oncelik)
        assertEquals(c, istek.aciliyet)
        assertEquals("Hasta, yaralı ya da bebek-yaşlı-engelli sayısı toplam kişiden fazla olamaz",
            vm.ihtiyacKaydet("N01", 5, "normal", Miktarlar(suL = 1.0), c.copy(hassas = 6)))
    }

    @Test
    fun saha_kaydedilen_ihtiyac_listede_hemen_ve_yeniden_yuklemede_gorunur() = runTest(dispatcher) {
        val vm = SahaViewModel(veri, depo, "ornek")
        advanceUntilIdle()
        val talep = Miktarlar(suL = 999.0, battaniye = 7.0)
        assertNull(vm.ihtiyacKaydet("N01", 321, "normal", talep))
        advanceUntilIdle()
        fun n01() = vm.durum.value.noktalar.single { it.id == "N01" }
        assertEquals(321, n01().kisi)
        assertEquals("normal", n01().oncelik)
        assertEquals(talep, n01().talep)

        // Kayıt henüz sunucuya gitmedi; sunucu eski değeri dönse de liste geri dönmemeli.
        vm.noktalariYukle()
        advanceUntilIdle()
        assertEquals(321, n01().kisi)
        assertEquals(3, vm.durum.value.noktalar.size)
    }

    @Test
    fun saha_gecersiz_girisi_reddeder() = runTest(dispatcher) {
        val vm = SahaViewModel(veri, depo, "ornek")
        advanceUntilIdle()
        assertEquals("Kişi sayısı negatif olamaz", vm.ihtiyacKaydet("N01", -1, "kritik", Miktarlar(suL = 1.0)))
        assertEquals("Miktarlar negatif olamaz", vm.ihtiyacKaydet("N01", 5, "kritik", Miktarlar(suL = -1.0)))
        assertEquals("En az bir malzeme miktarı girin", vm.ihtiyacKaydet("N01", 5, "kritik", Miktarlar()))
        assertEquals("Nokta bulunamadı", vm.ihtiyacKaydet("N99", 5, "kritik", Miktarlar(suL = 1.0)))
        assertEquals("Geçersiz konum", vm.yolKapanmasiBildir(listOf(38.68)))
        assertEquals("Geçersiz konum", vm.yolKapanmasiBildir(listOf(99.0, 39.2)))
        advanceUntilIdle()
        assertTrue(dao.kayitlar.value.isEmpty())
    }

    @Test
    fun sofor_rota_yukler_ve_ayni_duragi_iki_kez_teslim_ettirmez() = runTest(dispatcher) {
        val vm = SoforViewModel(veri, depo, "ornek")
        advanceUntilIdle()
        assertEquals(listOf("A1", "A2"), vm.durum.value.araclar)

        vm.aracSec("A1")
        dispatcher.scheduler.runCurrent()
        assertEquals(2, vm.durum.value.rota!!.duraklar.size)

        val yuk = vm.durum.value.rota!!.duraklar.first().yuk
        assertNull(vm.teslimEt("N01", yuk))
        assertEquals("Bu durak zaten teslim edildi", vm.teslimEt("N01", yuk))
        assertEquals("Durak bu rotada yok", vm.teslimEt("N03", yuk))
        dispatcher.scheduler.runCurrent()
        assertEquals(KayitTuru.TESLIMAT, dao.kayitlar.value.single().tur)
        assertEquals(setOf("N01"), vm.durum.value.teslimEdilenler)
        vm.viewModelScope.cancel()   // sürüm kontrol döngüsünü durdur
    }

    @Test
    fun sofor_plan_surumu_degisince_rotayi_yeniden_ceker() = runTest(dispatcher) {
        var surum = 1
        var rotaCagrisi = 0
        val degisenApi = object : com.yardimrota.app.data.remote.ApiServisi by api {
            override suspend fun aktifPlan(senaryoId: String) = api.aktifPlan(senaryoId).copy(surum = surum)
            override suspend fun rota(planId: String, aracId: String) = api.rota(planId, aracId).also { rotaCagrisi++ }
        }
        val vm = SoforViewModel(OnbellekliVeri(degisenApi, SahteOnbellekDao()), depo, "ornek", kontrolAraligiMs = 1_000)
        dispatcher.scheduler.runCurrent()
        vm.aracSec("A1")
        dispatcher.scheduler.runCurrent()
        assertEquals(1, rotaCagrisi)

        dispatcher.scheduler.advanceTimeBy(1_001); dispatcher.scheduler.runCurrent()
        assertEquals(1, rotaCagrisi)              // sürüm aynı, yeniden çekilmez

        surum = 2                                  // ör. yol kapandı, sunucu planı güncelledi
        dispatcher.scheduler.advanceTimeBy(1_000); dispatcher.scheduler.runCurrent()
        assertEquals(2, rotaCagrisi)
        assertEquals(2, vm.durum.value.planSurumu)
        vm.viewModelScope.cancel()
    }

    @Test
    fun saha_kapali_yolu_konumla_kuyruga_yazar_ve_haritada_gosterir() = runTest(dispatcher) {
        val vm = SahaViewModel(veri, depo, "ornek")
        advanceUntilIdle()
        assertNull(vm.yolKapanmasiBildir(listOf(38.6795, 39.2291)))
        advanceUntilIdle()
        val kayit = dao.kayitlar.value.single()
        assertEquals(KayitTuru.YOL_KAPANMASI, kayit.tur)
        val govde = com.google.gson.JsonParser.parseString(kayit.govdeJson).asJsonObject
        assertEquals(listOf(38.6795, 39.2291), govde.getAsJsonArray("konum").map { it.asDouble })
        assertTrue("a ve b gönderilmez", !govde.has("a") && !govde.has("b"))
        assertEquals(listOf(listOf(38.6795, 39.2291)), vm.durum.value.kapaliYerler)
    }

    /** #60: ekran yeniden açılınca (yeni ViewModel) teslim edilen durak hâlâ teslim edilmiş görünür. */
    @Test
    fun sofor_teslim_durumu_yeni_ekranda_da_kalir() = runTest(dispatcher) {
        val onbellek = SahteOnbellekDao()
        val ilk = SoforViewModel(OnbellekliVeri(api, onbellek), depo, "ornek")
        dispatcher.scheduler.runCurrent()
        ilk.aracSec("A1"); dispatcher.scheduler.runCurrent()
        assertNull(ilk.teslimEt("N01", ilk.durum.value.rota!!.duraklar.first().yuk))
        dispatcher.scheduler.runCurrent()
        ilk.viewModelScope.cancel()

        val ikinci = SoforViewModel(OnbellekliVeri(api, onbellek), depo, "ornek")
        dispatcher.scheduler.runCurrent()
        ikinci.aracSec("A1"); dispatcher.scheduler.runCurrent()
        assertEquals(setOf("N01"), ikinci.durum.value.teslimEdilenler)
        assertEquals("Bu durak zaten teslim edildi", ikinci.teslimEt("N01", ikinci.durum.value.rota!!.duraklar.first().yuk))
        ikinci.viewModelScope.cancel()
    }

    /** #60: ekran açıkken bağlantı koparsa çevrimdışı uyarısı çıkar, gelince kalkar. */
    @Test
    fun sofor_baglanti_koparsa_cevrimdisi_uyarisi_cikar() = runTest(dispatcher) {
        var bagli = true
        val kopan = object : com.yardimrota.app.data.remote.ApiServisi by api {
            override suspend fun aktifPlan(senaryoId: String) =
                if (bagli) api.aktifPlan(senaryoId) else throw java.io.IOException("ağ yok")
        }
        val vm = SoforViewModel(OnbellekliVeri(kopan, SahteOnbellekDao()), depo, "ornek", kontrolAraligiMs = 1_000)
        dispatcher.scheduler.runCurrent()
        vm.aracSec("A1"); dispatcher.scheduler.runCurrent()
        assertNull(vm.durum.value.onbellekZamani)

        bagli = false
        dispatcher.scheduler.advanceTimeBy(1_001); dispatcher.scheduler.runCurrent()
        assertTrue(vm.durum.value.onbellekZamani != null)
        assertEquals(2, vm.durum.value.rota!!.duraklar.size)   // eldeki rota kalır

        bagli = true
        dispatcher.scheduler.advanceTimeBy(1_000); dispatcher.scheduler.runCurrent()
        assertNull(vm.durum.value.onbellekZamani)
        vm.viewModelScope.cancel()
    }

    @Test
    fun sofor_plakasi_eslesirse_arac_secilmeden_rota_acilir() = runTest(dispatcher) {
        // #134: hesap açarken plaka girildi; giriş yapınca araç seçtirilmez
        val v = OnbellekliVeri(com.yardimrota.app.data.remote.SahteApiServisi(0), SahteOnbellekDao())
        val vm = SoforViewModel(v, depo, "ornek", benimPlakam = { "23 bh 6021" })
        try {
            dispatcher.scheduler.runCurrent()
            assertEquals("A2", vm.durum.value.seciliArac)
            assertTrue(vm.durum.value.aracPlakadan)
            assertEquals("23 BH 6021", vm.durum.value.seciliPlaka)
            assertEquals("A2", vm.durum.value.rota?.aracId)
        } finally { vm.viewModelScope.cancel() }

        val bilinmeyen = SoforViewModel(v, depo, "ornek", benimPlakam = { "00 TMS 99" })
        try {
            dispatcher.scheduler.runCurrent()
            assertNull(bilinmeyen.durum.value.seciliArac)  // eşleşmedi: eskisi gibi seçilir
            assertFalse(bilinmeyen.durum.value.aracPlakadan)
        } finally { bilinmeyen.viewModelScope.cancel() }
    }

    @Test
    fun plaka_karsilastirmasi_bosluk_ve_harf_buyuklugunu_saymaz() {
        val araclar = listOf(com.yardimrota.app.data.remote.AracDto("A1", "D1", 1.0, plaka = "00 TMS 01"),
            com.yardimrota.app.data.remote.AracDto("A2", "D1", 1.0, plaka = null))
        assertEquals("A1", SoforViewModel.plakadanArac(araclar, listOf("A1", "A2"), "00tms01"))
        assertEquals("A1", SoforViewModel.plakadanArac(araclar, listOf("A1"), "00-TMS-01"))
        assertNull(SoforViewModel.plakadanArac(araclar, listOf("A2"), "00 TMS 01"))  // araç planda yok
        assertNull(SoforViewModel.plakadanArac(araclar, listOf("A1", "A2"), null))
    }
}
