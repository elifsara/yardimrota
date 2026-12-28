package com.yardimrota.app.rota

/*
 * Tek aracın durak sırası; sunucudaki `sirala` ve `yedek_sira`nın (backend/app/planlama/rota.py) karşılığı.
 * 10 durağa kadar kesin çözüm, sunucuyla aynı. Daha uzun rotada sunucu OR-Tools kullanır; telefonda onun yerine
 * en yakın komşu + 2-opt çalışır, sonuç sunucudakinden biraz farklı olabilir.
 */

const val TAM_COZUM_SINIRI = 10
private const val EPS = 1e-6

/** Öncelik ağırlıkları, sunucudaki AGIRLIK ile aynı. */
fun oncelikAgirligi(oncelik: String): Int = when (oncelik) {
    "kritik" -> 3
    "yuksek" -> 2
    else -> 1
}

/**
 * Ağırlıklı varış süreleri toplamı en küçük olan sıra. [duraklar]: nokta -> öncelik ağırlığı (sırası önemli).
 * Kapalı yollar yüzünden hepsine gidilemiyorsa ağırlığı en yüksek erişilebilir alt küme döner.
 */
fun sirala(harita: SokakHaritasi, baslangic: String, hiz: Double, duraklar: Map<String, Int>): List<String> {
    val noktalar = duraklar.keys.toList()
    if (noktalar.size > TAM_COZUM_SINIRI) return yedekSira(harita, baslangic, hiz, duraklar)
    if (noktalar.isEmpty()) return emptyList()

    fun dk(a: String, b: String) = harita.km(a, b) / hiz * 60 + harita.bosaltmaDk

    val n = noktalar.size
    val toplam = duraklar.values.sum()
    val kumeAgirlik = IntArray(1 shl n) { k -> (0 until n).filter { k shr it and 1 == 1 }.sumOf { duraklar.getValue(noktalar[it]) } }
    fun anahtar(kume: Int, son: Int) = kume.toLong() shl 4 or son.toLong()
    // maliyet[(küme, son)] = (maliyet, önceki son). Ekleme sırası sunucudakiyle aynı: eşitlikte aynı sıra seçilsin.
    val maliyet = LinkedHashMap<Long, Pair<Double, Int>>()
    for (i in 0 until n) {
        val ilk = dk(baslangic, noktalar[i])
        if (ilk < YASAK) maliyet[anahtar(1 shl i, i)] = ilk * toplam to -1
    }
    for (kume in 1 until (1 shl n)) {
        val bekleyen = toplam - kumeAgirlik[kume]
        for (son in 0 until n) {
            val m = maliyet[anahtar(kume, son)]?.first ?: continue
            for (j in 0 until n) {
                if (kume shr j and 1 == 1) continue
                val yeni = m + dk(noktalar[son], noktalar[j]) * bekleyen
                val a = anahtar(kume or (1 shl j), j)
                if (yeni < (maliyet[a]?.first ?: YASAK)) maliyet[a] = yeni to son
            }
        }
    }
    if (maliyet.isEmpty()) return emptyList()
    var enIyi = maliyet.keys.first()
    for (a in maliyet.keys) {
        val ka = kumeAgirlik[(a shr 4).toInt()]
        val ke = kumeAgirlik[(enIyi shr 4).toInt()]
        if (ka > ke || (ka == ke && maliyet.getValue(a).first < maliyet.getValue(enIyi).first)) enIyi = a
    }
    var kume = (enIyi shr 4).toInt()
    var son = (enIyi and 15).toInt()
    if (kume != (1 shl n) - 1) {
        return sirala(harita, baslangic, hiz, noktalar.filterIndexed { i, _ -> kume shr i and 1 == 1 }
            .associateWith { duraklar.getValue(it) })
    }
    val sira = ArrayList<String>()
    while (son != -1) {
        sira.add(noktalar[son])
        val onceki = maliyet.getValue(anahtar(kume, son)).second
        kume = kume xor (1 shl son)
        son = onceki
    }
    return sira.asReversed()
}

/** Öncelik ağırlıklı varış süreleri toplamı. */
fun siraMaliyeti(harita: SokakHaritasi, baslangic: String, hiz: Double, duraklar: Map<String, Int>, sira: List<String>): Double {
    var dakika = 0.0
    var yer = baslangic
    var toplam = 0.0
    for (nokta in sira) {
        dakika += harita.km(yer, nokta) / hiz * 60
        toplam += duraklar.getValue(nokta) * dakika
        dakika += harita.bosaltmaDk
        yer = nokta
    }
    return toplam
}

/** En yakın komşu, ardından 2-opt. Erişilemeyen durak listeye girmez. */
fun yedekSira(harita: SokakHaritasi, baslangic: String, hiz: Double, duraklar: Map<String, Int>): List<String> {
    var sira = ArrayList<String>()
    val kalan = duraklar.keys.toSortedSet()
    while (kalan.isNotEmpty()) {
        val yer = sira.lastOrNull() ?: baslangic
        val nokta = kalan.minBy { harita.km(yer, it) }
        if (harita.km(yer, nokta) == YASAK) break
        sira.add(nokta)
        kalan.remove(nokta)
    }
    var enIyi = siraMaliyeti(harita, baslangic, hiz, duraklar, sira)
    var iyilesti = true
    while (iyilesti) {
        iyilesti = false
        for (i in 0 until sira.size - 1) {
            for (j in i + 2..sira.size) {
                val aday = ArrayList(sira.subList(0, i) + sira.subList(i, j).asReversed() + sira.subList(j, sira.size))
                val m = siraMaliyeti(harita, baslangic, hiz, duraklar, aday)
                if (m < enIyi - EPS) { sira = aday; enIyi = m; iyilesti = true }
            }
        }
    }
    return sira
}
