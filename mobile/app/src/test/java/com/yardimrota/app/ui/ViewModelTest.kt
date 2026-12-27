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
    fun saha_gecersiz_girisi_reddeder() = runTest(dispatcher) {
        val vm = SahaViewModel(veri, depo, "ornek")
        advanceUntilIdle()
        assertEquals("Kişi sayısı negatif olamaz", vm.ihtiyacKaydet("N01", -1, "kritik", Miktarlar(suL = 1.0)))
        assertEquals("Miktarlar negatif olamaz", vm.ihtiyacKaydet("N01", 5, "kritik", Miktarlar(suL = -1.0)))
        assertEquals("En az bir malzeme miktarı girin", vm.ihtiyacKaydet("N01", 5, "kritik", Miktarlar()))
        assertEquals("Nokta bulunamadı", vm.ihtiyacKaydet("N99", 5, "kritik", Miktarlar(suL = 1.0)))
        assertEquals("İki farklı nokta seçin", vm.yolKapanmasiBildir("N01", "N01"))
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
}
