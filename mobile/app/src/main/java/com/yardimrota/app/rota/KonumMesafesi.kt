package com.yardimrota.app.rota

import com.yardimrota.app.data.remote.RotaDto
import com.yardimrota.app.data.remote.SenaryoDto

/**
 * Şoförün bulunduğu yerden sıradaki (teslim edilmemiş ilk) durağa sokaktan mesafe. Kapalı yollar kapalı,
 * yoğun yollar uzun sayılır; rota hesabıyla aynı harita. Rota değişmez, yalnızca bilgi verir.
 */
object KonumMesafesi {
    sealed interface Sonuc {
        data class Mesafe(val noktaId: String, val km: Double, val dakika: Double, val cizgi: List<List<Double>>) : Sonuc
        /** Konum sokak haritasından 1 km'den uzak (ör. telefon temsili bölgede değil). */
        data object HaritaDisinda : Sonuc
        /** Bütün duraklar teslim edildi. */
        data object DurakYok : Sonuc
        /** Açık yollardan ulaşılamıyor. */
        data class Ulasilamaz(val noktaId: String) : Sonuc
    }

    private const val ARAC = "_arac"

    fun siradakiDuraga(
        ag: SokakAgi,
        senaryo: SenaryoDto,
        rota: RotaDto,
        teslimEdilen: Set<String>,
        kapali: List<List<Double>>,
        konum: List<Double>
    ): Sonuc {
        val durak = rota.duraklar.sortedBy { it.sira }.firstOrNull { it.noktaId !in teslimEdilen } ?: return Sonuc.DurakYok
        if (ag.enYakinDugum(konum[0], konum[1]).second > EN_COK_UZAKLIK_KM) return Sonuc.HaritaDisinda
        val arac = senaryo.araclar.firstOrNull { it.id == rota.aracId }
        val harita = SokakHaritasi(ag, mapOf(ARAC to konum, durak.noktaId to durak.konum), 0.0, kapali,
            senaryo.yogunSokaklar.orEmpty())
        val km = harita.km(ARAC, durak.noktaId)
        if (km >= YASAK) return Sonuc.Ulasilamaz(durak.noktaId)
        val hiz = arac?.hizKmsa ?: 30.0
        return Sonuc.Mesafe(durak.noktaId, km, km / hiz * 60, harita.yolCizgisi(ARAC, durak.noktaId))
    }
}
