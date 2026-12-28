package com.yardimrota.app.telsiz

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec

/**
 * Telefonun telsiz imza anahtarı. Gizli anahtar Android Keystore'da üretilir ve telefondan çıkmaz;
 * uygulama silinince anahtar da silinir, yeni anahtar yeniden kaydedilmelidir (#96, 2. adım).
 */
class KeystoreAnahtari(private val takmaAd: String = "yardimrota-telsiz") : CihazAnahtari {
    private val depo = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    init {
        if (!depo.containsAlias(takmaAd)) {
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply {
                initialize(
                    KeyGenParameterSpec.Builder(takmaAd, KeyProperties.PURPOSE_SIGN)
                        .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .build()
                )
                generateKeyPair()
            }
        }
    }

    override val acikAnahtar: ByteArray get() = depo.getCertificate(takmaAd).publicKey.encoded

    override fun imzala(veri: ByteArray): ByteArray = Signature.getInstance("SHA256withECDSA").run {
        initSign(depo.getKey(takmaAd, null) as PrivateKey)
        update(veri)
        sign()
    }
}
