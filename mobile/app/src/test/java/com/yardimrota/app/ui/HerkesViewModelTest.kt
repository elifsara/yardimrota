package com.yardimrota.app.ui

import com.google.gson.Gson
import com.yardimrota.app.data.SahteOnbellekDao
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.SahteApiServisi
import com.yardimrota.app.data.remote.SenaryoDto
import com.yardimrota.app.data.repo.OnbellekliVeri
import com.yardimrota.app.rota.SokakAgi
import com.yardimrota.app.rota.YerTuru
import com.yardimrota.app.telsiz.TelsizKapanmasi
import com.yardimrota.app.ui.herkes.HerkesViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

@OptIn(ExperimentalCoroutinesApi::class)
class HerkesViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val kok = File("../..").canonicalFile
    private val ag: SokakAgi by lazy {
        GZIPInputStream(File(kok, "backend/app/planlama/veri/sokak_agi.json.gz").inputStream()).use { SokakAgi.oku(it) }
    }
    private val s1 = Gson().fromJson(File(kok, "data/senaryolar/s1-temel.json").readText(), SenaryoDto::class.java)
    private val api = object : ApiServisi by SahteApiServisi(0) {
        override suspend fun senaryo(senaryoId: String) = s1
        override suspend fun aktifPlan(senaryoId: String) = throw java.io.IOException("plan yok")
    }

    @Before fun kur() = Dispatchers.setMain(dispatcher)
    @After fun temizle() = Dispatchers.resetMain()

    @Test
    fun dokunulan_yerden_en_yakin_yerler_ve_telsizle_gelen_kapanma() = runTest(dispatcher) {
        val telsiz = MutableStateFlow<List<TelsizKapanmasi>>(emptyList())
        val vm = HerkesViewModel(OnbellekliVeri(api, SahteOnbellekDao()), "s1", { ag }, telsiz, dispatcher)
        advanceUntilIdle()
        assertEquals(null, vm.durum.value.hata)
        vm.konumSec(38.6748, 39.2225)
        advanceUntilIdle()
        val d = vm.durum.value
        assertEquals(YerTuru.entries.toList(), d.sonuclar.map { it.hedef.tur })
        assertTrue(d.koridorlar.isEmpty())  // plan alınamadı, koridor yok; ekran yine çalışır
        vm.sec(YerTuru.KARAKOL)
        assertEquals(YerTuru.KARAKOL, vm.durum.value.seciliRota!!.hedef.tur)

        // Telsizle kapanma gelir: seçili konum için yeniden hesaplanır, kapanma haritaya eklenir
        val rota = vm.durum.value.seciliRota!!
        val (p, q) = rota.cizgi[rota.cizgi.size / 2] to rota.cizgi[rota.cizgi.size / 2 + 1]
        telsiz.value = listOf(TelsizKapanmasi(listOf((p[0] + q[0]) / 2, (p[1] + q[1]) / 2), "abc", 1))
        advanceUntilIdle()
        assertEquals(1, vm.durum.value.kapaliYerler.size)
        assertNotNull(vm.durum.value.seciliRota)
        assertTrue(vm.durum.value.seciliRota!!.cizgi != rota.cizgi)
    }

    @Test
    fun guvensiz_toplanma_alani_onerilmez() {
        // Kübra'nın #114 incelemesi, 3. madde
        val hepsi = HerkesViewModel.hedefler(s1).filter { it.tur == YerTuru.TOPLANMA }.map { it.id }
        assertTrue("N01" in hepsi)
        val guvensizli = HerkesViewModel.hedefler(s1.copy(guvensizNoktalar = listOf("N01")))
            .filter { it.tur == YerTuru.TOPLANMA }.map { it.id }
        assertEquals(hepsi - "N01", guvensizli)
    }
}
