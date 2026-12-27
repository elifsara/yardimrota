package com.yardimrota.app.data

import com.yardimrota.app.data.local.Onbellek
import com.yardimrota.app.data.local.OnbellekDao
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.AktifPlanDto
import com.yardimrota.app.data.remote.SahteApiServisi
import com.yardimrota.app.data.repo.OnbellekliVeri
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class SahteOnbellekDao : OnbellekDao {
    val kayitlar = mutableMapOf<String, Onbellek>()
    override suspend fun yaz(kayit: Onbellek) { kayitlar[kayit.anahtar] = kayit }
    override suspend fun oku(anahtar: String) = kayitlar[anahtar]
}

class OnbellekliVeriTest {

    private val dao = SahteOnbellekDao()
    private var agVar = true
    private var aktifPlanHatasi: Int? = null
    private val api = object : ApiServisi by SahteApiServisi(0) {
        override suspend fun senaryo(senaryoId: String) =
            if (agVar) SahteApiServisi(0).senaryo(senaryoId) else throw IOException("ağ yok")
        override suspend fun rota(planId: String, aracId: String) =
            if (agVar) SahteApiServisi(0).rota(planId, aracId) else throw IOException("ağ yok")
        override suspend fun aktifPlan(senaryoId: String): AktifPlanDto {
            aktifPlanHatasi?.let { throw HttpException(Response.error<Any>(it, "{}".toResponseBody())) }
            return SahteApiServisi(0).aktifPlan(senaryoId)
        }
    }
    private var saat = 1_000L
    private val veri = OnbellekliVeri(api, dao, simdi = { saat })

    @Test
    fun ag_varken_sunucudan_gelir_ve_onbellege_yazilir() = runTest {
        val s = veri.senaryo("ornek")
        assertFalse(s.onbellekten)
        assertEquals(3, s.veri.ihtiyacNoktalari.size)
        assertTrue("senaryo/ornek" in dao.kayitlar)
    }

    @Test
    fun ag_yokken_son_yanit_ve_alindigi_zaman_doner() = runTest {
        veri.rota("p-sahte", "A1")
        agVar = false; saat = 9_000L
        val r = veri.rota("p-sahte", "A1")
        assertTrue(r.onbellekten)
        assertEquals(1_000L, r.zaman)
        assertEquals("N01", r.veri.duraklar.first().noktaId)
        // geçilecek noktalar önbellekten de geri gelir (#28)
        assertEquals("D1", r.veri.duraklar.first { it.noktaId == "N02" }.gecisler.single().id)
    }

    @Test
    fun ag_yok_ve_onbellek_bossa_hata_firlar() = runTest {
        agVar = false
        try { veri.senaryo("ornek"); fail("hata bekleniyordu") } catch (_: IOException) {}
    }

    @Test
    fun sunucu_5xx_ise_onbellek_4xx_ise_hata() = runTest {
        veri.aktifPlan("ornek")
        aktifPlanHatasi = 503
        assertTrue(veri.aktifPlan("ornek").onbellekten)
        aktifPlanHatasi = 404       // plan_yok: eski plan gösterilmemeli
        try { veri.aktifPlan("ornek"); fail("hata bekleniyordu") } catch (e: HttpException) { assertEquals(404, e.code()) }
    }
}
