package com.yardimrota.app.ui.saha

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yardimrota.app.R
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.data.remote.IhtiyacNoktasiDto
import com.yardimrota.app.ui.ortak.BosDurum
import com.yardimrota.app.ui.ortak.CevrimdisiSeridi
import com.yardimrota.app.ui.ortak.HataKutusu
import com.yardimrota.app.ui.ortak.MiktarAlanlari
import com.yardimrota.app.ui.ortak.OncelikEtiketi
import com.yardimrota.app.ui.ortak.SayiAlani
import com.yardimrota.app.ui.ortak.Serit
import com.yardimrota.app.ui.ortak.UstCubuk
import com.yardimrota.app.ui.ortak.Yukleniyor
import com.yardimrota.app.ui.ortak.miktarOzeti
import com.yardimrota.app.ui.ortak.oncelikAdi
import com.yardimrota.app.ui.ortak.rememberMiktarGirdisi
import androidx.compose.ui.graphics.Color

/**
 * Saha görevlisi: ihtiyaç noktaları listesi → nokta seçilince ihtiyaç formu (alt sayfa),
 * "Kapalı yol bildir" → iki yer seçilir. Kayıtlar önce telefona yazılır (internet şart değil).
 */
@Composable
fun SahaEkrani(geri: () -> Unit, vm: SahaViewModel = viewModel(factory = SahaViewModel.Fabrika)) {
    val durum by vm.durum.collectAsState()
    val app = LocalContext.current.applicationContext as YardimRotaApp
    val reddedilenler by app.kayitDeposu.hataliKayitlar.collectAsState(initial = emptyList())
    val snackbar = remember { SnackbarHostState() }
    var seciliNokta by rememberSaveable { mutableStateOf<String?>(null) }
    var yolFormu by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(durum.mesaj) {
        durum.mesaj?.let { snackbar.showSnackbar(it); vm.mesajGosterildi() }
    }

    Scaffold(
        topBar = { UstCubuk(stringResource(R.string.saha_baslik), geri) },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (durum.noktalar.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { yolFormu = true },
                    icon = { Icon(Icons.Filled.Warning, contentDescription = null) },
                    text = { Text(stringResource(R.string.saha_kapali_yol)) }
                )
            }
        }
    ) { ic ->
        Column(Modifier.fillMaxSize().padding(ic)) {
            CevrimdisiSeridi(durum.onbellekZamani)
            if (reddedilenler.isNotEmpty()) {
                Serit(
                    stringResource(R.string.saha_reddedilen, reddedilenler.size) + ": " +
                        reddedilenler.mapNotNull { it.kaliciHata }.distinct().joinToString("; "),
                    Color(0xFFB71C1C), Color(0xFFFFEBEE)
                )
            }
            when {
                durum.yukleniyor && durum.noktalar.isEmpty() -> Yukleniyor()
                durum.yuklemeHatasi != null && durum.noktalar.isEmpty() ->
                    HataKutusu(durum.yuklemeHatasi!!, vm::noktalariYukle)
                durum.noktalar.isEmpty() -> BosDurum(stringResource(R.string.saha_bos))
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(stringResource(R.string.saha_noktalar), style = MaterialTheme.typography.titleMedium)
                    }
                    items(durum.noktalar, key = { it.id }) { n -> NoktaKarti(n) { seciliNokta = n.id } }
                }
            }
        }
    }

    durum.noktalar.firstOrNull { it.id == seciliNokta }?.let { n ->
        IhtiyacFormu(n, kapat = { seciliNokta = null }, kaydet = { kisi, oncelik, talep ->
            vm.ihtiyacKaydet(n.id, kisi, oncelik, talep).also { if (it == null) seciliNokta = null }
        })
    }
    if (yolFormu) {
        val yerler = durum.yerler
        YolKapanmasiFormu(yerler, kapat = { yolFormu = false }, bildir = { a, b ->
            vm.yolKapanmasiBildir(a, b).also { if (it == null) yolFormu = false }
        })
    }
}

@Composable
private fun NoktaKarti(n: IhtiyacNoktasiDto, tiklandi: () -> Unit) {
    Card(onClick = tiklandi, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(n.ad, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                OncelikEtiketi(n.oncelik)
            }
            Text("${n.id} · ${stringResource(R.string.kisi, n.kisi)}", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            Text(miktarOzeti(n.talep), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IhtiyacFormu(
    n: IhtiyacNoktasiDto,
    kapat: () -> Unit,
    kaydet: (Int, String, com.yardimrota.app.data.remote.Miktarlar) -> String?
) {
    val miktar = rememberMiktarGirdisi(n.id, n.talep)
    var kisi by rememberSaveable(n.id) { mutableStateOf(n.kisi.toString()) }
    var oncelik by rememberSaveable(n.id) { mutableStateOf(n.oncelik) }
    var hata by remember(n.id) { mutableStateOf<String?>(null) }
    val gecersizSayi = stringResource(R.string.sayi_girin)

    ModalBottomSheet(onDismissRequest = kapat, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.saha_ihtiyac_baslik, n.ad), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.saha_ihtiyac_aciklama), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            SayiAlani(kisi, { kisi = it }, stringResource(R.string.kisi_sayisi), tamSayi = true)
            Text(stringResource(R.string.oncelik), style = MaterialTheme.typography.labelLarge)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ONCELIKLER.forEachIndexed { i, o ->
                    SegmentedButton(
                        selected = oncelik == o,
                        onClick = { oncelik = o },
                        shape = SegmentedButtonDefaults.itemShape(i, ONCELIKLER.size)
                    ) { Text(oncelikAdi(o)) }
                }
            }
            MiktarAlanlari(miktar)
            hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = kapat) { Text(stringResource(R.string.iptal)) }
                Button(onClick = {
                    val k = kisi.trim().toIntOrNull()
                    val m = miktar.miktarlar
                    hata = if (k == null || m == null) gecersizSayi else kaydet(k, oncelik, m)
                }) { Text(stringResource(R.string.kaydet)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YolKapanmasiFormu(yerler: List<Pair<String, String>>, kapat: () -> Unit, bildir: (String, String) -> String?) {
    var a by rememberSaveable { mutableStateOf(yerler.getOrNull(0)?.first) }
    var b by rememberSaveable { mutableStateOf(yerler.getOrNull(1)?.first) }
    var hata by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = kapat, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.saha_kapali_yol), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.saha_yol_aciklama), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            YerSecici(stringResource(R.string.saha_yol_a), yerler, a) { a = it }
            YerSecici(stringResource(R.string.saha_yol_b), yerler, b) { b = it }
            hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = kapat) { Text(stringResource(R.string.iptal)) }
                Button(onClick = { hata = bildir(a ?: return@Button, b ?: return@Button) }, enabled = a != null && b != null) {
                    Text(stringResource(R.string.saha_bildir))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YerSecici(etiket: String, yerler: List<Pair<String, String>>, secili: String?, secildi: (String) -> Unit) {
    var acik by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = acik, onExpandedChange = { acik = it }) {
        OutlinedTextField(
            value = yerler.firstOrNull { it.first == secili }?.let { "${it.second} (${it.first})" } ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(etiket) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(acik) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(expanded = acik, onDismissRequest = { acik = false }) {
            yerler.forEach { (id, ad) ->
                DropdownMenuItem(text = { Text("$ad ($id)") }, onClick = { secildi(id); acik = false })
            }
        }
    }
}
