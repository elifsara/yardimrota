package com.yardimrota.app.ui.saha

import com.yardimrota.app.ui.tema.hataSeridiRengi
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import com.yardimrota.app.ui.ortak.GuvenlikDugmesi
import com.yardimrota.app.ui.ortak.GuvensizEtiketi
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
 * "Kapalı yol bildir" → haritada kapalı yola dokunulur (K9). Kayıtlar önce telefona yazılır (internet şart değil).
 */
@Composable
fun SahaEkrani(
    geri: (() -> Unit)? = null,
    /** Yol bildir sayfası açık mı; alt menüdeki "Yol bildir" sekmesi de açar (#135). */
    yolFormu: Boolean = false, yolFormuDegisti: (Boolean) -> Unit = {},
    vm: SahaViewModel = viewModel(factory = SahaViewModel.Fabrika)
) {
    val durum by vm.durum.collectAsState()
    val app = LocalContext.current.applicationContext as YardimRotaApp
    val reddedilenler by app.kayitDeposu.hataliKayitlar.collectAsState(initial = emptyList())
    val snackbar = remember { SnackbarHostState() }
    var seciliNokta by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(durum.mesaj) {
        durum.mesaj?.let { snackbar.showSnackbar(it); vm.mesajGosterildi() }
    }

    Scaffold(
        topBar = { UstCubuk(stringResource(R.string.saha_baslik), geri) },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (durum.noktalar.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = { yolFormuDegisti(true) },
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
                    hataSeridiRengi().yazi, hataSeridiRengi().zemin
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
                        Column {
                            Text(stringResource(R.string.saha_noktalar), style = MaterialTheme.typography.titleMedium)
                            val bakilmamis = durum.noktalar.count { it.sonBildirim == null }
                            if (bakilmamis > 0) {
                                Text(stringResource(R.string.saha_kontrol_ozet, bakilmamis), style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.tertiary)
                            }
                        }
                    }
                    items(durum.noktalar, key = { it.id }) { n -> NoktaKarti(n, n.id in durum.guvensizNoktalar) { seciliNokta = n.id } }
                }
            }
        }
    }

    durum.noktalar.firstOrNull { it.id == seciliNokta }?.let { n ->
        IhtiyacFormu(n, n.id in durum.guvensizNoktalar, kapat = { seciliNokta = null }, kaydet = { kisi, aciliyet, talep ->
            vm.ihtiyacKaydet(n.id, kisi, n.oncelik, talep, aciliyet).also { if (it == null) seciliNokta = null }
        }, guvenlikDegistir = { guvenli -> vm.guvenlikBildir(n.id, guvenli); seciliNokta = null })
    }
    if (yolFormu) {
        KapaliYolHaritasi(durum.noktalar, durum.depolar, durum.kapaliYerler, durum.yogunYerler, kapat = { yolFormuDegisti(false) },
            bildir = { konum, tur ->
                when (tur) {
                    YolBildirimi.KAPALI -> vm.yolKapanmasiBildir(konum)
                    YolBildirimi.YOGUN -> vm.yolYogunluguBildir(konum, yogun = true)
                    YolBildirimi.YOGUNLUK_BITTI -> vm.yolYogunluguBildir(konum, yogun = false)
                }.also { if (it == null) yolFormuDegisti(false) }
            })
    }
}

@Composable
private fun NoktaKarti(n: IhtiyacNoktasiDto, guvensiz: Boolean, tiklandi: () -> Unit) {
    Card(onClick = tiklandi, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(n.ad, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                OncelikEtiketi(n.oncelik)
            }
            Text("${n.id} · ${stringResource(R.string.kisi, n.kisi)}", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (guvensiz) GuvensizEtiketi()
            val son = n.sonBildirim?.let { runCatching { java.time.OffsetDateTime.parse(it) }.getOrNull() }
            if (n.sonBildirim == null) {
                Text(stringResource(R.string.saha_kontrol_edilecek), color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.labelLarge)
            } else if (son != null) {
                Text(stringResource(R.string.saha_son_bildirim,
                    son.atZoneSameInstant(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("dd.MM HH:mm"))),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(4.dp))
            Text(miktarOzeti(n.talep), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IhtiyacFormu(
    n: IhtiyacNoktasiDto,
    guvensiz: Boolean,
    kapat: () -> Unit,
    kaydet: (Int, com.yardimrota.app.data.remote.AciliyetCevaplari, com.yardimrota.app.data.remote.Miktarlar) -> String?,
    guvenlikDegistir: (Boolean) -> Unit
) {
    val miktar = rememberMiktarGirdisi(n.id, n.talep)
    var kisi by rememberSaveable(n.id) { mutableStateOf(n.kisi.toString()) }
    val aciliyet = rememberAciliyetGirdisi(n.id, n.aciliyet)
    var hata by remember(n.id) { mutableStateOf<String?>(null) }
    val gecersizSayi = stringResource(R.string.sayi_girin)
    val aciliyetEksik = stringResource(R.string.aciliyet_eksik)

    ModalBottomSheet(onDismissRequest = kapat, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 20.dp).navigationBarsPadding().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.saha_ihtiyac_baslik, n.ad), style = MaterialTheme.typography.titleLarge)
            GuvenlikDugmesi(guvensiz, guvenlikDegistir)
            Text(stringResource(R.string.saha_ihtiyac_aciklama), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            SayiAlani(kisi, { kisi = it }, stringResource(R.string.kisi_sayisi), tamSayi = true)
            AciliyetSorulari(aciliyet, kisi.trim().toIntOrNull())
            Text(stringResource(R.string.saha_talep), style = MaterialTheme.typography.labelLarge)
            MiktarAlanlari(miktar)
            hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = kapat) { Text(stringResource(R.string.iptal)) }
                Button(onClick = {
                    val k = kisi.trim().toIntOrNull()
                    val m = miktar.miktarlar
                    val a = aciliyet.cevaplar
                    hata = when {
                        k == null || m == null -> gecersizSayi
                        a == null -> aciliyetEksik
                        else -> kaydet(k, a, m)
                    }
                }) { Text(stringResource(R.string.kaydet)) }
            }
        }
    }
}
