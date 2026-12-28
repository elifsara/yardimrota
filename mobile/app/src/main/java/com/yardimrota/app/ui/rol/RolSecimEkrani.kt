package com.yardimrota.app.ui.rol

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.yardimrota.app.BuildConfig
import com.yardimrota.app.R
import com.yardimrota.app.ui.tema.YardimRotaTema

@Composable
fun RolSecimEkrani(
    sahaSecildi: () -> Unit, soforSecildi: () -> Unit, herkesSecildi: () -> Unit = {},
    /** Giriş yapılmış kullanıcı adı (#98); null ise oturum yok. */
    oturum: String? = null, cik: () -> Unit = {},
    koordinatorSecildi: () -> Unit = {}
) {
    Scaffold { ic ->
        Column(
            modifier = Modifier.fillMaxSize().padding(ic).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary)) {
                Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineLarge)
            Text(stringResource(R.string.rol_alt_baslik), style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(40.dp))
            Text(stringResource(R.string.rol_sec), style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            RolKarti(Icons.Filled.Person, stringResource(R.string.rol_saha), stringResource(R.string.rol_saha_aciklama), sahaSecildi)
            Spacer(Modifier.height(12.dp))
            RolKarti(Icons.Filled.LocationOn, stringResource(R.string.rol_sofor), stringResource(R.string.rol_sofor_aciklama), soforSecildi)
            Spacer(Modifier.height(12.dp))
            RolKarti(Icons.Filled.Info, stringResource(R.string.rol_herkes), stringResource(R.string.rol_herkes_aciklama), herkesSecildi)
            Spacer(Modifier.height(8.dp))
            androidx.compose.material3.TextButton(onClick = koordinatorSecildi) {
                Text(stringResource(R.string.koordinator_giris))
            }
            if (oturum != null) {
                Spacer(Modifier.height(16.dp))
                com.yardimrota.app.ui.giris.OturumSatiri(oturum, cik)
            }
            if (BuildConfig.SAHTE_API) {
                Spacer(Modifier.height(24.dp))
                Text(stringResource(R.string.rol_sahte_veri), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun RolKarti(ikon: ImageVector, baslik: String, aciklama: String, tiklandi: () -> Unit) {
    Card(
        onClick = tiklandi,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(ikon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            Spacer(Modifier.width(16.dp))
            Column {
                Text(baslik, style = MaterialTheme.typography.titleLarge)
                Text(aciklama, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun RolSecimOnizleme() {
    YardimRotaTema { RolSecimEkrani({}, {}) }
}
