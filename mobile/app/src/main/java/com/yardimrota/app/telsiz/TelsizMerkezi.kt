package com.yardimrota.app.telsiz

import com.google.gson.Gson
import com.yardimrota.app.OlcumKaydi
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.CihazAnahtarIstegi
import com.yardimrota.app.data.remote.CihazAnahtarlariDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Base64

/** Telsizle öğrenilen, imzası doğrulanmış kapanma. */
data class TelsizKapanmasi(val konum: List<Double>, val cihaz: String, val sira: Long)

/**
 * Telsiz tarafının tek giriş noktası (#96):
 *
 * - Saha telefonu: [kapaliYolYayinla] yol kapanmasını imzalayıp telsizle yayınlar. Telsiz kayıplı olduğu için mesaj
 *   [tekrarSayisi] kez, [tekrarAraligiMs] arayla gönderilir; alıcı aynı mesajı bir kez işler.
 * - Şoför telefonu: gelen mesajları doğrular ve [kapanmalar]'a ekler. Rotayı `SoforViewModel` yeniler.
 * - İnternet varken: [anahtarlariEsitle] bu telefonun anahtarını kaydeder, güvenilen anahtarları indirip saklar.
 *   İndirilen liste dosyada durur: internet yokken açılan uygulama da mesajları doğrulayabilir.
 */
