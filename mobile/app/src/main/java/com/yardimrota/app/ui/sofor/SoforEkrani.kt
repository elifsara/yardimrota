package com.yardimrota.app.ui.sofor

import com.yardimrota.app.ui.ortak.OncelikEtiketi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yardimrota.app.R
import com.yardimrota.app.data.remote.DurakDto
import com.yardimrota.app.ui.ortak.BosDurum
import com.yardimrota.app.ui.ortak.CevrimdisiSeridi
import com.yardimrota.app.ui.tema.cevrimdisiRengi
import com.yardimrota.app.ui.ortak.Serit
import com.yardimrota.app.ui.ortak.HataKutusu
import com.yardimrota.app.ui.ortak.MiktarAlanlari
import com.yardimrota.app.ui.ortak.UstCubuk
import com.yardimrota.app.ui.ortak.Yukleniyor
import com.yardimrota.app.ui.ortak.miktarOzeti
import com.yardimrota.app.ui.ortak.rememberMiktarGirdisi
import com.yardimrota.app.ui.ortak.sayiYaz
import kotlin.math.roundToInt
import com.yardimrota.app.konum.rememberKonum
import com.yardimrota.app.rota.KonumMesafesi

/**
 * Şoför: araç seçimi → harita (rota çizgisi, numaralı duraklar) + durak listesi →
 * durak detayı (alt sayfa) → teslim onayı. Plan sürümü değişince rota kendiliğinden yenilenir.
 */
