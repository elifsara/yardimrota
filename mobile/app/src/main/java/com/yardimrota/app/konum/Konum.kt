package com.yardimrota.app.konum

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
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
import kotlinx.coroutines.delay

/**
 * Telefonun konumu. GPS uydudan çalışır, internet istemez; deprem sonrası baz istasyonları çökse de kullanılır.
 * Konum yalnızca telefonda kullanılır (haritada nokta, sokaktan mesafe); sunucuya gönderilmez.
 */
data class KonumDurumu(
    val izinVar: Boolean,
    /** [enlem, boylam]; henüz alınmadıysa null. */
    val konum: List<Double>?,
    /** Metre; düşük değer daha iyi. */
    val dogrulukM: Float? = null,
    /** Konum kaç ms önce ölçüldü; henüz alınmadıysa null. */
    val yasMs: Long? = null
) {
    /**
     * "Bulunduğum yer" ile yol bildirmek için yeterince yeni ve kesin mi (Kübra'nın #129 incelemesi).
     * Sunucu bildirilen yerin 100 m içindeki sokağı kapatır; eski ya da kaba konum yanlış sokağı kapatabilir.
     */
    val bildirimeUygun: Boolean get() = konum != null && bildirimeUygun(yasMs, dogrulukM)
}

/** Bildirim için en çok bu kadar eski konum kullanılır. */
internal const val BILDIRIM_EN_ESKI_MS = 2 * 60_000L
/** Bildirim için en çok bu kadar belirsiz konum kullanılır (sunucunun 100 m sınırının yarısı). */
internal const val BILDIRIM_EN_KABA_M = 50f

internal fun bildirimeUygun(yasMs: Long?, dogrulukM: Float?): Boolean =
    yasMs != null && dogrulukM != null && yasMs <= BILDIRIM_EN_ESKI_MS && dogrulukM <= BILDIRIM_EN_KABA_M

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
    // Yeni konum gelmese de yaşı artar: "Bulunduğum yer" eski konumla açık kalmasın.
    var simdi by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(Unit) {
        while (true) { delay(10_000); simdi = SystemClock.elapsedRealtime() }
    }
    val k = konum
    return KonumDurumu(izin, k?.let { listOf(it.latitude, it.longitude) }, k?.accuracy,
        k?.let { maxOf(0L, simdi - it.elapsedRealtimeNanos / 1_000_000) })
}

private fun dahaIyi(yeni: Location, eski: Location?): Boolean = eski == null ||
    dahaIyi(yeni.elapsedRealtimeNanos / 1_000_000, yeni.accuracy, eski.elapsedRealtimeNanos / 1_000_000, eski.accuracy)

/** Doğrulukları bu kadar yakın iki konumdan yenisi alınır. */
internal const val YAKIN_DOGRULUK_M = 20f

/**
 * Yeni konum alınır mı (Kübra'nın #129 incelemesi): 2 dakikadan yeniyse evet, 2 dakikadan eskiyse hayır;
 * arada daha doğruysa ya da daha yeni ve doğruluğu yakınsa (en çok [YAKIN_DOGRULUK_M] kötü) evet.
 * Önceki kural, biraz daha kaba olan yeni konumu 2 dakika boyunca reddediyordu; araç giderken mesafe eskiyordu.
 */
internal fun dahaIyi(yeniMs: Long, yeniDogrulukM: Float, eskiMs: Long, eskiDogrulukM: Float): Boolean {
    val fark = yeniMs - eskiMs
    return when {
        fark > 120_000 -> true
        fark < -120_000 -> false
        yeniDogrulukM <= eskiDogrulukM -> true
        else -> fark > 0 && yeniDogrulukM - eskiDogrulukM <= YAKIN_DOGRULUK_M
    }
}
