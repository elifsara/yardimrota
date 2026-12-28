package com.yardimrota.app.telsiz

import java.math.BigInteger
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.PublicKey
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.Locale

/*
 * İnternet yokken telsizle giden kısa, imzalı mesaj (#96). Biçim (ASCII, ";" ile ayrılmış):
 *
 *   YR1;<tür>;<senaryo>;<cihaz>;<sıra>;<zaman>;<içerik>;<imza>
 *
 * - tür: K (kapalı yol), I (ihtiyaç), G (nokta güvenliği)
 * - cihaz: gönderenin açık anahtarından türetilen 8 harflik kimlik (bkz. [cihazKimligi])
 * - sıra: gönderen cihazdaki artan sayı; (cihaz, sıra) aynı mesajın iki kez işlenmesini önler
 * - zaman: Unix saniyesi
 * - içerik: K için "enlem,boylam" (5 basamak, yaklaşık 1 m); I için "nokta,öncelik,kişi,su,gıda,battaniye,ilaç"
 *   (öncelik k/y/n); G için "nokta,0" (güvensiz) ya da "nokta,1" (yeniden güvenli)
 * - imza: kendisinden önceki her şeyin ("…;<içerik>") ECDSA P-256 / SHA-256 imzası, ham r||s, base64url
 *
 * LoRa paketi en çok 200 bayt taşır; [EN_BUYUK_BAYT] aşılırsa mesaj oluşturulmaz.
 */

const val SURUM = "YR1"
const val EN_BUYUK_BAYT = 200

sealed interface Icerik {
    /** Kapanan yer, haritada dokunulan konum. */
    data class KapaliYol(val enlem: Double, val boylam: Double) : Icerik

    /** Bir noktanın güncel ihtiyacı. Öncelik "kritik" / "yuksek" / "normal". */
    data class Ihtiyac(
        val noktaId: String, val oncelik: String, val kisi: Int,
        val suL: Int, val gidaKoli: Int, val battaniye: Int, val ilacKiti: Int
    ) : Icerik

    /** Nokta güvensiz ([guvenli] false) ya da yeniden güvenli (#109). */
    data class NoktaGuvenligi(val noktaId: String, val guvenli: Boolean) : Icerik
}

data class TelsizMesaji(
    val senaryoId: String,
    val cihaz: String,
    val sira: Long,
    val zaman: Long,
    val icerik: Icerik
) {
    /** İmzalanan kısım, imzasız metin. */
    fun govde(): String {
        val (tur, metin) = when (icerik) {
            is Icerik.KapaliYol -> "K" to "${bes(icerik.enlem)},${bes(icerik.boylam)}"
            is Icerik.Ihtiyac -> "I" to listOf(
                icerik.noktaId, ONCELIK_KISA.getValue(icerik.oncelik), icerik.kisi,
                icerik.suL, icerik.gidaKoli, icerik.battaniye, icerik.ilacKiti
            ).joinToString(",")
            is Icerik.NoktaGuvenligi -> "G" to "${icerik.noktaId},${if (icerik.guvenli) 1 else 0}"
        }
        return listOf(SURUM, tur, senaryoId, cihaz, sira, zaman, metin).joinToString(";")
    }

    companion object {
        private val ONCELIK_KISA = mapOf("kritik" to "k", "yuksek" to "y", "normal" to "n")
        private val ONCELIK_UZUN = ONCELIK_KISA.entries.associate { (k, v) -> v to k }
        private val GUVENLI = Regex("[A-Za-z0-9_-]{1,16}")

        private fun bes(x: Double) = String.format(Locale.ROOT, "%.5f", x)

        /** Metni çözer; biçim bozuksa null. İmzayı denetlemez, bkz. [TelsizDogrulayici]. */
        fun coz(metin: String): Pair<TelsizMesaji, ByteArray>? = runCatching {
            val p = metin.split(";")
            if (p.size != 8 || p[0] != SURUM) return null
            if (!GUVENLI.matches(p[2]) || !GUVENLI.matches(p[3])) return null
            val icerik: Icerik = when (p[1]) {
                "K" -> p[6].split(",").let { (e, b) -> Icerik.KapaliYol(e.toDouble(), b.toDouble()) }
                "I" -> p[6].split(",").let { a ->
                    if (a.size != 7 || !GUVENLI.matches(a[0])) return null
                    Icerik.Ihtiyac(a[0], ONCELIK_UZUN[a[1]] ?: return null, a[2].toInt(), a[3].toInt(), a[4].toInt(),
                        a[5].toInt(), a[6].toInt())
                }
                "G" -> p[6].split(",").let { a ->
                    if (a.size != 2 || !GUVENLI.matches(a[0]) || a[1] !in setOf("0", "1")) return null
                    Icerik.NoktaGuvenligi(a[0], a[1] == "1")
                }
                else -> return null
            }
            val mesaj = TelsizMesaji(p[2], p[3], p[4].toLong(), p[5].toLong(), icerik)
            if (mesaj.govde() != metin.substringBeforeLast(";")) return null  // tek bir yazılış kabul edilir
            mesaj to Base64.getUrlDecoder().decode(p[7])
        }.getOrNull()
    }
}

