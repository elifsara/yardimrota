package com.yardimrota.app.aciliyet

import com.yardimrota.app.data.remote.AciliyetCevaplari

/**
 * Saha cevaplarından öncelik (#110). Sunucudaki `planlama/aciliyet.py` ile birebir aynı kural; ikisi de
 * `backend/app/planlama/aciliyet_ornekleri.json` ile test edilir. Eşikler ÖRNEKTİR, uzmanla belirlenecek.
 */
object AciliyetHesabi {
    const val SU_KRITIK_SAAT = 6.0
    const val SU_YUKSEK_SAAT = 24.0
    const val HASSAS_YUKSEK_ORAN = 0.2
    const val YARDIM_YUKSEK_SAAT = 24.0

    data class Sonuc(val oncelik: String, val gerekce: List<String>)

    fun hesapla(kisi: Int, c: AciliyetCevaplari): Sonuc {
        val kritik = buildList {
            if (c.suSaat < SU_KRITIK_SAAT) add("su_6")
            if (c.ilacYarali > 0) add("ilac_yarali")
            if (c.barinak == "acikta" && c.soguk) add("acikta_soguk")
        }
        if (kritik.isNotEmpty()) return Sonuc("kritik", kritik)
        val yuksek = buildList {
            if (c.suSaat < SU_YUKSEK_SAAT) add("su_24")
            if (c.hassas > 0 && (kisi == 0 || c.hassas.toDouble() / kisi >= HASSAS_YUKSEK_ORAN)) add("hassas_20")
            if (c.barinak == "acikta") add("acikta")
            if (c.barinak == "gecici" && c.soguk) add("gecici_soguk")
            val son = c.sonYardimSaat
            if (son == null) add("yardim_hic") else if (son >= YARDIM_YUKSEK_SAAT) add("yardim_24")
        }
        if (yuksek.isNotEmpty()) return Sonuc("yuksek", yuksek)
        return Sonuc("normal", emptyList())
    }
}
