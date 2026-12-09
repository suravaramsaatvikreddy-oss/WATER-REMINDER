package com.saatvikwater.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppColors = lightColorScheme(
    primary = Tide,
    onPrimary = Color.White,
    primaryContainer = Spring,
    onPrimaryContainer = TideDeep,
    secondary = Amber,
    onSecondary = AmberInk,
    background = Foam,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Mist,
    onSurfaceVariant = Muted,
    outline = Line,
)

@Composable
fun SaatvikWaterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AppColors,
        typography = AppTypography,
        content = content,
    )
}
