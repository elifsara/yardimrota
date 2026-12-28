package com.yardimrota.app.ui.ortak

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.yardimrota.app.R
import com.yardimrota.app.data.remote.Miktarlar

/** Malzemeler için metin durumu. [miktarlar] geçersiz alan varsa null. Çadır alanı yalnızca başlangıçta çadır varsa (#111). */
class MiktarGirdisi(baslangic: Miktarlar) {
    val cadirVar = baslangic.cadir != null
    var cadir by mutableStateOf(baslangic.cadir?.let(::sayiYaz) ?: "0")
    var su by mutableStateOf(sayiYaz(baslangic.suL))
    var gida by mutableStateOf(sayiYaz(baslangic.gidaKoli))
    var battaniye by mutableStateOf(sayiYaz(baslangic.battaniye))
    var ilac by mutableStateOf(sayiYaz(baslangic.ilacKiti))

    val miktarlar: Miktarlar?
        get() {
            val s = sayiAyristir(su) ?: return null
            val g = sayiAyristir(gida) ?: return null
            val b = sayiAyristir(battaniye) ?: return null
            val i = sayiAyristir(ilac) ?: return null
            val c = if (cadirVar) sayiAyristir(cadir) ?: return null else null
            return Miktarlar(s, g, b, i, c)
        }
}

@Composable
fun MiktarAlanlari(girdi: MiktarGirdisi) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SayiAlani(girdi.su, { girdi.su = it }, stringResource(R.string.su_l), Modifier.weight(1f))
            SayiAlani(girdi.gida, { girdi.gida = it }, stringResource(R.string.gida_koli), Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SayiAlani(girdi.battaniye, { girdi.battaniye = it }, stringResource(R.string.battaniye), Modifier.weight(1f))
            SayiAlani(girdi.ilac, { girdi.ilac = it }, stringResource(R.string.ilac_kiti), Modifier.weight(1f))
        }
        if (girdi.cadirVar) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SayiAlani(girdi.cadir, { girdi.cadir = it }, stringResource(R.string.cadir), Modifier.weight(1f))
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun SayiAlani(
    deger: String, degisti: (String) -> Unit, etiket: String, modifier: Modifier = Modifier, tamSayi: Boolean = false,
    /** Boş bırakılabilir (ör. "hiç gelmedi"); boşken hata gösterilmez. */
    bosOlabilir: Boolean = false
) {
    val gecersiz = !(bosOlabilir && deger.isBlank()) &&
        (sayiAyristir(deger) == null || (tamSayi && deger.contains(Regex("[.,]"))))
    OutlinedTextField(
        value = deger,
        onValueChange = degisti,
        label = { Text(etiket) },
        singleLine = true,
        isError = gecersiz,
        supportingText = if (gecersiz) {{ Text(stringResource(R.string.sayi_girin)) }} else null,
        keyboardOptions = KeyboardOptions(keyboardType = if (tamSayi) KeyboardType.Number else KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth()
    )
}

/** [anahtar] değişince (ör. başka nokta seçilince) alanlar [baslangic] ile yeniden dolar. */
@Composable
fun rememberMiktarGirdisi(anahtar: Any, baslangic: Miktarlar): MiktarGirdisi = remember(anahtar) { MiktarGirdisi(baslangic) }
