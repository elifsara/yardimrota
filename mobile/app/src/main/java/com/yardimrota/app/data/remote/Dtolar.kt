package com.yardimrota.app.data.remote

import com.google.gson.annotations.SerializedName

/*
 * docs/07-api-sozlesmesi.md ile birebir aynı alan adları.
 * Sözleşme değişirse önce doküman, sonra bu dosya güncellenir.
 */

/**
 * Malzeme miktarları. Birimler: su litre, diğerleri adet.
 * [cadir] yalnızca senaryoda çadır varsa dolu (S4, #111); null ise sunucuya hiç gönderilmez.
 */
data class Miktarlar(
    @SerializedName("su_l") val suL: Double = 0.0,
    @SerializedName("gida_koli") val gidaKoli: Double = 0.0,
    @SerializedName("battaniye") val battaniye: Double = 0.0,
    @SerializedName("ilac_kiti") val ilacKiti: Double = 0.0,
    @SerializedName("cadir") val cadir: Double? = null
) {
    fun negatifVarMi(): Boolean = suL < 0 || gidaKoli < 0 || battaniye < 0 || ilacKiti < 0 || (cadir ?: 0.0) < 0
    fun bosMu(): Boolean = suL == 0.0 && gidaKoli == 0.0 && battaniye == 0.0 && ilacKiti == 0.0 && (cadir ?: 0.0) == 0.0
}

data class DepoDto(
    val id: String,
    val ad: String,
    val konum: List<Double>           // [enlem, boylam]
)

data class IhtiyacNoktasiDto(
    val id: String,
    val ad: String,
    val konum: List<Double>,
    val kisi: Int,
    val oncelik: String,              // kritik / yuksek / normal
    val talep: Miktarlar,
    /** Son bildirilen saha cevapları (#110); form bunlarla açılır. */
    val aciliyet: AciliyetCevaplari? = null,
    /** Son ihtiyaç bildirimi (ISO 8601); null: hiç gelmedi, nokta kontrol edilecek (#110). */
    @SerializedName("son_bildirim") val sonBildirim: String? = null
)

/** Saha görevlisinin gördükleri (#110, docs/07 "Aciliyet"). Öncelik bunlardan hesaplanır. */
data class AciliyetCevaplari(
    /** Güvenli içme suyu (şişe, dağıtılan) kaç saat yeter. Şebeke ve kuyu suyu sayılmaz. */
    @SerializedName("su_saat") val suSaat: Double,
    /** İlacı biten hasta ya da yaralı kişi sayısı. */
    @SerializedName("ilac_yarali") val ilacYarali: Int,
    /** Bebek, yaşlı, engelli sayısı. */
    val hassas: Int,
    /** acikta / gecici / bina */
    val barinak: String,
    /** Hava soğuk ya da yağışlı. */
    val soguk: Boolean,
    /** Son yardım kaç saat önce geldi; null: hiç gelmedi. */
    @SerializedName("son_yardim_saat") val sonYardimSaat: Double?
)

data class AracDto(
    val id: String,
    val depo: String,
    @SerializedName("kapasite_kg") val kapasiteKg: Double,
    /** Ortalama hız; telefonda rota hesaplanırken kullanılır (#95). */
    @SerializedName("hiz_kmsa") val hizKmsa: Double? = null,
    /** Temsili plaka; şoför hesabındaki plakayla eşleşirse araç seçtirilmez (#134). */
    val plaka: String? = null
)

