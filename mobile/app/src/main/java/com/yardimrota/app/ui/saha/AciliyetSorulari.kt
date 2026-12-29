package com.yardimrota.app.ui.saha

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yardimrota.app.R
import com.yardimrota.app.aciliyet.AciliyetHesabi
import com.yardimrota.app.data.remote.AciliyetCevaplari
import com.yardimrota.app.ui.ortak.OncelikEtiketi
import com.yardimrota.app.ui.ortak.SayiAlani
import com.yardimrota.app.ui.ortak.sayiAyristir
import com.yardimrota.app.ui.ortak.sayiYaz

val BARINAKLAR = listOf("acikta", "gecici", "bina")

/** Aciliyet sorularının metin durumu (#110). [cevaplar] eksik ya da geçersiz alan varsa null. */
class AciliyetGirdisi(b: AciliyetCevaplari?) {
    var su by mutableStateOf(b?.suSaat?.let(::sayiYaz) ?: "")
    var ilacYarali by mutableStateOf((b?.ilacYarali ?: 0).toString())
    var hassas by mutableStateOf((b?.hassas ?: 0).toString())
    var barinak by mutableStateOf(b?.barinak ?: "bina")
    var soguk by mutableStateOf(b?.soguk ?: false)
    var sonYardim by mutableStateOf(b?.sonYardimSaat?.let(::sayiYaz) ?: "")
    /**
     * "Hiç yardım gelmedi" ayrı bir cevaptır (Meryem, #118): boş bırakılan alan "hiç gelmedi" sayılırsa soruyu
     * atlayan herkes noktayı en az Yüksek yapar. Kayıtlı cevapta saat yoksa hiç gelmemiştir.
     */
    var hicGelmedi by mutableStateOf(b != null && b.sonYardimSaat == null)

    val cevaplar: AciliyetCevaplari?
        get() {
            val s = su.trim().takeIf { it.isNotEmpty() }?.let(::sayiAyristir) ?: return null
            val i = ilacYarali.trim().toIntOrNull() ?: return null
            val h = hassas.trim().toIntOrNull() ?: return null
            val y = when {
                hicGelmedi -> null
                sonYardim.isBlank() -> return null  // cevaplanmadı
                else -> sayiAyristir(sonYardim) ?: return null
            }
            return AciliyetCevaplari(s, i, h, barinak, soguk, y)
        }
}

@Composable
fun rememberAciliyetGirdisi(anahtar: Any, b: AciliyetCevaplari?) = remember(anahtar) { AciliyetGirdisi(b) }

@Composable
fun gerekceYazisi(kod: String): String = stringResource(
    when (kod) {
        "su_6" -> R.string.gerekce_su_6
        "ilac_yarali" -> R.string.gerekce_ilac_yarali
        "acikta_soguk" -> R.string.gerekce_acikta_soguk
        "su_24" -> R.string.gerekce_su_24
        "hassas_20" -> R.string.gerekce_hassas_20
        "acikta" -> R.string.gerekce_acikta
        "gecici_soguk" -> R.string.gerekce_gecici_soguk
        "yardim_24" -> R.string.gerekce_yardim_24
        else -> R.string.gerekce_yardim_hic
    }
)

/** Sorular ve hesaplanan öncelik. Görevli önceliği seçmez; gördüğünü girer. */
@Composable
fun AciliyetSorulari(g: AciliyetGirdisi, kisi: Int?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SayiAlani(g.su, { g.su = it }, stringResource(R.string.aciliyet_su), Modifier.fillMaxWidth(), bosOlabilir = true)
        Text(stringResource(R.string.aciliyet_su_aciklama), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SayiAlani(g.ilacYarali, { g.ilacYarali = it }, stringResource(R.string.aciliyet_ilac_yarali), Modifier.weight(1f), tamSayi = true)
            SayiAlani(g.hassas, { g.hassas = it }, stringResource(R.string.aciliyet_hassas), Modifier.weight(1f), tamSayi = true)
        }
        Text(stringResource(R.string.aciliyet_barinak), style = MaterialTheme.typography.labelLarge)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            BARINAKLAR.forEachIndexed { i, b ->
                SegmentedButton(selected = g.barinak == b, onClick = { g.barinak = b },
                    shape = SegmentedButtonDefaults.itemShape(i, BARINAKLAR.size)) {
                    Text(stringResource(when (b) {
                        "acikta" -> R.string.barinak_acikta
                        "gecici" -> R.string.barinak_gecici
                        else -> R.string.barinak_bina
                    }))
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.aciliyet_soguk), Modifier.weight(1f))
            Switch(checked = g.soguk, onCheckedChange = { g.soguk = it })
        }
        if (!g.hicGelmedi) {
            SayiAlani(g.sonYardim, { g.sonYardim = it }, stringResource(R.string.aciliyet_son_yardim),
                Modifier.fillMaxWidth(), bosOlabilir = true)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.aciliyet_hic_gelmedi), Modifier.weight(1f))
            Switch(checked = g.hicGelmedi, onCheckedChange = { g.hicGelmedi = it })
        }
        val c = g.cevaplar
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (c == null || kisi == null) {
                    Text(stringResource(R.string.aciliyet_eksik), style = MaterialTheme.typography.bodyMedium)
                } else {
                    val s = AciliyetHesabi.hesapla(kisi, c)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.aciliyet_hesaplanan), style = MaterialTheme.typography.labelLarge)
                        OncelikEtiketi(s.oncelik)
                    }
                    s.gerekce.forEach { Text("• " + gerekceYazisi(it), style = MaterialTheme.typography.bodyMedium) }
                    Text(stringResource(R.string.aciliyet_ornek_esik), style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
