package com.etrisad.zenith.ui.screens.settings

import androidx.compose.runtime.Composable
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey

@Composable
fun NotificationExcludedAppsBottomSheet(
    initialExcluded: Set<String>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit
) = WhitelistBottomSheet(
    initialWhitelisted = initialExcluded,
    onDismiss = onDismiss,
    onSave = onSave,
    title = AppStringsHolder.current.t(StringKey.General.excludeNotifications),
    subtitle = AppStringsHolder.current.t(StringKey.General.notificationsFromSelectedApps),
    autoSelectSystemApps = false
)
