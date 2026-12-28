package com.yardimrota.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class KayitTuru { IHTIYAC, YOL_KAPANMASI, TESLIMAT, NOKTA_GUVENLIGI, YOL_YOGUNLUGU }

/**
 * Sunucuya henüz gönderilmemiş kayıt. Önce buraya yazılır, Senkronizator gönderince silinir.
 * cihazKayitId sunucuya da gider; aynı kayıt iki kez gelirse sunucu tekrar işlemez.
 *
 * [kaliciHata] dolu ise sunucu kaydı reddetmiştir (4xx); tekrar denenmez. İçinde kullanıcıya
 * gösterilecek Türkçe mesaj vardır (HataCevirici), ekran doğrudan gösterebilir.
 */
@Entity(tableName = "bekleyen_kayitlar")
data class BekleyenKayit(
    @PrimaryKey val cihazKayitId: String,
    val tur: KayitTuru,
    val govdeJson: String,
    val olusturmaZamani: Long = System.currentTimeMillis(),
    val denemeSayisi: Int = 0,
    val kaliciHata: String? = null
)
