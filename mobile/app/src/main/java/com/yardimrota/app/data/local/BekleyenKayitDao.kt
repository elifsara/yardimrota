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

    @Query("SELECT * FROM bekleyen_kayitlar ORDER BY olusturmaZamani")
    suspend fun hepsi(): List<BekleyenKayit>

    @Query("SELECT COUNT(*) FROM bekleyen_kayitlar")
    fun sayiAkisi(): Flow<Int>

    @Query("DELETE FROM bekleyen_kayitlar WHERE cihazKayitId = :id")
    suspend fun sil(id: String)

    @Query("UPDATE bekleyen_kayitlar SET denemeSayisi = denemeSayisi + 1 WHERE cihazKayitId = :id")
    suspend fun denemeArttir(id: String)
}
