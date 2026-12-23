package com.etrisad.zenith.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

private val Ink = Color(0xFF0F2D35)
private val Paper = Color(0xFFEFF5F3)
private val Deep = Color(0xFF14525B)

/** Peach sky, teal sea, deep teal ink. Yellow belongs to the sun, red to a limit that is used up. */
val DayColors = lightColorScheme(
    primary = Deep,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE6E7),
    onPrimaryContainer = Ink,
    secondary = Color(0xFF2B4A52),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCDE6E7),
    onSecondaryContainer = Ink,
    tertiary = Color(0xFF2B4A52),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCDE6E7),
    onTertiaryContainer = Ink,
    error = Color(0xFF8E1C12),
    onError = Color.White,
    errorContainer = Color(0xFFFBDDD6),
    onErrorContainer = Color(0xFF551006),
    background = Color(0xFFF9E1D4),
    onBackground = Ink,
    surface = Color(0xFFF3FAFA),
    onSurface = Ink,
    surfaceVariant = Color(0xFFC3DCDE),
    onSurfaceVariant = Color(0xFF24434A),
    surfaceTint = Deep,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFFAFDFD),
    surfaceContainerHigh = Color(0xFFE0EEEF),
    surfaceContainerHighest = Color(0xFFD2E5E7),
    outline = Color(0xFF4E6C73),
    outlineVariant = Color(0xFFB6D0D3),
)

/** The same sea under the moon. */
val NightColors = darkColorScheme(
    primary = Color(0xFFA8DDD5),
    onPrimary = Color(0xFF0C2A30),
    primaryContainer = Color(0xFF1D4A52),
    onPrimaryContainer = Paper,
    secondary = Color(0xFFBFD2D1),
    onSecondary = Color(0xFF0C2A30),
    secondaryContainer = Color(0xFF1D4A52),
    onSecondaryContainer = Paper,
    tertiary = Color(0xFFBFD2D1),
    onTertiary = Color(0xFF0C2A30),
    tertiaryContainer = Color(0xFF1D4A52),
    onTertiaryContainer = Paper,
    error = Color(0xFFFFA694),
    onError = Color(0xFF3F0B03),
    errorContainer = Color(0xFF5C1C10),
    onErrorContainer = Color(0xFFFFDAD2),
    background = Color(0xFF1F284C),
    onBackground = Paper,
    surface = Color(0xFF0C2129),
    onSurface = Paper,
    surfaceVariant = Color(0xFF27525B),
    onSurfaceVariant = Color(0xFFC4D6D5),
    surfaceTint = Paper,
    surfaceContainerLowest = Color(0xFF07161B),
    surfaceContainerLow = Color(0xFF0A2029),
    surfaceContainer = Color(0xFF12303A),
    surfaceContainerHigh = Color(0xFF183B45),
    surfaceContainerHighest = Color(0xFF214A55),
    outline = Color(0xFF86A5A8),
    outlineVariant = Color(0xFF356069),
)

/** The picture behind every page. */
data class SeaColors(
    val sky: Color, val sea: Color, val light: Color, val deep: Color, val sun: Color, val moon: Color, val crater: Color, val isNight: Boolean
)

private val DaySea = SeaColors(DayColors.background, Color(0xFF8CC3C6), Color(0xFFA0D0D1), Color(0xFF80B9BD), Color(0xFFF5B01C), Color(0xFFFFF6E3), Color(0xFFEBDDC0), false)
private val NightSea = SeaColors(NightColors.background, Color(0xFF124B54), Color(0xFF185A62), Color(0xFF0E3F49), Color(0xFFF2B43A), Color(0xFFF2D27A), Color(0xFFDDBC62), true)

val ColorScheme.seaColors: SeaColors
    get() = when (background) {
        DayColors.background -> DaySea
        NightColors.background -> NightSea
        // With wallpaper colours.
        else -> (if (onSurface.luminance() < 0.5f) DaySea else NightSea).copy(
            sky = background, sea = lerp(background, primary, 0.30f), light = lerp(background, primary, 0.22f), deep = lerp(background, primary, 0.36f)
        )
    }

/** Only for the sun itself and its path, never for buttons, bars or progress. Always yellow, also with wallpaper colours. */
val ColorScheme.sun: Color get() = if (onSurface.luminance() < 0.5f) Color(0xFFF5B01C) else Color(0xFFF2C04E)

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
