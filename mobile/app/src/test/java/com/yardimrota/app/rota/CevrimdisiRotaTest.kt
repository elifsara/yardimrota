package com.yardimrota.app.rota

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.yardimrota.app.data.remote.RotaDto
import com.yardimrota.app.data.remote.SenaryoDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream
import kotlin.math.abs

/**
 * Telefondaki rota hesabı sunucunun planlama motoruyla aynı sonucu vermeli. Örnekler sunucuyla üretildi:
 * `cd backend && python ../mobile/araclar/rota_ornegi_uret.py` (sokak ağı ya da planlama değişince yeniden).
 */
class CevrimdisiRotaTest {

    private val kok = File("../..").canonicalFile
    private val gson = Gson()

    private val ag: SokakAgi by lazy {
        GZIPInputStream(File(kok, "backend/app/planlama/veri/sokak_agi.json.gz").inputStream()).use { SokakAgi.oku(it) }
    }

    private fun senaryo(dosya: String): SenaryoDto =
        gson.fromJson(File(kok, "data/senaryolar/$dosya").readText(), SenaryoDto::class.java)

    private val ornekler: List<JsonObject> by lazy {
        val metin = javaClass.getResource("/rota/sunucu-ornekleri.json")!!.readText()
        JsonParser.parseString(metin).asJsonArray.map { it.asJsonObject }
    }

    private fun rota(o: JsonObject, alan: String): RotaDto =
        gson.fromJson(o.getAsJsonObject(alan).deepCopy().apply { addProperty("plan_id", "p") }, RotaDto::class.java)

    private fun konumlar(o: JsonObject, alan: String): List<List<Double>> =
        o.getAsJsonArray(alan).map { k -> k.asJsonArray.map { it.asDouble } }

    @Test
    fun sokak_agi_sunucudakiyle_ayni_boyutta_okunur() {
        assertTrue(ag.boyut > 50_000)
        assertEquals(ag.komsuBas.size, ag.boyut + 1)
    }

    @Test
    fun yeni_kapanmada_telefondaki_rota_sunucuyla_ayni() {
        assertTrue(ornekler.size >= 5)
        for (o in ornekler) {
            val ad = "${o["senaryo"].asString} ${o["arac_id"].asString}"
            val once = rota(o, "once")
            val beklenen = rota(o, "sonra")
            val yeni = CevrimdisiRota.yenile(ag, senaryo(o["senaryo"].asString), once, konumlar(o, "onceki_kapali"),
                konumlar(o, "yeni_kapali"), o.getAsJsonArray("teslim_edilen").map { it.asString }.toSet())
            if (!o["degisti"].asBoolean) { assertNull(ad, yeni); continue }
            requireNotNull(yeni) { "$ad: sunucu rotayı değiştirdi, telefon değiştirmedi" }
            assertEquals(ad, beklenen.duraklar.map { it.noktaId }, yeni.duraklar.map { it.noktaId })
            assertEquals(ad, beklenen.toplamKm, yeni.toplamKm, 0.011)
            for ((b, y) in beklenen.duraklar.zip(yeni.duraklar)) {
                assertEquals("$ad ${b.noktaId}", b.varisDk, y.varisDk, 0.11)
                val bc = b.yolCizgisi.orEmpty()
                val yc = y.yolCizgisi.orEmpty()
                assertEquals("$ad ${b.noktaId} çizgi", bc.size, yc.size)
                assertTrue("$ad ${b.noktaId} çizgi", bc.zip(yc).all { (p, q) -> abs(p[0] - q[0]) < 1e-9 && abs(p[1] - q[1]) < 1e-9 })
            }
        }
    }

    @Test
    fun rotadan_uzak_kapanma_rotayi_degistirmez() {
        val o = ornekler.first()
        val once = rota(o, "once")
        val uzak = listOf(listOf(ag.enlem[0], ag.boylam[0]))  // ağın ilk düğümü, şehrin kenarı
        val yeni = CevrimdisiRota.yenile(ag, senaryo(o["senaryo"].asString), once, konumlar(o, "onceki_kapali"), uzak, emptySet())
        assertNull(yeni)
    }
}
