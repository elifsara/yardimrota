package com.yardimrota.app.konum

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Hangi konum alınır, "Bulunduğum yer" ne zaman açılır (Kübra'nın #129 incelemesi). */
class KonumSecimiTest {

    @Test
    fun dogrulugu_yakin_yeni_konum_alinir() {
        // 4 m doğruluklu konumdan 60 sn sonra 6 m'lik konum: önceki kural reddediyordu
        assertTrue(dahaIyi(yeniMs = 60_000, yeniDogrulukM = 6f, eskiMs = 0, eskiDogrulukM = 4f))
    }

    @Test
    fun cok_daha_kaba_yeni_konum_iki_dakika_icinde_alinmaz_sonra_alinir() {
        assertFalse(dahaIyi(yeniMs = 60_000, yeniDogrulukM = 300f, eskiMs = 0, eskiDogrulukM = 5f))
        assertTrue(dahaIyi(yeniMs = 121_000, yeniDogrulukM = 300f, eskiMs = 0, eskiDogrulukM = 5f))
    }

    @Test
    fun eski_konum_yenisinin_yerine_gecmez() {
        assertFalse(dahaIyi(yeniMs = 0, yeniDogrulukM = 6f, eskiMs = 60_000, eskiDogrulukM = 4f))
        assertTrue(dahaIyi(yeniMs = 0, yeniDogrulukM = 3f, eskiMs = 60_000, eskiDogrulukM = 30f))  // çok daha doğru
        assertFalse(dahaIyi(yeniMs = 0, yeniDogrulukM = 1f, eskiMs = 200_000, eskiDogrulukM = 30f))
    }

    @Test
    fun bildirim_icin_yalnizca_yeni_ve_kesin_konum() {
        assertTrue(bildirimeUygun(yasMs = 10_000, dogrulukM = 8f))
        assertFalse(bildirimeUygun(yasMs = 30 * 60_000, dogrulukM = 8f))  // eski getLastKnownLocation
        assertFalse(bildirimeUygun(yasMs = 10_000, dogrulukM = 400f))  // baz istasyonundan kaba konum
        assertFalse(bildirimeUygun(yasMs = null, dogrulukM = null))
        assertTrue(KonumDurumu(true, listOf(37.0, 37.0), 8f, 5_000).bildirimeUygun)
        assertFalse(KonumDurumu(true, null, 8f, 5_000).bildirimeUygun)
    }
}
