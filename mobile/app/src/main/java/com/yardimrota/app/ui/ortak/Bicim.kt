package com.yardimrota.app.ui.ortak

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import com.yardimrota.app.R
import com.yardimrota.app.data.remote.Miktarlar
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** "12,5" ve "12.5" kabul edilir, boş alan 0 sayılır. Geçersizse null. */
fun sayiAyristir(metin: String): Double? {
    val t = metin.trim().replace(',', '.')
    if (t.isEmpty()) return 0.0
    return t.toDoubleOrNull()?.takeIf { it.isFinite() }
}

/** 12.0 → "12", 12.5 → "12,5" */
fun sayiYaz(d: Double): String =
    if (d == Math.floor(d) && !d.isInfinite()) d.toLong().toString() else d.toString().replace('.', ',')

fun saatYaz(ms: Long): String = SimpleDateFormat("HH:mm", Locale.forLanguageTag("tr")).format(Date(ms))

/** "Su 360 L · Gıda 24 koli · Battaniye 120 · İlaç 6" (sıfır olanlar yazılmaz). */
fun miktarOzeti(m: Miktarlar): String = buildList {
    if (m.suL > 0) add("Su ${sayiYaz(m.suL)} L")
    if (m.gidaKoli > 0) add("Gıda ${sayiYaz(m.gidaKoli)} koli")
    if (m.battaniye > 0) add("Battaniye ${sayiYaz(m.battaniye)}")
    if (m.ilacKiti > 0) add("İlaç ${sayiYaz(m.ilacKiti)}")
}.joinToString(" · ").ifEmpty { "—" }

@Composable
fun oncelikAdi(oncelik: String): String = when (oncelik) {
    "kritik" -> stringResource(R.string.oncelik_kritik)
    "yuksek" -> stringResource(R.string.oncelik_yuksek)
    else -> stringResource(R.string.oncelik_normal)
}

fun oncelikRengi(oncelik: String): Color = when (oncelik) {
    "kritik" -> Color(0xFFC62828)
    "yuksek" -> Color(0xFFEF6C00)
    else -> Color(0xFF2E7D32)
}
