package com.yardimrota.app.ui

import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.yardimrota.app.SahteDao
import com.yardimrota.app.data.SahteOnbellekDao
import com.yardimrota.app.data.remote.AktifPlanDto
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.RotaDto
import com.yardimrota.app.data.remote.SahteApiServisi
import com.yardimrota.app.data.remote.SenaryoDto
import com.yardimrota.app.data.repo.KayitDeposu
import com.yardimrota.app.data.repo.OnbellekliVeri
import com.yardimrota.app.rota.SokakAgi
import com.yardimrota.app.telsiz.TelsizGuvenligi
import com.yardimrota.app.telsiz.TelsizKapanmasi
import com.yardimrota.app.ui.sofor.SoforViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

/** Telsizle gelen kapanma şoför ekranındaki rotayı internetsiz yeniler (#96, 3. adım). */
@OptIn(ExperimentalCoroutinesApi::class)
class SoforTelsizTest {
    private val dispatcher = StandardTestDispatcher()
    private val kok = File("../..").canonicalFile
    private val gson = Gson()

    private val ag: SokakAgi by lazy {
        GZIPInputStream(File(kok, "backend/app/planlama/veri/sokak_agi.json.gz").inputStream()).use { SokakAgi.oku(it) }
    }
    // Sunucuyla üretilmiş örnek: S1, A1, kapanma rotayı değiştiriyor (CevrimdisiRotaTest ile aynı dosya)
    private val ornek = JsonParser.parseString(javaClass.getResource("/rota/sunucu-ornekleri.json")!!.readText())
        .asJsonArray.first().asJsonObject
    private val senaryo = gson.fromJson(File(kok, "data/senaryolar/${ornek["senaryo"].asString}").readText(), SenaryoDto::class.java)
    private fun rota(alan: String) =
        gson.fromJson(ornek.getAsJsonObject(alan).deepCopy().apply { addProperty("plan_id", "p1") }, RotaDto::class.java)
    private val kapanma = ornek.getAsJsonArray("yeni_kapali")[0].asJsonArray.map { it.asDouble }

    private var sunucuKapali = emptyList<List<Double>>()
    private var sunucuGuvensiz = emptyList<String>()
    private var simdi = 1_000_000L
    private var sunucuRotasi = rota("once")
    private var surum = 1
    private val api = object : ApiServisi by SahteApiServisi(0) {
        override suspend fun senaryo(senaryoId: String) =
            senaryo.copy(kapaliSokaklar = sunucuKapali, guvensizNoktalar = sunucuGuvensiz)
        override suspend fun aktifPlan(senaryoId: String) = AktifPlanDto("p1", surum, listOf("A1"))
        override suspend fun rota(planId: String, aracId: String) = sunucuRotasi
    }
    private val telsiz = MutableStateFlow<List<TelsizKapanmasi>>(emptyList())

    @Before fun kur() = Dispatchers.setMain(dispatcher)
    @After fun temizle() = Dispatchers.resetMain()

    private val guvenlik = MutableStateFlow<Map<String, TelsizGuvenligi>>(emptyMap())
    private val dao = SahteDao()

    private fun vm() = SoforViewModel(
        OnbellekliVeri(api, SahteOnbellekDao()), KayitDeposu(dao, {}), senaryo.id, kontrolAraligiMs = 1_000,
        telsizKapanmalari = telsiz, telsizGuvenlikleri = guvenlik, sokakAgi = { ag }, hesapDispatcher = dispatcher,
        saat = { simdi }
    )

    /** Test başarısız olsa da ekranın yoklama döngüsü kapanır; yoksa runTest bitmez. */
    private inline fun vmIle(blok: (SoforViewModel) -> Unit) {
        val vm = vm()
        try { blok(vm) } finally { vm.viewModelScope.cancel() }
    }

    private fun sira(r: RotaDto?) = r!!.duraklar.map { it.noktaId }

    @Test
    fun telsizle_gelen_kapanma_rotayi_sunucuyla_ayni_sekilde_yeniler() = runTest(dispatcher) {
        val vm = vm()
        vm.aracSec("A1")
        dispatcher.scheduler.runCurrent()
        assertEquals(sira(rota("once")), sira(vm.durum.value.rota))

        telsiz.value = listOf(TelsizKapanmasi(kapanma, "abc", 1))
        dispatcher.scheduler.runCurrent()
        val d = vm.durum.value
        assertEquals(sira(rota("sonra")), sira(d.rota))
        assertEquals(rota("sonra").toplamKm, d.rota!!.toplamKm, 0.011)
        assertTrue(d.telsizleYenilendi)
        assertTrue(kapanma in d.kapaliYerler)
        assertEquals(1, d.planSurumu)  // sunucu sürümü değişmedi

        // Bağlantı geldi, sunucu da kapanmayı öğrenip yeni sürüm yayınladı: sunucunun rotası geçerli olur
        sunucuKapali = listOf(kapanma); sunucuRotasi = rota("sonra"); surum = 2
        dispatcher.scheduler.advanceTimeBy(1_001); dispatcher.scheduler.runCurrent()
        assertFalse(vm.durum.value.telsizleYenilendi)
        assertEquals(sira(rota("sonra")), sira(vm.durum.value.rota))
        assertEquals(1, vm.durum.value.kapaliYerler.size)  // aynı kapanma iki kez çizilmez
        vm.viewModelScope.cancel()
    }

