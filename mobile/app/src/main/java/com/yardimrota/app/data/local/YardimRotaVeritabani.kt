package com.yardimrota.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Şema değişince: version'ı artır, aşağıya yeni Migration ekle, MigrasyonTest'e bir test ekle.
 * Şema dosyaları app/schemas/ altında (commit edilir). Telefondaki kayıtlar silinmez.
 */
@Database(entities = [BekleyenKayit::class, Onbellek::class], version = 3, exportSchema = true)
abstract class YardimRotaVeritabani : RoomDatabase() {
    abstract fun bekleyenKayitDao(): BekleyenKayitDao
    abstract fun onbellekDao(): OnbellekDao

    companion object {
        fun olustur(context: Context): YardimRotaVeritabani =
            Room.databaseBuilder(context, YardimRotaVeritabani::class.java, "yardimrota.db")
                .addMigrations(*MIGRASYONLAR)
                .build()
    }
}

/** v1 → v2: sunucunun reddettiği kayıt için hata alanı (PR #18). */
val MIGRASYON_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `bekleyen_kayitlar` ADD COLUMN `kaliciHata` TEXT")
    }
}

/** v2 → v3: çevrimdışı önbellek tablosu. */
val MIGRASYON_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `onbellek` (`anahtar` TEXT NOT NULL, `json` TEXT NOT NULL, " +
                "`zaman` INTEGER NOT NULL, PRIMARY KEY(`anahtar`))"
        )
    }
}

val MIGRASYONLAR = arrayOf(MIGRASYON_1_2, MIGRASYON_2_3)
