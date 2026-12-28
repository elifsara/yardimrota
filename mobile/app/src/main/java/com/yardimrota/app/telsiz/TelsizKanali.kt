package com.yardimrota.app.telsiz

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket

/**
 * Telsizle mesaj gönderip alan kanal. Uygulamanın geri kalanı yalnızca bunu bilir: atölyede LoRa modülü bulunursa
 * (örnek: Meshtastic, Bluetooth ile) yalnızca bu arayüzün yeni bir uygulaması yazılır.
 *
 * Telsiz yayındır: gönderilen mesajı menzildeki herkes alır, ulaşacağının garantisi yoktur.
 */
interface TelsizKanali {
    /** Kanaldan gelen mesaj metinleri (imzası henüz denetlenmemiş). */
    val gelenler: SharedFlow<String>

    /** Kanal şu an mesaj gönderebiliyor mu. */
    val bagli: StateFlow<Boolean>

    /** Yayınlar; kanal bağlı değilse ya da mesaj [EN_BUYUK_BAYT]'tan uzunsa false. Ulaştığını garanti etmez. */
    suspend fun gonder(metin: String): Boolean
}

/**
 * Benzetim kanalı: bilgisayarda çalışan `mobile/araclar/telsiz_benzetici.py`'ye TCP ile bağlanır. Benzetici her
 * mesajı diğer telefonlara gecikmeli ve kayıplı aktarır, 200 bayttan uzununu düşürür. Bağlantı koparsa
 * [yenidenDeneMs] sonra yeniden bağlanır. Satır sonuyla ayrılmış ASCII metin taşır.
 */
class BenzetimKanali(
    private val adres: String,
    private val port: Int,
    kapsam: CoroutineScope,
    private val yenidenDeneMs: Long = 3_000
) : TelsizKanali {
    private val _gelenler = MutableSharedFlow<String>(extraBufferCapacity = 64)
    override val gelenler: SharedFlow<String> = _gelenler
    private val _bagli = MutableStateFlow(false)
    override val bagli: StateFlow<Boolean> = _bagli

    @Volatile private var cikis: OutputStream? = null
    private val is_: Job = kapsam.launch(Dispatchers.IO) { dinle() }

    private suspend fun dinle() {
        while (kotlin.coroutines.coroutineContext.isActive) {
            try {
                Socket().use { soket ->
                    soket.connect(InetSocketAddress(adres, port), 5_000)
                    cikis = soket.getOutputStream()
                    _bagli.value = true
                    val okuyucu = BufferedReader(InputStreamReader(soket.getInputStream(), Charsets.US_ASCII))
                    while (true) {
                        val satir = okuyucu.readLine() ?: break
                        if (satir.isNotBlank()) _gelenler.emit(satir.trim())
                    }
                }
            } catch (_: Exception) {
                // bağlanamadı ya da koptu: yeniden denenir
            } finally {
                cikis = null
                _bagli.value = false
            }
            delay(yenidenDeneMs)
        }
    }

    override suspend fun gonder(metin: String): Boolean {
        if (metin.toByteArray().size > EN_BUYUK_BAYT || '\n' in metin) return false
        val akis = cikis ?: return false
        return withContext(Dispatchers.IO) {
            runCatching { synchronized(akis) { akis.write("$metin\n".toByteArray(Charsets.US_ASCII)); akis.flush() } }.isSuccess
        }
    }

    fun kapat() = is_.cancel()
}