/** Mesajı imzalayan cihaz anahtarı. Telefonda Android Keystore'da durur ([KeystoreAnahtari]). */
interface CihazAnahtari {
    /** X.509 biçiminde açık anahtar. */
    val acikAnahtar: ByteArray

    /** SHA256withECDSA imzası, DER biçiminde. */
    fun imzala(veri: ByteArray): ByteArray
}

/** Açık anahtardan türeyen 8 harflik kimlik: SHA-256 özetinin ilk 6 baytı, base64url. */
fun cihazKimligi(acikAnahtar: ByteArray): String =
    Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256").digest(acikAnahtar).copyOf(6))

/** Mesajı imzalar ve telsizle gönderilecek metni verir. Mesaj [EN_BUYUK_BAYT]'ı aşarsa hata. */
fun imzala(mesaj: TelsizMesaji, anahtar: CihazAnahtari): String {
    require(mesaj.cihaz == cihazKimligi(anahtar.acikAnahtar)) { "Mesajın cihaz kimliği anahtarla uyuşmuyor" }
    val govde = mesaj.govde()
    val imza = Base64.getUrlEncoder().withoutPadding().encodeToString(derdenHama(anahtar.imzala(govde.toByteArray())))
    val metin = "$govde;$imza"
    require(metin.toByteArray().size <= EN_BUYUK_BAYT) { "Telsiz mesajı ${metin.length} bayt, en çok $EN_BUYUK_BAYT" }
    return metin
}

/**
 * Gelen metni çözer ve imzasını denetler. Yalnızca [guvenilen] (cihaz kimliği → X.509 açık anahtar) listesindeki
 * cihazların mesajı kabul edilir; telsizde herkes yayın yapabildiği için imzasız ya da tanınmayan mesaj yok sayılır.
 */
class TelsizDogrulayici(guvenilen: Collection<ByteArray>) {
    private val anahtarlar: Map<String, PublicKey> = guvenilen.mapNotNull { a ->
        runCatching { cihazKimligi(a) to KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(a)) }.getOrNull()
    }.toMap()

    fun dogrula(metin: String): TelsizMesaji? {
        if (metin.toByteArray().size > EN_BUYUK_BAYT) return null
        val (mesaj, imza) = TelsizMesaji.coz(metin) ?: return null
        val anahtar = anahtarlar[mesaj.cihaz] ?: return null
        if (imza.size != 64) return null
        val dogru = runCatching {
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(anahtar)
                update(metin.substringBeforeLast(";").toByteArray())
                verify(hamdanDere(imza))
            }
        }.getOrDefault(false)
        return mesaj.takeIf { dogru }
    }
}

/** DER ECDSA imzası → 64 baytlık r||s (telsizde daha kısa ve sabit boyutlu). */
internal fun derdenHama(der: ByteArray): ByteArray {
    var i = 2
    if (der[1].toInt() and 0x80 != 0) i += der[1].toInt() and 0x7f
    fun tamsayi(): BigInteger {
        require(der[i].toInt() == 0x02) { "DER imza bozuk" }
        val n = der[i + 1].toInt()
        val deger = BigInteger(1, der.copyOfRange(i + 2, i + 2 + n))
        i += 2 + n
        return deger
    }
    val r = tamsayi()
    val s = tamsayi()
    return otuzIki(r) + otuzIki(s)
}

/** 64 baytlık r||s → DER. */
internal fun hamdanDere(ham: ByteArray): ByteArray {
    fun parca(b: ByteArray): ByteArray {
        val x = BigInteger(1, b).toByteArray()  // gerekirse başa 0 ekler (işaret biti)
        return byteArrayOf(0x02, x.size.toByte()) + x
    }
    val icerik = parca(ham.copyOfRange(0, 32)) + parca(ham.copyOfRange(32, 64))
    return byteArrayOf(0x30, icerik.size.toByte()) + icerik
}

private fun otuzIki(x: BigInteger): ByteArray {
    val b = x.toByteArray()
    return when {
        b.size == 32 -> b
        b.size > 32 -> b.copyOfRange(b.size - 32, b.size)
        else -> ByteArray(32 - b.size) + b
    }
}
