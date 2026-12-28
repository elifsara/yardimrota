package com.yardimrota.app.ui.koordinator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.data.remote.ApiServisi
import com.yardimrota.app.data.remote.HataCevirici
import com.yardimrota.app.data.remote.HesapDto
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException

data class KoordinatorDurumu(
    val yukleniyor: Boolean = true,
    val bekleyenler: List<HesapDto> = emptyList(),
    /** Onaylanıyor olan hesap: düğmesi devre dışı. */
    val onaylanan: Int? = null,
    val hata: String? = null,
    val mesaj: String? = null
)

/** Koordinatör: onay bekleyen hesapları görür ve onaylar (#98). İnternet gerekir. */
class KoordinatorViewModel(private val api: ApiServisi) : ViewModel() {
    private val _durum = MutableStateFlow(KoordinatorDurumu())
    val durum: StateFlow<KoordinatorDurumu> = _durum

    init { yenile() }

    fun yenile() {
        _durum.update { it.copy(yukleniyor = true, hata = null) }
        viewModelScope.launch {
            val hata = istek {
                val y = api.hesaplar("bekleyen")
                val liste = y.body()
                if (y.isSuccessful && liste != null) { _durum.update { it.copy(bekleyenler = liste) }; null }
                else HataCevirici.kullaniciMesaji(y.code(), y.errorBody()?.string())
            }
            _durum.update { it.copy(yukleniyor = false, hata = hata) }
        }
    }

    fun onayla(h: HesapDto) {
        _durum.update { it.copy(onaylanan = h.hesapId, hata = null) }
        viewModelScope.launch {
            val hata = istek {
                val y = api.hesapOnayla(h.hesapId)
                if (y.isSuccessful) {
                    _durum.update { d -> d.copy(bekleyenler = d.bekleyenler.filter { it.hesapId != h.hesapId },
                        mesaj = "${h.kullaniciAdi} onaylandı") }
                    null
                } else HataCevirici.kullaniciMesaji(y.code(), y.errorBody()?.string())
            }
            _durum.update { it.copy(onaylanan = null, hata = hata) }
        }
    }

    fun mesajGosterildi() = _durum.update { it.copy(mesaj = null) }

    private suspend fun istek(blok: suspend () -> String?): String? = try {
        blok()
    } catch (_: IOException) {
        "İnternet yok. Onay için internet gerekir."
    }

    companion object {
        val Fabrika = viewModelFactory {
            initializer { KoordinatorViewModel((this[APPLICATION_KEY] as YardimRotaApp).api) }
        }
    }
}
