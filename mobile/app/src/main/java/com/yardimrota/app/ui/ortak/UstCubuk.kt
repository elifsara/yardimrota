package com.yardimrota.app.ui.ortak

import androidx.compose.ui.platform.LocalDensity
import android.app.Activity
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.yardimrota.app.R
import com.yardimrota.app.YardimRotaApp

/** Başlık + senkronizasyon durumu ("3 kayıt gönderilmeyi bekliyor" / "Bekleyen kayıt yok"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UstCubuk(baslik: String, geri: (() -> Unit)? = null, kayitDurumu: Boolean = true) {
    val app = LocalContext.current.applicationContext as YardimRotaApp
    val bekleyen by app.kayitDeposu.bekleyenSayisi.collectAsState(initial = 0)
    val koyu = isSystemInDarkTheme()
    // Üst çubuk iki temada da koyu zeminli: durum çubuğu simgeleri açık renk olsun, ekrandan çıkınca geri alınır.
    val gorunum = LocalView.current
    if (!gorunum.isInEditMode) {
        DisposableEffect(koyu) {
            val pencere = (gorunum.context as? Activity)?.window
            val denetleyici = pencere?.let { WindowCompat.getInsetsController(it, gorunum) }
            denetleyici?.isAppearanceLightStatusBars = false
            onDispose { denetleyici?.isAppearanceLightStatusBars = !koyu }
        }
    }
    TopAppBar(
        title = {
            Column {
                Text(baslik)
                // Girişsiz harita kayıt göndermez; orada "bekleyen kayıt" satırı yok (#135).
                if (kayitDurumu) {
                    Text(
                        if (bekleyen == 0) stringResource(R.string.guncel) else stringResource(R.string.kayit_bekliyor, bekleyen),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        },
        // Alt menüdeki sekmelerde geri oku yok (#135); geri tuşu haritaya döner.
        navigationIcon = {
            if (geri != null) {
                IconButton(onClick = geri) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.geri))
                }
            }
        },
        // Başlık ve durum iki satır; yazı büyütülünce sabit 64 dp'ye sığmıyordu (#79).
        expandedHeight = TopAppBarDefaults.TopAppBarExpandedHeight * LocalDensity.current.fontScale.coerceIn(1f, 1.7f),
        colors = TopAppBarDefaults.topAppBarColors(
            // Karanlık temada açık turuncu zemin durum çubuğu simgelerini okunmaz yapıyordu; koyu kap rengi (#78).
            containerColor = if (koyu) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary,
            titleContentColor = if (koyu) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary,
            navigationIconContentColor = if (koyu) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary
        )
    )
}
