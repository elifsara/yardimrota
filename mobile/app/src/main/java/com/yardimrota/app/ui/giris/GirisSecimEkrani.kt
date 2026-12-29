package com.yardimrota.app.ui.giris

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yardimrota.app.BuildConfig
import com.yardimrota.app.R
import com.yardimrota.app.ui.ortak.UstCubuk

/**
 * Alt menüdeki "Giriş yap" (#135): görevli rolünü seçer ya da ziyaretçi olarak haritaya döner.
 * Ziyaretçi için hesap gerekmez; harita, toplanma alanı, hastane ve kapalı yollar girişsiz görünür.
 */
@Composable
fun GirisSecimEkrani(rolSecildi: (String) -> Unit, ziyaretci: () -> Unit) {
    Scaffold(topBar = { UstCubuk(stringResource(R.string.menu_giris), kayitDurumu = false) }) { ic ->
        Column(
            Modifier.fillMaxSize().padding(ic).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.giris_secim_baslik), style = MaterialTheme.typography.titleMedium)
            RolKarti(Icons.Filled.Person, stringResource(R.string.giris_secim_saha), stringResource(R.string.giris_secim_saha_aciklama)) { rolSecildi("saha") }
            RolKarti(Icons.Filled.LocationOn, stringResource(R.string.giris_secim_sofor), stringResource(R.string.giris_secim_sofor_aciklama)) { rolSecildi("sofor") }
            RolKarti(Icons.Filled.CheckCircle, stringResource(R.string.giris_secim_koordinator), stringResource(R.string.giris_secim_koordinator_aciklama)) { rolSecildi("koordinator") }
            Spacer(Modifier.size(4.dp))
            OutlinedButton(onClick = ziyaretci, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.giris_secim_ziyaretci))
            }
            Text(stringResource(R.string.giris_secim_ziyaretci_aciklama), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (BuildConfig.SAHTE_API) {
                Text(stringResource(R.string.rol_sahte_veri), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun RolKarti(ikon: ImageVector, baslik: String, aciklama: String, tiklandi: () -> Unit) {
    Card(
        onClick = tiklandi, modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(ikon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(baslik, style = MaterialTheme.typography.titleMedium)
                Text(aciklama, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
