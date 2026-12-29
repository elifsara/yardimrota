package com.yardimrota.app.ui.saha

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.yardimrota.app.R
import com.yardimrota.app.data.remote.DepoDto
import com.yardimrota.app.data.remote.IhtiyacNoktasiDto
import com.yardimrota.app.ui.ortak.LACIVERT
import com.yardimrota.app.ui.ortak.konumIsareti
import com.yardimrota.app.konum.rememberKonum
import com.yardimrota.app.ui.ortak.atifKatmani
import com.yardimrota.app.ui.ortak.rememberSokakKatmani
import com.yardimrota.app.ui.ortak.geo
import com.yardimrota.app.ui.ortak.haritaKur
import com.yardimrota.app.ui.ortak.kapaliYolIsareti
import com.yardimrota.app.ui.ortak.yogunYolIsareti
import com.yardimrota.app.ui.ortak.numaraliIsaret
import com.yardimrota.app.ui.tema.oncelikRengi
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

/**
 * Kapalı yolu haritadan bildirme (K9): saha görevlisi kapalı yolun üzerine dokunur, "Bildir" der.
 * Sunucu dokunulan yere en yakın sokağı (100 m içinde) iki kavşak arasında kapatır.
 * Noktalar, depolar ve önceden bildirilmiş kapalı yollar haritada görünür.
 */
/** Haritadan yapılan yol bildirimi türü (#121). */
enum class YolBildirimi { KAPALI, YOGUN, YOGUNLUK_BITTI }

@Composable
fun KapaliYolHaritasi(
    noktalar: List<IhtiyacNoktasiDto>,
    depolar: List<DepoDto>,
    kapaliYerler: List<List<Double>>,
    yogunYerler: List<List<Double>> = emptyList(),
    kapat: () -> Unit,
    bildir: (List<Double>, YolBildirimi) -> String?
) {
    val gps = rememberKonum()
    val buradasiniz = stringResource(R.string.konum_buradasiniz)
    var secili by rememberSaveable { mutableStateOf<List<Double>?>(null) }
    var tur by rememberSaveable { mutableStateOf(YolBildirimi.KAPALI) }
    val yogunAdi = stringResource(R.string.yogun_yol)
    var hata by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val kapaliAdi = stringResource(R.string.kapali_yol)
    val seciliAdi = stringResource(R.string.saha_secilen_yer)
    val harita = remember { haritaKur(context, depolar.firstOrNull()?.konum?.geo()) }
    val atif = remember { atifKatmani(context) }
    val altlik = rememberSokakKatmani()
    val dokunma = remember {
        MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                secili = listOf(p.latitude, p.longitude); hata = null; return true
            }
            override fun longPressHelper(p: GeoPoint) = false
        })
    }
    val ortalandi = remember { booleanArrayOf(false) }
    DisposableEffect(Unit) {
        harita.onResume()
        onDispose { harita.onPause(); harita.onDetach() }
    }

    Dialog(onDismissRequest = kapat, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.saha_kapali_yol), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = kapat) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.iptal)) }
            }
            Text(stringResource(R.string.saha_yol_harita_aciklama), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
            val erisimAciklamasi = stringResource(R.string.saha_harita_erisim)
            AndroidView(factory = { harita }, modifier = Modifier.fillMaxWidth().weight(1f).clipToBounds()
                .semantics { contentDescription = erisimAciklamasi }, update = { m ->
                m.overlays.clear()
                altlik?.let { m.overlays += it }  // internet yokken sokaklar (#108)
                m.overlays += atif
                m.overlays += dokunma  // en altta: işaretlere dokunma önce onlara gider
                depolar.forEach { d ->
                    m.overlays += Marker(m).apply {
                        position = d.konum.geo(); title = d.ad
                        icon = numaraliIsaret(m.context, "D", LACIVERT, boyutDp = 26)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    }
                }
                noktalar.forEach { n ->
                    m.overlays += Marker(m).apply {
                        position = n.konum.geo(); title = n.ad
                        icon = numaraliIsaret(m.context, n.id.trimStart('N', '0').ifEmpty { "0" }, oncelikRengi(n.oncelik).toArgb(), boyutDp = 24)
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    }
                }
                kapaliYerler.forEach { m.overlays += kapaliYolIsareti(m, it, kapaliAdi) }
                yogunYerler.forEach { m.overlays += yogunYolIsareti(m, it, yogunAdi) }
                gps.konum?.let { m.overlays += konumIsareti(m, it, buradasiniz) }
                secili?.let {
                    m.overlays += (if (tur == YolBildirimi.KAPALI) kapaliYolIsareti(m, it, seciliAdi)
                    else yogunYolIsareti(m, it, seciliAdi)).apply { alpha = 0.75f }
                }
                if (!ortalandi[0]) {
                    val hepsi = (depolar.map { it.konum } + noktalar.map { it.konum }).map { it.geo() }
                    if (hepsi.size > 1) {
                        ortalandi[0] = true
                        m.post { m.zoomToBoundingBox(BoundingBox.fromGeoPoints(hepsi).increaseByScale(1.15f), false) }
                    }
                }
                m.invalidate()
            })
            Column(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val turler = YolBildirimi.entries
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    turler.forEachIndexed { i, t ->
                        SegmentedButton(
                            selected = tur == t, onClick = { tur = t },
                            shape = SegmentedButtonDefaults.itemShape(i, turler.size)
                        ) {
                            Text(stringResource(when (t) {
                                YolBildirimi.KAPALI -> R.string.yol_kapali
                                YolBildirimi.YOGUN -> R.string.yol_yogun
                                YolBildirimi.YOGUNLUK_BITTI -> R.string.yol_yogunluk_bitti
                            }), maxLines = 1)
                        }
                    }
                }
                if (tur != YolBildirimi.KAPALI) {
                    Text(stringResource(R.string.yol_yogun_aciklama), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    secili?.let { stringResource(R.string.saha_secilen_konum, it[0], it[1]) } ?: stringResource(R.string.saha_yer_sec),
                    style = MaterialTheme.typography.bodyMedium
                )
                hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    // Bulunduğu yolu bildirmek için: konumu seçili yer yapar, haritayı sokak düzeyinde oraya götürür.
                    TextButton(onClick = {
                        gps.konum?.let { k -> secili = k; hata = null; harita.controller.animateTo(k.geo(), 17.0, 600L) }
                    }, enabled = gps.bildirimeUygun, modifier = Modifier.weight(1f)) {
                        Text(stringResource(when {
                            !gps.izinVar -> R.string.konum_izin_yok
                            gps.konum != null && !gps.bildirimeUygun -> R.string.konum_kesin_degil
                            else -> R.string.konum_bulundugum_yer
                        }), maxLines = 1)
                    }
                    TextButton(onClick = kapat) { Text(stringResource(R.string.iptal)) }
                    Button(onClick = { secili?.let { hata = bildir(it, tur) } }, enabled = secili != null) {
                        Text(stringResource(R.string.saha_bildir))
                    }
                }
            }
        }
    }
}
