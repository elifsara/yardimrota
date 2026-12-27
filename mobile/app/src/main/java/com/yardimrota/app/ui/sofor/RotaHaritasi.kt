package com.yardimrota.app.ui.sofor

import android.content.Context
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import com.yardimrota.app.R
import com.yardimrota.app.data.remote.RotaDto
import com.yardimrota.app.data.remote.cizgiNoktalari
import com.yardimrota.app.ui.ortak.oncelikRengi
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

private val TURUNCU = androidx.compose.ui.graphics.Color(0xFFE65100).toArgb()
private val LACIVERT = androidx.compose.ui.graphics.Color(0xFF1A237E).toArgb()
private val GRI = androidx.compose.ui.graphics.Color(0xFF9E9E9E).toArgb()

private fun List<Double>.geo() = GeoPoint(this[0], this[1])

/**
 * Rota çizgisi (depo → geçişler → duraklar), depo ve numaralı durak işaretleri.
 * Geçiş noktalarına işaret konmaz (#28). Teslim edilen durak gri görünür.
 */
@Composable
fun RotaHaritasi(
    rota: RotaDto?,
    depo: List<Double>?,
    teslimEdilenler: Set<String>,
    noktaAdi: (String) -> String,
    oncelikBul: (String) -> String?,
    durakSecildi: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val depoAdi = stringResource(R.string.sofor_depo)
    val harita = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(14.0)
            controller.setCenter(depo?.geo() ?: GeoPoint(38.6748, 39.2225))
        }
    }
    // OSM karo kullanım kuralı: "© OpenStreetMap contributors" haritada görünmeli.
    val atif = remember { CopyrightOverlay(context) }
    // Aynı rota için haritayı her çizimde yeniden ortalamamak için son ortalanan rota tutulur.
    val ortalanan = remember { arrayOfNulls<Any>(1) }
    DisposableEffect(Unit) {
        harita.onResume()
        onDispose { harita.onPause(); harita.onDetach() }
    }
    AndroidView(factory = { harita }, modifier = modifier.clipToBounds(), update = { m ->
        m.overlays.clear()
        m.overlays += atif
        if (rota != null && depo != null) {
            val noktalar = rota.cizgiNoktalari(depo).map { it.geo() }
            m.overlays += Polyline(m).apply {
                setPoints(noktalar)
                outlinePaint.color = TURUNCU
                outlinePaint.strokeWidth = 10f
            }
            m.overlays += Marker(m).apply {
                position = depo.geo()
                icon = numaraliIsaret(m.context, "D", LACIVERT)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = depoAdi
            }
            rota.duraklar.sortedBy { it.sira }.forEach { d ->
                m.overlays += Marker(m).apply {
                    position = d.konum.geo()
                    icon = numaraliIsaret(m.context, d.sira.toString(), durakRengi(d.noktaId in teslimEdilenler, oncelikBul(d.noktaId)).toArgb())
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    title = noktaAdi(d.noktaId)
                    setOnMarkerClickListener { _, _ -> durakSecildi(d.noktaId); true }
                }
            }
            val anahtar = rota.planId to rota.surum to rota.aracId
            if (ortalanan[0] != anahtar && noktalar.size > 1) {
                ortalanan[0] = anahtar
                m.post { m.zoomToBoundingBox(BoundingBox.fromGeoPoints(noktalar).increaseByScale(1.4f), false) }
            }
        }
        m.invalidate()
    })
}

/** Ortasında numara yazan daire (osmdroid işaret simgesi). */
private fun numaraliIsaret(context: Context, metin: String, renk: Int): BitmapDrawable {
    val yogunluk = context.resources.displayMetrics.density
    val boyut = (32 * yogunluk).toInt()
    val bmp = createBitmap(boyut, boyut)
    val c = Canvas(bmp)
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.color = android.graphics.Color.WHITE
    c.drawCircle(boyut / 2f, boyut / 2f, boyut / 2f, p)
    p.color = renk
    c.drawCircle(boyut / 2f, boyut / 2f, boyut / 2f - 2 * yogunluk, p)
    p.color = android.graphics.Color.WHITE
    p.textSize = 15 * yogunluk
    p.isFakeBoldText = true
    p.textAlign = Paint.Align.CENTER
    c.drawText(metin, boyut / 2f, boyut / 2f - (p.descent() + p.ascent()) / 2, p)
    return bmp.toDrawable(context.resources)
}

/** Haritada ve listede aynı renk: teslim edildiyse gri, değilse önceliğin rengi. */
fun durakRengi(teslimEdildi: Boolean, oncelik: String?) =
    if (teslimEdildi) androidx.compose.ui.graphics.Color(GRI) else oncelik?.let { oncelikRengi(it) } ?: androidx.compose.ui.graphics.Color(TURUNCU)
