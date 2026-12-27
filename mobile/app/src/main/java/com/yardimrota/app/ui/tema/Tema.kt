package com.yardimrota.app.ui.tema

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Ana renkler: turuncu (yardım, uygulama simgesi) ve lacivert (depo, ikincil).
// Görsel tasarım (#12) Meryem'de; buradaki değerler ilk sürüm için.
private val Turuncu = Color(0xFFE65100)
private val Lacivert = Color(0xFF1A237E)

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
private val Koyu = darkColorScheme(
    primary = Color(0xFFFFB68A),
    onPrimary = Color(0xFF4A1F00),
    primaryContainer = Color(0xFF6B2E00),
    onPrimaryContainer = Color(0xFFFFDBC7),
    secondary = Color(0xFFBAC3FF),
    secondaryContainer = Color(0xFF2A3478)
)

@Composable
fun YardimRotaTema(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Koyu else Acik,
        content = content
    )
}
