package com.yardimrota.app.data.remote

import com.google.gson.JsonParser

/**
 * Sunucunun hata yanıtını ({"hata": kod, "mesaj": ayrıntı}, docs/07 "Hata kodları")
 * saha görevlisinin ve şoförün anlayacağı Türkçe cümleye çevirir.
 */
object HataCevirici {

    private val basliklar = mapOf(
        "senaryo_bulunamadi" to "Senaryo sunucuda yüklü değil",
        "plan_yok" to "Henüz plan üretilmemiş",
        "plan_bulunamadi" to "Plan bulunamadı",
        "arac_bulunamadi" to "Araç bu planda yok",
        "nokta_bulunamadi" to "Nokta bulunamadı",
        "bilinmeyen_malzeme" to "Tanımsız malzeme",
        "gecersiz_yol" to "Geçersiz yol: iki uç aynı",
        "kayit_kimligi_cakisti" to "Kayıt kimliği çakıştı",
        "gecersiz_istek" to "Kayıt eksik veya hatalı",
        "kullanici_adi_alinmis" to "Bu kullanıcı adı alınmış",
        "giris_hatali" to "Kullanıcı adı ya da parola yanlış",
        "oturum_gerekli" to "Giriş yapın",
        "oturum_gecersiz" to "Oturum geçersiz, yeniden giriş yapın",
        "hesap_onaysiz" to "Hesabınız koordinatör onayı bekliyor",
        "yetki_yok" to "Bu rol bu işi yapamaz"
    )

    /** Ayrıntısı İngilizce (doğrulama kütüphanesinden) gelen kodlar: ayrıntı gösterilmez. */
    private val ayrintisizKodlar = setOf("gecersiz_istek", "giris_hatali", "oturum_gerekli", "oturum_gecersiz", "hesap_onaysiz")

    fun kullaniciMesaji(httpKodu: Int, govde: String?): String {
        val (kod, ayrinti) = coz(govde)
        val baslik = basliklar[kod]
        return when {
            baslik != null && kod !in ayrintisizKodlar && !ayrinti.isNullOrBlank() -> "$baslik ($ayrinti)"
            baslik != null -> baslik
            !ayrinti.isNullOrBlank() -> ayrinti
            else -> "Sunucu kaydı kabul etmedi (HTTP $httpKodu)"
        }
    }

    /** Hata yanıtının kodu ("hesap_onaysiz" gibi); çözülemezse null. */
    fun kod(govde: String?): String? = coz(govde).first

    private fun coz(govde: String?): Pair<String?, String?> = try {
        val nesne = JsonParser.parseString(govde.orEmpty()).asJsonObject
        nesne.get("hata")?.asString to nesne.get("mesaj")?.asString
    } catch (_: Exception) {
        null to null
    }
}
