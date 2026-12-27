package com.yardimrota.app

import androidx.lifecycle.viewModelScope
import com.yardimrota.app.data.SahteOnbellekDao
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.SahteApiServisi
import com.yardimrota.app.data.repo.KayitDeposu
import com.yardimrota.app.data.repo.OnbellekliVeri
import com.yardimrota.app.sync.Senkronizator
import com.yardimrota.app.ui.sofor.SoforViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** T3 ölçüm olayları doğru anda ve bir kez yazılıyor mu? (araclar/t3_olc.py bunlara güvenir) */
@OptIn(ExperimentalCoroutinesApi::class)
class OlcumKaydiTest {

    private val dispatcher = StandardTestDispatcher()
    private val satirlar = mutableListOf<String>()
    private val dao = SahteDao()
    private val depo = KayitDeposu(dao, senkronuTetikle = {}, yeniKimlik = { "k1" }, simdi = { "2027-02-01T10:00:00+03:00" })

    @Before fun kur() {
        Dispatchers.setMain(dispatcher)
        OlcumKaydi.yazici = { satirlar += it }
        OlcumKaydi.saat = { 5_000L }
    }

    @After fun sok() {
        Dispatchers.resetMain()
        OlcumKaydi.yazici = { }
    }

    private fun olaylar() = satirlar.map { it.substringBefore(" ") }

    @Test
    fun yol_kapanmasi_kaydedilince_ve_iletilince_yazilir() = runTest(dispatcher) {
        depo.yolKapanmasiKaydet("ornek", "N02", "N03")
        assertEquals("yol_kapanmasi_kaydedildi t=5000 id=k1 yol=N02-N03", satirlar.single())
        Senkronizator(dao, SahteApiServisi(gecikmeMs = 0)).calistir()
        assertEquals(listOf("yol_kapanmasi_kaydedildi", "yol_kapanmasi_iletildi"), olaylar())
        assertEquals("yol_kapanmasi_iletildi t=5000 id=k1 http=201", satirlar[1])
    }

    @Test
    fun yeni_rota_yalnizca_surum_degisince_yazilir() = runTest(dispatcher) {
        var surum = 1
        val api = SahteApiServisi(gecikmeMs = 0)
        val degisen = object : ApiServisi by api {
            override suspend fun aktifPlan(senaryoId: String) = api.aktifPlan(senaryoId).copy(surum = surum)
        }
        val vm = SoforViewModel(OnbellekliVeri(degisen, SahteOnbellekDao()), depo, "ornek", kontrolAraligiMs = 1_000)
        dispatcher.scheduler.runCurrent()
        vm.aracSec("A1")
        dispatcher.scheduler.runCurrent()
        dispatcher.scheduler.advanceTimeBy(1_001); dispatcher.scheduler.runCurrent()
        assertEquals(emptyList<String>(), olaylar())      // ilk yükleme ve aynı sürüm ölçüm değil

        surum = 2
        dispatcher.scheduler.advanceTimeBy(1_000); dispatcher.scheduler.runCurrent()
        assertEquals(listOf("yeni_rota_ekranda"), olaylar())
        assertEquals("yeni_rota_ekranda t=5000 plan=p-sahte surum=2 arac=A1", satirlar.single())
        vm.viewModelScope.cancel()
    }
}
