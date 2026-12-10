package com.saatvik.water.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF1976D2),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E4FF),
    onPrimaryContainer = Color(0xFF001C3A),
    secondary = Color(0xFF00838F),
    background = Color(0xFFF5F9FF),
    surface = Color(0xFFF5F9FF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF64B5F6),
    onPrimary = Color(0xFF00315C),
    primaryContainer = Color(0xFF004A87),
    onPrimaryContainer = Color(0xFFD3E4FF),
    secondary = Color(0xFF4DD0E1),
    background = Color(0xFF0E141B),
    surface = Color(0xFF0E141B)
)

@Composable
fun SaatvikTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
