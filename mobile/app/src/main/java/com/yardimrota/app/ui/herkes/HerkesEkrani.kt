package com.yardimrota.app.ui.herkes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yardimrota.app.R
import com.yardimrota.app.rota.YerRotasi
import com.yardimrota.app.rota.YerTuru
import com.yardimrota.app.ui.ortak.CevrimdisiSeridi
import com.yardimrota.app.ui.ortak.HataKutusu
import com.yardimrota.app.ui.ortak.LACIVERT
import com.yardimrota.app.ui.ortak.TURUNCU
import com.yardimrota.app.ui.ortak.UstCubuk
import com.yardimrota.app.ui.ortak.Yukleniyor
import com.yardimrota.app.ui.ortak.atifKatmani
import com.yardimrota.app.ui.ortak.donmeKatmani
import com.yardimrota.app.ui.ortak.geo
import com.yardimrota.app.ui.ortak.haritaKur
import com.yardimrota.app.ui.ortak.kapaliYolIsareti
import com.yardimrota.app.ui.ortak.numaraliIsaret
import com.yardimrota.app.ui.ortak.rememberSokakKatmani
import com.yardimrota.app.ui.ortak.sayiYaz
import com.yardimrota.app.ui.tema.Renk
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline

/**
 * Haritada ne gösterilir (#135): girişsiz alt menüden seçilir. [tur] null ise o katmanda yer işareti yok
 * (kapalı yollar) ya da hepsi var (HEPSI).
 */
enum class HerkesKatmani(val tur: YerTuru?) {
    HEPSI(null), TOPLANMA(YerTuru.TOPLANMA), HASTANE(YerTuru.HASTANE), KAPALI_YOL(null)
}

/** Görünen yer işaretleri ve sonuçlar: katmanın türü varsa yalnızca o tür; kapalı yol katmanında yer yok. */
internal fun HerkesDurumu.katmanda(k: HerkesKatmani): HerkesDurumu = when (k) {
    HerkesKatmani.HEPSI -> this
    HerkesKatmani.KAPALI_YOL -> copy(hedefler = emptyList(), sonuclar = emptyList())
    else -> copy(hedefler = hedefler.filter { it.tur == k.tur }, sonuclar = sonuclar.filter { it.hedef.tur == k.tur })
}

/**
 * Uygulamanın açılış ekranı (#97, #135): en yakın hastane, karakol, toplanma alanı, dağıtım noktası ve şehir çıkışı.
 * Harita ekranın çoğunu kaplar; alttaki bilgi alanı içeriği kadar, en çok ekranın üçte biri.
 */
@Composable
fun HerkesEkrani(
    geri: (() -> Unit)? = null, katman: HerkesKatmani = HerkesKatmani.HEPSI,
    vm: HerkesViewModel = viewModel(factory = HerkesViewModel.Fabrika)
) {
    val tum by vm.durum.collectAsState()
    val d = tum.katmanda(katman)
    LaunchedEffect(katman) { katman.tur?.let(vm::sec) }
    val baslik = stringResource(when (katman) {
        HerkesKatmani.HEPSI -> R.string.herkes_baslik
        HerkesKatmani.TOPLANMA -> R.string.herkes_toplanma_alanlari
        HerkesKatmani.HASTANE -> R.string.herkes_hastaneler
        HerkesKatmani.KAPALI_YOL -> R.string.herkes_kapali_yollar
    })
    Scaffold(topBar = { UstCubuk(baslik, geri, kayitDurumu = false) }) { ic ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(ic)) {
          val enCokBilgi = maxHeight / 3
          Column(Modifier.fillMaxSize()) {
            CevrimdisiSeridi(d.onbellekZamani)
            when {
                d.yukleniyor -> Yukleniyor()
                d.hata != null -> HataKutusu(d.hata!!, vm::yenile)
                else -> {
                    YerHaritasi(d, vm::konumSec, Modifier.fillMaxWidth().weight(1f))
                    Column(Modifier.fillMaxWidth().heightIn(max = enCokBilgi)) {
                        when {
                            katman == HerkesKatmani.KAPALI_YOL -> KisaBilgi(
                                if (d.kapaliYerler.isEmpty()) stringResource(R.string.herkes_kapali_yok)
                                else pluralStringResource(R.plurals.herkes_kapali_sayisi, d.kapaliYerler.size, d.kapaliYerler.size))
                            d.konum == null -> KisaBilgi(stringResource(R.string.herkes_konum_sec))
                            d.hesaplaniyor -> KisaBilgi(stringResource(R.string.herkes_hesaplaniyor))
                            d.ulasilamadi -> KisaBilgi(stringResource(R.string.herkes_ulasilamadi))
                            else -> LazyColumn(
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                items(d.sonuclar, key = { it.hedef.tur }) { r ->
                                    YerKarti(r, secili = d.seciliRota == r) { vm.sec(r.hedef.tur) }
                                }
                                item {
                                    Text(stringResource(R.string.herkes_konum_notu), style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp))
                                }
                            }
                        }
                    }
                }
            }
          }
        }
    }
}

