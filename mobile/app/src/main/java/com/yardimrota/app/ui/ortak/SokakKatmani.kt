package com.yardimrota.app.ui.ortak

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Point
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.rota.SokakAgi
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import kotlin.math.floor

/**
 * İnternetsiz harita altlığı (#108): bağlantı yokken sokaklar telefondaki sokak ağından çizilir. OpenStreetMap
 * karoları kurala göre önceden toplu indirilemez; daha önce görülen karolar osmdroid önbelleğinden yine gelir, hiç
 * görülmemiş bölgede ise bu çizgiler haritanın yerini tutar.
 *
 * [hepsiniGoster] true ise internet varken de çizer (test ve gösterim için).
 */
class SokakKatmani(context: Context, private val ag: SokakAgi, private val hepsiniGoster: Boolean = false) : Overlay() {
    private val baglanti = context.getSystemService(ConnectivityManager::class.java)
    private var sonBakis = 0L
    private var cevrimdisi = false
    private val boya = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF9E9E9E.toInt()
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    // Kenarlar ızgarada: ekrana düşen hücrelerin kenarları çizilir. Her kenar bir kez (a < b).
    private val hucreBoyu = 0.01
    private val izgara: Map<Long, IntArray>

    init {
        val gecici = HashMap<Long, MutableList<Int>>()
        for (a in 0 until ag.boyut) {
            for (b in ag.bagli[a]) {
                if (a < b) gecici.getOrPut(hucre(ag.enlem[a], ag.boylam[a])) { ArrayList() }.apply { add(a); add(b) }
            }
        }
        izgara = gecici.mapValues { it.value.toIntArray() }
    }

    private fun hucre(e: Double, b: Double): Long = floor(e / hucreBoyu).toLong() * 100_000L + floor(b / hucreBoyu).toLong()

    private fun internetYok(): Boolean {
        val simdi = SystemClock.elapsedRealtime()
        if (simdi - sonBakis > 3_000) {
            sonBakis = simdi
            val y = baglanti?.getNetworkCapabilities(baglanti.activeNetwork)
            cevrimdisi = y?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) != true
        }
        return cevrimdisi
    }

    override fun draw(c: Canvas, harita: MapView, golge: Boolean) {
        if (golge || (!hepsiniGoster && !internetYok())) return
        val p = harita.projection
        if (p.zoomLevel < 11.5) return
        boya.strokeWidth = if (p.zoomLevel >= 15) 5f else 3f
        val kutu = p.boundingBox
        val e0 = floor(kutu.latSouth / hucreBoyu).toLong() - 1
        val e1 = floor(kutu.latNorth / hucreBoyu).toLong() + 1
        val b0 = floor(kutu.lonWest / hucreBoyu).toLong() - 1
        val b1 = floor(kutu.lonEast / hucreBoyu).toLong() + 1
        val g = GeoPoint(0.0, 0.0)
        val n1 = Point(); val n2 = Point()
        var cizgi = FloatArray(4096); var k = 0
        for (e in e0..e1) for (b in b0..b1) {
            val kenarlar = izgara[e * 100_000L + b] ?: continue
            var i = 0
            while (i < kenarlar.size) {
                val x = kenarlar[i]; val y = kenarlar[i + 1]; i += 2
                g.setCoords(ag.enlem[x], ag.boylam[x]); p.toPixels(g, n1)
                g.setCoords(ag.enlem[y], ag.boylam[y]); p.toPixels(g, n2)
                if (k + 4 > cizgi.size) cizgi = cizgi.copyOf(cizgi.size * 2)
                cizgi[k++] = n1.x.toFloat(); cizgi[k++] = n1.y.toFloat(); cizgi[k++] = n2.x.toFloat(); cizgi[k++] = n2.y.toFloat()
            }
        }
        c.drawLines(cizgi, 0, k, boya)
    }
}

/** Telefondaki sokak ağından altlık; ağ henüz indirilmediyse null (harita karolarla çalışır). */
@Composable
fun rememberSokakKatmani(): SokakKatmani? {
    val context = LocalContext.current
    var katman by remember { mutableStateOf<SokakKatmani?>(null) }
    LaunchedEffect(Unit) {
        val app = context.applicationContext as? YardimRotaApp ?: return@LaunchedEffect
        val ag = app.sokakAgi.ag() ?: return@LaunchedEffect
        katman = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { SokakKatmani(context, ag) }
    }
    return katman
}