data class SenaryoDto(
    val id: String,
    val ad: String,
    val depolar: List<DepoDto> = emptyList(),
    @SerializedName("ihtiyac_noktalari") val ihtiyacNoktalari: List<IhtiyacNoktasiDto>,
    val araclar: List<AracDto> = emptyList(),
    /** "sokak": kapalı yol haritadan konumla bildirilir (K9). Eski sunucuda yok (null). */
    @SerializedName("yol_agi") val yolAgi: String? = null,
    /** Kapanan yerlerin [enlem, boylam] konumları (yalnızca sokak ağlı senaryoda). */
    @SerializedName("kapali_sokaklar") val kapaliSokaklar: List<List<Double>>? = null,
    /** Yoğun bildirilen yerler (#121); kapanmaz, yavaş sayılır. */
    @SerializedName("yogun_sokaklar") val yogunSokaklar: List<List<Double>>? = null,
    /** Planlama varsayımları, ör. "bosaltma_dk" (durakta boşaltma süresi). */
    val varsayimlar: Map<String, Double>? = null,
    /** Herkese açık ekran (#97): temsili hastane ve karakollar. Eski sunucuda yok. */
    @SerializedName("onemli_yerler") val onemliYerler: List<OnemliYerDto>? = null,
    @SerializedName("sehir_cikislari") val sehirCikislari: List<SehirCikisiDto>? = null,
    /** Güvensiz bildirilen noktalar (#109); araç gönderilmez. */
    @SerializedName("guvensiz_noktalar") val guvensizNoktalar: List<String>? = null
) {
    val kapaliYerler: List<List<Double>> get() = kapaliSokaklar.orEmpty()
}

data class AktifPlanDto(
    @SerializedName("plan_id") val planId: String,
    val surum: Int,
    @SerializedName("arac_idleri") val aracIdleri: List<String>
)

data class IhtiyacIstegi(
    @SerializedName("cihaz_kayit_id") val cihazKayitId: String,
    @SerializedName("senaryo_id") val senaryoId: String,
    @SerializedName("nokta_id") val noktaId: String,
    val kisi: Int,
    val oncelik: String,
    val talep: Miktarlar,
    val zaman: String,                // ISO 8601
    /** Varsa öncelik sunucuda bundan hesaplanır (#110). */
    val aciliyet: AciliyetCevaplari? = null
)

/**
 * Sokak ağlı senaryoda [konum] (haritada dokunulan yer), kuş uçuşu senaryoda [a] ve [b] (docs/07).
 * Gson null alanları göndermez, sunucu ikisinden yalnızca birini görür.
 */
/** POST /yol-yogunluklari (#121). [yogun] false: yoğunluk bitti. */
data class YolYogunluguIstegi(
    @SerializedName("cihaz_kayit_id") val cihazKayitId: String,
    @SerializedName("senaryo_id") val senaryoId: String,
    val konum: List<Double>,
    val yogun: Boolean,
    val zaman: String
)

data class YolKapanmasiIstegi(
    @SerializedName("cihaz_kayit_id") val cihazKayitId: String,
    @SerializedName("senaryo_id") val senaryoId: String,
    val a: String? = null,
    val b: String? = null,
    val zaman: String,
    val konum: List<Double>? = null
)

data class TeslimatIstegi(
    @SerializedName("cihaz_kayit_id") val cihazKayitId: String,
    @SerializedName("plan_id") val planId: String,
    @SerializedName("arac_id") val aracId: String,
    @SerializedName("nokta_id") val noktaId: String,
    @SerializedName("teslim_edilen") val teslimEdilen: Miktarlar,
    val zaman: String
)

/** Aracın dolaşırken uğradığı, ama durmadığı nokta ya da depo (#28). */
data class GecisNoktasiDto(
    val id: String,
    val konum: List<Double>
)

data class DurakDto(
    val sira: Int,
    @SerializedName("nokta_id") val noktaId: String,
    val konum: List<Double>,
    @SerializedName("varis_dk") val varisDk: Double,
    val yuk: Miktarlar,
    /**
     * Bir önceki duraktan (ilk durakta depodan) bu durağa giderken geçilen noktalar, uçlar hariç.
     * Eski planlarda alan yoktur ve Gson null bırakır: [gecisler] kullan.
     */
    @SerializedName("gecilecek_noktalar") val gecilecekNoktalar: List<GecisNoktasiDto>? = null,
    /**
     * Sokak haritasıyla planlanan rotada önceki duraktan bu durağa sokak çizgisi, iki uç dahil (docs/07).
     * Kuş uçuşu planlarda yoktur (null).
     */
    @SerializedName("yol_cizgisi") val yolCizgisi: List<List<Double>>? = null
) {
    val gecisler: List<GecisNoktasiDto> get() = gecilecekNoktalar.orEmpty()
}

