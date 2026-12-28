package com.yardimrota.app.rota

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.yardimrota.app.data.remote.RotaDto
import com.yardimrota.app.data.remote.SenaryoDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

/** GPS konumundan sıradaki durağa sokak mesafesi: rota hesabıyla aynı harita, kapalı yol kapalı. */
class KonumMesafesiTest {
    private val kok = File("../..").canonicalFile
    private val gson = Gson()
    private val ag: SokakAgi by lazy {
        GZIPInputStream(File(kok, "backend/app/planlama/veri/sokak_agi.json.gz").inputStream()).use { SokakAgi.oku(it) }
    }
    private val s1 = gson.fromJson(File(kok, "data/senaryolar/s1-temel.json").readText(), SenaryoDto::class.java)
    private val rota: RotaDto by lazy {
        val o = JsonParser.parseString(javaClass.getResource("/rota/guvenlik-ornekleri.json")!!.readText()).asJsonArray
            .map { it.asJsonObject }.first { it["senaryo"].asString == "s1-temel.json" && it.getAsJsonArray("kapali").isEmpty }
        gson.fromJson(o.getAsJsonObject("once").deepCopy().apply { addProperty("plan_id", "p") }, RotaDto::class.java)
    }
    private val konumlar = s1.depolar.associate { it.id to it.konum } + s1.ihtiyacNoktalari.associate { it.id to it.konum }

    @Test
    fun depodaki_aracin_mesafesi_rotanin_ilk_bacagina_esit() {
        val depo = s1.araclar.first { it.id == rota.aracId }.depo
        val ilk = rota.duraklar.minBy { it.sira }
        val m = KonumMesafesi.siradakiDuraga(ag, s1, rota, emptySet(), emptyList(), konumlar.getValue(depo))
        assertTrue(m is KonumMesafesi.Sonuc.Mesafe)
        m as KonumMesafesi.Sonuc.Mesafe
        assertEquals(ilk.noktaId, m.noktaId)
        assertEquals(SokakHaritasi(ag, konumlar, 0.0).km(depo, ilk.noktaId), m.km, 1e-9)
        assertTrue(m.cizgi.size > 2)
    }

    @Test
    fun teslim_edilen_atlanir_harita_disi_ve_bitmis_rota_ayri_bildirilir() {
        val sirali = rota.duraklar.sortedBy { it.sira }
        val ikinci = KonumMesafesi.siradakiDuraga(ag, s1, rota, setOf(sirali[0].noktaId), emptyList(), sirali[0].konum)
        assertEquals(sirali[1].noktaId, (ikinci as KonumMesafesi.Sonuc.Mesafe).noktaId)
        assertEquals(KonumMesafesi.Sonuc.HaritaDisinda,
            KonumMesafesi.siradakiDuraga(ag, s1, rota, emptySet(), emptyList(), listOf(41.0, 29.0)))
        assertEquals(KonumMesafesi.Sonuc.DurakYok,
            KonumMesafesi.siradakiDuraga(ag, s1, rota, sirali.map { it.noktaId }.toSet(), emptyList(), sirali[0].konum))
    }

    @Test
    fun kapali_yol_mesafeyi_uzatir_ya_da_degistirmez_kisaltmaz() {
        val depo = konumlar.getValue(s1.araclar.first { it.id == rota.aracId }.depo)
        val acik = KonumMesafesi.siradakiDuraga(ag, s1, rota, emptySet(), emptyList(), depo) as KonumMesafesi.Sonuc.Mesafe
        val kapali = listOf(acik.cizgi[acik.cizgi.size / 2])
        val sonra = KonumMesafesi.siradakiDuraga(ag, s1, rota, emptySet(), kapali, depo)
        if (sonra is KonumMesafesi.Sonuc.Mesafe) {
            assertTrue(sonra.km > acik.km)
            assertTrue(sonra.cizgi != acik.cizgi)
        } else assertTrue(sonra is KonumMesafesi.Sonuc.Ulasilamaz)
    }
}
