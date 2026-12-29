package com.yardimrota.app.ui.giris

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.flowOf
import com.yardimrota.app.R
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.ui.ortak.UstCubuk

/**
 * Giriş ve hesap açma (#98). Giriş bir kez internetle yapılır; oturum telefonda kalır.
 * Hesap koordinatör onaylayana kadar bekler; onaylanınca [girildi] çağrılır.
 */
@Composable
fun GirisEkrani(rol: String, girildi: () -> Unit, geri: () -> Unit, vm: GirisViewModel = viewModel(key = "giris-$rol", factory = GirisViewModel.fabrika(rol))) {
    val d by vm.durum.collectAsState()
    LaunchedEffect(d.hesap) { if (vm.hazir(d.hesap)) girildi() }
    // Giriş ve hesap oluşturma iki ayrı sayfa gibi: alttaki bağlantıyla geçilir (#135). Koordinatör hesabı açılmaz.
    var hesapAc by rememberSaveable { mutableStateOf(false) }
    val baslik = stringResource(when {
        hesapAc && rol == "sofor" -> R.string.giris_hesap_olustur_sofor
        hesapAc -> R.string.giris_hesap_olustur_saha
        rol == "sofor" -> R.string.giris_baslik_sofor
        rol == "koordinator" -> R.string.giris_baslik_koordinator
        else -> R.string.giris_baslik_saha
    })
    Scaffold(topBar = { UstCubuk(baslik, geri) }) { ic ->
        Column(
            Modifier.fillMaxSize().padding(ic).padding(horizontal = 20.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            val h = d.hesap
            if (h != null && !h.onayli && (h.rol == rol)) {
                OnayBekleniyor(h.kullaniciAdi, d.calisiyor, vm::onayiYenile, vm::cik)
            } else {
                if (hesapAc && rol != "koordinator") HesapAcmaFormu(rol, d.calisiyor, vm) else GirisFormu(d.calisiyor, vm)
                // Yanlış parola, alınmış kullanıcı adı…: formun hemen altında belirgin uyarı
                d.hata?.let { Uyari(it) }
                if (rol != "koordinator") {
                    TextButton(onClick = { hesapAc = !hesapAc; vm.hataKapat() }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(if (hesapAc) R.string.giris_hesabim_var else R.string.giris_hesabim_yok))
                    }
                }
            }
            if (h != null && !h.onayli && h.rol == rol) d.hata?.let { Uyari(it) }
            Text(stringResource(R.string.giris_aciklama), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Uyari(metin: String) {
    androidx.compose.material3.Surface(
        color = MaterialTheme.colorScheme.errorContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Warning, contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer)
            Spacer(Modifier.width(8.dp))
            Text(metin, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun GirisFormu(calisiyor: Boolean, vm: GirisViewModel) {
    var ad by rememberSaveable { mutableStateOf("") }
    var parola by rememberSaveable { mutableStateOf("") }
    Alan(ad, { ad = it }, stringResource(R.string.giris_kullanici_adi))
    Alan(parola, { parola = it }, stringResource(R.string.giris_parola), parola = true)
    GonderDugmesi(stringResource(R.string.giris_giris), calisiyor) { vm.girisYap(ad, parola) }
}

@Composable
private fun HesapAcmaFormu(rol: String, calisiyor: Boolean, vm: GirisViewModel) {
    var kullanici by rememberSaveable { mutableStateOf("") }
    var parola by rememberSaveable { mutableStateOf("") }
    var ad by rememberSaveable { mutableStateOf("") }
    var kurulus by rememberSaveable { mutableStateOf("") }
    var plaka by rememberSaveable { mutableStateOf("") }
    var aracTuru by rememberSaveable { mutableStateOf("kamyon") }
    var kapasite by rememberSaveable { mutableStateOf("") }
    var bolge by rememberSaveable { mutableStateOf("") }
    Alan(kullanici, { kullanici = it }, stringResource(R.string.giris_kullanici_adi))
    Alan(parola, { parola = it }, stringResource(R.string.giris_parola_yeni), parola = true)
    Alan(ad, { ad = it }, stringResource(R.string.giris_ad))
    Alan(kurulus, { kurulus = it }, stringResource(R.string.giris_kurulus))
    if (rol == "sofor") {
        Alan(plaka, { plaka = it }, stringResource(R.string.giris_plaka))
        Text(stringResource(R.string.giris_arac_turu), style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ARAC_TURLERI.forEachIndexed { i, t ->
                SegmentedButton(selected = aracTuru == t, onClick = { aracTuru = t }, shape = SegmentedButtonDefaults.itemShape(i, ARAC_TURLERI.size)) {
                    Text(aracTuruAdi(t), maxLines = 1)
                }
            }
        }
        Alan(kapasite, { kapasite = it }, stringResource(R.string.giris_kapasite), klavye = KeyboardType.Decimal)
    } else {
        Alan(bolge, { bolge = it }, stringResource(R.string.giris_gorev_bolgesi))
    }
    GonderDugmesi(stringResource(R.string.giris_hesap_ac), calisiyor) {
        vm.hesapAc(kullanici, parola, ad, kurulus, plaka, aracTuru, kapasite, bolge)
    }
}

@Composable
private fun OnayBekleniyor(kullanici: String, calisiyor: Boolean, yenile: () -> Unit, cik: () -> Unit) {
    Text(stringResource(R.string.giris_onay_bekleniyor_baslik), style = MaterialTheme.typography.titleLarge)
    Text(stringResource(R.string.giris_onay_bekleniyor, kullanici), style = MaterialTheme.typography.bodyMedium)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = yenile, enabled = !calisiyor) { Text(stringResource(R.string.giris_onay_yenile)) }
        CikisDugmesi(cik, cerceveli = true)
    }
}

@Composable
private fun Alan(deger: String, degisti: (String) -> Unit, etiket: String, parola: Boolean = false, klavye: KeyboardType = KeyboardType.Text) {
    OutlinedTextField(
        value = deger, onValueChange = degisti, label = { Text(etiket) }, singleLine = true,
        visualTransformation = if (parola) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (parola) KeyboardType.Password else klavye),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun GonderDugmesi(yazi: String, calisiyor: Boolean, tiklandi: () -> Unit) {
    Button(onClick = tiklandi, enabled = !calisiyor, modifier = Modifier.fillMaxWidth()) {
        if (calisiyor) CircularProgressIndicator(Modifier.height(20.dp)) else Text(yazi)
    }
}

@Composable
fun aracTuruAdi(t: String) = stringResource(when (t) {
    "kamyonet" -> R.string.arac_kamyonet
    "tir" -> R.string.arac_tir
    "otomobil" -> R.string.arac_otomobil
    else -> R.string.arac_kamyon
})

/**
 * Çıkış. Gönderilmemiş kayıt varsa önce sorar: başka hesapla giriş yapılırsa sunucu o kayıtları reddedebilir
 * (Kübra'nın #126 incelemesi). Aynı hesapla yeniden girilince kayıtlar gider.
 */
@Composable
internal fun CikisDugmesi(cik: () -> Unit, cerceveli: Boolean = false) {
    val app = LocalContext.current.applicationContext as? YardimRotaApp
    val bekleyen by (app?.kayitDeposu?.bekleyenSayisi ?: flowOf(0)).collectAsState(initial = 0)
    var soruluyor by rememberSaveable { mutableStateOf(false) }
    val tiklandi = { if (bekleyen > 0) soruluyor = true else cik() }
    if (cerceveli) OutlinedButton(onClick = tiklandi) { Text(stringResource(R.string.giris_cikis)) }
    else TextButton(onClick = tiklandi) { Text(stringResource(R.string.giris_cikis)) }
    if (soruluyor) {
        AlertDialog(
            onDismissRequest = { soruluyor = false },
            title = { Text(stringResource(R.string.giris_cikis_onay_baslik)) },
            text = { Text(pluralStringResource(R.plurals.giris_cikis_onay_metin, bekleyen, bekleyen)) },
            confirmButton = {
                TextButton(onClick = { soruluyor = false; cik() }) {
                    Text(stringResource(R.string.giris_cikis_yine_de), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { soruluyor = false }) { Text(stringResource(R.string.giris_kal)) } }
        )
    }
}
