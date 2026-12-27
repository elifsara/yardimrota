package com.yardimrota.app

import com.google.gson.Gson
import com.yardimrota.app.data.remote.RotaDto
import com.yardimrota.app.data.remote.cizgiNoktalari
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GecilecekNoktalarTest {

    private val yuk = """{"su_l":1,"gida_koli":0,"battaniye":0,"ilac_kiti":0}"""

    @Test
    fun yeni_plan_gecisleri_cozer_ve_cizgiyi_sirayla_kurar() {
        val json = """{"plan_id":"p-002","arac_id":"A1","toplam_km":9.1,"surum":2,"duraklar":[
            {"sira":2,"nokta_id":"N03","konum":[38.66,39.21],"varis_dk":30,"yuk":$yuk,
             "gecilecek_noktalar":[{"id":"D1","konum":[38.67,39.22]}]},
            {"sira":1,"nokta_id":"N01","konum":[38.68,39.23],"varis_dk":2,"yuk":$yuk,"gecilecek_noktalar":[]}]}"""
        val rota = Gson().fromJson(json, RotaDto::class.java)
        assertEquals(listOf("D1"), rota.duraklar.first { it.noktaId == "N03" }.gecisler.map { it.id })
        assertEquals(
            listOf(listOf(38.67, 39.22), listOf(38.68, 39.23), listOf(38.67, 39.22), listOf(38.66, 39.21)),
            rota.cizgiNoktalari(baslangic = listOf(38.67, 39.22))
        )
    }

    /** Rümeysa'nın notu: eski kayıtlı planlarda alan yok. Çökmemeli, düz çizgi çizilmeli. */
    @Test
    fun eski_planda_alan_yoksa_bos_sayilir() {
        val json = """{"plan_id":"p-001","arac_id":"A1","toplam_km":7.2,"duraklar":[
            {"sira":1,"nokta_id":"N01","konum":[38.68,39.23],"varis_dk":2,"yuk":$yuk}]}"""
        val durak = Gson().fromJson(json, RotaDto::class.java).duraklar.single()
        assertNull(durak.gecilecekNoktalar)
        assertEquals(emptyList<Any>(), durak.gecisler)
    }

    /** Sokak haritasıyla planlanan rota (#54): yol_cizgisi olan bacak sokaktan, olmayan düz çizilir. */
    @Test
    fun yol_cizgisi_varsa_o_bacak_sokaktan_cizilir() {
        val json = """{"plan_id":"p-003","arac_id":"A1","toplam_km":3.0,"surum":1,"duraklar":[
            {"sira":1,"nokta_id":"N01","konum":[38.68,39.23],"varis_dk":2,"yuk":$yuk,"gecilecek_noktalar":[],
             "yol_cizgisi":[[38.67,39.22],[38.675,39.221],[38.68,39.23]]},
            {"sira":2,"nokta_id":"N02","konum":[38.69,39.24],"varis_dk":9,"yuk":$yuk,"gecilecek_noktalar":[],
             "yol_cizgisi":[]}]}"""
        val rota = Gson().fromJson(json, RotaDto::class.java)
        assertEquals(
            listOf(listOf(38.67, 39.22), listOf(38.675, 39.221), listOf(38.68, 39.23), listOf(38.69, 39.24)),
            rota.cizgiNoktalari(baslangic = listOf(38.67, 39.22))
        )
    }
}
