package com.etrisad.zenith.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.google.android.material.color.utilities.DynamicScheme
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.MaterialDynamicColors
import com.google.android.material.color.utilities.SchemeMonochrome
import com.google.android.material.color.utilities.SchemeTonalSpot

private val materialDynamicColors = MaterialDynamicColors()

fun createM3ColorSchemeFromSeed(
    seed: Color,
    isDark: Boolean,
    forceMonochrome: Boolean = false
): ColorScheme {
    val effectiveSeed = if (seed == Color.Transparent || seed.alpha == 0f) {
        Color(0xFF4D568D)
    } else {
        seed
    }
    val seedArgb = effectiveSeed.toArgb()
    val hct = Hct.fromInt(seedArgb)
    val isMonochrome = forceMonochrome || hct.chroma < 5.0
    val scheme: DynamicScheme = if (isMonochrome) {
        SchemeMonochrome(hct, isDark, 0.0)
    } else {
        SchemeTonalSpot(hct, isDark, 0.0)
    }

    val mdc = materialDynamicColors

    return if (isDark) {
        darkColorScheme(
            primary = Color(mdc.primary().getArgb(scheme)),
            onPrimary = Color(mdc.onPrimary().getArgb(scheme)),
            primaryContainer = Color(mdc.primaryContainer().getArgb(scheme)),
            onPrimaryContainer = Color(mdc.onPrimaryContainer().getArgb(scheme)),
            inversePrimary = Color(mdc.inversePrimary().getArgb(scheme)),
            secondary = Color(mdc.secondary().getArgb(scheme)),
            onSecondary = Color(mdc.onSecondary().getArgb(scheme)),
            secondaryContainer = Color(mdc.secondaryContainer().getArgb(scheme)),
            onSecondaryContainer = Color(mdc.onSecondaryContainer().getArgb(scheme)),
            tertiary = Color(mdc.tertiary().getArgb(scheme)),
            onTertiary = Color(mdc.onTertiary().getArgb(scheme)),
            tertiaryContainer = Color(mdc.tertiaryContainer().getArgb(scheme)),
            onTertiaryContainer = Color(mdc.onTertiaryContainer().getArgb(scheme)),
            background = Color(mdc.background().getArgb(scheme)),
            onBackground = Color(mdc.onBackground().getArgb(scheme)),
            surface = Color(mdc.surface().getArgb(scheme)),
            onSurface = Color(mdc.onSurface().getArgb(scheme)),
            surfaceVariant = Color(mdc.surfaceVariant().getArgb(scheme)),
            onSurfaceVariant = Color(mdc.onSurfaceVariant().getArgb(scheme)),
            surfaceTint = Color(mdc.surfaceTint().getArgb(scheme)),
            inverseSurface = Color(mdc.inverseSurface().getArgb(scheme)),
            inverseOnSurface = Color(mdc.inverseOnSurface().getArgb(scheme)),
            error = Color(mdc.error().getArgb(scheme)),
            onError = Color(mdc.onError().getArgb(scheme)),
            errorContainer = Color(mdc.errorContainer().getArgb(scheme)),
            onErrorContainer = Color(mdc.onErrorContainer().getArgb(scheme)),
            outline = Color(mdc.outline().getArgb(scheme)),
            outlineVariant = Color(mdc.outlineVariant().getArgb(scheme)),
            scrim = Color(mdc.scrim().getArgb(scheme)),
            surfaceBright = Color(mdc.surfaceBright().getArgb(scheme)),
            surfaceDim = Color(mdc.surfaceDim().getArgb(scheme)),
            surfaceContainer = Color(mdc.surfaceContainer().getArgb(scheme)),
            surfaceContainerHigh = Color(mdc.surfaceContainerHigh().getArgb(scheme)),
            surfaceContainerHighest = Color(mdc.surfaceContainerHighest().getArgb(scheme)),
            surfaceContainerLow = Color(mdc.surfaceContainerLow().getArgb(scheme)),
            surfaceContainerLowest = Color(mdc.surfaceContainerLowest().getArgb(scheme))
        )
    } else {
        lightColorScheme(
            primary = Color(mdc.primary().getArgb(scheme)),
            onPrimary = Color(mdc.onPrimary().getArgb(scheme)),
            primaryContainer = Color(mdc.primaryContainer().getArgb(scheme)),
            onPrimaryContainer = Color(mdc.onPrimaryContainer().getArgb(scheme)),
            inversePrimary = Color(mdc.inversePrimary().getArgb(scheme)),
            secondary = Color(mdc.secondary().getArgb(scheme)),
            onSecondary = Color(mdc.onSecondary().getArgb(scheme)),
            secondaryContainer = Color(mdc.secondaryContainer().getArgb(scheme)),
            onSecondaryContainer = Color(mdc.onSecondaryContainer().getArgb(scheme)),
            tertiary = Color(mdc.tertiary().getArgb(scheme)),
            onTertiary = Color(mdc.onTertiary().getArgb(scheme)),
            tertiaryContainer = Color(mdc.tertiaryContainer().getArgb(scheme)),
            onTertiaryContainer = Color(mdc.onTertiaryContainer().getArgb(scheme)),
            background = Color(mdc.background().getArgb(scheme)),
            onBackground = Color(mdc.onBackground().getArgb(scheme)),
            surface = Color(mdc.surface().getArgb(scheme)),
            onSurface = Color(mdc.onSurface().getArgb(scheme)),
            surfaceVariant = Color(mdc.surfaceVariant().getArgb(scheme)),
            onSurfaceVariant = Color(mdc.onSurfaceVariant().getArgb(scheme)),
            surfaceTint = Color(mdc.surfaceTint().getArgb(scheme)),
            inverseSurface = Color(mdc.inverseSurface().getArgb(scheme)),
            inverseOnSurface = Color(mdc.inverseOnSurface().getArgb(scheme)),
            error = Color(mdc.error().getArgb(scheme)),
            onError = Color(mdc.onError().getArgb(scheme)),
            errorContainer = Color(mdc.errorContainer().getArgb(scheme)),
            onErrorContainer = Color(mdc.onErrorContainer().getArgb(scheme)),
            outline = Color(mdc.outline().getArgb(scheme)),
            outlineVariant = Color(mdc.outlineVariant().getArgb(scheme)),
            scrim = Color(mdc.scrim().getArgb(scheme)),
            surfaceBright = Color(mdc.surfaceBright().getArgb(scheme)),
            surfaceDim = Color(mdc.surfaceDim().getArgb(scheme)),
            surfaceContainer = Color(mdc.surfaceContainer().getArgb(scheme)),
            surfaceContainerHigh = Color(mdc.surfaceContainerHigh().getArgb(scheme)),
            surfaceContainerHighest = Color(mdc.surfaceContainerHighest().getArgb(scheme)),
            surfaceContainerLow = Color(mdc.surfaceContainerLow().getArgb(scheme)),
            surfaceContainerLowest = Color(mdc.surfaceContainerLowest().getArgb(scheme))
        )
    }
}
