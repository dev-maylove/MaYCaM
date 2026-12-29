package com.mport.maycam.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MayCamColors = darkColorScheme(
    primary = Color(0xFF45D9E8),
    onPrimary = Color(0xFF002F35),
    secondary = Color(0xFF9AA8C0),
    background = Color(0xFF080B12),
    surface = Color(0xFF111722),
    surfaceVariant = Color(0xFF202A38),
    onBackground = Color(0xFFF2F5FA),
    onSurface = Color(0xFFF2F5FA)
)

@Composable
fun MaYCaMTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MayCamColors, content = content)
}
