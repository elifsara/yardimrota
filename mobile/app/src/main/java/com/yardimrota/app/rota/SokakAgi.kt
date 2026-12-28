package com.yardimrota.app.rota

import com.google.gson.stream.JsonReader
import java.io.InputStream
import java.io.InputStreamReader
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/*
 * Sunucudaki sokak ağı hesabının (backend/app/planlama/sokak.py) telefondaki karşılığı (#95).
 * Bağlantı yokken kapanan sokağın etrafından yeni rota telefonda çizilsin diye. Aynı girdiyle sunucuyla
 * aynı sonucu vermesi CevrimdisiRotaTest ile denetlenir; sunucu değişirse bu dosya da değişir.
 * Veri © OpenStreetMap katkıcıları (ODbL).
 */

const val YASAK = Double.POSITIVE_INFINITY
const val EN_COK_UZAKLIK_KM = 1.0       // yola bundan uzak nokta haritanın dışındadır
const val YOGUNLUK_CARPANI = 3.0        // yoğun sokak bu kadar kat uzun (#121); sunucudakiyle aynı, örnek değer
const val KAPATMA_UZAKLIGI_KM = 0.1     // bildirilen konumun en çok bu kadar yakınında sokak aranır

/** Haversine: iki [enlem, boylam] konumu arasındaki uzaklık (km). */
fun kusUcusuKm(e1: Double, b1: Double, e2: Double, b2: Double): Double {
    val f1 = Math.toRadians(e1)
    val f2 = Math.toRadians(e2)
    val h = sin((f2 - f1) / 2).let { it * it } +
        cos(f1) * cos(f2) * sin(Math.toRadians(b2 - b1) / 2).let { it * it }
    return 2 * 6371.0 * asin(min(1.0, sqrt(h)))
}

/**
 * Düğümler [enlem]/[boylam], kenarlar (a, b, tek yön). Komşular sunucudaki sırayla tutulur: eşit uzunlukta iki
 * yol olduğunda ikisi de aynı yolu seçsin.
 */
class SokakAgi(val enlem: DoubleArray, val boylam: DoubleArray, kenarlar: List<IntArray>) {
    val boyut: Int get() = enlem.size

    /** Gidilebilen komşular: [komsuBas] (düğüm başına başlangıç) üzerinden [komsu] ve [komsuKm]. */
    internal val komsuBas: IntArray
    internal val komsu: IntArray
    internal val komsuKm: DoubleArray

    /** Yöne bakmadan bağlı komşular. */
    internal val bagli: Array<IntArray>

    init {
        val gidilen = Array(boyut) { LinkedHashMap<Int, Double>(4) }
        val bag = Array(boyut) { LinkedHashSet<Int>(4) }
        for ((a, b, tekYon) in kenarlar) {
            val km = kusUcusuKm(enlem[a], boylam[a], enlem[b], boylam[b])
            gidilen[a][b] = km
            if (tekYon == 0) gidilen[b][a] = km
            bag[a].add(b)
            bag[b].add(a)
        }
        komsuBas = IntArray(boyut + 1)
        for (d in 0 until boyut) komsuBas[d + 1] = komsuBas[d] + gidilen[d].size
        komsu = IntArray(komsuBas[boyut])
        komsuKm = DoubleArray(komsuBas[boyut])
        for (d in 0 until boyut) {
            var i = komsuBas[d]
            for ((k, km) in gidilen[d]) { komsu[i] = k; komsuKm[i] = km; i++ }
        }
        bagli = Array(boyut) { bag[it].toIntArray() }
    }

    fun km(a: Int, b: Int): Double = kusUcusuKm(enlem[a], boylam[a], enlem[b], boylam[b])

    /** Konuma en yakın düğüm ve uzaklığı (km). Eşitlikte küçük numaralı düğüm, sunucudaki gibi. */
    fun enYakinDugum(e: Double, b: Double): Pair<Int, Double> {
        val olcek = cos(Math.toRadians(e))
        var enIyi = 0
        var enKucuk = Double.MAX_VALUE
        for (d in 0 until boyut) {
            val dy = enlem[d] - e
            val dx = (boylam[d] - b) * olcek
            val u = dy * dy + dx * dx
            if (u < enKucuk) { enKucuk = u; enIyi = d }
        }
        return enIyi to kusUcusuKm(enlem[enIyi], boylam[enIyi], e, b)
    }

    /** Konuma en yakın sokağın iki kavşak arasındaki parçası, düğüm sırasıyla. Yakında sokak yoksa hata. */
    fun sokakParcasi(e: Double, b: Double): List<Int> {
        val olcek = cos(Math.toRadians(e))
        fun uzaklik(p: Int, q: Int): Double {  // derece; bu ölçekte düzlem kabulü yeterli
            val y1 = enlem[p] - e
            val x1 = (boylam[p] - b) * olcek
            val dy = enlem[q] - e - y1
            val dx = (boylam[q] - b) * olcek - x1
            val uzunluk = dx * dx + dy * dy
            val t = if (uzunluk != 0.0) max(0.0, min(1.0, -(x1 * dx + y1 * dy) / uzunluk)) else 0.0
            return hypot(x1 + t * dx, y1 + t * dy)
        }
        var ea = -1
        var eb = -1
        var enKucuk = Double.MAX_VALUE
        for (a in 0 until boyut) for (k in bagli[a]) {
            if (a < k) {
                val u = uzaklik(a, k)
                if (u < enKucuk) { enKucuk = u; ea = a; eb = k }
            }
        }
        require(ea >= 0 && Math.toRadians(enKucuk) * 6371.0 <= KAPATMA_UZAKLIGI_KM) {
            "($e, $b) konumunun ${(KAPATMA_UZAKLIGI_KM * 1000).toInt()} m yakınında sokak yok"
        }
        val parca = mutableListOf(ea, eb)
        repeat(2) {  // iki uca doğru kavşağa kadar uzat
            while (bagli[parca.last()].size == 2 && parca.first() != parca.last()) {
                val onceki = parca[parca.size - 2]
                parca.add(bagli[parca.last()].first { it != onceki })
            }
            parca.reverse()
        }
        return parca
    }

    companion object {
        /** `GET /sokak-agi` biçimindeki (açılmış) JSON'u akış hâlinde okur; birkaç MB'lık dosya belleğe bütün alınmaz. */
        fun oku(girdi: InputStream): SokakAgi {
            val enlem = DoubleArrayListesi()
            val boylam = DoubleArrayListesi()
            val kenarlar = ArrayList<IntArray>()
            JsonReader(InputStreamReader(girdi, Charsets.UTF_8)).use { r ->
                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "dugumler" -> {
                            r.beginArray()
                            while (r.hasNext()) {
                                r.beginArray(); enlem.ekle(r.nextDouble()); boylam.ekle(r.nextDouble()); r.endArray()
                            }
                            r.endArray()
                        }
                        "kenarlar" -> {
                            r.beginArray()
                            while (r.hasNext()) {
                                r.beginArray()
                                kenarlar.add(intArrayOf(r.nextInt(), r.nextInt(), r.nextInt()))
                                r.endArray()
                            }
                            r.endArray()
                        }
                        else -> r.skipValue()
                    }
                }
                r.endObject()
            }
            return SokakAgi(enlem.dizi(), boylam.dizi(), kenarlar)
        }
    }
}

private class DoubleArrayListesi {
    private var veri = DoubleArray(1024)
    private var n = 0
    fun ekle(x: Double) {
        if (n == veri.size) veri = veri.copyOf(n * 2)
        veri[n++] = x
    }
    fun dizi(): DoubleArray = veri.copyOf(n)
}