    @Test
    fun sunucu_kapanmayi_bilmiyorsa_yeni_surumde_de_telsiz_kapanmasi_uygulanir() = runTest(dispatcher) {
        val vm = vm()
        vm.aracSec("A1")
        dispatcher.scheduler.runCurrent()
        telsiz.value = listOf(TelsizKapanmasi(kapanma, "abc", 1))
        dispatcher.scheduler.runCurrent()
        surum = 2  // başka bir sebeple yeni sürüm; sunucu kapanmayı henüz bilmiyor
        dispatcher.scheduler.advanceTimeBy(1_001); dispatcher.scheduler.runCurrent()
        assertTrue(vm.durum.value.telsizleYenilendi)
        assertEquals(sira(rota("sonra")), sira(vm.durum.value.rota))
        vm.viewModelScope.cancel()
    }

    @Test
    fun sokak_agi_yoksa_rota_degismez_ama_kapanma_haritada_gorunur() = runTest(dispatcher) {
        val vm = SoforViewModel(OnbellekliVeri(api, SahteOnbellekDao()), KayitDeposu(SahteDao(), {}), senaryo.id,
            kontrolAraligiMs = 1_000, telsizKapanmalari = telsiz, sokakAgi = { null }, hesapDispatcher = dispatcher)
        vm.aracSec("A1")
        dispatcher.scheduler.runCurrent()
        telsiz.value = listOf(TelsizKapanmasi(kapanma, "abc", 1))
        dispatcher.scheduler.runCurrent()
        assertEquals(sira(rota("once")), sira(vm.durum.value.rota))
        assertFalse(vm.durum.value.telsizleYenilendi)
        vm.viewModelScope.cancel()
    }

    @Test
    fun guvensiz_durak_cikar_telsizle_yeniden_guvenli_olunca_geri_gelir() = runTest(dispatcher) {
        val vm = vm()
        vm.aracSec("A1")
        dispatcher.scheduler.runCurrent()
        val once = sira(vm.durum.value.rota)
        val nokta = once[1]
        vm.guvenlikBildir(nokta, guvenli = false)
        dispatcher.scheduler.runCurrent()
        assertTrue(nokta !in sira(vm.durum.value.rota))
        assertTrue(nokta in vm.durum.value.guvensizNoktalar)
        assertTrue(vm.durum.value.telsizleYenilendi)
        assertEquals(com.yardimrota.app.data.local.KayitTuru.NOKTA_GUVENLIGI, dao.kayitlar.value.single().tur)

        guvenlik.value = mapOf(nokta to TelsizGuvenligi(true, simdi / 1000 + 60))  // saha görevlisi telsizle "yeniden güvenli" dedi
        dispatcher.scheduler.runCurrent()
        assertEquals(once.sorted(), sira(vm.durum.value.rota).sorted())
        assertTrue(nokta !in vm.durum.value.guvensizNoktalar)
        vm.viewModelScope.cancel()
    }

    @Test
    fun bildirim_sunucuya_ulasinca_sunucunun_yeniden_guvenli_bilgisi_gecerli() = runTest(dispatcher) {
        // Kübra'nın #114 incelemesi, 1. madde
        vmIle { vm ->
            vm.aracSec("A1")
            dispatcher.scheduler.runCurrent()
            val nokta = sira(vm.durum.value.rota)[1]
            vm.guvenlikBildir(nokta, guvenli = false)
            dispatcher.scheduler.runCurrent()
            assertTrue(nokta !in sira(vm.durum.value.rota))

            // Kayıt sunucuya ulaştı; sonra sunucuda nokta yeniden güvenli oldu ve rota durakla geldi
            dao.sil(dao.kayitlar.value.single().cihazKayitId)
            sunucuGuvensiz = emptyList(); sunucuRotasi = rota("once"); surum = 2
            dispatcher.scheduler.advanceTimeBy(1_001); dispatcher.scheduler.runCurrent()
            assertTrue(nokta in sira(vm.durum.value.rota))
            assertTrue(nokta !in vm.durum.value.guvensizNoktalar)
        }
    }

    @Test
    fun baska_noktanin_telsiz_mesaji_soforun_daha_yeni_bildirimini_silmez() = runTest(dispatcher) {
        // Kübra'nın #114 incelemesi, 2. madde
        vmIle { vm ->
            vm.aracSec("A1")
            dispatcher.scheduler.runCurrent()
            val duraklar = sira(vm.durum.value.rota)
            val nokta = duraklar[1]
            guvenlik.value = mapOf(nokta to TelsizGuvenligi(true, simdi / 1000 - 600))  // 10 dk önce: güvenli
            dispatcher.scheduler.runCurrent()
            vm.guvenlikBildir(nokta, guvenli = false)  // şoför şimdi: güvensiz
            dispatcher.scheduler.runCurrent()
            assertTrue(nokta !in sira(vm.durum.value.rota))

            val baska = duraklar.last()
            guvenlik.value = guvenlik.value + (baska to TelsizGuvenligi(true, simdi / 1000 + 60))
            dispatcher.scheduler.runCurrent()
            assertTrue(nokta !in sira(vm.durum.value.rota))
            assertTrue(nokta in vm.durum.value.guvensizNoktalar)

            // Bildirim sunucuya ulaştıktan sonra da eski telsiz mesajı yeniden uygulanmaz
            dao.sil(dao.kayitlar.value.single().cihazKayitId)
            sunucuGuvensiz = listOf(nokta); surum = 2
            dispatcher.scheduler.advanceTimeBy(1_001); dispatcher.scheduler.runCurrent()
            guvenlik.value = guvenlik.value + ("N99" to TelsizGuvenligi(true, simdi / 1000 + 120))
            dispatcher.scheduler.runCurrent()
            assertTrue(nokta in vm.durum.value.guvensizNoktalar)
        }
    }
}
