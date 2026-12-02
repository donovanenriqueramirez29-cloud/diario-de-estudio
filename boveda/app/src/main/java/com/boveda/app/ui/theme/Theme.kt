package com.boveda.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.boveda.app.ThemeMode

/*
 * SISTEMA DE DISEÑO
 * Estilo limpio tipo iOS: fondo gris muy claro, tarjetas blancas muy
 * redondeadas con borde fino, mucho espacio y tipografía grande.
 *
 * En Compose, el equivalente a las "variables CSS" es el colorScheme:
 * cada pantalla pide MaterialTheme.colorScheme.surface (no un color fijo),
 * y al cambiar entre claro/oscuro cambian todos a la vez.
 */

// ---------------------------------------------------------------- Colores base
private val LightBg = Color(0xFFF2F2F5)      // fondo de pantalla (gris muy claro)
private val LightCard = Color(0xFFFFFFFF)    // tarjetas
private val LightInner = Color(0xFFF6F6F8)   // cajas dentro de tarjetas
private val LightBorder = Color(0xFFE4E4E9)
private val LightText = Color(0xFF1C1C1E)
private val LightMuted = Color(0xFF6E6E73)

private val DarkBg = Color(0xFF0E0F12)
private val DarkCard = Color(0xFF18191D)
private val DarkInner = Color(0xFF212227)
private val DarkBorder = Color(0xFF2C2D33)
private val DarkText = Color(0xFFF2F2F5)
private val DarkMuted = Color(0xFF9A9AA2)

/** Radios de esquina usados en toda la app. */
object Radius {
    val S = 12.dp
    val M = 16.dp
    val L = 24.dp
}

/** ¿El tema efectivo es oscuro? (resuelve la opción "Sistema"). */
@Composable
fun isDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(Radius.S),
    medium = RoundedCornerShape(20.dp),   // tarjetas (Card usa "medium")
    large = RoundedCornerShape(Radius.L),
    extraLarge = RoundedCornerShape(28.dp),
)

private val base = Typography()
private val AppTypography = Typography(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold, fontSize = 22.sp),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold, fontSize = 17.sp),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    bodyLarge = base.bodyLarge.copy(fontSize = 17.sp, lineHeight = 24.sp),
    bodyMedium = base.bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = base.labelLarge.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
)

/** Estilo de los títulos de sección en mayúsculas ("AJUSTES", "MÁS"). */
val SectionLabelStyle = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)

/**
 * El tema se construye a partir de UN color de acento.
 * lerp(a, b, t) mezcla dos colores: t=0 es a, t=1 es b.
 */
@Composable
fun BovedaTheme(accentArgb: Int, mode: ThemeMode, content: @Composable () -> Unit) {
    val accent = Color(accentArgb)
    val onAccent = if (accent.luminance() > 0.45f) Color(0xFF111114) else Color.White

    val scheme = if (isDark(mode)) {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            primaryContainer = lerp(accent, DarkBg, 0.72f),
            onPrimaryContainer = lerp(accent, Color.White, 0.7f),
            secondary = DarkMuted,
            secondaryContainer = lerp(accent, DarkBg, 0.8f),
            onSecondaryContainer = lerp(accent, Color.White, 0.75f),
            background = DarkBg,
            onBackground = DarkText,
            surface = DarkBg,
            onSurface = DarkText,
            surfaceVariant = DarkInner,
            onSurfaceVariant = DarkMuted,
            surfaceContainerLowest = DarkBg,
            surfaceContainerLow = DarkCard,
            surfaceContainer = DarkCard,
            surfaceContainerHigh = DarkInner,
            surfaceContainerHighest = Color(0xFF2A2B31),
            outline = DarkBorder,
            outlineVariant = DarkBorder,
            error = Color(0xFFFF6B6B),
        )
    } else {
        val strong = lerp(accent, Color.Black, 0.18f)
        lightColorScheme(
            primary = strong,
            onPrimary = Color.White,
            primaryContainer = lerp(accent, Color.White, 0.8f),
            onPrimaryContainer = lerp(accent, Color.Black, 0.6f),
            secondary = LightMuted,
            secondaryContainer = lerp(accent, Color.White, 0.85f),
            onSecondaryContainer = lerp(accent, Color.Black, 0.6f),
            background = LightBg,
            onBackground = LightText,
            surface = LightBg,
            onSurface = LightText,
            surfaceVariant = LightInner,
            onSurfaceVariant = LightMuted,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = LightCard,
            surfaceContainer = LightCard,
            surfaceContainerHigh = LightInner,
            surfaceContainerHighest = Color(0xFFEDEDF1),
            outline = LightBorder,
            outlineVariant = LightBorder,
            error = Color(0xFFD93A3A),
        )
    }
    MaterialTheme(colorScheme = scheme, shapes = AppShapes, typography = AppTypography) {
        // Color de texto por defecto. Sin esto, un Text fuera de un Surface/Scaffold
        // sale NEGRO, y en modo oscuro no se vería (negro sobre negro).
        CompositionLocalProvider(LocalContentColor provides scheme.onBackground, content = content)
    }
}
