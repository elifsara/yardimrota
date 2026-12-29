package com.yardimrota.app

import android.util.Log

/**
 * T3 ve T4 ölçümleri için zaman damgalı olaylar (docs/06). `mobile/araclar/t3_olc.py` ve `t4_say.py` toplar.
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
    /** Telsizle yayınlandı (#96). Ayrıntı: cihaz, sira, deneme. */
    const val TELSIZ_GONDERILDI = "telsiz_gonderildi"
    /** Telsizden imzası doğrulanmış yeni mesaj geldi. */
    const val TELSIZ_ALINDI = "telsiz_alindi"
    const val IHTIYAC_KAYDEDILDI = "ihtiyac_kaydedildi"
    const val IHTIYAC_ILETILDI = "ihtiyac_iletildi"
    const val TESLIMAT_KAYDEDILDI = "teslimat_kaydedildi"
    const val TESLIMAT_ILETILDI = "teslimat_iletildi"
    /** Sunucu 4xx ile reddetti; kayıt tekrar gönderilmez. Ayrıntı: id, tur, http. */
    const val KAYIT_REDDEDILDI = "kayit_reddedildi"

    fun olay(ad: String, ayrinti: String = "") = yazici("$ad t=${saat()} $ayrinti".trimEnd())
}
