package com.etrisad.zenith.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private val Ink = Color(0xFF16233D)

/** The day sky: pale blue air, white paper, one strong blue. */
val DayColors = lightColorScheme(
    primary = Color(0xFF2F63D3),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5E2FB),
    onPrimaryContainer = Color(0xFF0E2657),
    secondary = Color(0xFF4A5D80),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDFE8F3),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF875900),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE2A8),
    onTertiaryContainer = Color(0xFF3B2700),
    error = Color(0xFFBD3F64),
    onError = Color.White,
    errorContainer = Color(0xFFFBDCE4),
    onErrorContainer = Color(0xFF5A0F28),
    background = Color(0xFFEAF0F7),
    onBackground = Ink,
    surface = Color(0xFFEAF0F7),
    onSurface = Ink,
    surfaceVariant = Color(0xFFDBE4F0),
    onSurfaceVariant = Color(0xFF53637E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF5F8FC),
    surfaceContainerHigh = Color(0xFFDFE8F3),
    surfaceContainerHighest = Color(0xFFD5DFEC),
    outline = Color(0xFF75859F),
    outlineVariant = Color(0xFFC9D4E3),
)

/** The night sky: deep blue, never black. */
val NightColors = darkColorScheme(
    primary = Color(0xFF8FB2FF),
    onPrimary = Color(0xFF0E2657),
    primaryContainer = Color(0xFF274B93),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFFB4C3E0),
    onSecondary = Color(0xFF1B2A47),
    secondaryContainer = Color(0xFF2B3C60),
    onSecondaryContainer = Color(0xFFE0E8F8),
    tertiary = Color(0xFFFFC043),
    onTertiary = Color(0xFF3B2700),
    tertiaryContainer = Color(0xFF5B430E),
    onTertiaryContainer = Color(0xFFFFE2A8),
    error = Color(0xFFFF8FAB),
    onError = Color(0xFF5A0F28),
    errorContainer = Color(0xFF6E2239),
    onErrorContainer = Color(0xFFFFD9E2),
    background = Color(0xFF101B30),
    onBackground = Color(0xFFE8EEFA),
    surface = Color(0xFF101B30),
    onSurface = Color(0xFFE8EEFA),
    surfaceVariant = Color(0xFF26365A),
    onSurfaceVariant = Color(0xFFA3B3CF),
    surfaceContainerLowest = Color(0xFF0B1424),
    surfaceContainerLow = Color(0xFF192641),
    surfaceContainer = Color(0xFF1D2B49),
    surfaceContainerHigh = Color(0xFF243356),
    surfaceContainerHighest = Color(0xFF2D3E66),
    outline = Color(0xFF7C8DAE),
    outlineVariant = Color(0xFF34456B),
)

/** The sun is always yellow, also with wallpaper colours. */
val ColorScheme.sun: Color get() = if (surface.luminance() > 0.5f) Color(0xFFF6A700) else Color(0xFFFFC043)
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
