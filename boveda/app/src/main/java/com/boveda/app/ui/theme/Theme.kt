package com.boveda.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Teal = Color(0xFF2EC4B6)
private val TealDark = Color(0xFF0E7C72)

private val DarkColors = darkColorScheme(
    primary = Teal,
    onPrimary = Color(0xFF00201D),
    primaryContainer = Color(0xFF0F3B3A),
    onPrimaryContainer = Color(0xFFB8F2EB),
    secondary = Color(0xFF8FA8C8),
    background = Color(0xFF0B1220),
    onBackground = Color(0xFFE3E8F0),
    surface = Color(0xFF0B1220),
    onSurface = Color(0xFFE3E8F0),
    surfaceVariant = Color(0xFF18233A),
    onSurfaceVariant = Color(0xFFB4BFD0),
    surfaceContainer = Color(0xFF131C2E),
    surfaceContainerHigh = Color(0xFF18233A),
    surfaceContainerHighest = Color(0xFF1E2A44),
    outline = Color(0xFF3A4A66),
    error = Color(0xFFFF7A7A),
)

private val LightColors = lightColorScheme(
    primary = TealDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB8F2EB),
    onPrimaryContainer = Color(0xFF00201D),
    secondary = Color(0xFF4A6080),
    background = Color(0xFFF6F8FB),
    surface = Color(0xFFF6F8FB),
    surfaceVariant = Color(0xFFE3E8F0),
)

@Composable
fun BovedaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
