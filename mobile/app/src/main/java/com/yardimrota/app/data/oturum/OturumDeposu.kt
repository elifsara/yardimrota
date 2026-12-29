package com.yardimrota.app.data.oturum

import android.content.SharedPreferences
import com.google.gson.Gson
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.GirisIstegi
import com.yardimrota.app.data.remote.HataCevirici
import com.yardimrota.app.data.remote.HesapAcmaIstegi
import com.yardimrota.app.data.remote.HesapDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException

/**
 * Oturum (#98): giriş bir kez internetle yapılır, belirteç ve hesap telefonda saklanır.
 * İnternet yokken saklanan oturumla devam edilir; onay durumu internet gelince [onayiYenile] ile güncellenir.
 */
class OturumDeposu(
    private val ayarlar: Ayarlar,
    private val api: () -> ApiServisi,
    private val gson: Gson = Gson(),
    /** Giriş yapıldı ya da hesap onaylandı: bekletilen kayıtlar hemen gönderilsin (Kübra'nın #126 incelemesi). */
    private val gonderimeHazir: () -> Unit = {}
) {
    /** Saklama yeri; uygulamada SharedPreferences, testte bellek. */
    interface Ayarlar {
        fun oku(anahtar: String): String?
        fun yaz(degerler: Map<String, String?>)
    }

    class Tercihler(private val p: SharedPreferences) : Ayarlar {
        override fun oku(anahtar: String) = p.getString(anahtar, null)
        override fun yaz(degerler: Map<String, String?>) = p.edit().apply {
            degerler.forEach { (k, v) -> if (v == null) remove(k) else putString(k, v) }
        }.apply()
    }

    private val _hesap = MutableStateFlow(ayarlar.oku(HESAP)?.let { gson.fromJson(it, HesapDto::class.java) })
    val hesap: StateFlow<HesapDto?> = _hesap

    val belirtec: String? get() = ayarlar.oku(BELIRTEC)

    private val _yenidenGiris = MutableStateFlow(false)
    /** Sunucu oturumu geçersiz saydı: kullanıcı yeniden giriş yapmalı, bekleyen kayıtlar o zaman gider. */
    val yenidenGirisGerekli: StateFlow<Boolean> = _yenidenGiris

    /** Gönderim sırasında sunucu `oturum_gecersiz` ya da `oturum_gerekli` döndü. */
    fun oturumGecersiz() {
        _yenidenGiris.value = true
    }

    fun uyariKapat() {
        _yenidenGiris.value = false
    }

    /** Başarılıysa null, değilse kullanıcıya gösterilecek mesaj. */
    suspend fun girisYap(kullaniciAdi: String, parola: String): String? = istek {
        val y = api().girisYap(GirisIstegi(kullaniciAdi.trim(), parola))
        val g = y.body()
        if (!y.isSuccessful || g == null) return@istek HataCevirici.kullaniciMesaji(y.code(), y.errorBody()?.string())
        ayarlar.yaz(mapOf(BELIRTEC to g.belirtec, HESAP to gson.toJson(g.hesap)))
        _hesap.value = g.hesap
        _yenidenGiris.value = false
        if (g.hesap.onayli) gonderimeHazir()
        null
    }

    /** Hesap açar, ardından aynı bilgilerle giriş yapar. */
    suspend fun hesapAc(istek: HesapAcmaIstegi): String? = istek {
        val y = api().hesapAc(istek)
        if (!y.isSuccessful) return@istek HataCevirici.kullaniciMesaji(y.code(), y.errorBody()?.string())
        girisYap(istek.kullaniciAdi, istek.parola)
    }

    /** Koordinatör onayladı mı? İnternet yoksa saklanan değer kalır. */
    suspend fun onayiYenile(): String? = istek {
        if (belirtec == null) return@istek null
        val y = api().ben()
        val h = y.body()
        when {
            y.isSuccessful && h != null -> {
                val yeniOnay = h.onayli && _hesap.value?.onayli != true
                ayarlar.yaz(mapOf(HESAP to gson.toJson(h))); _hesap.value = h
                if (yeniOnay) gonderimeHazir()
                null
            }
            y.code() == 401 -> { cik(); "Oturum geçersiz, yeniden giriş yapın" }
            else -> null
        }
    }

    fun cik() {
        ayarlar.yaz(mapOf(BELIRTEC to null, HESAP to null))
        _hesap.value = null
    }

    private suspend fun istek(blok: suspend () -> String?): String? = try {
        blok()
    } catch (_: IOException) {
        "İnternet yok. Giriş için bir kez internet gerekir."
    }

    companion object {
        private const val BELIRTEC = "belirtec"
        private const val HESAP = "hesap"
    }
}
