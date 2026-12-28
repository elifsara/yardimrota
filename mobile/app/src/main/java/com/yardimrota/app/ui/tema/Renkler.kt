package com.yardimrota.app.ui.tema

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Uygulamanın anlam taşıyan renkleri (#78). Hepsi beyaz yazıyla en az 4,5:1 kontrast verir (WCAG AA),
 * çünkü öncelik etiketleri ve harita işaretleri üzerinde beyaz yazı/numara var.
 * Harita karoları her zaman açık renkli olduğu için harita renkleri karanlık temada değişmez.
 */
object Renk {
    /** Marka turuncusu: üst çubuk, ana düğmeler, rota çizgisi. Beyaz yazıyla 5,2:1. */
    val Turuncu = Color(0xFFC2410C)
    /** Uygulama simgesindeki parlak turuncu; yazı zemini olarak kullanılmaz. */
    val SimgeTuruncu = Color(0xFFE65100)
    /** Depo işareti. 13,2:1. */
    val Lacivert = Color(0xFF1A237E)

    /** Öncelikler: renk yalnızca ek ipucu, etikette ve listede adı da yazar (#79). */
    val Kritik = Color(0xFFB3261E)   // 6,5:1
    val Yuksek = Color(0xFFB54800)   // 5,4:1
    val Normal = Color(0xFF1B6E20)   // 6,4:1

    /** Teslim edilmiş durak. 4,6:1. */
    val Teslim = Color(0xFF757575)
    /** Kapalı yol ✕. */
    val Kapali = Kritik
}

fun oncelikRengi(oncelik: String): Color = when (oncelik) {
    "kritik" -> Renk.Kritik
    "yuksek" -> Renk.Yuksek
    else -> Renk.Normal
}

/** Bilgi şeridi (yazı, zemin). Açık ve karanlık temada ayrı; yazı/zemin kontrastı ≥ 7:1. */
data class SeritRengi(val yazi: Color, val zemin: Color)

@Composable
fun cevrimdisiRengi() = if (isSystemInDarkTheme()) SeritRengi(Color(0xFFFFDCC2), Color(0xFF4A2A12))
    else SeritRengi(Color(0xFF5D4037), Color(0xFFFFF3E0))

@Composable
fun hataSeridiRengi() = if (isSystemInDarkTheme()) SeritRengi(Color(0xFFFFDAD6), Color(0xFF5C1313))
    else SeritRengi(Color(0xFF8C1D18), Color(0xFFFFEBEE))
