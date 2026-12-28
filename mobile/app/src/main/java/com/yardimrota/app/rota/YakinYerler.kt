package com.yardimrota.app.rota

import java.util.PriorityQueue
import kotlin.math.roundToLong

/** Herkese açık ekranda bir hedef türü (#97). */
enum class YerTuru { HASTANE, KARAKOL, TOPLANMA, DAGITIM, CIKIS }

/** Gidilebilecek yer: hastane, karakol, toplanma alanı (ihtiyaç noktası), dağıtım noktası (depo) ya da şehir çıkışı. */
data class Hedef(val id: String, val ad: String, val tur: YerTuru, val konum: List<Double>, val durumBilinmiyor: Boolean = false)

/**
 * Bulunulan yerden bir hedefe açık sokaklardan rota. [km] gerçek uzunluk; [koridorKm] bunun yardım araçlarının
 * geçtiği sokaklardaki kısmı (0 değilse ekran uyarır).
 */
data class YerRotasi(val hedef: Hedef, val km: Double, val koridorKm: Double, val cizgi: List<List<Double>>)

/**
 * Herkese açık ekranın hesabı (#97): bulunulan yerden her türün en yakın hedefine açık sokaklardan rota. Telefonda,
 * internetsiz çalışır.
 *
 * Kapalı sokaklar şoför rotasındaki kuralla kapanır ([SokakHaritasi]). Yardım araçlarının rotalarının geçtiği
 * sokaklar ([koridorlar], `yol_cizgisi`) "yardım koridoru"dur: rota onları [KORIDOR_CEZASI] kat uzun sayar, yani
 * kısa bir dolaşma varsa koridoru kullanmaz. Kalabalığın yardım araçlarının yolunu tıkamaması için.
 */
class YakinYerler(
    private val ag: SokakAgi,
    hedefler: List<Hedef>,
    kapaliSokaklar: List<List<Double>>,
    koridorlar: List<List<List<Double>>> = emptyList()
) {
    // Ağın dışında kalan hedef (en yakın yol 1 km'den uzak) listelenmez.
    private val hedefler = hedefler.filter { ag.enYakinDugum(it.konum[0], it.konum[1]).second <= EN_COK_UZAKLIK_KM }
    private val harita = SokakHaritasi(ag, this.hedefler.associate { it.id to it.konum }, 0.0, kapaliSokaklar)
    private val koridor = HashSet<Long>()

    init {
        val dugum = HashMap<Long, Int>(ag.boyut * 2)
        for (i in 0 until ag.boyut) dugum[konumAnahtari(ag.enlem[i], ag.boylam[i])] = i
        for (cizgi in koridorlar) {
            val d = cizgi.mapNotNull { dugum[konumAnahtari(it[0], it[1])] }
            for ((a, b) in d.zipWithNext()) { koridor.add(a.toLong() * ag.boyut + b); koridor.add(b.toLong() * ag.boyut + a) }
        }
    }

    /** Her tür için en yakın hedef (ulaşılabilenler), türe göre sıralı. [enlem], [boylam]: bulunulan yer. */
    fun enYakinlar(enlem: Double, boylam: Double): List<YerRotasi> {
        val (bas, uzak) = ag.enYakinDugum(enlem, boylam)
        if (uzak > EN_COK_UZAKLIK_KM) return emptyList()
        val maliyet = DoubleArray(ag.boyut) { YASAK }
        val km = DoubleArray(ag.boyut) { YASAK }
        val onceki = IntArray(ag.boyut) { -1 }
        val bitti = BooleanArray(ag.boyut)
        val kuyruk = PriorityQueue<Pair<Double, Int>>(compareBy({ it.first }, { it.second }))
        maliyet[bas] = uzak; km[bas] = uzak; kuyruk.add(uzak to bas)
        while (kuyruk.isNotEmpty()) {
            val (m, d) = kuyruk.poll()!!
            if (bitti[d]) continue
            bitti[d] = true
            for (i in ag.komsuBas[d] until ag.komsuBas[d + 1]) {
                val k = ag.komsu[i]
                if (harita.kapaliMi(d, k)) continue
                val ceza = if (d.toLong() * ag.boyut + k in koridor) KORIDOR_CEZASI else 1.0
                val yeni = m + ag.komsuKm[i] * ceza
                if (yeni < maliyet[k]) {
                    maliyet[k] = yeni; km[k] = km[d] + ag.komsuKm[i]; onceki[k] = d
                    kuyruk.add(yeni to k)
                }
            }
        }
        val enIyi = HashMap<YerTuru, Pair<Double, YerRotasi>>()
        for (h in hedefler) {
            var son = -1; var m = YASAK; var kalan = 0.0
            for ((d, ek) in harita.giris.getValue(h.id)) {
                if (maliyet[d] + ek < m) { m = maliyet[d] + ek; son = d; kalan = ek }
            }
            if (son == -1) continue
            val dugumler = generateSequence(son) { onceki[it].takeIf { o -> o != -1 } }.toList().asReversed()
            val koridorKm = dugumler.zipWithNext().sumOf { (a, b) -> if (a.toLong() * ag.boyut + b in koridor) ag.km(a, b) else 0.0 }
            val cizgi = listOf(listOf(enlem, boylam)) + dugumler.map { listOf(ag.enlem[it], ag.boylam[it]) } + listOf(h.konum)
            val rota = YerRotasi(h, yuvarla(km[son] + kalan), yuvarla(koridorKm), cizgi)
            val mevcut = enIyi[h.tur]
            if (mevcut == null || m < mevcut.first) enIyi[h.tur] = m to rota
        }
        return YerTuru.entries.mapNotNull { enIyi[it]?.second }
    }

    companion object {
        const val KORIDOR_CEZASI = 3.0
        private fun konumAnahtari(e: Double, b: Double) = (e * 1e6).roundToLong() * 1_000_000_000L + (b * 1e6).roundToLong()
        private fun yuvarla(x: Double) = (x * 100).roundToLong() / 100.0
    }
}
