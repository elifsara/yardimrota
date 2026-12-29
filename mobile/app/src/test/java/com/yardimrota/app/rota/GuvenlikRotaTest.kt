package com.yardimrota.app.rota

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.yardimrota.app.data.remote.RotaDto
import com.yardimrota.app.data.remote.SenaryoDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

/**
 * Güvensiz durağın telefonda çıkarılması sunucunun `nokta_guvenligi` sonucuyla aynı olmalı (#109). Örnekler:
 * `mobile/araclar/guvenlik_ornegi_uret.py`.
 */
class GuvenlikRotaTest {
    private val kok = File("../..").canonicalFile
    private val gson = Gson()
    private val ag: SokakAgi by lazy {
        GZIPInputStream(File(kok, "backend/app/planlama/veri/sokak_agi.json.gz").inputStream()).use { SokakAgi.oku(it) }
    }
    private val ornekler: List<JsonObject> by lazy {
        JsonParser.parseString(javaClass.getResource("/rota/guvenlik-ornekleri.json")!!.readText()).asJsonArray.map { it.asJsonObject }
    }

    private fun senaryo(dosya: String) = gson.fromJson(File(kok, "data/senaryolar/$dosya").readText(), SenaryoDto::class.java)
    private fun rota(o: JsonObject, alan: String) =
        gson.fromJson(o.getAsJsonObject(alan).deepCopy().apply { addProperty("plan_id", "p") }, RotaDto::class.java)

    private fun ayniMi(ad: String, beklenen: RotaDto, bulunan: RotaDto) {
        assertEquals(ad, beklenen.duraklar.map { it.noktaId }, bulunan.duraklar.map { it.noktaId })
        assertEquals(ad, beklenen.toplamKm, bulunan.toplamKm, 0.011)
        beklenen.duraklar.zip(bulunan.duraklar).forEach { (b, y) -> assertEquals("$ad ${b.noktaId}", b.varisDk, y.varisDk, 0.11) }
    }

    @Test
    fun guvensiz_durak_cikar_ve_geri_gelir_sunucuyla_ayni() {
        assertTrue(ornekler.size >= 5)
        for (o in ornekler) {
            val ad = "${o["senaryo"].asString} ${o["arac_id"].asString}"
            val s = senaryo(o["senaryo"].asString)
            val kapali = o.getAsJsonArray("kapali").map { k -> k.asJsonArray.map { it.asDouble } }
            val teslim = o.getAsJsonArray("teslim_edilen").map { it.asString }.toSet()
            val nokta = o["guvensiz"].asString
            val once = rota(o, "once")
            val sonra = CevrimdisiRota.duraklariDegistir(ag, s, once, kapali, teslim, setOf(nokta))
            ayniMi("$ad güvensiz", rota(o, "sonra"), sonra)
            val geri = CevrimdisiRota.duraklariDegistir(ag, s, sonra, kapali, teslim, emptySet(),
                once.duraklar.filter { it.noktaId == nokta })
            ayniMi("$ad geri", rota(o, "geri"), geri)
        }
    }

    @Test
    fun rotadan_cikinca_teslim_edilen_durak_geri_gelmez() {
        val o = ornekler.first()
        val s = senaryo(o["senaryo"].asString)
        val kapali = o.getAsJsonArray("kapali").map { k -> k.asJsonArray.map { it.asDouble } }
        val nokta = o["guvensiz"].asString
        val once = rota(o, "once")
        val sonra = CevrimdisiRota.duraklariDegistir(ag, s, once, kapali, emptySet(), setOf(nokta))
        // Şoför çevrimdışıyken durağı teslim etti, sonra nokta yeniden güvenli oldu
        val geri = CevrimdisiRota.duraklariDegistir(ag, s, sonra, kapali, setOf(nokta), emptySet(),
            once.duraklar.filter { it.noktaId == nokta })
        ayniMi("teslim edilmiş", sonra, geri)
    }
}
