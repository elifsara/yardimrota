package com.yardimrota.app

import android.util.Log

/**
 * T3 ölçümü için zaman damgalı olaylar (docs/06, T3). İki telefondan `mobile/araclar/t3-olc.sh` toplar.
 * Satır biçimi: `<olay> t=<epoch ms> <ayrıntı>`, etiket [ETIKET].
 */
object OlcumKaydi {
    const val ETIKET = "YardimRotaT3"

    /** Testler değiştirir. */
    var yazici: (String) -> Unit = { Log.i(ETIKET, it) }
    var saat: () -> Long = System::currentTimeMillis

    const val YOL_KAPANMASI_KAYDEDILDI = "yol_kapanmasi_kaydedildi"
    const val YOL_KAPANMASI_ILETILDI = "yol_kapanmasi_iletildi"
    const val YENI_ROTA_EKRANDA = "yeni_rota_ekranda"

    fun olay(ad: String, ayrinti: String = "") = yazici("$ad t=${saat()} $ayrinti".trimEnd())
}