/** Haritanın altında tek satırlık bilgi; eski ortalanmış büyük yazı haritayı yarıya indiriyordu (#135). */
@Composable
private fun KisaBilgi(metin: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(metin, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun turAdi(tur: YerTuru): String = stringResource(
    when (tur) {
        YerTuru.HASTANE -> R.string.herkes_hastane
        YerTuru.KARAKOL -> R.string.herkes_karakol
        YerTuru.TOPLANMA -> R.string.herkes_toplanma
        YerTuru.DAGITIM -> R.string.herkes_dagitim
        YerTuru.CIKIS -> R.string.herkes_cikis
    }
)

private fun turHarfi(tur: YerTuru) = when (tur) {
    YerTuru.HASTANE -> "H"; YerTuru.KARAKOL -> "K"; YerTuru.TOPLANMA -> "T"; YerTuru.DAGITIM -> "D"; YerTuru.CIKIS -> "Ç"
}

private fun turRengi(tur: YerTuru) = when (tur) {
    YerTuru.HASTANE -> Renk.Kritik; YerTuru.KARAKOL -> Renk.Lacivert; YerTuru.TOPLANMA -> Renk.Normal
    YerTuru.DAGITIM -> Renk.Yuksek; YerTuru.CIKIS -> Renk.Teslim
}

@Composable
private fun YerKarti(r: YerRotasi, secili: Boolean, tiklandi: () -> Unit) {
    Card(
        onClick = tiklandi, modifier = Modifier.fillMaxWidth(),
        colors = if (secili) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
        else CardDefaults.cardColors()
    ) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Beyaz yazılı renkli etiket: renkler beyazla en az 4,5:1, açık ve koyu temada okunur (Meryem, #106)
                Text(
                    turAdi(r.hedef.tur), style = MaterialTheme.typography.labelLarge, color = Color.White,
                    modifier = Modifier.background(turRengi(r.hedef.tur), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.herkes_km, sayiYaz(r.km)), style = MaterialTheme.typography.labelLarge)
            }
            Text(r.hedef.ad, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (r.hedef.durumBilinmiyor) {
                Text(stringResource(R.string.herkes_durum_bilinmiyor), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            }
            if (r.koridorKm > 0) {
                Text(stringResource(R.string.herkes_koridor, sayiYaz(r.koridorKm)), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun YerHaritasi(d: HerkesDurumu, dokunuldu: (Double, Double) -> Unit, modifier: Modifier) {
    val context = LocalContext.current
    val harita = remember { haritaKur(context, yakinlik = 13.0) }
    val atif = remember { atifKatmani(context) }
    val donme = remember { donmeKatmani(harita) }
    val altlik = rememberSokakKatmani()
    val olaylar = remember {
        MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean { dokunuldu(p.latitude, p.longitude); return true }
            override fun longPressHelper(p: GeoPoint) = false
        })
    }
    val kapaliAdi = stringResource(R.string.kapali_yol)
    val buradayim = stringResource(R.string.herkes_buradayim)
    val adlar = YerTuru.entries.associateWith { turAdi(it) }
    DisposableEffect(Unit) {
        harita.onResume()
        onDispose { harita.onPause(); harita.onDetach() }
    }
    val aciklama = stringResource(R.string.herkes_harita_aciklama)
    AndroidView(factory = { harita }, modifier = modifier.clipToBounds().semantics { contentDescription = aciklama }, update = { m ->
        m.overlays.clear()
        altlik?.let { m.overlays += it }  // internet yokken sokaklar (#108)
        m.overlays += atif
        m.overlays += donme
        m.overlays += olaylar  // önce eklenir: işaretlere dokunmak yine işaretin bilgisini açar
        d.koridorlar.forEach { c ->
            m.overlays += Polyline(m).apply {
                setPoints(c.map { it.geo() })
                outlinePaint.color = LACIVERT and 0x55FFFFFF
                outlinePaint.strokeWidth = 6f
            }
        }
        d.seciliRota?.let { r ->
            m.overlays += Polyline(m).apply {
                setPoints(r.cizgi.map { it.geo() })
                outlinePaint.color = TURUNCU
                outlinePaint.strokeWidth = 12f
            }
        }
        d.hedefler.forEach { h ->
            m.overlays += Marker(m).apply {
                position = h.konum.geo()
                icon = numaraliIsaret(m.context, turHarfi(h.tur), turRengi(h.tur).toArgb(), boyutDp = 24)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = "${adlar[h.tur]}: ${h.ad}"
            }
        }
        d.kapaliYerler.forEach { m.overlays += kapaliYolIsareti(m, it, kapaliAdi) }
        d.konum?.let { k ->
            m.overlays += Marker(m).apply {
                position = k.geo()
                icon = numaraliIsaret(m.context, "●", TURUNCU, boyutDp = 30)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                title = buradayim
            }
        }
        m.invalidate()
    })
}
