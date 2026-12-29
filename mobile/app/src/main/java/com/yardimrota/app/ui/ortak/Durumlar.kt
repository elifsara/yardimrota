package com.yardimrota.app.ui.ortak

import com.yardimrota.app.ui.tema.cevrimdisiRengi
import com.yardimrota.app.ui.tema.oncelikRengi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.yardimrota.app.R

@Composable
fun Yukleniyor(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.yukleniyor), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun HataKutusu(mesaj: String, tekrarDene: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(12.dp))
        Text(mesaj, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(16.dp))
        Button(onClick = tekrarDene) { Text(stringResource(R.string.tekrar_dene)) }
    }
}

@Composable
fun BosDurum(mesaj: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(12.dp))
        Text(mesaj, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** İnternet yokken üstte görünen şerit: veri önbellekten, şu saatte alınmış. */
@Composable
fun CevrimdisiSeridi(zamanMs: Long?) {
    if (zamanMs == null) return
    val r = cevrimdisiRengi()
    Serit(stringResource(R.string.cevrimdisi, saatYaz(zamanMs)), r.yazi, r.zemin)
}

@Composable
fun Serit(metin: String, yazi: Color, zemin: Color, modifier: Modifier = Modifier) {
    Surface(color = zemin, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Info, contentDescription = null, tint = yazi)
            Spacer(Modifier.width(8.dp))
            Text(metin, color = yazi, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Öncelik için küçük renkli etiket. */
@Composable
fun OncelikEtiketi(oncelik: String) {
    val renk = oncelikRengi(oncelik)
    Text(
        oncelikAdi(oncelik),
        color = Color.White,
        style = MaterialTheme.typography.labelMedium,
        modifier = Modifier.background(renk, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 2.dp)
    )
}


/** "Güvenli değil" etiketi (#109). */
@Composable
fun GuvensizEtiketi() {
    Text(
        androidx.compose.ui.res.stringResource(com.yardimrota.app.R.string.guvenli_degil), color = MaterialTheme.colorScheme.error,
        style = MaterialTheme.typography.labelLarge
    )
}

/** Noktayı güvensiz ya da yeniden güvenli bildirme düğmesi (#109). [degistir] yeni durumla (güvenli mi) çağrılır. */
@Composable
fun GuvenlikDugmesi(guvensiz: Boolean, degistir: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    // Güvensiz bildirmek durağı rotadan çıkarır: yanlış basılmasın diye önce sorulur (Meryem, #114).
    // Yeniden güvenli bildirmek geri alınabilir, sorulmaz.
    var soruluyor by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    if (soruluyor) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { soruluyor = false },
            title = { Text(androidx.compose.ui.res.stringResource(com.yardimrota.app.R.string.guvensiz_onay_baslik)) },
            text = { Text(androidx.compose.ui.res.stringResource(com.yardimrota.app.R.string.guvensiz_onay_metin)) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { soruluyor = false; degistir(false) }) {
                    Text(androidx.compose.ui.res.stringResource(com.yardimrota.app.R.string.burasi_guvenli_degil),
                        color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { soruluyor = false }) {
                    Text(androidx.compose.ui.res.stringResource(com.yardimrota.app.R.string.vazgec))
                }
            }
        )
    }
    androidx.compose.material3.OutlinedButton(
        onClick = { if (guvensiz) degistir(true) else soruluyor = true }, modifier = modifier,
        colors = if (guvensiz) androidx.compose.material3.ButtonDefaults.outlinedButtonColors()
        else androidx.compose.material3.ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
    ) {
        Text(androidx.compose.ui.res.stringResource(
            if (guvensiz) com.yardimrota.app.R.string.yeniden_guvenli else com.yardimrota.app.R.string.burasi_guvenli_degil))
    }
}
