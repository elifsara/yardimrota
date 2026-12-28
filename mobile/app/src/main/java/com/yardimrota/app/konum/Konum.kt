package com.yardimrota.app.konum

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Telefonun konumu. GPS uydudan çalışır, internet istemez; deprem sonrası baz istasyonları çökse de kullanılır.
 * Konum yalnızca telefonda kullanılır (haritada nokta, sokaktan mesafe); sunucuya gönderilmez.
 */
data class KonumDurumu(
    val izinVar: Boolean,
    /** [enlem, boylam]; henüz alınmadıysa null. */
    val konum: List<Double>?,
    /** Metre; düşük değer daha iyi. */
    val dogrulukM: Float? = null
)

private fun izinVar(context: Context) = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    .any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

/** Ekran açıkken konumu izler; izin yoksa bir kez sorar. */
@SuppressLint("MissingPermission")  // izin izinVar() ile denetleniyor
@Composable
fun rememberKonum(): KonumDurumu {
    val context = LocalContext.current
    var izin by remember { mutableStateOf(izinVar(context)) }
    var konum by remember { mutableStateOf<Location?>(null) }
    val istek = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { s ->
        izin = s.values.any { it }
    }
    LaunchedEffect(Unit) {
        if (!izin) istek.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    DisposableEffect(izin) {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val dinleyici = LocationListener { yeni -> if (dahaIyi(yeni, konum)) konum = yeni }
        if (izin) {
            val saglayicilar = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
                .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
            saglayicilar.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }
                .forEach { if (dahaIyi(it, konum)) konum = it }
            saglayicilar.forEach { lm.requestLocationUpdates(it, 5_000L, 10f, dinleyici, Looper.getMainLooper()) }
        }
        onDispose { lm.removeUpdates(dinleyici) }
    }
    return KonumDurumu(izin, konum?.let { listOf(it.latitude, it.longitude) }, konum?.accuracy)
}

/** Yeni konum eskisinden 2 dakikadan yeniyse ya da daha doğruysa alınır. */
internal fun dahaIyi(yeni: Location, eski: Location?): Boolean =
    eski == null || yeni.time - eski.time > 120_000 || yeni.accuracy <= eski.accuracy
