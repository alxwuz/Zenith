package com.etrisad.zenith.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private val Ink = Color(0xFF141414)
private val Paper = Color(0xFFF5F4F1)

/** White cards on light grey, black ink. The only colours are the sun, a green for "on" and "reached", a warning, and the icons of the apps. */
val DayColors = lightColorScheme(
    primary = Ink,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE8E8E4),
    onPrimaryContainer = Ink,
    secondary = Color(0xFF55554F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8E8E4),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF1B7F4F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD3EDDD),
    onTertiaryContainer = Color(0xFF06351D),
    error = Color(0xFFC22F1C),
    onError = Color.White,
    errorContainer = Color(0xFFFBDDD6),
    onErrorContainer = Color(0xFF551006),
    background = Color(0xFFF1F1EF),
    onBackground = Ink,
    surface = Color(0xFFF1F1EF),
    onSurface = Ink,
    surfaceVariant = Color(0xFFE2E2DE),
    onSurfaceVariant = Color(0xFF5E5E5A),
    surfaceTint = Ink,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFFAFAF8),
    surfaceContainerHigh = Color(0xFFE9E9E6),
    surfaceContainerHighest = Color(0xFFDFDFDB),
    outline = Color(0xFF777772),
    outlineVariant = Color(0xFFDADAD5),
)

/** Real black, so an OLED screen rests, with dark grey cards and paper-white ink. */
val NightColors = darkColorScheme(
    primary = Paper,
    onPrimary = Ink,
    primaryContainer = Color(0xFF2C2B29),
    onPrimaryContainer = Paper,
    secondary = Color(0xFFC4C1BA),
    onSecondary = Ink,
    secondaryContainer = Color(0xFF2C2B29),
    onSecondaryContainer = Paper,
    tertiary = Color(0xFF5CCB8E),
    onTertiary = Ink,
    tertiaryContainer = Color(0xFF16402A),
    onTertiaryContainer = Color(0xFFD3EDDD),
    error = Color(0xFFFF7A60),
    onError = Color(0xFF3F0B03),
    errorContainer = Color(0xFF5C1C10),
    onErrorContainer = Color(0xFFFFDAD2),
    background = Color.Black,
    onBackground = Paper,
    surface = Color.Black,
    onSurface = Paper,
    surfaceVariant = Color(0xFF32312E),
    onSurfaceVariant = Color(0xFFAFACA4),
    surfaceTint = Paper,
    surfaceContainerLowest = Color(0xFF0B0B0A),
    surfaceContainerLow = Color(0xFF181817),
    surfaceContainer = Color(0xFF1E1E1C),
    surfaceContainerHigh = Color(0xFF282725),
    surfaceContainerHighest = Color(0xFF353431),
    outline = Color(0xFF8D8A83),
    outlineVariant = Color(0xFF3B3A37),
)

/** Only for the sun itself and its path, never for buttons, bars or progress. Always yellow, also with wallpaper colours. */
val ColorScheme.sun: Color get() = if (onSurface.luminance() < 0.5f) Color(0xFFFFB000) else Color(0xFFFFB637)

/** A flat poster of a sunset: the sky, then bands that get lighter towards the sun. */
data class Poster(val sky: Color, val bands: List<Color>, val sun: Color)

/** Colours of the block screens. */
object PosterColors {
    val day = Poster(Color(0xFFE4502A), listOf(Color(0xFFEC6830), Color(0xFFF38436), Color(0xFFFAA23E)), Color(0xFFFFCB52))
    val dusk = Poster(Color(0xFF9E2F1C), listOf(Color(0xFFB64423), Color(0xFFCD5E2A), Color(0xFFE27E33)), Color(0xFFFFB637))
    val night = Poster(Color(0xFF0C1128), listOf(Color(0xFF141B3D), Color(0xFF1E2855), Color(0xFF2B376F)), Color(0xFFE9EEFA))
    val land = Color(0xFF141414)
    val landText = Color(0xFFC9C6BF)
    val button = Paper
    val buttonText = Ink
}
