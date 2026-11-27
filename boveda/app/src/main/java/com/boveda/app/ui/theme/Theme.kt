package com.boveda.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.boveda.app.ThemeMode

private val DarkBg = Color(0xFF0B1220)
private val LightBg = Color(0xFFF6F8FB)

/** ¿El tema efectivo es oscuro? (resuelve la opción "Sistema"). */
@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
}

/**
 * El tema se construye a partir de UN color de acento.
 * lerp(a, b, t) mezcla dos colores: t=0 es a, t=1 es b. Así sacamos versiones
 * más oscuras o más claras del acento sin tener que definir cada una a mano.
 */
@Composable
fun BovedaTheme(accentArgb: Int, mode: ThemeMode, content: @Composable () -> Unit) {
    val accent = Color(accentArgb)
    val onAccent = if (accent.luminance() > 0.45f) Color(0xFF0B1220) else Color.White

    val scheme = if (isDark(mode)) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = lerp(accent, DarkBg, 0.72f),
            onPrimaryContainer = lerp(accent, Color.White, 0.7f),
            secondary = Color(0xFF8FA8C8),
            secondaryContainer = lerp(accent, DarkBg, 0.8f),
            onSecondaryContainer = lerp(accent, Color.White, 0.75f),
            background = DarkBg,
            onBackground = Color(0xFFE3E8F0),
            surface = DarkBg,
            onSurface = Color(0xFFE3E8F0),
            surfaceVariant = Color(0xFF18233A),
            onSurfaceVariant = Color(0xFFB4BFD0),
            surfaceContainer = Color(0xFF131C2E),
            surfaceContainerHigh = Color(0xFF18233A),
            surfaceContainerHighest = Color(0xFF1E2A44),
            outline = Color(0xFF3A4A66),
            error = Color(0xFFFF7A7A),
        )
    } else {
        val strong = lerp(accent, Color.Black, 0.25f)
        lightColorScheme(
            primary = strong,
            onPrimary = Color.White,
            primaryContainer = lerp(accent, Color.White, 0.75f),
            onPrimaryContainer = lerp(accent, Color.Black, 0.65f),
            secondary = Color(0xFF4A6080),
            secondaryContainer = lerp(accent, Color.White, 0.82f),
            onSecondaryContainer = lerp(accent, Color.Black, 0.65f),
            background = LightBg,
            surface = LightBg,
            surfaceVariant = Color(0xFFE3E8F0),
            surfaceContainer = Color(0xFFECEFF5),
            surfaceContainerHigh = Color(0xFFE5E9F0),
            surfaceContainerHighest = Color(0xFFDDE2EA),
        )
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
