package com.yardimrota.app.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

/**
 * Sunucudan son alınan yanıtlar (senaryo, aktif plan, rota). İnternet yokken ekranlar bunları gösterir.
 * [anahtar] ör. "senaryo/ornek", "aktif-plan/ornek", "rota/p-001/A1".
 */
@Entity(tableName = "onbellek")
data class Onbellek(
    @PrimaryKey val anahtar: String,
    val json: String,
    val zaman: Long
)

@Dao
interface OnbellekDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun yaz(kayit: Onbellek)

    @Query("SELECT * FROM onbellek WHERE anahtar = :anahtar")
    suspend fun oku(anahtar: String): Onbellek?
}
