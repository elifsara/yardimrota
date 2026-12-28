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
    fun girdi_bos_su_ile_eksik_bos_son_yardim_hic_gelmedi() {
        val g = AciliyetGirdisi(null)
        assertNull(g.cevaplar)
        g.su = "5,5"
        assertEquals(AciliyetCevaplari(5.5, 0, 0, "bina", false, null), g.cevaplar)
        g.sonYardim = "12"
        assertEquals(12.0, g.cevaplar!!.sonYardimSaat!!, 0.0)
        g.hassas = "iki"
        assertNull(g.cevaplar)
    }
}
