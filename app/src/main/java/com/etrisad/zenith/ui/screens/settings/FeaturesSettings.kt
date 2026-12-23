package com.etrisad.zenith.ui.screens.settings

import com.etrisad.zenith.ui.components.frostCard
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.ForegroundNotificationStatusMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.featureContainerSharedKey
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import android.annotation.SuppressLint
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.etrisad.zenith.data.preferences.AodMode

@Composable
fun FeaturesSettings(
    preferences: UserPreferences,
    onTotalUsagePillEnabledChange: (Boolean) -> Unit,
    onForegroundNotificationStatusModeChange: (ForegroundNotificationStatusMode) -> Unit,
    onUsageGlimpseEnabledChange: (Boolean) -> Unit,
    onInterceptAudioFocusEnabledChange: (Boolean) -> Unit,
    onBatteryStatsResetEnabledChange: (Boolean) -> Unit,
    onWeeklyInsightEnabledChange: (Boolean) -> Unit,
    onAodModeChange: (AodMode) -> Unit,
    onNavigateToLockdown: () -> Unit,
    onNavigateToTamperProtection: () -> Unit,
    onNavigateToPomodoro: () -> Unit,
    onNavigateToAppCategories: () -> Unit = {},
    onEditCategories: () -> Unit = {},
) {
    val context = LocalContext.current
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current
    val F = com.etrisad.zenith.i18n.StringKey.Features

    Column {
        PreferenceCategory(title = "Always-on screen")
        AodSettings(preferences.aodMode, onAodModeChange)

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.overlays))

        SettingsToggle(
            title = strings.t(F.totalUsagePill),
            description = strings.t(F.totalUsagePillDesc),
            checked = preferences.totalUsagePillEnabled,
            onCheckedChange = onTotalUsagePillEnabledChange,
            icon = ZenithIcons.Public,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        SettingsToggle(
            title = strings.t(F.usageGlimpse),
            description = strings.t(F.usageGlimpseDesc),
            checked = preferences.usageGlimpseEnabled,
            onCheckedChange = onUsageGlimpseEnabledChange,
            icon = ZenithIcons.Visibility,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.notifications))

        ForegroundNotificationStatusSelector(
            selectedMode = preferences.foregroundNotificationStatusMode,
            onModeChange = onForegroundNotificationStatusModeChange,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(F.weeklyInsight),
            description = strings.t(F.weeklyInsightDesc),
            checked = preferences.weeklyInsightEnabled,
            onCheckedChange = onWeeklyInsightEnabledChange,
            icon = ZenithIcons.Assessment,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.entryControl))

        SettingsActionItem(
            title = strings.t(F.pomodoro),
            summary = strings.t(F.pomodoroDesc),
            onClick = onNavigateToPomodoro,
            icon = ZenithIcons.Visibility,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
            containerSharedKey = remember { featureContainerSharedKey("pomodoro", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsActionItem(
            title = strings.t(F.lockdown),
            summary = if (preferences.lockdownEnabled && preferences.isInLockdown()) strings.t(F.lockdownRestricted)
            else strings.t(F.lockdownDesc),
            onClick = onNavigateToLockdown,
            icon = ZenithIcons.Lock,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
            containerSharedKey = remember { featureContainerSharedKey("lockdown", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.protection))

        SettingsActionItem(
            title = strings.t(F.tamperProtection),
            summary = if (preferences.tamperProtectionEnabled) strings.t(F.tamperProtectionOn)
            else strings.t(F.tamperProtectionOff),
            onClick = onNavigateToTamperProtection,
            icon = ZenithIcons.AdminPanelSettings,
            shape = RoundedCornerShape(24.dp),
            containerSharedKey = remember { featureContainerSharedKey("tamper_protection", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.triggers))

        SettingsToggle(
            title = strings.t(F.pauseMedia),
            description = strings.t(F.pauseMediaDesc),
            checked = preferences.interceptAudioFocusEnabled,
            onCheckedChange = onInterceptAudioFocusEnabledChange,
            icon = ZenithIcons.MusicNote,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))
        SettingsToggle(
            title = strings.t(F.batteryReset),
            description = strings.t(F.batteryResetDesc),
            checked = preferences.batteryStatsResetEnabled,
            onCheckedChange = onBatteryStatsResetEnabledChange,
            icon = ZenithIcons.BatteryChargingFull,
            shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))
        PreferenceCategory(title = strings.t(F.usageTracking))

        SettingsActionItem(
            title = strings.t(F.appCategories),
            summary = if (preferences.appCategories.isEmpty()) {
                strings.t(F.appCategoriesEmpty)
            } else {
                strings.t(F.appCategoriesCount, preferences.appCategories.size)
            },
            onClick = onNavigateToAppCategories,
            icon = ZenithIcons.Label,
            shape = RoundedCornerShape(24.dp),
            containerSharedKey = remember { featureContainerSharedKey("app_categories", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
        )
    }
}

/** When the always-on screen shows, a way to see it now, and the one permission newer phones ask for. */
@Composable
private fun AodSettings(mode: AodMode, onModeChange: (AodMode) -> Unit) {
    val context = LocalContext.current
    val manager = remember { context.getSystemService(android.app.NotificationManager::class.java) }
    var mayOpen by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        mayOpen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE || manager.canUseFullScreenIntent()
        onPauseOrDispose { }
    }
    val needsPermission = mode != AodMode.OFF && !mayOpen
    Card(
        Modifier.fillMaxWidth().frostCard(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                when (mode) {
                    AodMode.OFF -> "Shows the time, your day or your Pomodoro on a black screen while the phone is locked."
                    AodMode.POMODORO -> "Shows when the phone locks while a Pomodoro runs."
                    AodMode.ALWAYS -> "Shows every time the phone locks. It uses extra battery, so it stays off at bedtime, in battery saver and below 15 %."
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(16.dp))
            val options = listOf(AodMode.OFF to "Off", AodMode.POMODORO to "Pomodoro", AodMode.ALWAYS to "Always")
            ZenithToggleButtonGroup(
                options = options.map { ZenithToggleOption(text = it.second) },
                selectedIndices = setOf(options.indexOfFirst { it.first == mode }),
                onToggle = { index -> onModeChange(options[index].first) },
                size = ZenithButtonSize.Medium,
                isInsideContainer = true
            )
        }
    }
    if (needsPermission) {
        Spacer(Modifier.height(4.dp))
        SettingsActionItem(
            title = "Allow it on the lock screen",
            summary = "Your phone needs you to allow full screen notifications for Zenith",
            onClick = {
                @SuppressLint("InlinedApi") // only shown on Android 14 and newer
                val page = android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, android.net.Uri.parse("package:${context.packageName}"))
                try { context.startActivity(page) } catch (_: Exception) {}
            },
            icon = ZenithIcons.Lock,
            shape = RoundedCornerShape(8.dp)
        )
    }
    Spacer(Modifier.height(4.dp))
    SettingsActionItem(
        title = "Show it now",
        summary = "Tap to close, swipe up or down for brightness",
        onClick = { com.etrisad.zenith.service.AodActivity.openByHand(context) },
        icon = ZenithIcons.Smartphone,
        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    )
}

@Composable
fun ForegroundNotificationStatusSelector(
    selectedMode: ForegroundNotificationStatusMode,
    onModeChange: (ForegroundNotificationStatusMode) -> Unit,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    Card(
        modifier = Modifier.fillMaxWidth().frostCard(shape),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(
                            MaterialTheme.colorScheme.primaryContainer,
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    ZenithIcon(
                        symbol = ZenithIcons.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Status Notification",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold
                    )
                    Text(
                        text = "Choose what Zenith shows while monitoring is active",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val modeOptions = listOf(
                ForegroundNotificationStatusMode.DAILY_USAGE to "Usage",
                ForegroundNotificationStatusMode.ACTIVE_FOCUS to "Focus",
                ForegroundNotificationStatusMode.DEFAULT to "Default"
            )

            ZenithToggleButtonGroup(
                options = modeOptions.map { ZenithToggleOption(text = it.second) },
                selectedIndices = setOf(modeOptions.indexOfFirst { it.first == selectedMode }.coerceAtLeast(0)),
                onToggle = { index -> onModeChange(modeOptions[index].first) },
                size = ZenithButtonSize.Medium,
                isInsideContainer = true
            )
        }
    }
}
