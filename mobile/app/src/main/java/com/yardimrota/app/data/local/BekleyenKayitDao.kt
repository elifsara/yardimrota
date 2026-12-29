package com.yardimrota.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BekleyenKayitDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun ekle(kayit: BekleyenKayit)

    /** Gönderilmeyi bekleyen (hatalı olmayan) kayıtlar, eskiden yeniye. */
    @Query("SELECT * FROM bekleyen_kayitlar WHERE kaliciHata IS NULL ORDER BY olusturmaZamani")
    suspend fun gonderilecekler(): List<BekleyenKayit>

    @Query("SELECT COUNT(*) FROM bekleyen_kayitlar WHERE kaliciHata IS NULL")
    fun sayiAkisi(): Flow<Int>

    @Query("SELECT * FROM bekleyen_kayitlar WHERE kaliciHata IS NOT NULL ORDER BY olusturmaZamani")
    fun hataliAkisi(): Flow<List<BekleyenKayit>>

    /** Kayıt hâlâ gönderilmeyi bekliyor mu (silinmedi ve hatalı değil). */
    @Query("SELECT COUNT(*) FROM bekleyen_kayitlar WHERE cihazKayitId = :id AND kaliciHata IS NULL")
    suspend fun bekleyenMi(id: String): Int

    @Query("DELETE FROM bekleyen_kayitlar WHERE cihazKayitId = :id")
    suspend fun sil(id: String)

    @Query("UPDATE bekleyen_kayitlar SET denemeSayisi = denemeSayisi + 1 WHERE cihazKayitId = :id")
    suspend fun denemeArttir(id: String)

    @Query("UPDATE bekleyen_kayitlar SET kaliciHata = :hata WHERE cihazKayitId = :id")
    suspend fun hataliIsaretle(id: String, hata: String)
}
