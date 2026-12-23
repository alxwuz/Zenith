package com.etrisad.zenith.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private val Ink = Color(0xFF12222F)
private val Paper = Color(0xFFEEF4F8)
private val Deep = Color(0xFF1C4766)

/** A cool, clear day: blue-grey hills, deep blue ink. Besides that only the sun, a warning, and the icons of the apps. */
val DayColors = lightColorScheme(
    primary = Deep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8F0),
    onPrimaryContainer = Ink,
    secondary = Color(0xFF46596A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE8F0),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF46596A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCE8F0),
    onTertiaryContainer = Ink,
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFBDDD6),
    onErrorContainer = Color(0xFF551006),
    background = Color(0xFFF3F7FA),
    onBackground = Ink,
    surface = Color(0xFFF3F7FA),
    onSurface = Ink,
    surfaceVariant = Color(0xFFD3DFE8),
    onSurfaceVariant = Color(0xFF3F5263),
    surfaceTint = Deep,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFF8FBFD),
    surfaceContainerHigh = Color(0xFFE4ECF2),
    surfaceContainerHighest = Color(0xFFD8E3EB),
    outline = Color(0xFF647888),
    outlineVariant = Color(0xFFC9D6E0),
)

/** The same hills on a clear night. */
val NightColors = darkColorScheme(
    primary = Color(0xFFBFDAEC),
    onPrimary = Color(0xFF0C2232),
    primaryContainer = Color(0xFF1F3A4D),
    onPrimaryContainer = Paper,
    secondary = Color(0xFFB4C6D3),
    onSecondary = Color(0xFF0C2232),
    secondaryContainer = Color(0xFF1F3A4D),
    onSecondaryContainer = Paper,
    tertiary = Color(0xFFB4C6D3),
    onTertiary = Color(0xFF0C2232),
    tertiaryContainer = Color(0xFF1F3A4D),
    onTertiaryContainer = Paper,
    error = Color(0xFFFF8A75),
    onError = Color(0xFF3F0B03),
    errorContainer = Color(0xFF5C1C10),
    onErrorContainer = Color(0xFFFFDAD2),
    background = Color(0xFF08121A),
    onBackground = Paper,
    surface = Color(0xFF0D1922),
    onSurface = Paper,
    surfaceVariant = Color(0xFF263D4E),
    onSurfaceVariant = Color(0xFFABBDCA),
    surfaceTint = Paper,
    surfaceContainerLowest = Color(0xFF060E15),
    surfaceContainerLow = Color(0xFF1B303F),
    surfaceContainer = Color(0xFF172935),
    surfaceContainerHigh = Color(0xFF1E3342),
    surfaceContainerHighest = Color(0xFF294152),
    outline = Color(0xFF7F96A7),
    outlineVariant = Color(0xFF2E4658),
)

/** From far to near. */
val DayHills = listOf(Color(0xFFDFE9F0), Color(0xFFC5D7E3), Color(0xFFA3BFD1))
val NightHills = listOf(Color(0xFF0F2130), Color(0xFF163448), Color(0xFF1F4860))

/** Only for the sun itself and its path, never for buttons, bars or progress. Always yellow, also with wallpaper colours. */
val ColorScheme.sun: Color get() = if (onSurface.luminance() < 0.5f) Color(0xFFFFB000) else Color(0xFFFFB637)

/** A flat poster of a sunset: the sky, then bands that get lighter towards the sun. */
data class Poster(val sky: Color, val bands: List<Color>, val sun: Color)

/** Colours of the block screens. */
object PosterColors {
    val day = Poster(Color(0xFFE4502A), listOf(Color(0xFFEC6830), Color(0xFFF38436), Color(0xFFFAA23E)), Color(0xFFFFCB52))
    val dusk = Poster(Color(0xFF9E2F1C), listOf(Color(0xFFB64423), Color(0xFFCD5E2A), Color(0xFFE27E33)), Color(0xFFFFB637))
    val night = Poster(Color(0xFF0C1128), listOf(Color(0xFF141B3D), Color(0xFF1E2855), Color(0xFF2B376F)), Color(0xFFE9EEFA))
    val land = Color(0xFF12181D)
    val landText = Color(0xFFC9C6BF)
    val button = Color(0xFFF5F4F1)
    val buttonText = Color(0xFF141414)
}
