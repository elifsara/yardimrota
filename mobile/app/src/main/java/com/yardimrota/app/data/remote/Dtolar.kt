package com.yardimrota.app.data.remote

import com.google.gson.annotations.SerializedName

/*
 * docs/07-api-sozlesmesi.md ile birebir aynı alan adları.
 * Sözleşme değişirse önce doküman, sonra bu dosya güncellenir.
 */

/** Malzeme miktarları. Birimler: su litre, diğerleri adet. */
data class Miktarlar(
    @SerializedName("su_l") val suL: Double = 0.0,
    @SerializedName("gida_koli") val gidaKoli: Double = 0.0,
    @SerializedName("battaniye") val battaniye: Double = 0.0,
    @SerializedName("ilac_kiti") val ilacKiti: Double = 0.0
) {
    fun negatifVarMi(): Boolean = suL < 0 || gidaKoli < 0 || battaniye < 0 || ilacKiti < 0
    fun bosMu(): Boolean = suL == 0.0 && gidaKoli == 0.0 && battaniye == 0.0 && ilacKiti == 0.0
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
    val talep: Miktarlar
)

data class AracDto(
    val id: String,
    val depo: String,
    @SerializedName("kapasite_kg") val kapasiteKg: Double
)

data class SenaryoDto(
    val id: String,
    val ad: String,
    val depolar: List<DepoDto> = emptyList(),
    @SerializedName("ihtiyac_noktalari") val ihtiyacNoktalari: List<IhtiyacNoktasiDto>,
    val araclar: List<AracDto> = emptyList()
)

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
    val zaman: String                 // ISO 8601
)

data class YolKapanmasiIstegi(
    @SerializedName("cihaz_kayit_id") val cihazKayitId: String,
    @SerializedName("senaryo_id") val senaryoId: String,
    val a: String,
    val b: String,
    val zaman: String
)

data class TeslimatIstegi(
    @SerializedName("cihaz_kayit_id") val cihazKayitId: String,
    @SerializedName("plan_id") val planId: String,
    @SerializedName("arac_id") val aracId: String,
    @SerializedName("nokta_id") val noktaId: String,
    @SerializedName("teslim_edilen") val teslimEdilen: Miktarlar,
    val zaman: String
)

data class DurakDto(
    val sira: Int,
    @SerializedName("nokta_id") val noktaId: String,
    val konum: List<Double>,
    @SerializedName("varis_dk") val varisDk: Double,
    val yuk: Miktarlar
)

data class RotaDto(
    @SerializedName("plan_id") val planId: String,
    @SerializedName("arac_id") val aracId: String,
    val duraklar: List<DurakDto>,
    @SerializedName("toplam_km") val toplamKm: Double,
    val surum: Int = 1
)
