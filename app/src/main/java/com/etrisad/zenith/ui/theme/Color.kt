package com.etrisad.zenith.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Zenith's own colours, for when the phone's wallpaper colours are off: a clear sky at noon and after dusk.
// The sky leads, and the sun is the one warm voice.

internal val ZenithLightColors = lightColorScheme(
    primary = Color(0xFF2C5F9A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E4FB),
    onPrimaryContainer = Color(0xFF07203C),
    inversePrimary = Color(0xFFA6C9F7),
    secondary = Color(0xFF4F6079),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE5F3),
    onSecondaryContainer = Color(0xFF121D2C),
    tertiary = Color(0xFFA36000),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE0B5),
    onTertiaryContainer = Color(0xFF2B1700),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBDAD6),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFF1F4F9),
    onBackground = Color(0xFF161B22),
    surface = Color(0xFFF1F4F9),
    onSurface = Color(0xFF161B22),
    surfaceVariant = Color(0xFFDEE4EE),
    onSurfaceVariant = Color(0xFF515B6B),
    surfaceTint = Color(0xFF2C5F9A),
    inverseSurface = Color(0xFF2A313B),
    inverseOnSurface = Color(0xFFEEF1F6),
    outline = Color(0xFF7A8596),
    outlineVariant = Color(0xFFC9D1DE),
    surfaceBright = Color(0xFFF1F4F9),
    surfaceDim = Color(0xFFD7DDE7),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE9EEF6),
    surfaceContainerHighest = Color(0xFFDFE6F0),
)

internal val ZenithDarkColors = darkColorScheme(
    primary = Color(0xFFA6C9F7),
    onPrimary = Color(0xFF0B2F55),
    primaryContainer = Color(0xFF234264),
    onPrimaryContainer = Color(0xFFD3E4FB),
    inversePrimary = Color(0xFF2C5F9A),
    secondary = Color(0xFFB7C6DC),
    onSecondary = Color(0xFF223044),
    secondaryContainer = Color(0xFF2A3546),
    onSecondaryContainer = Color(0xFFDCE5F3),
    tertiary = Color(0xFFF6BD6F),
    onTertiary = Color(0xFF402700),
    tertiaryContainer = Color(0xFF4B3412),
    onTertiaryContainer = Color(0xFFFFDDAE),
    error = Color(0xFFF7B3AB),
    onError = Color(0xFF5F1511),
    errorContainer = Color(0xFF5A2320),
    onErrorContainer = Color(0xFFFBDAD6),
    background = Color(0xFF0B0E13),
    onBackground = Color(0xFFE5E9F0),
    surface = Color(0xFF0B0E13),
    onSurface = Color(0xFFE5E9F0),
    surfaceVariant = Color(0xFF2B333F),
    onSurfaceVariant = Color(0xFFA5AFBF),
    surfaceTint = Color(0xFFA6C9F7),
    inverseSurface = Color(0xFFE5E9F0),
    inverseOnSurface = Color(0xFF21272F),
    outline = Color(0xFF6A7586),
    outlineVariant = Color(0xFF2E3744),
    surfaceBright = Color(0xFF2C3440),
    surfaceDim = Color(0xFF0B0E13),
    surfaceContainerLowest = Color(0xFF07090D),
    surfaceContainerLow = Color(0xFF151A21),
    surfaceContainer = Color(0xFF151A21),
    surfaceContainerHigh = Color(0xFF1E252F),
    surfaceContainerHighest = Color(0xFF29313D),
)

/** The sun stays gold and the moon pale whatever colours the wallpaper gives. */
val sunColor: Color
    @androidx.compose.runtime.Composable get() = if (isDarkTheme) Color(0xFFF6BD6F) else Color(0xFFEE9B1E)
val moonColor: Color
    @androidx.compose.runtime.Composable get() = if (isDarkTheme) Color(0xFFDCE6F7) else Color(0xFF5E7396)
val onSunColor = Color(0xFF402700)
