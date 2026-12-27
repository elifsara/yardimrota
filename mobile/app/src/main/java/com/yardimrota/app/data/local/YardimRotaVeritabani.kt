package com.yardimrota.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [BekleyenKayit::class], version = 1, exportSchema = false)
abstract class YardimRotaVeritabani : RoomDatabase() {
    abstract fun bekleyenKayitDao(): BekleyenKayitDao

    companion object {
        fun olustur(context: Context): YardimRotaVeritabani =
            Room.databaseBuilder(context, YardimRotaVeritabani::class.java, "yardimrota.db").build()
    }
}
