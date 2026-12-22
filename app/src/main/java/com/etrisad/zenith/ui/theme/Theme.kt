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
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.dp

// Generous, soft corners throughout.
private val ZenithShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(36.dp)
)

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

/** Wallpaper colours come with grey tiles on a white page; the app is white tiles on a tinted page. */
private fun ColorScheme.whiteTiles() = copy(
    background = surfaceContainer, surface = surfaceContainer, surfaceBright = surfaceContainer,
    surfaceContainerLow = surfaceContainerLowest, surfaceContainer = surfaceContainerLowest,
)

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
    val look = prefs ?: UserPreferences()
    ZenithTheme(
        darkTheme = look.themeConfig.isDark(),
        dynamicColor = look.dynamicColor,
        expressiveColors = look.expressiveColors,
        content = content
    )
}

@Composable
fun ZenithTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    expressiveColors: Boolean = false,
    content: @Composable () -> Unit
) {
    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context).whiteTiles()
        }
        darkTheme -> ZenithDarkColors
        else -> ZenithLightColors
    }
    val colorScheme = if (expressiveColors) base.expressive(darkTheme) else base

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
        typography = ZenithTypography,
        shapes = ZenithShapes,
        content = content
    )
}
