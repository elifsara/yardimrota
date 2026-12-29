package com.yardimrota.app

import android.app.Application
import com.yardimrota.app.data.local.YardimRotaVeritabani
import com.yardimrota.app.data.oturum.OturumDeposu
import com.yardimrota.app.data.remote.AgIstemcisi
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.SahteApiServisi
import com.yardimrota.app.data.remote.SahteHesaplar
import com.yardimrota.app.data.repo.KayitDeposu
import com.yardimrota.app.data.repo.OnbellekliVeri
import com.yardimrota.app.rota.SokakAgiDeposu
import com.yardimrota.app.telsiz.BenzetimKanali
import com.yardimrota.app.telsiz.KeystoreAnahtari
import com.yardimrota.app.telsiz.TelsizMerkezi
import com.yardimrota.app.sync.SenkronPlanlayici
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration

/**
 * Uygulama genelinde tek örnek nesneler (basit, elle bağımlılık yönetimi).
 * BuildConfig.SAHTE_API true ise sunucu yerine SahteApiServisi kullanılır.
 */
class YardimRotaApp : Application() {

    val veritabani by lazy { YardimRotaVeritabani.olustur(this) }
    val api: ApiServisi by lazy {
        if (BuildConfig.SAHTE_API) {
            // Gösterim hesapları (data/demo/hesaplar.json) ve telefonda açılanlar; açılanlar dosyada kalır
            val demo = SahteHesaplar.oku(assets.open("hesaplar.json").bufferedReader().readText())
            SahteApiServisi(
                hesapDeposu = SahteHesaplar(demo, java.io.File(filesDir, "sahte_hesaplar.json")),
                sokakAgiAc = { assets.open("sokak_agi.json") }
            )
        } else AgIstemcisi.olustur(BuildConfig.API_TABAN_URL) { oturum.belirtec }
    }

    /** Giriş ve hesap (#98). */
    val oturum by lazy {
        OturumDeposu(OturumDeposu.Tercihler(getSharedPreferences("oturum", MODE_PRIVATE)), { api },
            gonderimeHazir = { SenkronPlanlayici.hemenGonder(this) })
    }
    val kayitDeposu by lazy {
        KayitDeposu(
            veritabani.bekleyenKayitDao(), senkronuTetikle = { SenkronPlanlayici.planla(this) },
            telsizeYayinla = { telsiz.kapaliYolYayinla(it) },
            guvenligiYayinla = { nokta, guvenli -> telsiz.guvenlikYayinla(nokta, guvenli) }
        )
    }
    val veri by lazy { OnbellekliVeri(api, veritabani.onbellekDao()) }
    val senaryoId: String get() = BuildConfig.SENARYO_ID

    /** İnternetsiz rota için telefondaki sokak ağı (#95). */
    val sokakAgi by lazy { SokakAgiDeposu(api, filesDir) }
    private val kapsam = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Telsiz (#96). TELSIZ_ADRES boşsa kanal yok: mesaj gönderilmez, gelmez. */
    val telsiz by lazy {
        val kanal = BuildConfig.TELSIZ_ADRES.takeIf { it.isNotBlank() }?.let {
            val (adres, port) = it.split(":").let { p -> p[0] to (p.getOrNull(1)?.toInt() ?: 8001) }
            BenzetimKanali(adres, port, kapsam)
        }
        TelsizMerkezi(kanal, KeystoreAnahtari(), api, filesDir, senaryoId, kapsam)
    }

    private var anahtarIsi: Job? = null

    /**
     * Ekran açılınca çağrılır: anahtar kaydı ve güvenilen listesi internet varken 30 sn'de bir güncellenir.
     * Tek seferlik indirme yetmez: sonradan kaydolan telefonun mesajı yoksa reddedilir.
     * "Herkes" ekranı [rol] null verir: liste indirilir, anahtar kaydedilmez (Kübra'nın #106 incelemesi).
     */
    fun telsiziHazirla(rol: String?) {
        anahtarIsi?.cancel()
        anahtarIsi = kapsam.launch {
            while (true) {
                telsiz.anahtarlariEsitle(rol)
                delay(30_000)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        // OpenStreetMap karo sunucuları kimliği belli bir User-Agent ister.
        Configuration.getInstance().userAgentValue = packageName
        // İnternet varken sokak ağını indir ya da güncelle; yoksa bir sonraki açılışta yeniden denenir.
        kapsam.launch { sokakAgi.guncelle() }
    }
}
