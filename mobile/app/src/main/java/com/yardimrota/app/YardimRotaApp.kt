package com.yardimrota.app

import android.app.Application
import com.yardimrota.app.data.local.YardimRotaVeritabani
import com.yardimrota.app.data.remote.AgIstemcisi
import com.yardimrota.app.data.repo.KayitDeposu
import org.osmdroid.config.Configuration

/**
 * Uygulama genelinde tek örnek nesneler (basit, elle bağımlılık yönetimi).
 * Proje büyürse Hilt'e geçilebilir.
 */
class YardimRotaApp : Application() {

    val veritabani by lazy { YardimRotaVeritabani.olustur(this) }
    val api by lazy { AgIstemcisi.olustur(BuildConfig.API_TABAN_URL) }
    val kayitDeposu by lazy { KayitDeposu(this, veritabani.bekleyenKayitDao()) }

    override fun onCreate() {
        super.onCreate()
        // OpenStreetMap karo sunucuları kimliği belli bir User-Agent ister.
        Configuration.getInstance().userAgentValue = packageName
    }
}