@Composable
fun SoforEkrani(geri: () -> Unit, vm: SoforViewModel = viewModel(factory = SoforViewModel.Fabrika)) {
    val d by vm.durum.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var seciliDurak by rememberSaveable { mutableStateOf<String?>(null) }
    var gorulenSurum by remember { mutableIntStateOf(0) }
    val guncellendi = stringResource(R.string.sofor_rota_guncellendi, d.planSurumu)
    val teslimKaydedildi = stringResource(R.string.sofor_teslim_kaydedildi)

    // Rota ekrandayken sürüm artarsa şoföre haber ver (T3: yeni rota ekranda).
    LaunchedEffect(d.planSurumu, d.rota) {
        if (d.rota != null) {
            if (gorulenSurum != 0 && d.planSurumu > gorulenSurum) snackbar.showSnackbar(guncellendi)
            gorulenSurum = d.planSurumu
        }
    }

    Scaffold(topBar = { UstCubuk(stringResource(R.string.sofor_baslik), geri) }, snackbarHost = { SnackbarHost(snackbar) }) { ic ->
        Column(Modifier.fillMaxSize().padding(ic)) {
            CevrimdisiSeridi(d.onbellekZamani)
            if (d.telsizleYenilendi) {
                val r = cevrimdisiRengi()
                Serit(stringResource(R.string.sofor_telsizle_yenilendi), r.yazi, r.zemin)
            }
            when {
                d.yukleniyor && d.planId == null -> Yukleniyor()
                d.planId == null -> HataKutusu(d.hata ?: "", vm::planiYukle)
                else -> {
                    AracSecici(d.araclar, d.seciliArac, vm::aracSec)
                    val rota = d.rota
                    when {
                        d.seciliArac == null -> BosDurum(stringResource(R.string.sofor_arac_sec))
                        rota == null && d.hata != null -> HataKutusu(d.hata!!, { vm.aracSec(d.seciliArac!!) })
                        rota == null -> Yukleniyor()
                        else -> {
                            val gps = rememberKonum()
                            LaunchedEffect(gps.konum, rota, d.teslimEdilenler) { vm.konumGuncelle(gps.konum) }
                            val mesafe = d.konumMesafesi
                            RotaHaritasi(
                                rota, d.depoKonumu ?: rota.duraklar.firstOrNull()?.konum, d.teslimEdilenler,
                                d::noktaAdi, { oncelik(d, it) }, { seciliDurak = it },
                                Modifier.fillMaxWidth().weight(1f), kapaliYerler = d.kapaliYerler,
                                benimKonumum = gps.konum.takeIf { mesafe !is KonumMesafesi.Sonuc.HaritaDisinda },
                                konumCizgisi = (mesafe as? KonumMesafesi.Sonuc.Mesafe)?.cizgi.orEmpty()
                            )
                            KonumSatiri(gps.izinVar, gps.konum != null, mesafe, d::noktaAdi)
                            Text(
                                stringResource(R.string.sofor_ozet, rota.duraklar.size, sayiYaz(rota.toplamKm), d.planSurumu),
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                            )
                            HorizontalDivider()
                            if (rota.duraklar.isEmpty()) {
                                BosDurum(stringResource(R.string.sofor_bos_rota), Modifier.weight(1f))
                            } else {
                                LazyColumn(
                                    Modifier.fillMaxWidth().weight(1f),
                                    contentPadding = PaddingValues(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(rota.duraklar.sortedBy { it.sira }, key = { it.sira }) { durak ->
                                        DurakSatiri(durak, d.noktaAdi(durak.noktaId), durak.noktaId in d.teslimEdilenler,
                                            oncelik(d, durak.noktaId), d::noktaAdi) { seciliDurak = durak.noktaId }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    d.rota?.duraklar?.firstOrNull { it.noktaId == seciliDurak }?.let { durak ->
        DurakDetayi(durak, d.noktaAdi(durak.noktaId), durak.noktaId in d.teslimEdilenler, kapat = { seciliDurak = null },
            guvensizBildir = { vm.guvenlikBildir(durak.noktaId, guvenli = false); seciliDurak = null }) { miktar ->
            vm.teslimEt(durak.noktaId, miktar).also { if (it == null) seciliDurak = null }
        }
    }
    LaunchedEffect(d.teslimEdilenler.size) {
        if (d.teslimEdilenler.isNotEmpty()) snackbar.showSnackbar(teslimKaydedildi)
    }
}

private fun oncelik(d: SoforDurumu, noktaId: String) = d.senaryo?.ihtiyacNoktalari?.firstOrNull { it.id == noktaId }?.oncelik

@Composable
private fun AracSecici(araclar: List<String>, secili: String?, secildi: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        araclar.forEach { a ->
            FilterChip(selected = a == secili, onClick = { secildi(a) }, label = { Text(stringResource(R.string.sofor_arac, a)) })
        }
    }
}

@Composable
private fun DurakSatiri(
    durak: DurakDto, ad: String, teslimEdildi: Boolean, oncelik: String?, noktaAdi: (String) -> String, tiklandi: () -> Unit
) {
    Card(
        onClick = tiklandi,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (teslimEdildi) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(36.dp).background(durakRengi(teslimEdildi, oncelik), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                // Açıklama yok: satırda "Teslim edildi" zaten yazıyor, TalkBack iki kez okumasın (#79).
                if (teslimEdildi) Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White)
                else Text(durak.sira.toString(), color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$ad (${durak.noktaId})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                    // Öncelik yalnızca dairenin renginde kalmasın, adı da yazsın (#79).
                    if (oncelik != null && !teslimEdildi) {
                        Spacer(Modifier.width(8.dp))
                        OncelikEtiketi(oncelik)
                    }
                }
                Text(
                    stringResource(R.string.sofor_varis, durak.varisDk.roundToInt()) +
                        if (teslimEdildi) " · " + stringResource(R.string.sofor_teslim_edildi) else "",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(miktarOzeti(durak.yuk), style = MaterialTheme.typography.bodyMedium)
                if (durak.gecisler.isNotEmpty()) {
                    Text(
                        stringResource(R.string.sofor_gecis, durak.gecisler.joinToString { noktaAdi(it.id) }),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DurakDetayi(
    durak: DurakDto, ad: String, teslimEdildi: Boolean, kapat: () -> Unit,
    guvensizBildir: () -> Unit = {},
    onayla: (com.yardimrota.app.data.remote.Miktarlar) -> String?
) {
    val girdi = rememberMiktarGirdisi(durak.noktaId, durak.yuk)
    var hata by remember(durak.noktaId) { mutableStateOf<String?>(null) }
    val gecersiz = stringResource(R.string.sayi_girin)
    ModalBottomSheet(onDismissRequest = kapat, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.sofor_durak_baslik, durak.sira, ad), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.sofor_varis, durak.varisDk.roundToInt()) + " · " + miktarOzeti(durak.yuk),
                style = MaterialTheme.typography.bodyMedium)
            if (teslimEdildi) {
                Text(stringResource(R.string.sofor_teslim_edildi), color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 24.dp))
            } else {
                Text(stringResource(R.string.sofor_teslim_aciklama), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                MiktarAlanlari(girdi)
                hata?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = kapat) { Text(stringResource(R.string.iptal)) }
                    Button(onClick = { hata = girdi.miktarlar?.let(onayla) ?: gecersiz }) {
                        Text(stringResource(R.string.sofor_teslim_onayla))
                    }
                }
                // Teslim onayından ayrı satırda, yanlışlıkla basılmasın (Meryem, #114)
                com.yardimrota.app.ui.ortak.GuvenlikDugmesi(guvensiz = false, degistir = { guvensizBildir() },
                    modifier = Modifier.padding(bottom = 24.dp))
            }
        }
    }
}

/** Haritanın altında: konumdan sıradaki durağa sokaktan mesafe ya da neden gösterilemediği. */
@Composable
private fun KonumSatiri(izinVar: Boolean, konumVar: Boolean, sonuc: KonumMesafesi.Sonuc?, noktaAdi: (String) -> String) {
    val yazi = when {
        !izinVar -> stringResource(R.string.konum_izin_yok)
        !konumVar -> stringResource(R.string.konum_araniyor)
        sonuc is KonumMesafesi.Sonuc.Mesafe -> stringResource(R.string.konum_siradaki,
            noktaAdi(sonuc.noktaId), sayiYaz(Math.round(sonuc.km * 10) / 10.0), sonuc.dakika.roundToInt().coerceAtLeast(1))
        sonuc is KonumMesafesi.Sonuc.Ulasilamaz -> stringResource(R.string.konum_ulasilamaz, noktaAdi(sonuc.noktaId))
        sonuc == KonumMesafesi.Sonuc.HaritaDisinda -> stringResource(R.string.konum_harita_disinda)
        else -> return
    }
    Text(yazi, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
}
