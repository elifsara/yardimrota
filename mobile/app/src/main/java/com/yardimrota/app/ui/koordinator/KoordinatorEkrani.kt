package com.yardimrota.app.ui.koordinator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yardimrota.app.R
import com.yardimrota.app.data.remote.HesapDto
import com.yardimrota.app.ui.giris.aracTuruAdi
import com.yardimrota.app.ui.ortak.BosDurum
import com.yardimrota.app.ui.ortak.HataKutusu
import com.yardimrota.app.ui.ortak.UstCubuk
import com.yardimrota.app.ui.ortak.Yukleniyor
import com.yardimrota.app.ui.ortak.sayiYaz

/** Koordinatör onay ekranı (#98): onay bekleyen şoför ve saha görevlisi hesapları. */
@Composable
fun KoordinatorEkrani(geri: (() -> Unit)? = null, cik: (() -> Unit)? = null, vm: KoordinatorViewModel = viewModel(factory = KoordinatorViewModel.Fabrika)) {
    val d by vm.durum.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(d.mesaj) { d.mesaj?.let { snackbar.showSnackbar(it); vm.mesajGosterildi() } }
    Scaffold(topBar = { UstCubuk(stringResource(R.string.koordinator_baslik), geri) }, snackbarHost = { SnackbarHost(snackbar) }) { ic ->
        Column(Modifier.fillMaxSize().padding(ic)) {
            when {
                d.yukleniyor && d.bekleyenler.isEmpty() -> Yukleniyor()
                d.hata != null && d.bekleyenler.isEmpty() -> HataKutusu(d.hata!!, vm::yenile)
                else -> LazyColumn(
                    Modifier.weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(stringResource(R.string.koordinator_aciklama), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        d.hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                    if (d.bekleyenler.isEmpty()) item { BosDurum(stringResource(R.string.koordinator_bos)) }
                    items(d.bekleyenler, key = { it.hesapId }) { h ->
                        HesapKarti(h, onaylaniyor = d.onaylanan == h.hesapId) { vm.onayla(h) }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = vm::yenile) { Text(stringResource(R.string.koordinator_yenile)) }
                // Alt menüde "Hesap" varken çıkış orada (#135)
                if (cik != null) TextButton(onClick = cik) { Text(stringResource(R.string.giris_cikis)) }
            }
        }
    }
}

@Composable
private fun HesapKarti(h: HesapDto, onaylaniyor: Boolean, onayla: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(h.ad ?: h.kullaniciAdi, style = MaterialTheme.typography.titleMedium)
                    Text("${h.kullaniciAdi} · ${stringResource(if (h.rol == "sofor") R.string.rol_sofor else R.string.rol_saha)}",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = onayla, enabled = !onaylaniyor) { Text(stringResource(R.string.koordinator_onayla)) }
            }
            h.kurulus?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            val ayrinti = if (h.rol == "sofor") listOfNotNull(h.plaka, h.aracTuru?.let { aracTuruAdi(it) },
                h.kapasiteKg?.let { "${sayiYaz(it)} kg" }).joinToString(" · ")
            else h.gorevBolgesi.orEmpty()
            if (ayrinti.isNotBlank()) Text(ayrinti, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
