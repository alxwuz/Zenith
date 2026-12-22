package com.etrisad.zenith.ui.screens.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.FontOption
import com.etrisad.zenith.data.preferences.ThemeConfig
import com.etrisad.zenith.data.preferences.UserPreferences

@Composable
fun AppearanceSettings(
    preferences: UserPreferences,
    onThemeChange: (ThemeConfig) -> Unit,
    onFontChange: (FontOption) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onExpressiveColorsChange: (Boolean) -> Unit,
    onFloatingTabBarEnabledChange: (Boolean) -> Unit,
    onHeaderInfoButtonEnabledChange: (Boolean) -> Unit,
    onSharedTransitionsEnabledChange: (Boolean) -> Unit
) {
    val strings = com.etrisad.zenith.i18n.AppStringsHolder.current
    Column(modifier = Modifier) {
        PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.theming))

        ThemeSelector(
            selectedTheme = preferences.themeConfig,
            onThemeChange = onThemeChange,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        FontSelector(
            selectedFont = preferences.fontOption,
            onFontChange = onFontChange,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.dynamicColor),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.dynamicColorDesc),
            checked = preferences.dynamicColor,
            onCheckedChange = onDynamicColorChange,
            icon = Icons.Outlined.Palette,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.expressiveColors),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.expressiveColorsDesc),
            checked = preferences.expressiveColors,
            onCheckedChange = onExpressiveColorsChange,
            icon = Icons.Outlined.Layers,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.layout))

        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.floatingTabBar),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.floatingTabBarDesc),
            checked = preferences.floatingTabBarEnabled,
            onCheckedChange = onFloatingTabBarEnabledChange,
            icon = Icons.Outlined.Flaky,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.headerInfoButton),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.headerInfoButtonDesc),
            checked = preferences.headerInfoButtonEnabled,
            onCheckedChange = onHeaderInfoButtonEnabledChange,
            icon = Icons.Outlined.Info,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.sharedTransitions),
            description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.sharedTransitionsDesc),
            checked = preferences.sharedTransitionsEnabled,
            onCheckedChange = onSharedTransitionsEnabledChange,
            icon = Icons.Outlined.Animation,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )
    }
}

