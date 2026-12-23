package com.etrisad.zenith.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private val Ink = Color(0xFF0B1528)

/** The day sky: pale blue air, white paper, one strong blue. */
val DayColors = lightColorScheme(
    primary = Color(0xFF1D4FC4),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC6D7FA),
    onPrimaryContainer = Color(0xFF0E2657),
    secondary = Color(0xFF384A6C),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFDBEA),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF875900),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE2A8),
    onTertiaryContainer = Color(0xFF3B2700),
    error = Color(0xFFAE2850),
    onError = Color.White,
    errorContainer = Color(0xFFFBDCE4),
    onErrorContainer = Color(0xFF5A0F28),
    background = Color(0xFFDCE6F2),
    onBackground = Ink,
    surface = Color(0xFFDCE6F2),
    onSurface = Ink,
    surfaceVariant = Color(0xFFCDD9E8),
    onSurfaceVariant = Color(0xFF3A4860),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEEF3FA),
    surfaceContainerHigh = Color(0xFFCAD7E8),
    surfaceContainerHighest = Color(0xFFBECDE1),
    outline = Color(0xFF586781),
    outlineVariant = Color(0xFFAFBED2),
)

/** The night sky: deep blue. */
val NightColors = darkColorScheme(
    primary = Color(0xFF9FBDFF),
    onPrimary = Color(0xFF0E2657),
    primaryContainer = Color(0xFF2D56AC),
    onPrimaryContainer = Color(0xFFEDF2FF),
    secondary = Color(0xFFB4C3E0),
    onSecondary = Color(0xFF1B2A47),
    secondaryContainer = Color(0xFF2B3C60),
    onSecondaryContainer = Color(0xFFE0E8F8),
    tertiary = Color(0xFFFFC043),
    onTertiary = Color(0xFF3B2700),
    tertiaryContainer = Color(0xFF5B430E),
    onTertiaryContainer = Color(0xFFFFE2A8),
    error = Color(0xFFFF9DB5),
    onError = Color(0xFF5A0F28),
    errorContainer = Color(0xFF6E2239),
    onErrorContainer = Color(0xFFFFD9E2),
    background = Color(0xFF080F1D),
    onBackground = Color(0xFFF4F7FE),
    surface = Color(0xFF080F1D),
    onSurface = Color(0xFFF4F7FE),
    surfaceVariant = Color(0xFF2C3E67),
    onSurfaceVariant = Color(0xFFC0CDE5),
    surfaceContainerLowest = Color(0xFF050A14),
    surfaceContainerLow = Color(0xFF17243E),
    surfaceContainer = Color(0xFF1C2B4A),
    surfaceContainerHigh = Color(0xFF26375D),
    surfaceContainerHighest = Color(0xFF324670),
    outline = Color(0xFF97A8CA),
    outlineVariant = Color(0xFF44598A),
)

/** The sun is always yellow, also with wallpaper colours. */
val ColorScheme.sun: Color get() = if (onSurface.luminance() < 0.5f) Color(0xFFF6A700) else Color(0xFFFFC043)
val OnSun = Ink

/** Colours of the block screens. They look the same whatever the theme is. */
object SkyColors {
    val sunsetDay = listOf(Color(0xFF27407C), Color(0xFF6A5A9B), Color(0xFFD9788A), Color(0xFFF8B26A))
    val sunsetNight = listOf(Color(0xFF0C1530), Color(0xFF2B2C5E), Color(0xFF7D4470), Color(0xFFC9785C))
    val night = listOf(Color(0xFF060B1C), Color(0xFF101C40), Color(0xFF1C2F63), Color(0xFF2C4583))
    val land = Color(0xFF142143)
    val landText = Color(0xFFC9D5EE)
    val glow = Color(0xFFFFD27A)
    val moon = Color(0xFFE9EEFA)
    val button = Color(0xFFFFB71F)
}
