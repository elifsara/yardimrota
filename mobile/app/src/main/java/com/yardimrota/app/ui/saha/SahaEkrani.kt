package com.yardimrota.app.ui.saha

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yardimrota.app.data.remote.IhtiyacNoktasiDto
import com.yardimrota.app.data.remote.Miktarlar
import com.yardimrota.app.ui.ortak.UstCubuk

/** Saha görevlisinin ihtiyaç ve kapalı yol bildirimlerini oluşturduğu ekran. */
@Composable
fun SahaEkrani(geri: () -> Unit) {
    val vm: SahaViewModel = viewModel(factory = SahaViewModel.Fabrika)
    val durum by vm.durum.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(durum.mesaj, durum.yuklemeHatasi) {
        (durum.mesaj ?: durum.yuklemeHatasi)?.let {
            snackbar.showSnackbar(it)
            if (durum.mesaj != null) vm.mesajGosterildi()
        }
    }

    Scaffold(topBar = { UstCubuk("Saha görevlisi", geri) }, snackbarHost = { SnackbarHost(snackbar) }) { ic ->
        if (durum.yukleniyor) {
            Column(Modifier.fillMaxSize().padding(ic), verticalArrangement = Arrangement.Center) { CircularProgressIndicator() }
        } else {
            SahaIcerigi(durum.noktalar, vm, Modifier.padding(ic))
        }
    }
}

@Composable
private fun SahaIcerigi(noktalar: List<IhtiyacNoktasiDto>, vm: SahaViewModel, modifier: Modifier) {
    var seciliNokta by remember { mutableStateOf<IhtiyacNoktasiDto?>(null) }
    var kisi by rememberSaveable { mutableStateOf("") }
    var su by rememberSaveable { mutableStateOf("") }
    var gida by rememberSaveable { mutableStateOf("") }
    var battaniye by rememberSaveable { mutableStateOf("") }
    var ilac by rememberSaveable { mutableStateOf("") }
    var oncelik by rememberSaveable { mutableStateOf("normal") }
    var yolA by rememberSaveable { mutableStateOf("") }
    var yolB by rememberSaveable { mutableStateOf("") }

    LazyColumn(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("İhtiyaç noktaları", style = MaterialTheme.typography.titleLarge); Text("Bir noktayı seçip güncel ihtiyacı kaydedin.") }
        items(noktalar, key = { it.id }) { nokta ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(nokta.ad); Text("${nokta.id} · ${nokta.kisi} kişi · ${nokta.oncelik}")
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { seciliNokta = nokta }, Modifier.fillMaxWidth()) { Text("İhtiyaç bildir") }
                }
            }
        }
        if (seciliNokta != null) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${seciliNokta!!.ad} için ihtiyaç", style = MaterialTheme.typography.titleMedium)
                        SayiAlani("Kişi sayısı", kisi) { kisi = it }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SayiAlani("Su (L)", su, Modifier.weight(1f)) { su = it }
                            SayiAlani("Gıda", gida, Modifier.weight(1f)) { gida = it }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SayiAlani("Battaniye", battaniye, Modifier.weight(1f)) { battaniye = it }
                            SayiAlani("İlaç", ilac, Modifier.weight(1f)) { ilac = it }
                        }
                        OncelikAlani(oncelik) { oncelik = it }
                        Button(onClick = {
                            vm.ihtiyacKaydet(seciliNokta!!.id, kisi.toIntOrNull() ?: -1, oncelik,
                                Miktarlar(su.toDoubleOrNull() ?: 0.0, gida.toDoubleOrNull() ?: 0.0,
                                    battaniye.toDoubleOrNull() ?: 0.0, ilac.toDoubleOrNull() ?: 0.0))
                        }, Modifier.fillMaxWidth()) { Text("Kaydet") }
                    }
                }
            }
        }
        item {
            Text("Kapalı yol bildir", style = MaterialTheme.typography.titleMedium)
            NoktaSecici("Başlangıç", noktalar, yolA) { yolA = it }
            Spacer(Modifier.height(8.dp))
            NoktaSecici("Bitiş", noktalar, yolB) { yolB = it }
            Spacer(Modifier.height(8.dp))
            Button(onClick = { vm.yolKapanmasiBildir(yolA, yolB) }, Modifier.fillMaxWidth()) { Text("Yolu kapat") }
        }
    }
}

@Composable
private fun SayiAlani(etiket: String, deger: String, modifier: Modifier = Modifier, degisti: (String) -> Unit) {
    OutlinedTextField(deger, degisti, label = { Text(etiket) }, modifier = modifier, singleLine = true)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OncelikAlani(secili: String, secildi: (String) -> Unit) {
    var acik by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(acik, { acik = !acik }) {
        OutlinedTextField(secili, {}, readOnly = true, label = { Text("Öncelik") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(acik) }, modifier = Modifier.menuAnchor().fillMaxWidth())
        ExposedDropdownMenu(acik, { acik = false }) {
            ONCELIKLER.forEach { secenek -> DropdownMenuItem({ Text(secenek) }, { secildi(secenek); acik = false }) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoktaSecici(label: String, noktalar: List<IhtiyacNoktasiDto>, secili: String, secildi: (String) -> Unit) {
    var acik by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(acik, { acik = !acik }) {
        OutlinedTextField(secili.ifBlank { "Seçin" }, {}, readOnly = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(acik) }, modifier = Modifier.menuAnchor().fillMaxWidth())
        ExposedDropdownMenu(acik, { acik = false }) {
            noktalar.forEach { nokta -> DropdownMenuItem({ Text("${nokta.id} · ${nokta.ad}") }, { secildi(nokta.id); acik = false }) }
        }
    }
}
