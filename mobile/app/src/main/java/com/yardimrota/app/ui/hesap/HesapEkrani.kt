package com.yardimrota.app.ui.hesap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.yardimrota.app.BuildConfig
import com.yardimrota.app.R
import com.yardimrota.app.YardimRotaApp
import com.yardimrota.app.ui.giris.CikisDugmesi
import com.yardimrota.app.ui.ortak.UstCubuk

/** Alt menüdeki "Hesap" (#135): kim giriş yaptı, onay durumu, çıkış. Rol ekranındaki oturum satırının yerine. */
@Composable
fun HesapEkrani(cikildi: () -> Unit) {
    val oturum = (LocalContext.current.applicationContext as YardimRotaApp).oturum
    val hesap by oturum.hesap.collectAsState()
    LaunchedEffect(hesap) { if (hesap == null) cikildi() }
    Scaffold(topBar = { UstCubuk(stringResource(R.string.sekme_hesap)) }) { ic ->
        val h = hesap ?: return@Scaffold
        Column(Modifier.fillMaxSize().padding(ic).padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(h.ad ?: h.kullaniciAdi, style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.giris_oturum, h.kullaniciAdi), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(when (h.rol) {
                "sofor" -> R.string.rol_sofor
                "saha" -> R.string.rol_saha
                else -> R.string.hesap_koordinator
            }), style = MaterialTheme.typography.bodyMedium)
            h.kurulus?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            h.plaka?.let { Text(stringResource(R.string.hesap_plaka, it), style = MaterialTheme.typography.bodyMedium) }
            if (!h.onayli) {
                Text(stringResource(R.string.giris_onay_bekleniyor_baslik), color = MaterialTheme.colorScheme.error)
            }
            CikisDugmesi(oturum::cik, cerceveli = true)
            if (BuildConfig.SAHTE_API) {
                Text(stringResource(R.string.rol_sahte_veri), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}
