package com.yardimrota.app.telsiz

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/** Testte Keystore yerine yazılımla üretilen anahtar. */
class YazilimAnahtari : CihazAnahtari {
    private val cift = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
    override val acikAnahtar: ByteArray = cift.public.encoded
    override fun imzala(veri: ByteArray): ByteArray =
        Signature.getInstance("SHA256withECDSA").run { initSign(cift.private); update(veri); sign() }
    val kimlik: String get() = cihazKimligi(acikAnahtar)
}

class TelsizMesajiTest {
    private val saha = YazilimAnahtari()
    private val yabanci = YazilimAnahtari()
    private val dogrulayici = TelsizDogrulayici(listOf(saha.acikAnahtar))

    private fun kapali(sira: Long = 7) = TelsizMesaji("s1", saha.kimlik, sira, 1_798_470_000, Icerik.KapaliYol(38.677761, 39.226143))
    private fun ihtiyac() = TelsizMesaji("s1", saha.kimlik, 8, 1_798_470_100,
        Icerik.Ihtiyac("N04", "kritik", 120, 400, 24, 120, 6))

    @Test
    fun kapali_yol_mesaji_imzalanir_dogrulanir_ve_telsize_sigar() {
        val metin = imzala(kapali(), saha)
        assertTrue(metin.startsWith("YR1;K;s1;${saha.kimlik};7;1798470000;38.67776,39.22614;"))
        assertTrue("${metin.length} bayt", metin.toByteArray().size <= 140)
        assertEquals(kapali().copy(icerik = Icerik.KapaliYol(38.67776, 39.22614)), dogrulayici.dogrula(metin))
    }

    @Test
    fun ihtiyac_mesaji_gidip_gelir() {
        val metin = imzala(ihtiyac(), saha)
        assertTrue("${metin.length} bayt", metin.toByteArray().size <= 160)
        assertEquals(ihtiyac(), dogrulayici.dogrula(metin))
    }

    @Test
    fun guvenlik_mesaji_gidip_gelir() {
        for (guvenli in listOf(false, true)) {
            val m = TelsizMesaji("s1", saha.kimlik, 9, 1_798_470_200, Icerik.NoktaGuvenligi("N04", guvenli))
            val metin = imzala(m, saha)
            assertTrue(metin, metin.contains(";N04,${if (guvenli) 1 else 0};"))
            assertEquals(m, dogrulayici.dogrula(metin))
        }
        assertNull(TelsizMesaji.coz("YR1;G;s1;abc;1;2;N04,2;xx"))
    }

    @Test
    fun degistirilen_mesaj_reddedilir() {
        val metin = imzala(kapali(), saha)
        assertNull(dogrulayici.dogrula(metin.replace("38.67776", "38.67777")))
        assertNull(dogrulayici.dogrula(metin.replace(";7;", ";8;")))
        val imza = metin.substringAfterLast(";")
        val bozuk = imza.replaceRange(10, 11, if (imza[10] == 'A') "B" else "A")
        assertNull(dogrulayici.dogrula(metin.substringBeforeLast(";") + ";" + bozuk))
    }

    @Test
    fun taninmayan_cihazin_mesaji_reddedilir() {
        val m = kapali().copy(cihaz = yabanci.kimlik)
        assertNull(dogrulayici.dogrula(imzala(m, yabanci)))
    }

    @Test
    fun baska_cihazin_kimligiyle_imzalanan_mesaj_reddedilir() {
        // Yabancı, güvenilen cihazın kimliğini yazıp kendi anahtarıyla imzalar
        val govde = kapali().govde()
        val imza = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(derdenHama(yabanci.imzala(govde.toByteArray())))
        assertNull(dogrulayici.dogrula("$govde;$imza"))
    }

    @Test
    fun bozuk_metinler_hata_vermeden_reddedilir() {
        for (m in listOf("", "merhaba", "YR1;K;s1", "YR2;K;s1;abc;1;2;3,4;x", "YR1;X;s1;abc;1;2;3,4;x",
            "YR1;K;s1;abc;bir;2;3,4;xx", "YR1;I;s1;abc;1;2;N01,z,1,1,1,1,1;xx", "YR1;K;s 1;abc;1;2;3,4;xx")) {
            assertNull(m, dogrulayici.dogrula(m))
        }
        assertNull(dogrulayici.dogrula(imzala(kapali(), saha) + "A".repeat(100)))  // 200 bayttan uzun
    }

    @Test
    fun der_ve_ham_imza_birbirine_donusur() {
        repeat(200) {
            val der = saha.imzala(byteArrayOf(it.toByte()))
            val ham = derdenHama(der)
            assertEquals(64, ham.size)
            assertArrayEquals(der, hamdanDere(ham))
        }
    }
}
