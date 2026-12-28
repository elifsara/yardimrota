package com.yardimrota.app.rota

import java.util.PriorityQueue

/**
 * Depo ve noktalar arası sokak mesafesi (km); sunucudaki `SokakHaritasi`nın karşılığı.
 *
 * [konumlar]: depo ve ihtiyaç noktalarının [enlem, boylam] konumları. [kapaliSokaklar]: kapanan yerlerin
 * konumları; her biri en yakın sokağı iki kavşak arasında, iki yönde kapatır. Kapalı sokağın içindeki noktaya
 * araç sokağın açık ucuna kadar gider, kalan kısım mesafeye eklenir.
 *
 * [yogunSokaklar] (#121): yoğun bildirilen yerler. Sokak kapanmaz, [YOGUNLUK_CARPANI] kat uzun sayılır
 * (sunucudaki `sokak.YOGUNLUK_CARPANI` ile aynı). Yoğun sokaktaki km süre eşdeğeridir.
 */
class SokakHaritasi(
    val ag: SokakAgi,
    val konumlar: Map<String, List<Double>>,
    val bosaltmaDk: Double,
    kapaliSokaklar: List<List<Double>> = emptyList(),
    yogunSokaklar: List<List<Double>> = emptyList()
) {
    private val kapali = HashSet<Long>()
    private val yogun = HashSet<Long>()
    internal val giris = HashMap<String, LinkedHashMap<Int, Double>>()  // nokta -> {varılan düğüm: noktaya kalan km}
    private val sonuc = HashMap<String, Pair<DoubleArray, IntArray>>()  // başlangıç -> (km, önceki düğüm)

    init {
        for ((liste, kume) in listOf(kapaliSokaklar to kapali, yogunSokaklar to yogun)) {
            for (k in liste) {
                val p = ag.sokakParcasi(k[0], k[1])
                for (i in 0 until p.size - 1) {
                    kume.add(anahtar(p[i], p[i + 1]))
                    kume.add(anahtar(p[i + 1], p[i]))
                }
            }
        }
        for ((id, konum) in konumlar) {
            val (dugum, uzak) = ag.enYakinDugum(konum[0], konum[1])
            require(uzak <= EN_COK_UZAKLIK_KM) {
                "$id sokak haritasının dışında: en yakın yol ${"%.1f".format(uzak)} km uzakta"
            }
            giris[id] = acikUclar(dugum, uzak)
        }
    }

    private fun anahtar(a: Int, b: Int): Long = a.toLong() * ag.boyut + b

    internal fun kapaliMi(a: Int, b: Int) = anahtar(a, b) in kapali

    /** Düğüm kapalı sokağın içinde ya da çıkmaz ucundaysa sokağın açık uçları, değilse kendisi. */
    private fun acikUclar(dugum: Int, km: Double): LinkedHashMap<Int, Double> {
        val uclar = LinkedHashMap<Int, Double>()
        val gorulen = hashSetOf(dugum)
        val yigin = ArrayDeque(listOf(dugum to km))
        while (yigin.isNotEmpty()) {
            val (d, uzak) = yigin.removeLast()
            if (ag.bagli[d].size > 2 || ag.bagli[d].any { !kapaliMi(d, it) }) {
                uclar[d] = uzak
                continue
            }
            for (k in ag.bagli[d]) {
                if (gorulen.add(k)) yigin.addLast(k to uzak + ag.km(d, k))
            }
        }
        return uclar
    }

    /** Dijkstra: a'dan bütün düğümlere. İlk sorulduğunda hesaplanır, sonra saklanır. */
    private fun hesapla(a: String): Pair<DoubleArray, IntArray> = sonuc.getOrPut(a) {
        val uzak = DoubleArray(ag.boyut) { YASAK }
        val onceki = IntArray(ag.boyut) { -1 }
        val bitti = BooleanArray(ag.boyut)
        val kuyruk = PriorityQueue<Pair<Double, Int>>(compareBy({ it.first }, { it.second }))
        for ((d, km) in giris.getValue(a)) {
            uzak[d] = km
            kuyruk.add(km to d)
        }
        while (kuyruk.isNotEmpty()) {
            val (km, d) = kuyruk.poll()!!
            if (bitti[d]) continue
            bitti[d] = true
            for (i in ag.komsuBas[d] until ag.komsuBas[d + 1]) {
                val k = ag.komsu[i]
                val yeni = km + if (anahtar(d, k) in yogun) ag.komsuKm[i] * YOGUNLUK_CARPANI else ag.komsuKm[i]
                if (yeni < uzak[k] && !kapaliMi(d, k)) {
                    uzak[k] = yeni
                    onceki[k] = d
                    kuyruk.add(yeni to k)
                }
            }
        }
        uzak to onceki
    }

    /** b'ye en kısa varış (km) ve araçla varılan düğüm; ulaşılamıyorsa (YASAK, -1). */
    private fun varis(a: String, b: String): Pair<Double, Int> {
        val uzak = hesapla(a).first
        var enIyi = YASAK to -1
        for ((d, km) in giris.getValue(b)) {
            val aday = uzak[d] + km
            if (aday < enIyi.first || (aday == enIyi.first && d < enIyi.second)) enIyi = aday to d
        }
        return enIyi
    }

    fun km(a: String, b: String): Double = if (a == b) 0.0 else varis(a, b).first

    /** a'dan b'ye haritada çizilecek yol, uçlar dahil. Ulaşılamıyorsa boş. */
    fun yolCizgisi(a: String, b: String): List<List<Double>> {
        val (km, son) = varis(a, b)
        if (a == b || km == YASAK) return emptyList()
        val onceki = hesapla(a).second
        val yol = ArrayList<List<Double>>()
        var d = son
        while (d != -1) {
            yol.add(listOf(ag.enlem[d], ag.boylam[d]))
            d = onceki[d]
        }
        return listOf(konumlar.getValue(a)) + yol.asReversed() + listOf(konumlar.getValue(b))
    }
}
