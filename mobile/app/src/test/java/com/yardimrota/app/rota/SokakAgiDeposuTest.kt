package com.yardimrota.app.rota

import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.SahteApiServisi
import kotlinx.coroutines.test.runTest
import okhttp3.Headers.Companion.headersOf
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import retrofit2.Response
import java.io.File
import java.util.zip.GZIPInputStream

class SokakAgiDeposuTest {

    @get:Rule val klasor = TemporaryFolder()

    private val agJson: ByteArray by lazy {
        GZIPInputStream(File("../../backend/app/planlama/veri/sokak_agi.json.gz").inputStream()).use { it.readBytes() }
    }

    /** Sunucu gibi davranır: ETag aynıysa 304. [govde] bozuk veri denemesi için değiştirilebilir. */
    private inner class Sunucu(var govde: ByteArray, var etiket: String = "\"v1\"") : ApiServisi by SahteApiServisi(0) {
        val istenenEtiketler = mutableListOf<String?>()
        override suspend fun sokakAgi(etiket: String?): Response<ResponseBody> {
            istenenEtiketler.add(etiket)
            if (etiket == this.etiket) return Response.success(304, "".toResponseBody(null))
            return Response.success(govde.toResponseBody("application/json".toMediaType()), headersOf("ETag", this.etiket))
        }
    }

    @Test
    fun ag_indirilir_saklanir_ve_degismediyse_yeniden_indirilmez() = runTest {
        val sunucu = Sunucu(agJson)
        val depo = SokakAgiDeposu(sunucu, klasor.root)
        assertNull(depo.ag())
        assertTrue(depo.guncelle())
        assertTrue(depo.guncelle().not())  // 304
        assertEquals(listOf(null, "\"v1\""), sunucu.istenenEtiketler)
        // Uygulama yeniden açıldı: ağ dosyadan okunur
        val yeniden = SokakAgiDeposu(sunucu, klasor.root).ag()
        assertNotNull(yeniden)
        assertTrue(yeniden!!.boyut > 50_000)
        assertTrue(File(klasor.root, "sokak_agi.json.gz").length() < agJson.size / 3)
    }

    @Test
    fun bozuk_indirme_eski_agi_bozmaz() = runTest {
        val sunucu = Sunucu(agJson)
        val depo = SokakAgiDeposu(sunucu, klasor.root)
        assertTrue(depo.guncelle())
        sunucu.govde = agJson.copyOf(agJson.size / 2)  // bağlantı yarıda koptu
        sunucu.etiket = "\"v2\""
        assertFalse(depo.guncelle())
        assertTrue(SokakAgiDeposu(sunucu, klasor.root).ag()!!.boyut > 50_000)
    }

    @Test
    fun sahte_sunucuda_ag_yok() = runTest {
        val depo = SokakAgiDeposu(SahteApiServisi(0), klasor.root)
        assertFalse(depo.guncelle())
        assertFalse(depo.varMi)
    }
}
