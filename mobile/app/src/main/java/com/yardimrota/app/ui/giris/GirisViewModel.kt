package com.yardimrota.app.ui.giris

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.data.oturum.OturumDeposu
import com.yardimrota.app.data.remote.HesapAcmaIstegi
import com.yardimrota.app.data.remote.HesapDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

val ARAC_TURLERI = listOf("kamyonet", "kamyon", "tir", "otomobil")

data class GirisDurumu(
    val calisiyor: Boolean = false,
    val hata: String? = null,
    /** Giriş yapılmış hesap; rol uygun ve onaylıysa ekrana geçilir. */
    val hesap: HesapDto? = null
)

/** Giriş ve hesap açma (#98). [rol]: kullanıcının açmak istediği ekran (sofor / saha). */
class GirisViewModel(private val oturum: OturumDeposu, val rol: String) : ViewModel() {
    private val _durum = MutableStateFlow(GirisDurumu(hesap = oturum.hesap.value))
    val durum: StateFlow<GirisDurumu> = _durum

    /** Oturum bu rol için kullanılabilir mi: rol uygun ve hesap onaylı. */
    fun hazir(h: HesapDto? = _durum.value.hesap) = h != null && h.onayli && (h.rol == rol || h.rol == "koordinator")

    // Koordinatör ekranı yalnızca koordinatör hesabıyla açılır.
    init { require(rol in setOf("saha", "sofor", "koordinator")) }

    fun girisYap(kullaniciAdi: String, parola: String) = calistir {
        if (kullaniciAdi.isBlank() || parola.isBlank()) "Kullanıcı adı ve parola girin" else oturum.girisYap(kullaniciAdi, parola)
    }

    /** Doğrulama hatası varsa mesajını döner. Şoförde plaka, araç türü, kapasite; saha görevlisinde görev bölgesi gerekli. */
    fun hesapAc(
        kullaniciAdi: String, parola: String, ad: String, kurulus: String,
        plaka: String = "", aracTuru: String = "", kapasiteKg: String = "", gorevBolgesi: String = ""
    ) {
        val kapasite = kapasiteKg.trim().replace(',', '.').toDoubleOrNull()
        val hata = when {
            !Regex("^[a-z0-9._-]{3,32}$").matches(kullaniciAdi.trim()) ->
                "Kullanıcı adı 3–32 karakter: küçük harf, rakam, nokta, tire"
            parola.length < 8 -> "Parola en az 8 karakter olmalı"
            ad.isBlank() || kurulus.isBlank() -> "Ad ve kuruluş gerekli"
            rol == "sofor" && (plaka.isBlank() || aracTuru !in ARAC_TURLERI) -> "Plaka ve araç türü gerekli"
            rol == "sofor" && (kapasite == null || kapasite <= 0 || kapasite > 40_000) -> "Kapasite 1–40.000 kg olmalı"
            rol == "saha" && gorevBolgesi.isBlank() -> "Görev bölgesi gerekli"
            else -> null
        }
        if (hata != null) { _durum.update { it.copy(hata = hata) }; return }
        val istek = HesapAcmaIstegi(
            kullaniciAdi.trim(), parola, rol, ad.trim(), kurulus.trim(),
            plaka = plaka.trim().takeIf { rol == "sofor" }, aracTuru = aracTuru.takeIf { rol == "sofor" },
            kapasiteKg = kapasite.takeIf { rol == "sofor" }, gorevBolgesi = gorevBolgesi.trim().takeIf { rol == "saha" }
        )
        calistir { oturum.hesapAc(istek) }
    }

    fun onayiYenile() = calistir { oturum.onayiYenile() }

    fun hataKapat() = _durum.update { it.copy(hata = null) }

    fun cik() {
        oturum.cik()
        _durum.update { GirisDurumu() }
    }

    private fun calistir(is_: suspend () -> String?) {
        _durum.update { it.copy(calisiyor = true, hata = null) }
        viewModelScope.launch {
            val hata = is_()
            val h = oturum.hesap.value
            val rolHatasi = if (hata == null && h != null && h.rol != rol && h.rol != "koordinator")
                "Bu hesap ${when (h.rol) { "sofor" -> "şoför"; "saha" -> "saha görevlisi"; else -> h.rol }} hesabı" else null
            _durum.update { it.copy(calisiyor = false, hata = hata ?: rolHatasi, hesap = h) }
        }
    }

    companion object {
        fun fabrika(rol: String) = viewModelFactory {
            initializer { GirisViewModel((this[APPLICATION_KEY] as YardimRotaApp).oturum, rol) }
        }
    }
}
