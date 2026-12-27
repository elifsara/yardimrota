package com.yardimrota.app.data.repo

import android.content.Context
import com.google.gson.Gson
import com.yardimrota.app.data.local.BekleyenKayit
import com.yardimrota.app.data.local.BekleyenKayitDao
import com.yardimrota.app.data.local.KayitTuru
import com.yardimrota.app.sync.SenkronPlanlayici
import kotlinx.coroutines.flow.Flow

/**
 * "Önce yerele yaz, sonra gönder" kuralı: ekranlar sunucuya doğrudan POST atmaz, buraya kaydeder.
 */
class KayitDeposu(
    private val context: Context,
    private val dao: BekleyenKayitDao,
    private val gson: Gson = Gson()
) {
    val bekleyenSayisi: Flow<Int> = dao.sayiAkisi()

    /** [govde] bir istek DTO'su olmalı (IhtiyacIstegi, YolKapanmasiIstegi, TeslimatIstegi). */
    suspend fun kaydet(cihazKayitId: String, tur: KayitTuru, govde: Any) {
        dao.ekle(BekleyenKayit(cihazKayitId, tur, gson.toJson(govde)))
        SenkronPlanlayici.planla(context)
    }
}
