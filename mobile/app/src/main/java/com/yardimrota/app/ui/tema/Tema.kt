package com.yardimrota.app.ui.tema

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Turuncu = Color(0xFFE65100)
private val Lacivert = Color(0xFF1A237E)

private val Acik = lightColorScheme(primary = Turuncu, secondary = Lacivert)
private val Koyu = darkColorScheme(primary = Color(0xFFFFB74D), secondary = Color(0xFF9FA8DA))

@Composable
fun YardimRotaTema(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Koyu else Acik,
        content = content
    )
}
