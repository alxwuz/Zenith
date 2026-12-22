package com.etrisad.zenith.ui.theme

import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.ThemeConfig
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.ColorScheme
import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.etrisad.zenith.data.preferences.FontOption
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    error = ErrorDark,
    onError = OnErrorDark,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    error = ErrorLight,
    onError = OnErrorLight,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight
)

// Generous, soft corners throughout.
private val ZenithShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(36.dp)
)

/** Serif display and headline styles over the chosen body font, for an editorial feel. */
private fun Typography.withSerifHeadlines(): Typography {
    fun TextStyle.serif() = copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, letterSpacing = 0.sp)
    return copy(
        displayLarge = displayLarge.serif(),
        displayMedium = displayMedium.serif(),
        displaySmall = displaySmall.serif(),
        headlineLarge = headlineLarge.serif(),
        headlineMedium = headlineMedium.serif(),
        headlineSmall = headlineSmall.serif()
    )
}

/** The user's Light / Dark / System choice. */
@Composable
fun ThemeConfig?.isDark(): Boolean = when (this) {
    ThemeConfig.LIGHT -> false
    ThemeConfig.DARK -> true
    else -> isSystemInDarkTheme()
}

/** Whether the theme around this composable is dark, whatever the phone itself is set to. */
val isDarkTheme: Boolean
    @Composable get() = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/** "Expressive colors": one flat background with clearly raised cards. */
internal fun ColorScheme.expressive(dark: Boolean): ColorScheme {
    val raised = if (dark) surfaceContainerHigh else Color.White
    return copy(
        background = surfaceContainerLow,
        surface = surfaceContainerLow,
        surfaceContainer = raised,
        surfaceContainerLow = raised,
        surfaceContainerHigh = raised,
        surfaceContainerHighest = raised,
        surfaceContainerLowest = raised
    )
}

/** The look chosen in the settings; null while they are still loading. */
@Composable
fun ZenithTheme(prefs: UserPreferences?, content: @Composable () -> Unit) {
    val look = prefs ?: UserPreferences(fontOption = FontOption.SYSTEM)
    ZenithTheme(
        darkTheme = look.themeConfig.isDark(),
        dynamicColor = look.dynamicColor,
        fontOption = look.fontOption,
        expressiveColors = look.expressiveColors,
        gsFlexSettings = look.gsFlexSettings,
        content = content
    )
}

@Composable
fun ZenithTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    fontOption: FontOption = FontOption.GOOGLE_SANS_FLEX,
    expressiveColors: Boolean = false,
    gsFlexSettings: GSFlexSettings = GSFlexSettings(),
    content: @Composable () -> Unit
) {
    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val colorScheme = if (expressiveColors) base.expressive(darkTheme) else base

    val typography = remember(fontOption, gsFlexSettings) {
        when (fontOption) {
            FontOption.SYSTEM -> SystemTypography
            FontOption.GOOGLE_SANS_FLEX -> VariableFontFactory.createTypography(gsFlexSettings)
            FontOption.NUNITO -> NunitoTypography
        }.withSerifHeadlines()
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val context = view.context
            if (context is Activity) {
                val window = context.window
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = ZenithShapes,
        content = content
    )
}
