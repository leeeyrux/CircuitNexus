package com.circuitnexus.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkScheme = darkColorScheme(
    primary = CircuitColors.Emerald,
    onPrimary = Color.Black,
    secondary = CircuitColors.Cyan,
    background = CircuitColors.Background,
    surface = CircuitColors.Surface,
    onBackground = CircuitColors.OnSurface,
    onSurface = CircuitColors.OnSurface,
    surfaceVariant = CircuitColors.SurfaceVariant,
    onSurfaceVariant = CircuitColors.OnSurfaceVariant,
    error = CircuitColors.Coral,
    outline = CircuitColors.Outline
)

@Composable
fun CircuitNexusTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        typography = CircuitTypography,
        shapes = CircuitShapes,
        content = content
    )
}
