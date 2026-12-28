package com.yardimrota.app.rota

import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.yardimrota.app.data.remote.SenaryoDto
import com.yardimrota.app.ui.herkes.HerkesViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

/**
 * Herkese açık web sayfası (web/herkes/yakin-yerler.js) telefonla aynı sonucu vermeli. Örnekleri JavaScript
 * hesabı üretir (`node web/herkes/test/ornek_uret.mjs`); burada aynı girdiler YakinYerler ile yeniden hesaplanır.
 */
class HerkesWebEsitlikTest {
    private val kok = File("../..").canonicalFile
    private val ag: SokakAgi by lazy {
        GZIPInputStream(File(kok, "backend/app/planlama/veri/sokak_agi.json.gz").inputStream()).use { SokakAgi.oku(it) }
    }

    private fun konumlar(j: com.google.gson.JsonArray) = j.map { k -> k.asJsonArray.map { it.asDouble } }

    @Test
    fun web_hesabi_telefonla_ayni() {
        val dosya = JsonParser.parseString(File(kok, "web/herkes/test/ornekler.json").readText()).asJsonObject
        val s = Gson().fromJson(File(kok, "data/senaryolar/${dosya["senaryo"].asString}").readText(), SenaryoDto::class.java)
        val hedefler = HerkesViewModel.hedefler(s)
        var sayi = 0
        for (o in dosya.getAsJsonArray("ornekler").map { it.asJsonObject }) {
            val koridorlar = o.getAsJsonArray("koridorlar").map { konumlar(it.asJsonArray) }
            val h = YakinYerler(ag, hedefler, konumlar(o.getAsJsonArray("kapali")), koridorlar)
            for (r in o.getAsJsonArray("sonuclar").map { it.asJsonObject }) {
                val yer = r.getAsJsonArray("yer").map { it.asDouble }
                val bulunan = h.enYakinlar(yer[0], yer[1])
                val beklenen = r.getAsJsonArray("yerler").map { it.asJsonObject }
                val ad = "${o["ad"].asString} $yer"
                assertEquals(ad, beklenen.map { it["tur"].asString to it["id"].asString }, bulunan.map { it.hedef.tur.name to it.hedef.id })
                beklenen.zip(bulunan).forEach { (b, y) -> karsilastir(ad, b, y) }
                sayi += beklenen.size
            }
        }
        assertTrue(sayi > 300)
    }

    private fun karsilastir(ad: String, b: JsonObject, y: YerRotasi) {
        assertEquals("$ad ${y.hedef.id} km", b["km"].asDouble, y.km, 1e-9)
        assertEquals("$ad ${y.hedef.id} koridor", b["koridor_km"].asDouble, y.koridorKm, 1e-9)
        assertEquals("$ad ${y.hedef.id} çizgi", b["cizgi_uzunlugu"].asInt, y.cizgi.size)
    }
}