/**
 * Haritada çizilecek çizginin noktaları: başlangıç → (geçişler → durak) × n.
 * Durakta `yol_cizgisi` varsa o bacak sokaklar üzerinden çizilir; ilk noktası önceki uç olduğu için atlanır.
 * [baslangic] aracın deposunun konumu.
 */
fun RotaDto.cizgiNoktalari(baslangic: List<Double>): List<List<Double>> =
    listOf(baslangic) + duraklar.sortedBy { it.sira }.flatMap { d ->
        val sokak = d.yolCizgisi
        if (!sokak.isNullOrEmpty()) sokak.drop(1) else d.gecisler.map { it.konum } + listOf(d.konum)
    }

data class RotaDto(
    @SerializedName("plan_id") val planId: String,
    @SerializedName("arac_id") val aracId: String,
    val duraklar: List<DurakDto>,
    @SerializedName("toplam_km") val toplamKm: Double,
    val surum: Int = 1
)

/** POST /cihaz-anahtarlari. [acikAnahtar]: X.509 ECDSA P-256, base64. [rol]: saha, sofor, koordinator. */
data class CihazAnahtarIstegi(@SerializedName("acik_anahtar") val acikAnahtar: String, val rol: String)

data class CihazAnahtariDto(val cihaz: String, val rol: String, @SerializedName("acik_anahtar") val acikAnahtar: String)

data class CihazAnahtarlariDto(val anahtarlar: List<CihazAnahtariDto> = emptyList())

/** tur: "hastane" / "karakol"; durum: "acik" / "bilinmiyor". */
data class OnemliYerDto(val id: String, val ad: String, val tur: String, val konum: List<Double>, val durum: String? = null)

data class SehirCikisiDto(val id: String, val ad: String, val konum: List<Double>)

/** POST /nokta-guvenligi (#109). [guvenli] false: nokta güvensiz, araç gönderilmez. */
data class NoktaGuvenligiIstegi(
    @SerializedName("cihaz_kayit_id") val cihazKayitId: String,
    @SerializedName("senaryo_id") val senaryoId: String,
    @SerializedName("nokta_id") val noktaId: String,
    val guvenli: Boolean,
    val zaman: String
)

/** POST /hesaplar (#98). Şoförde plaka, araç türü ve kapasite; saha görevlisinde görev bölgesi zorunlu. */
data class HesapAcmaIstegi(
    @SerializedName("kullanici_adi") val kullaniciAdi: String,
    val parola: String,
    val rol: String,                  // sofor / saha
    val ad: String,
    val kurulus: String,
    val plaka: String? = null,
    @SerializedName("arac_turu") val aracTuru: String? = null,
    @SerializedName("kapasite_kg") val kapasiteKg: Double? = null,
    @SerializedName("gorev_bolgesi") val gorevBolgesi: String? = null
)

data class GirisIstegi(
    @SerializedName("kullanici_adi") val kullaniciAdi: String,
    val parola: String
)

/** Parolasız hesap bilgisi. */
data class HesapDto(
    @SerializedName("hesap_id") val hesapId: Int,
    @SerializedName("kullanici_adi") val kullaniciAdi: String,
    val rol: String,                  // sofor / saha / koordinator
    val onayli: Boolean,
    val ad: String? = null,
    val kurulus: String? = null,
    val plaka: String? = null,
    @SerializedName("arac_turu") val aracTuru: String? = null,
    @SerializedName("kapasite_kg") val kapasiteKg: Double? = null,
    @SerializedName("gorev_bolgesi") val gorevBolgesi: String? = null
)

data class GirisYaniti(val belirtec: String, val hesap: HesapDto)
