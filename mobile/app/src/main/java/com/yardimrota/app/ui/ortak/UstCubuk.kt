package com.yardimrota.app.ui.ortak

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

/** Başlık + senkronizasyon durumu ("3 kayıt gönderilmeyi bekliyor" / "Güncel"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UstCubuk(baslik: String, geri: () -> Unit) {
    val app = LocalContext.current.applicationContext as YardimRotaApp
    val bekleyen by app.kayitDeposu.bekleyenSayisi.collectAsState(initial = 0)
    TopAppBar(
        title = {
            Column {
                Text(baslik)
                Text(
                    if (bekleyen == 0) stringResource(R.string.guncel) else stringResource(R.string.kayit_bekliyor, bekleyen),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        },
        navigationIcon = {
            IconButton(onClick = geri) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.geri))
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primary,
            titleContentColor = MaterialTheme.colorScheme.onPrimary,
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
        )
    )
}
