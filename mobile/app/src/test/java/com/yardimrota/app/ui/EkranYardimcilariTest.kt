package com.yardimrota.app.ui

import com.yardimrota.app.data.remote.AracDto
import com.yardimrota.app.data.remote.DepoDto
import com.yardimrota.app.data.remote.IhtiyacNoktasiDto
import com.yardimrota.app.data.remote.Miktarlar
import com.yardimrota.app.data.remote.SenaryoDto
import com.yardimrota.app.ui.ortak.MiktarGirdisi
import com.yardimrota.app.ui.ortak.miktarOzeti
import com.yardimrota.app.ui.ortak.sayiAyristir
import com.yardimrota.app.ui.ortak.sayiYaz
import com.yardimrota.app.ui.sofor.SoforDurumu
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EkranYardimcilariTest {

    @Test
    fun sayi_virgul_ve_nokta_kabul_edilir_bos_sifirdir() {
        assertEquals(12.5, sayiAyristir("12,5")!!, 0.0)
        assertEquals(12.5, sayiAyristir(" 12.5 ")!!, 0.0)
        assertEquals(0.0, sayiAyristir("")!!, 0.0)
        assertNull(sayiAyristir("abc"))
        assertNull(sayiAyristir("1,2,3"))
        assertEquals("12", sayiYaz(12.0))
        assertEquals("12,5", sayiYaz(12.5))
    }

    @Test
    fun miktar_ozeti_sifirlari_yazmaz() {
        assertEquals("Su 360 L · İlaç 6", miktarOzeti(Miktarlar(suL = 360.0, ilacKiti = 6.0)))
        assertEquals("—", miktarOzeti(Miktarlar()))
        assertEquals("Su 10 L · Çadır 4", miktarOzeti(Miktarlar(suL = 10.0, cadir = 4.0)))
    }

    @Test
    fun cadir_alani_yalnizca_senaryoda_cadir_varsa() {
        val yok = MiktarGirdisi(Miktarlar(suL = 10.0))
        assertEquals(false, yok.cadirVar)
        assertNull(yok.miktarlar!!.cadir)
        val var_ = MiktarGirdisi(Miktarlar(suL = 10.0, cadir = 4.0))
        var_.cadir = "6"
        assertEquals(6.0, var_.miktarlar!!.cadir!!, 0.0)
        var_.cadir = "-"
        assertNull(var_.miktarlar)
    }

    @Test
    fun miktar_girdisi_gecersiz_alanda_null() {
        val g = MiktarGirdisi(Miktarlar(suL = 10.0))
        assertEquals(Miktarlar(suL = 10.0), g.miktarlar)
        g.gida = "beş"
        assertNull(g.miktarlar)
        g.gida = "5"
        assertEquals(Miktarlar(suL = 10.0, gidaKoli = 5.0), g.miktarlar)
    }

    @Test
    fun sofor_durumu_ad_ve_depo_konumu() {
        val s = SenaryoDto(
            id = "x", ad = "x",
            depolar = listOf(DepoDto("D1", "Merkez", listOf(1.0, 1.0)), DepoDto("D2", "Kuzey", listOf(2.0, 2.0))),
            ihtiyacNoktalari = listOf(IhtiyacNoktasiDto("N01", "Okul", listOf(0.0, 0.0), 10, "kritik", Miktarlar())),
            araclar = listOf(AracDto("A2", "D2", 1000.0))
        )
        assertEquals("N01", SoforDurumu().noktaAdi("N01"))          // senaryo yokken kimlik
        val d = SoforDurumu(senaryo = s, seciliArac = "A2")
        assertEquals("Okul", d.noktaAdi("N01"))
        assertEquals("Kuzey", d.noktaAdi("D2"))
        assertEquals(listOf(2.0, 2.0), d.depoKonumu)                // aracın kendi deposu
        assertEquals(listOf(1.0, 1.0), d.copy(seciliArac = "A9").depoKonumu)  // bilinmiyorsa ilk depo
    }
}
