package com.yardimrota.app.rota

import com.yardimrota.app.data.remote.ApiServisi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Sokak ağını internet varken indirip [klasor] altında saklar (#95). Bağlantı yokken rota bu kopyayla hesaplanır.
 *
 * Dosya sıkıştırılmış tutulur (yaklaşık 600 KB). İndirilen ağ önce okunup denetlenir, sonra eskisinin yerine
 * konur: yarıda kalan indirme eski kopyayı bozmaz.
 */
class SokakAgiDeposu(private val api: ApiServisi, private val klasor: File) {
    private val dosya = File(klasor, "sokak_agi.json.gz")
    private val etiketDosyasi = File(klasor, "sokak_agi.etag")
    private val kilit = Mutex()

    @Volatile private var bellekte: SokakAgi? = null

    /** Telefonda kayıtlı bir ağ var mı. */
    val varMi: Boolean get() = dosya.exists()

    /**
     * Sunucuda ağ değiştiyse indirir. Yeni ağ indirildiyse true; aynıysa, ağ yoksa ya da sunucuda sokak ağı
     * yoksa false. Hata fırlatmaz: indirme bir sonraki fırsatta yeniden denenir.
     */
    suspend fun guncelle(): Boolean = kilit.withLock {
        withContext(Dispatchers.IO) {
            try {
                val etiket = etiketDosyasi.takeIf { it.exists() && dosya.exists() }?.readText()
                val yanit = api.sokakAgi(etiket)
                val govde = yanit.body()
                if (yanit.code() != 200 || govde == null) return@withContext false
                klasor.mkdirs()
                val gecici = File(klasor, "sokak_agi.indiriliyor")
                govde.byteStream().use { girdi -> GZIPOutputStream(gecici.outputStream()).use { girdi.copyTo(it) } }
                val ag = GZIPInputStream(gecici.inputStream()).use { SokakAgi.oku(it) }  // bozuksa burada hata verir
                if (!gecici.renameTo(dosya)) throw IOException("sokak ağı kaydedilemedi")
                yanit.headers()["ETag"]?.let { etiketDosyasi.writeText(it) } ?: etiketDosyasi.delete()
                bellekte = ag
                true
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                false
            }
        }
    }

    /** Kayıtlı ağ; hiç indirilmediyse null. İlk çağrıda dosyadan okunur (bir iki saniye sürebilir). */
    suspend fun ag(): SokakAgi? = bellekte ?: kilit.withLock {
        bellekte ?: withContext(Dispatchers.IO) {
            if (!dosya.exists()) null else GZIPInputStream(dosya.inputStream()).use { SokakAgi.oku(it) }
        }?.also { bellekte = it }
    }
}
