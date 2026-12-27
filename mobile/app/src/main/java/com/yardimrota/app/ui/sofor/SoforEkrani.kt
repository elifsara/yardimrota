package com.yardimrota.app.ui.sofor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.yardimrota.app.ui.ortak.UstCubuk
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

/** data/senaryolar/ornek-mini.json içindeki merkez depo (temsili konum). */
private val BASLANGIC = GeoPoint(38.6748, 39.2225)

/**
 * Şoför ana ekranı: harita + durak listesi.
 *
 * TODO (İP-4, H5):
 *  - Araç seçimi, GET /planlar/{planId}/araclar/{aracId}/rota
 *  - Rota çizgisi (org.osmdroid.views.overlay.Polyline) ve numaralı durak işaretleri (Marker)
 *  - Alt listede duraklar; durak detayında "Teslim edildi" → KayitTuru.TESLIMAT
 */
@Composable
fun SoforEkrani(geri: () -> Unit) {
    val context = LocalContext.current
    val harita = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(14.0)
            controller.setCenter(BASLANGIC)
        }
    }
    DisposableEffect(Unit) {
        harita.onResume()
        onDispose { harita.onPause(); harita.onDetach() }
    }
    Scaffold(topBar = { UstCubuk("Şoför", geri) }) { ic ->
        Column(Modifier.fillMaxSize().padding(ic)) {
            AndroidView(factory = { harita }, modifier = Modifier.fillMaxWidth().weight(1f))
            Text("Duraklar burada listelenecek.", Modifier.padding(16.dp))
        }
    }
}
