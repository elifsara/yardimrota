package com.yardimrota.app.data.remote

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import java.io.File

/**
 * Sahte sunucunun hesap veritabanı: gösterim hesapları (`data/demo/hesaplar.json`) ve telefonda açılan hesaplar.
 * Açılan hesaplar ve onaylar [dosya]'da saklanır; uygulama kapanıp açılınca kaybolmaz.
 */
class SahteHesaplar(baslangic: List<Kayit>, private val dosya: File? = null, private val gson: Gson = Gson()) {

    data class Kayit(
        @SerializedName("kullanici_adi") val kullaniciAdi: String,
        val parola: String,
        val rol: String,
        val onayli: Boolean,
        val ad: String? = null,
        val kurulus: String? = null,
        val plaka: String? = null,
        @SerializedName("arac_turu") val aracTuru: String? = null,
        @SerializedName("kapasite_kg") val kapasiteKg: Double? = null,
        @SerializedName("gorev_bolgesi") val gorevBolgesi: String? = null
    )

    private class Dosya(val hesaplar: List<Kayit> = emptyList())

    /** Kullanıcı adı → kayıt; sıra hesap numarasını belirler. */
    private val kayitlar = LinkedHashMap<String, Kayit>()

    init {
        baslangic.forEach { kayitlar[it.kullaniciAdi] = it }
        // Telefonda sonradan açılan hesaplar ve verilen onaylar dosyadan gelir
        dosya?.takeIf { it.exists() }?.let { f ->
            runCatching { gson.fromJson(f.readText(), Dosya::class.java).hesaplar }.getOrNull()
                ?.forEach { kayitlar[it.kullaniciAdi] = it }
        }
    }

    @Synchronized fun giris(kullaniciAdi: String, parola: String): HesapDto? =
        kayitlar[kullaniciAdi]?.takeIf { it.parola == parola }?.let(::dto)

    @Synchronized fun hesap(kullaniciAdi: String): HesapDto? = kayitlar[kullaniciAdi]?.let(::dto)

    /** Yeni hesap onaysız başlar; kullanıcı adı alınmışsa null. */
    @Synchronized fun ac(istek: HesapAcmaIstegi): HesapDto? {
        if (istek.kullaniciAdi in kayitlar) return null
        val k = Kayit(istek.kullaniciAdi, istek.parola, istek.rol, false, istek.ad, istek.kurulus, istek.plaka,
            istek.aracTuru, istek.kapasiteKg, istek.gorevBolgesi)
        kayitlar[k.kullaniciAdi] = k
        kaydet()
        return dto(k)
    }

    @Synchronized fun bekleyenler(): List<HesapDto> = kayitlar.values.filter { !it.onayli }.map(::dto)

    @Synchronized fun onayla(hesapId: Int): HesapDto? {
        val k = kayitlar.values.elementAtOrNull(hesapId - 1) ?: return null
        val onayli = k.copy(onayli = true)
        kayitlar[k.kullaniciAdi] = onayli
        kaydet()
        return dto(onayli)
    }

    private fun dto(k: Kayit) = HesapDto(
        kayitlar.keys.indexOf(k.kullaniciAdi) + 1, k.kullaniciAdi, k.rol, k.onayli, ad = k.ad, kurulus = k.kurulus,
        plaka = k.plaka, aracTuru = k.aracTuru, kapasiteKg = k.kapasiteKg, gorevBolgesi = k.gorevBolgesi
    )

    private fun kaydet() {
        val f = dosya ?: return
        f.parentFile?.mkdirs()
        f.writeText(gson.toJson(Dosya(kayitlar.values.toList())))
    }

    companion object {
        /** `data/demo/hesaplar.json` biçimi: `{ "hesaplar": [ … ] }`. */
        fun oku(json: String, gson: Gson = Gson()): List<Kayit> = gson.fromJson(json, Dosya::class.java).hesaplar
    }
}
