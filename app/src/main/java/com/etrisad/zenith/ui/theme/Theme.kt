package com.etrisad.zenith.ui.theme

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

@Composable
fun ZenithTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    expressiveColors: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            val base = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (expressiveColors) {
                if (darkTheme) {
                    base.copy(
                        background = base.surfaceContainerLow,
                        surface = base.surfaceContainerLow,
                        surfaceContainer = base.surfaceContainerHigh,
                        surfaceContainerLow = base.surfaceContainerHigh,
                        surfaceContainerHigh = base.surfaceContainerHigh,
                        surfaceContainerHighest = base.surfaceContainerHigh,
                        surfaceContainerLowest = base.surfaceContainerHigh
                    )
                } else {
                    base.copy(
                        background = base.surfaceContainerLow,
                        surface = base.surfaceContainerLow,
                        surfaceContainer = Color.White,
                        surfaceContainerLow = Color.White,
                        surfaceContainerHigh = Color.White,
                        surfaceContainerHighest = Color.White,
                        surfaceContainerLowest = Color.White
                    )
                }
            } else base
        }

        darkTheme -> {
            if (expressiveColors) {
                NightColors.copy(
                    background = NightColors.surfaceContainerLow,
                    surface = NightColors.surfaceContainerLow,
                    surfaceContainer = NightColors.surfaceContainerHigh,
                    surfaceContainerLow = NightColors.surfaceContainerHigh,
                    surfaceContainerHigh = NightColors.surfaceContainerHigh,
                    surfaceContainerHighest = NightColors.surfaceContainerHigh,
                    surfaceContainerLowest = NightColors.surfaceContainerHigh
                )
            } else NightColors
        }

        else -> {
            if (expressiveColors) {
                DayColors.copy(
                    background = DayColors.surfaceContainerLow,
                    surface = DayColors.surfaceContainerLow,
                    surfaceContainer = Color.White,
                    surfaceContainerLow = Color.White,
                    surfaceContainerHigh = Color.White,
                    surfaceContainerHighest = Color.White,
                    surfaceContainerLowest = Color.White
                )
            } else DayColors
        }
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

    val reduceMotion = rememberSystemReduceMotion()
    androidx.compose.runtime.CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ZenithTypography,
            content = content
        )
    }
}
