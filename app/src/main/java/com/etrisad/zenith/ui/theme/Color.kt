package com.etrisad.zenith.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/** Mist: blue-grey, one deep slate. Yellow belongs to the sun, and red only to words about a limit that is reached. */
val DayColors = lightColorScheme(
    primary = Color(0xFF2E4A62),
    onPrimary = Color(0xFFF4F8FB),
    primaryContainer = Color(0xFFD3DFE9),
    onPrimaryContainer = Color(0xFF13222E),
    secondary = Color(0xFF3A5266),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3DFE9),
    onSecondaryContainer = Color(0xFF13222E),
    tertiary = Color(0xFF3A5266),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD3DFE9),
    onTertiaryContainer = Color(0xFF13222E),
    error = Color(0xFF9C2F24),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF3DAD5),
    onErrorContainer = Color(0xFF5A1910),
    background = Color(0xFFE3EBF1),
    onBackground = Color(0xFF13222E),
    surface = Color(0xFFF3F7FA),
    onSurface = Color(0xFF13222E),
    surfaceVariant = Color(0xFFCBD6DF),
    onSurfaceVariant = Color(0xFF2E4252),
    surfaceTint = Color(0xFF2E4A62),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFAFCFD),
    surfaceContainerHigh = Color(0xFFE3EAF0),
    surfaceContainerHighest = Color(0xFFD5DFE7),
    outline = Color(0xFF566B7C),
    outlineVariant = Color(0xFFBCC9D4),
)

/** The same mist at night. */
val NightColors = darkColorScheme(
    primary = Color(0xFFA9C4D9),
    onPrimary = Color(0xFF12222F),
    primaryContainer = Color(0xFF2A4055),
    onPrimaryContainer = Color(0xFFEDF2F6),
    secondary = Color(0xFFC2CFDA),
    onSecondary = Color(0xFF12222F),
    secondaryContainer = Color(0xFF2A4055),
    onSecondaryContainer = Color(0xFFEDF2F6),
    tertiary = Color(0xFFC2CFDA),
    onTertiary = Color(0xFF12222F),
    tertiaryContainer = Color(0xFF2A4055),
    onTertiaryContainer = Color(0xFFEDF2F6),
    error = Color(0xFFF09A90),
    onError = Color(0xFF43100A),
    errorContainer = Color(0xFF5A201A),
    onErrorContainer = Color(0xFFFFDAD5),
    background = Color(0xFF1A2633),
    onBackground = Color(0xFFEDF2F6),
    surface = Color(0xFF111B25),
    onSurface = Color(0xFFEDF2F6),
    surfaceVariant = Color(0xFF33485A),
    onSurfaceVariant = Color(0xFFBFCDD8),
    surfaceTint = Color(0xFFEDF2F6),
    surfaceContainerLowest = Color(0xFF0B131B),
    surfaceContainerLow = Color(0xFF101A24),
    surfaceContainer = Color(0xFF172430),
    surfaceContainerHigh = Color(0xFF1E2E3C),
    surfaceContainerHighest = Color(0xFF283A4A),
    outline = Color(0xFF8BA0B1),
    outlineVariant = Color(0xFF3F5567),
)

/** The picture behind every page. */
data class SeaColors(
    val sky: Color, val sea: Color, val light: Color, val deep: Color, val sun: Color, val moon: Color, val crater: Color, val isNight: Boolean
)

private val DaySea = SeaColors(DayColors.background, Color(0xFFB3C5D2), Color(0xFFBCCCD8), Color(0xFFABBECC), Color(0xFFE2BD66), Color(0xFFF4EFE2), Color(0xFFDDD5C2), false)
private val NightSea = SeaColors(NightColors.background, Color(0xFF24394A), Color(0xFF293F51), Color(0xFF203444), Color(0xFFD6C189), Color(0xFFDBCF9F), Color(0xFFBFB283), true)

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
val ColorScheme.sun: Color get() = if (onSurface.luminance() < 0.5f) Color(0xFFE2BD66) else Color(0xFFD6C189)

/** The second colour in a chart: far enough from [ColorScheme.primary] to tell them apart. */
val ColorScheme.chartQuiet: Color get() = lerp(primary, surface, 0.55f)
