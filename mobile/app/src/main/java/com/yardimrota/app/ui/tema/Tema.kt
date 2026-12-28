package com.yardimrota.app.ui.tema

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Ana renkler: turuncu (yardım) ve lacivert (depo, ikincil). Anlam taşıyan renkler Renkler.kt'de (#78).
private val Turuncu = Renk.Turuncu
private val Lacivert = Renk.Lacivert

private val Acik = lightColorScheme(
    primary = Turuncu,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0CC),
    onPrimaryContainer = Color(0xFF3B1600),
    secondary = Lacivert,
    secondaryContainer = Color(0xFFE3E6F8),
    onSecondaryContainer = Color(0xFF0D1250),
    background = Color(0xFFFFFBF8),
    surface = Color(0xFFFFFBF8),
    surfaceVariant = Color(0xFFF1E8E2),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF4EC),
    surfaceContainer = Color(0xFFFBEEE5),
    surfaceContainerHigh = Color(0xFFF6E8DE),
    surfaceContainerHighest = Color(0xFFF0E2D8),
    outline = Color(0xFF85736A)
)
// Karanlık tema: sıcak koyu yüzeyler; üst çubuk koyu turuncu zeminde açık yazı.
private val Koyu = darkColorScheme(
    primary = Color(0xFFFFB68A),
    onPrimary = Color(0xFF4A1F00),
    primaryContainer = Color(0xFF6B2E00),
    onPrimaryContainer = Color(0xFFFFDBC7),
    secondary = Color(0xFFBAC3FF),
    onSecondary = Color(0xFF0D1250),
    secondaryContainer = Color(0xFF2A3478),
    onSecondaryContainer = Color(0xFFDFE1FF),
    background = Color(0xFF1A120D),
    onBackground = Color(0xFFF0DFD6),
    surface = Color(0xFF1A120D),
    onSurface = Color(0xFFF0DFD6),
    surfaceVariant = Color(0xFF52443C),
    onSurfaceVariant = Color(0xFFD7C2B8),
    surfaceContainerLowest = Color(0xFF140D08),
    surfaceContainerLow = Color(0xFF231914),
    surfaceContainer = Color(0xFF271D18),
    surfaceContainerHigh = Color(0xFF322722),
    surfaceContainerHighest = Color(0xFF3D322C),
    outline = Color(0xFFA08D84),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

@Composable
fun YardimRotaTema(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Koyu else Acik,
        content = content
    )
}
