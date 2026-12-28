package com.yardimrota.app.rota

import com.google.gson.Gson
import com.yardimrota.app.data.remote.SenaryoDto
import com.yardimrota.app.ui.herkes.HerkesViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class YakinYerlerTest {
    private val kok = File("../..").canonicalFile
    private val ag: SokakAgi by lazy {
        GZIPInputStream(File(kok, "backend/app/planlama/veri/sokak_agi.json.gz").inputStream()).use { SokakAgi.oku(it) }
    }
    private val senaryo: SenaryoDto by lazy {
        Gson().fromJson(File(kok, "data/senaryolar/s1-temel.json").readText(), SenaryoDto::class.java)
    }
    private val hedefler by lazy { HerkesViewModel.hedefler(senaryo) }
    private val ben = 38.6748 to 39.2225  // şehir merkezi

    @Test
    fun her_tur_icin_en_yakin_yer_sokaktan_bulunur() {
        val sonuc = YakinYerler(ag, hedefler, emptyList()).enYakinlar(ben.first, ben.second)
        assertEquals(YerTuru.entries.toList(), sonuc.map { it.hedef.tur })
        for (r in sonuc) {
            val kus = kusUcusuKm(ben.first, ben.second, r.hedef.konum[0], r.hedef.konum[1])
            assertTrue("${r.hedef.id}: ${r.km} km < kuş uçuşu $kus", r.km >= kus - 0.01)
            assertEquals(r.hedef.konum, r.cizgi.last())
            assertEquals(0.0, r.koridorKm, 0.0)
        }
        // Aynı türdeki diğer hedefler daha uzak değilse seçilmez
        val hastane = sonuc.first { it.hedef.tur == YerTuru.HASTANE }
        for (h in hedefler.filter { it.tur == YerTuru.HASTANE }) {
            val tek = YakinYerler(ag, listOf(h), emptyList()).enYakinlar(ben.first, ben.second).single()
            assertTrue(tek.km >= hastane.km - 1e-9)
        }
    }

    @Test
    fun kapanan_sokak_rotayi_uzatir_ya_da_degistirir() {
        val once = YakinYerler(ag, hedefler, emptyList()).enYakinlar(ben.first, ben.second).first { it.hedef.tur == YerTuru.HASTANE }
        // Rotadaki iki ardışık düğümün ortası: kavşağın kendisi olsa çapraz sokak da kapanabilirdi
        val (p, q) = once.cizgi[once.cizgi.size / 2] to once.cizgi[once.cizgi.size / 2 + 1]
        val orta = listOf((p[0] + q[0]) / 2, (p[1] + q[1]) / 2)
        val sonra = YakinYerler(ag, hedefler, listOf(orta)).enYakinlar(ben.first, ben.second).first { it.hedef.tur == YerTuru.HASTANE }
        assertTrue(sonra.km > once.km || sonra.hedef != once.hedef)
        assertTrue(sonra.cizgi != once.cizgi)
    }

    @Test
    fun yardim_koridorundan_kacinir_kacinamazsa_bildirir() {
        val once = YakinYerler(ag, hedefler, emptyList()).enYakinlar(ben.first, ben.second).first { it.hedef.tur == YerTuru.CIKIS }
        // Rotanın tamamı yardım koridoru olsun: başka yol varsa onu seçer, yoksa koridor km'si gösterilir
        val koridorlu = YakinYerler(ag, hedefler, emptyList(), listOf(once.cizgi.drop(1).dropLast(1)))
            .enYakinlar(ben.first, ben.second).first { it.hedef.tur == YerTuru.CIKIS }
        assertTrue(koridorlu.cizgi != once.cizgi)
        assertTrue("koridor ${koridorlu.koridorKm} km, rota ${once.km} km", koridorlu.koridorKm < once.km)
        assertTrue(koridorlu.km + 1e-9 >= once.km)
    }

    @Test
    fun harita_disindaki_konumda_sonuc_yok() {
        assertTrue(YakinYerler(ag, hedefler, emptyList()).enYakinlar(36.6, 39.3).isEmpty())
    }
}
