package com.yardimrota.app

import android.app.Application
import com.yardimrota.app.data.local.YardimRotaVeritabani
import com.yardimrota.app.data.remote.AgIstemcisi
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.SahteApiServisi
import com.yardimrota.app.data.repo.KayitDeposu
import com.yardimrota.app.data.repo.OnbellekliVeri
import com.yardimrota.app.sync.SenkronPlanlayici
import org.osmdroid.config.Configuration

/**
 * Uygulama genelinde tek örnek nesneler (basit, elle bağımlılık yönetimi).
 * BuildConfig.SAHTE_API true ise sunucu yerine SahteApiServisi kullanılır.
 */
class YardimRotaApp : Application() {

    val veritabani by lazy { YardimRotaVeritabani.olustur(this) }
    val api: ApiServisi by lazy {
        if (BuildConfig.SAHTE_API) SahteApiServisi() else AgIstemcisi.olustur(BuildConfig.API_TABAN_URL)
    }
    val kayitDeposu by lazy {
        KayitDeposu(veritabani.bekleyenKayitDao(), senkronuTetikle = { SenkronPlanlayici.planla(this) })
    }
    val veri by lazy { OnbellekliVeri(api, veritabani.onbellekDao()) }
    val senaryoId: String get() = BuildConfig.SENARYO_ID

    override fun onCreate() {
        super.onCreate()
        // OpenStreetMap karo sunucuları kimliği belli bir User-Agent ister.
        Configuration.getInstance().userAgentValue = packageName
    }
}
