package com.yardimrota.app.ui.sofor

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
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
import com.yardimrota.app.ui.ortak.GRI
import com.yardimrota.app.ui.ortak.LACIVERT
import com.yardimrota.app.ui.ortak.MAVI
import com.yardimrota.app.ui.ortak.konumIsareti
import com.yardimrota.app.ui.ortak.TURUNCU
import com.yardimrota.app.ui.ortak.atifKatmani
import com.yardimrota.app.ui.ortak.rememberSokakKatmani
import com.yardimrota.app.ui.ortak.geo
import com.yardimrota.app.ui.ortak.haritaKur
import com.yardimrota.app.ui.ortak.kapaliYolIsareti
import com.yardimrota.app.ui.ortak.numaraliIsaret
import com.yardimrota.app.ui.tema.oncelikRengi
import org.osmdroid.util.BoundingBox
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/**
 * Rota çizgisi, depo, numaralı durak ve kapalı yol işaretleri. Sokak ağlı planda çizgi sokakları izler
 * (`yol_cizgisi`), değilse depo → geçişler → duraklar düz çizilir. Teslim edilen durak gri görünür.
 */
@Composable
fun RotaHaritasi(
    rota: RotaDto?,
    depo: List<Double>?,
    teslimEdilenler: Set<String>,
    noktaAdi: (String) -> String,
    oncelikBul: (String) -> String?,
    durakSecildi: (String) -> Unit,
    modifier: Modifier = Modifier,
    kapaliYerler: List<List<Double>> = emptyList(),
    /** Telefonun konumu ve oradan sıradaki durağa sokak çizgisi (kesik). */
    benimKonumum: List<Double>? = null,
    konumCizgisi: List<List<Double>> = emptyList()
) {
    val buradasiniz = stringResource(R.string.konum_buradasiniz)
    val context = LocalContext.current
    val depoAdi = stringResource(R.string.sofor_depo)
    val kapaliAdi = stringResource(R.string.kapali_yol)
    val harita = remember { haritaKur(context, depo?.geo()) }
    val atif = remember { atifKatmani(context) }
    val altlik = rememberSokakKatmani()
    // Aynı rota için haritayı her çizimde yeniden ortalamamak için son ortalanan rota tutulur.
    val ortalanan = remember { arrayOfNulls<Any>(1) }
    DisposableEffect(Unit) {
        harita.onResume()
        onDispose { harita.onPause(); harita.onDetach() }
    }
    val aciklama = stringResource(R.string.sofor_harita_aciklama, rota?.duraklar?.size ?: 0, kapaliYerler.size)
    AndroidView(factory = { harita }, modifier = modifier.clipToBounds().semantics { contentDescription = aciklama }, update = { m ->
        m.overlays.clear()
        altlik?.let { m.overlays += it }  // internet yokken sokaklar (#108)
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
        kapaliYerler.forEach { m.overlays += kapaliYolIsareti(m, it, kapaliAdi) }
        if (konumCizgisi.size > 1) m.overlays += Polyline(m).apply {
            setPoints(konumCizgisi.map { it.geo() })
            outlinePaint.color = MAVI
            outlinePaint.strokeWidth = 7f
            outlinePaint.pathEffect = android.graphics.DashPathEffect(floatArrayOf(18f, 12f), 0f)
        }
        benimKonumum?.let { m.overlays += konumIsareti(m, it, buradasiniz) }
        m.invalidate()
    })
}

/** Haritada ve listede aynı renk: teslim edildiyse gri, değilse önceliğin rengi. */
fun durakRengi(teslimEdildi: Boolean, oncelik: String?) =
    if (teslimEdildi) androidx.compose.ui.graphics.Color(GRI) else oncelik?.let { oncelikRengi(it) } ?: androidx.compose.ui.graphics.Color(TURUNCU)
