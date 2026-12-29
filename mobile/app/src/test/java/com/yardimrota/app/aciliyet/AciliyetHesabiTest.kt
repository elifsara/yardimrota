package com.yardimrota.app.aciliyet

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.yardimrota.app.data.remote.AciliyetCevaplari
import com.yardimrota.app.data.remote.IhtiyacIstegi
import com.yardimrota.app.data.remote.Miktarlar
import com.yardimrota.app.ui.saha.AciliyetGirdisi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Telefondaki öncelik hesabı sunucudakiyle aynı mı (#110)? Örnekler sunucu testleriyle ortak. */
class AciliyetHesabiTest {
    private val gson = Gson()

    @Test
    fun ortak_orneklerde_sunucuyla_ayni() {
        val dosya = File("../../backend/app/planlama/aciliyet_ornekleri.json")
        val ornekler = JsonParser.parseString(dosya.readText()).asJsonArray.map { it.asJsonObject }
        assertTrue(ornekler.size >= 15)
        for (o in ornekler) {
            val c = gson.fromJson(o["cevaplar"], AciliyetCevaplari::class.java)
            val beklenen = AciliyetHesabi.Sonuc(o["oncelik"].asString, o.getAsJsonArray("gerekce").map { it.asString })
            assertEquals(o["ad"].asString, beklenen, AciliyetHesabi.hesapla(o["kisi"].asInt, c))
        }
    }

    @Test
    fun istekte_sozlesmedeki_alan_adlari() {
        val c = AciliyetCevaplari(4.0, 1, 3, "gecici", true, null)
        val istek = IhtiyacIstegi("id", "s1", "N01", 10, "kritik", Miktarlar(suL = 1.0), "z", c)
        val json = JsonParser.parseString(gson.toJson(istek)).asJsonObject.getAsJsonObject("aciliyet")
        assertEquals(setOf("su_saat", "ilac_yarali", "hassas", "barinak", "soguk"), json.keySet())  // null gönderilmez = hiç gelmedi
    }

    @Test
    fun girdi_su_ve_son_yardim_gerekli_hic_gelmedi_ayri_cevap() {
        val g = AciliyetGirdisi(null)
        assertNull(g.cevaplar)
        g.su = "5,5"
        assertNull("son yardım boş: cevaplanmamış, 'hiç gelmedi' sayılmaz (#118 inceleme)", g.cevaplar)
        g.hicGelmedi = true
        assertEquals(AciliyetCevaplari(5.5, 0, 0, "bina", false, null), g.cevaplar)
        g.hicGelmedi = false
        g.sonYardim = "12"
        assertEquals(12.0, g.cevaplar!!.sonYardimSaat!!, 0.0)
        g.hassas = "iki"
        assertNull(g.cevaplar)
    }

    @Test
    fun kayitli_cevapta_saat_yoksa_hic_gelmedi_secili_gelir() {
        assertTrue(AciliyetGirdisi(AciliyetCevaplari(4.0, 0, 0, "bina", false, null)).hicGelmedi)
        val g = AciliyetGirdisi(AciliyetCevaplari(4.0, 0, 0, "bina", false, 8.0))
        assertEquals(false, g.hicGelmedi)
        assertEquals("8", g.sonYardim)
    }
}
