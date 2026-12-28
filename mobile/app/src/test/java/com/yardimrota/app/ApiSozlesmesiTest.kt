package com.yardimrota.app

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.yardimrota.app.data.remote.IhtiyacIstegi
import com.yardimrota.app.data.remote.Miktarlar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gönderilen JSON'un alan adları docs/07-api-sozlesmesi.md ile aynı mı? */
class ApiSozlesmesiTest {

    @Test
    fun ihtiyacIstegi_sozlesmedekiAlanAdlariylaSerilesir() {
        val istek = IhtiyacIstegi(
            cihazKayitId = "6f1c2b9e-8a7d-4c1e-9f00-1b2c3d4e5f60",
            senaryoId = "s1",
            noktaId = "N03",
            kisi = 120,
            oncelik = "kritik",
            talep = Miktarlar(suL = 360.0, gidaKoli = 24.0, battaniye = 120.0, ilacKiti = 6.0),
            zaman = "2027-02-01T10:15:00+03:00"
        )
        val json = JsonParser.parseString(Gson().toJson(istek)).asJsonObject

        assertEquals(
            setOf("cihaz_kayit_id", "senaryo_id", "nokta_id", "kisi", "oncelik", "talep", "zaman"),
            json.keySet()
        )
        assertTrue(json.getAsJsonObject("talep").has("su_l"))
        assertTrue(json.getAsJsonObject("talep").has("ilac_kiti"))
        // Çadırsız senaryoda "cadir" hiç gönderilmez; sunucu bilinmeyen malzemeyi reddeder (#111).
        assertTrue(!json.getAsJsonObject("talep").has("cadir"))
        val cadirli = JsonParser.parseString(Gson().toJson(Miktarlar(cadir = 4.0))).asJsonObject
        assertEquals(4.0, cadirli["cadir"].asDouble, 0.0)
    }
}
