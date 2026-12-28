package com.yardimrota.app.ui.ortak

import com.yardimrota.app.ui.tema.Renk
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.Marker

/** Saha ve şoför haritalarının ortak parçaları (osmdroid). */

// Renkler ui/tema/Renkler.kt'den; harita karoları açık olduğu için iki temada da aynı.
val TURUNCU = Renk.Turuncu.toArgb()
val LACIVERT = Renk.Lacivert.toArgb()
val GRI = Renk.Teslim.toArgb()
val KIRMIZI = Renk.Kapali.toArgb()
/** Konum noktası; harita uygulamalarındaki alışılmış mavi. */
val MAVI = android.graphics.Color.rgb(26, 115, 232)

fun List<Double>.geo() = GeoPoint(this[0], this[1])

/** OpenStreetMap karolu harita. Ortası verilmezse S1 bölgesinin merkezi. */
fun haritaKur(context: Context, orta: GeoPoint? = null, yakinlik: Double = 14.0) = MapView(context).apply {
    setTileSource(TileSourceFactory.MAPNIK)
    setMultiTouchControls(true)
    controller.setZoom(yakinlik)
    controller.setCenter(orta ?: GeoPoint(38.6748, 39.2225))
}

/** OSM karo kullanım kuralı: "© OpenStreetMap contributors" haritada görünmeli. Her çizimde ilk katman. */
fun atifKatmani(context: Context) = CopyrightOverlay(context)

/** Ortasında yazı olan daire (osmdroid işaret simgesi). */
fun numaraliIsaret(context: Context, metin: String, renk: Int, boyutDp: Int = 32): BitmapDrawable {
    val yogunluk = context.resources.displayMetrics.density
    val boyut = (boyutDp * yogunluk).toInt()
    val bmp = createBitmap(boyut, boyut)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = android.graphics.Color.WHITE
    c.drawCircle(boyut / 2f, boyut / 2f, boyut / 2f, p)
    p.color = renk
    c.drawCircle(boyut / 2f, boyut / 2f, boyut / 2f - 2 * yogunluk, p)
    p.color = android.graphics.Color.WHITE
    p.textSize = boyut * 0.47f
    p.isFakeBoldText = true
    p.textAlign = Paint.Align.CENTER
    c.drawText(metin, boyut / 2f, boyut / 2f - (p.descent() + p.ascent()) / 2, p)
    return bmp.toDrawable(context.resources)
}

/** Telefonun konumu: beyaz çerçeveli mavi nokta ("Buradasınız"). Dokunmaları yutmaz. */
fun konumIsareti(m: MapView, konum: List<Double>, baslik: String) = Marker(m).apply {
    position = konum.geo()
    icon = numaraliIsaret(m.context, "", MAVI, boyutDp = 20)
    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
    title = baslik
    setOnMarkerClickListener { _, _ -> false }
}

/** Kapalı yol işareti: kırmızı daire içinde ✕. */
/** Yoğun yol (#121): turuncu "!"; kapalı yoldan ayrı görünür. */
fun yogunYolIsareti(m: MapView, konum: List<Double>, baslik: String) = Marker(m).apply {
    position = konum.geo()
    icon = numaraliIsaret(m.context, "!", TURUNCU, boyutDp = 26)
    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
    title = baslik
}

fun kapaliYolIsareti(m: MapView, konum: List<Double>, baslik: String) = Marker(m).apply {
    position = konum.geo()
    icon = numaraliIsaret(m.context, "✕", KIRMIZI, boyutDp = 28)
    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
    title = baslik
}
