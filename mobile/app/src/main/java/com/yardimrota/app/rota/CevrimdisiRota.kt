package com.yardimrota.app.rota

import com.yardimrota.app.data.remote.DurakDto
import com.yardimrota.app.data.remote.RotaDto
import com.yardimrota.app.data.remote.SenaryoDto
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Bağlantı yokken yeni kapanan sokağa göre aracın kalan rotasını telefonda yeniler (#95).
 * Sunucudaki `yeniden_planla_sokak` (backend/app/planlama/__init__.py) ile aynı kural:
 *
 * - Teslim edilen duraklar yerinde kalır, yükler araçlar arasında taşınmaz.
 * - Kalan yolunun bir bacağı yeni kapanmadan etkilenmediyse rota değişmez.
 * - Etkilendiyse kalan duraklar öncelik ağırlığıyla yeniden sıralanır. Hiçbir yoldan ulaşılamayan durak rotadan çıkar.
 */
object CevrimdisiRota {

    /**
     * Yeni rota; rota değişmediyse null. [oncekiKapali] rota hesaplanırken bilinen, [yeniKapali] sonradan öğrenilen
     * kapanma konumları. [teslimEdilen] bu araçta teslim edilmiş noktalar. Sürüm değişmez: telefonun yerel
     * düzeltmesidir, sunucunun sürümü bağlantı gelince yerini alır.
     */
    fun yenile(
        ag: SokakAgi,
        senaryo: SenaryoDto,
        rota: RotaDto,
        oncekiKapali: List<List<Double>>,
        yeniKapali: List<List<Double>>,
        teslimEdilen: Set<String>
    ): RotaDto? {
        val arac = senaryo.araclar.first { it.id == rota.aracId }
        val hiz = requireNotNull(arac.hizKmsa) { "${arac.id} için hız bilinmiyor" }
        val bosaltma = senaryo.varsayimlar?.get("bosaltma_dk") ?: 10.0
        val konumlar = senaryo.depolar.associate { it.id to it.konum } + senaryo.ihtiyacNoktalari.associate { it.id to it.konum }
        val onceki = SokakHaritasi(ag, konumlar, bosaltma, oncekiKapali, senaryo.yogunSokaklar.orEmpty())
        val harita = SokakHaritasi(ag, konumlar, bosaltma, oncekiKapali + yeniKapali, senaryo.yogunSokaklar.orEmpty())

        val duraklar = rota.duraklar.sortedBy { it.sira }
        val gecmis = duraklar.filter { it.noktaId in teslimEdilen }
        val kalan = duraklar.filter { it.noktaId !in teslimEdilen }
        val yer = gecmis.lastOrNull()?.noktaId ?: arac.depo
        val yol = listOf(yer) + kalan.map { it.noktaId }
        val etkilendi = yol.zipWithNext().any { (x, y) ->
            harita.km(x, y) > onceki.km(x, y) + 1e-6 || harita.yolCizgisi(x, y) != onceki.yolCizgisi(x, y)
        }
        if (!etkilendi) return null

        val oncelik = senaryo.ihtiyacNoktalari.associate { it.id to oncelikAgirligi(it.oncelik) }
        val sira = sirala(harita, yer, hiz, kalan.associate { it.noktaId to oncelik.getValue(it.noktaId) })
        val yukler = kalan.associateBy { it.noktaId }
        val yeni = rotaCiktisi(harita, arac.depo, hiz, sira.map { yukler.getValue(it) }, gecmis)
        val yeniRota = rota.copy(duraklar = yeni.first, toplamKm = yeni.second)
        return if (ayni(yeniRota, rota)) null else yeniRota
    }

    /**
     * Sunucudaki `nokta_guvenligi` (#109): [cikar] noktaları kalan rotadan çıkar, [ekle] durakları (yeniden güvenli
     * olanlar) eklenir, kalan duraklar öncelik ağırlığıyla yeniden sıralanır. Teslim edilenler yerinde kalır.
     * Rotadan çıktıktan sonra teslim edilmiş durak (çevrimdışı şoför) [ekle]'de olsa da geri gelmez (#113 inceleme).
     * [kapali]: bilinen bütün kapanmalar.
     */
    fun duraklariDegistir(
        ag: SokakAgi,
        senaryo: SenaryoDto,
        rota: RotaDto,
        kapali: List<List<Double>>,
        teslimEdilen: Set<String>,
        cikar: Set<String>,
        ekle: List<DurakDto> = emptyList()
    ): RotaDto {
        val arac = senaryo.araclar.first { it.id == rota.aracId }
        val hiz = requireNotNull(arac.hizKmsa) { "${arac.id} için hız bilinmiyor" }
        val bosaltma = senaryo.varsayimlar?.get("bosaltma_dk") ?: 10.0
        val konumlar = senaryo.depolar.associate { it.id to it.konum } + senaryo.ihtiyacNoktalari.associate { it.id to it.konum }
        val harita = SokakHaritasi(ag, konumlar, bosaltma, kapali, senaryo.yogunSokaklar.orEmpty())
        val duraklar = rota.duraklar.sortedBy { it.sira }
        val gecmis = duraklar.filter { it.noktaId in teslimEdilen }
        val kalan = duraklar.filter { it.noktaId !in teslimEdilen && it.noktaId !in cikar } +
            ekle.filter { e -> e.noktaId !in teslimEdilen && duraklar.none { it.noktaId == e.noktaId } }
        val yer = gecmis.lastOrNull()?.noktaId ?: arac.depo
        val oncelik = senaryo.ihtiyacNoktalari.associate { it.id to oncelikAgirligi(it.oncelik) }
        val sira = sirala(harita, yer, hiz, kalan.associate { it.noktaId to oncelik.getValue(it.noktaId) })
        val yukler = kalan.associateBy { it.noktaId }
        val yeni = rotaCiktisi(harita, arac.depo, hiz, sira.map { yukler.getValue(it) }, gecmis)
        return rota.copy(duraklar = yeni.first, toplamKm = yeni.second)
    }

    /** Sunucudaki `rota_ciktisi`: varış süreleri ve km baştan hesaplanır, geçmiş duraklar olduğu gibi kalır. */
    private fun rotaCiktisi(
        harita: SokakHaritasi, depo: String, hiz: Double, duraklar: List<DurakDto>, gecmis: List<DurakDto>
    ): Pair<List<DurakDto>, Double> {
        var yer = depo
        var dakika = 0.0
        var km = 0.0
        val cikti = ArrayList<DurakDto>()
        for (d in gecmis) {
            km += (d.varisDk - dakika) * hiz / 60
            cikti.add(d.copy(sira = cikti.size + 1))
            dakika = d.varisDk + harita.bosaltmaDk
            yer = d.noktaId
        }
        for (d in duraklar) {
            val bacak = harita.km(yer, d.noktaId)
            km += bacak
            val varis = dakika + bacak / hiz * 60
            cikti.add(d.copy(sira = cikti.size + 1, varisDk = yuvarla(varis, 1), gecilecekNoktalar = emptyList(),
                yolCizgisi = harita.yolCizgisi(yer, d.noktaId)))
            dakika = varis + harita.bosaltmaDk
            yer = d.noktaId
        }
        return cikti to yuvarla(km, 2)
    }

    private fun yuvarla(x: Double, basamak: Int): Double {
        val olcek = Math.pow(10.0, basamak.toDouble())
        return (x * olcek).roundToLong() / olcek
    }

    private fun ayni(a: RotaDto, b: RotaDto): Boolean =
        abs(a.toplamKm - b.toplamKm) < 1e-9 && a.duraklar.size == b.duraklar.size &&
            a.duraklar.zip(b.duraklar).all { (x, y) ->
                x.noktaId == y.noktaId && abs(x.varisDk - y.varisDk) < 1e-9 && x.yolCizgisi == y.yolCizgisi
            }
}
