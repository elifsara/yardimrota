package com.yardimrota.app.rota

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.yardimrota.app.data.remote.SenaryoDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

/** Yoğun sokak (#121) telefonda sunucuyla aynı km'yi vermeli. Örnekler: `mobile/araclar/yogunluk_ornegi_uret.py`. */
class YogunlukTest {
    private val kok = File("../..").canonicalFile

    @Test
    fun yogun_sokakla_km_sunucuyla_ayni() {
        val ag = GZIPInputStream(File(kok, "backend/app/planlama/veri/sokak_agi.json.gz").inputStream()).use { SokakAgi.oku(it) }
        val s = Gson().fromJson(File(kok, "data/senaryolar/s1-temel.json").readText(), SenaryoDto::class.java)
        val o = JsonParser.parseString(javaClass.getResource("/rota/yogunluk-ornekleri.json")!!.readText()).asJsonObject
        assertEquals(o["carpan"].asDouble, YOGUNLUK_CARPANI, 0.0)
        val yogun = o.getAsJsonArray("yogun").map { k -> k.asJsonArray.map { it.asDouble } }
        val konumlar = s.depolar.associate { it.id to it.konum } + s.ihtiyacNoktalari.associate { it.id to it.konum }
        val harita = SokakHaritasi(ag, konumlar, 10.0, yogunSokaklar = yogun)
        val duz = SokakHaritasi(ag, konumlar, 10.0)
        var etkilenen = 0
        for ((cift, km) in o.getAsJsonObject("km").entrySet()) {
            val (a, b) = cift.split("-")
            assertEquals(cift, km.asDouble, harita.km(a, b), 1e-6)
            if (harita.km(a, b) > duz.km(a, b) + 1e-9) etkilenen++
        }
        assertTrue(etkilenen > 0)
    }
}