class TelsizMerkezi(
    private val kanal: TelsizKanali?,
    private val anahtar: CihazAnahtari,
    private val api: ApiServisi,
    private val klasor: File,
    private val senaryoId: String,
    private val kapsam: CoroutineScope,
    private val saat: () -> Long = System::currentTimeMillis,
    private val tekrarSayisi: Int = 3,
    private val tekrarAraligiMs: Long = 5_000
) {
    val cihaz: String = cihazKimligi(anahtar.acikAnahtar)
    private val gson = Gson()
    private val anahtarDosyasi = File(klasor, "telsiz_anahtarlari.json")
    private val siraDosyasi = File(klasor, "telsiz_sira")

    @Volatile private var dogrulayici = TelsizDogrulayici(kayitliAnahtarlar())
    private val islenenler = HashSet<Pair<String, Long>>()

    private val _kapanmalar = MutableStateFlow<List<TelsizKapanmasi>>(emptyList())
    /** Bu oturumda telsizle gelen kapanmalar, geliş sırasıyla. */
    val kapanmalar: StateFlow<List<TelsizKapanmasi>> = _kapanmalar

    private val _guvenlikler = MutableStateFlow<Map<String, TelsizGuvenligi>>(emptyMap())
    /**
     * Telsizle gelen son güvenlik durumu, mesaj zamanıyla (#109). Aynı noktada en yeni mesaj geçerli. Zaman,
     * alan tarafın kendi bildirimiyle karşılaştırabilmesi için verilir (Kübra'nın #114 incelemesi).
     */
    val guvenlikler: StateFlow<Map<String, TelsizGuvenligi>> = _guvenlikler
    private val guvenlikZamani = HashMap<String, Long>()

    /** Telsiz kanalı var ve bağlı mı (ekranda gösterilebilir). */
    val bagli: StateFlow<Boolean> = kanal?.bagli ?: MutableStateFlow(false)

    init {
        kanal?.let { k -> kapsam.launch { k.gelenler.collect { al(it) } } }
    }

    /** Bu telefonun anahtarını kaydeder, güvenilenleri indirir. İnternet yoksa false; eldeki liste kullanılır. */
    suspend fun anahtarlariEsitle(rol: String): Boolean = try {
        val acik = Base64.getEncoder().encodeToString(anahtar.acikAnahtar)
        api.cihazAnahtariKaydet(CihazAnahtarIstegi(acik, rol))
        val liste = api.cihazAnahtarlari()
        klasor.mkdirs()
        anahtarDosyasi.writeText(gson.toJson(liste))
        dogrulayici = TelsizDogrulayici(cozulmus(liste))
        true
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        false
    }

    /** Kapanan yeri telsizle yayınlar (internetten bağımsız). Telsiz yoksa hiçbir şey yapmaz. */
    fun kapaliYolYayinla(konum: List<Double>) = yayinla(Icerik.KapaliYol(konum[0], konum[1]))

    /** Nokta güvenliğini telsizle yayınlar (#109). */
    fun guvenlikYayinla(noktaId: String, guvenli: Boolean) = yayinla(Icerik.NoktaGuvenligi(noktaId, guvenli))

    private fun yayinla(icerik: Icerik) {
        val k = kanal ?: return
        val mesaj = TelsizMesaji(senaryoId, cihaz, sonrakiSira(), saat() / 1000, icerik)
        val metin = imzala(mesaj, anahtar)
        kapsam.launch {
            repeat(tekrarSayisi) { i ->
                // Kanal bağlı değilse en çok 10 dk beklenir; telsizdeki bilgi daha geç işe yaramaz.
                val gitti = withTimeoutOrNull(10 * 60_000L) { k.bagli.first { it }; k.gonder(metin) } ?: return@launch
                if (gitti) OlcumKaydi.olay(OlcumKaydi.TELSIZ_GONDERILDI, "cihaz=$cihaz sira=${mesaj.sira} deneme=${i + 1}")
                if (i < tekrarSayisi - 1) delay(tekrarAraligiMs)
            }
        }
    }

    /** Gelen metin; doğrulanmayan, başka senaryonun ya da daha önce işlenmiş mesaj yok sayılır. */
    internal fun al(metin: String) {
        val mesaj = dogrulayici.dogrula(metin) ?: return
        if (mesaj.senaryoId != senaryoId || mesaj.cihaz == cihaz) return
        if (mesaj.icerik is Icerik.Ihtiyac) return  // ihtiyaç mesajı merkez tarafında işlenecek
        synchronized(islenenler) { if (!islenenler.add(mesaj.cihaz to mesaj.sira)) return }
        OlcumKaydi.olay(OlcumKaydi.TELSIZ_ALINDI, "cihaz=${mesaj.cihaz} sira=${mesaj.sira}")
        when (val icerik = mesaj.icerik) {
            is Icerik.KapaliYol ->
                _kapanmalar.update { it + TelsizKapanmasi(listOf(icerik.enlem, icerik.boylam), mesaj.cihaz, mesaj.sira) }
            is Icerik.NoktaGuvenligi -> synchronized(guvenlikZamani) {
                if ((guvenlikZamani[icerik.noktaId] ?: Long.MIN_VALUE) > mesaj.zaman) return  // daha yenisi geldi
                guvenlikZamani[icerik.noktaId] = mesaj.zaman
                _guvenlikler.update { it + (icerik.noktaId to TelsizGuvenligi(icerik.guvenli, mesaj.zaman)) }
            }
            is Icerik.Ihtiyac -> Unit
        }
    }

    /** Uygulama yeniden kurulsa da artar: zaman tabanlı başlar, dosyada saklanır. */
    @Synchronized private fun sonrakiSira(): Long {
        val onceki = runCatching { siraDosyasi.readText().trim().toLong() }.getOrDefault(0L)
        val sira = maxOf(onceki + 1, saat() / 1000)
        klasor.mkdirs()
        siraDosyasi.writeText(sira.toString())
        return sira
    }

    private fun kayitliAnahtarlar(): List<ByteArray> = runCatching {
        cozulmus(gson.fromJson(anahtarDosyasi.readText(), CihazAnahtarlariDto::class.java))
    }.getOrDefault(emptyList())

    private fun cozulmus(liste: CihazAnahtarlariDto): List<ByteArray> =
        liste.anahtarlar.mapNotNull { runCatching { Base64.getDecoder().decode(it.acikAnahtar) }.getOrNull() }
}

/** Telsizle gelen güvenlik bildirimi: [zamanSn] mesajın gönderildiği an (Unix saniyesi). */
data class TelsizGuvenligi(val guvenli: Boolean, val zamanSn: Long)
