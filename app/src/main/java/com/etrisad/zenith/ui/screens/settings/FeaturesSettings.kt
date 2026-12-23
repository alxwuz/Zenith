package com.etrisad.zenith.ui.screens.settings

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

@Composable
fun FeaturesSettings(
    preferences: UserPreferences,
    onTotalUsagePillEnabledChange: (Boolean) -> Unit,
    onForegroundNotificationStatusModeChange: (ForegroundNotificationStatusMode) -> Unit,
    onUsageGlimpseEnabledChange: (Boolean) -> Unit,
    onInterceptAudioFocusEnabledChange: (Boolean) -> Unit,
    onBatteryStatsResetEnabledChange: (Boolean) -> Unit,
    onWeeklyInsightEnabledChange: (Boolean) -> Unit,
    onWebsiteAutoTrackingEnabledChange: (Boolean) -> Unit,
    onWebsiteBlockerBlockAdultChange: (Boolean) -> Unit,
    onWebsiteBlockerKeywordsChange: (List<String>) -> Unit,
    onNavigateToLockdown: () -> Unit,
    onNavigateToTamperProtection: () -> Unit,
    onNavigateToPomodoro: () -> Unit,
    onNavigateToReelsShield: () -> Unit = {},
    onNavigateToAppCategories: () -> Unit = {},
    onEditCategories: () -> Unit = {},
) {
    val context = LocalContext.current
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current
    val F = com.etrisad.zenith.i18n.StringKey.Features
    var showKeywordsSheet by remember { mutableStateOf(false) }

    if (showKeywordsSheet) {
        WebsiteBlockerKeywordsBottomSheet(
            initialKeywords = preferences.websiteBlockerKeywords,
            onDismiss = { showKeywordsSheet = false },
            onSave = onWebsiteBlockerKeywordsChange
        )
    }

    Column {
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
        PreferenceCategory(title = strings.t(F.shortVideo))

        SettingsActionItem(
            title = strings.t(F.reelsShield),
            summary = if (preferences.reelsShieldEnabled) {
                strings.t(F.reelsShieldOn, preferences.reelsShieldDailyLimit, preferences.reelsShieldPackages.size)
            } else {
                strings.t(F.reelsShieldOff)
            },
            onClick = onNavigateToReelsShield,
            icon = ZenithIcons.SwapVert,
            shape = RoundedCornerShape(24.dp),
            containerSharedKey = remember { featureContainerSharedKey("reels_shield", AppSharedTransition.ORIGIN_SETTINGS_FEATURES) }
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
        PreferenceCategory(title = strings.t(F.website))

        SettingsToggle(
            title = strings.t(F.autoTrackWebsites),
            description = strings.t(F.autoTrackWebsitesDesc),
            checked = preferences.websiteAutoTrackingEnabled,
            onCheckedChange = onWebsiteAutoTrackingEnabledChange,
            icon = ZenithIcons.Language,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        SettingsToggle(
            title = strings.t(F.blockAdultWebsites),
            description = strings.t(F.blockAdultWebsitesDesc),
            checked = preferences.websiteBlockerBlockAdult,
            onCheckedChange = onWebsiteBlockerBlockAdultChange,
            icon = ZenithIcons.Security,
            shape = RoundedCornerShape(8.dp)
        )

        Spacer(modifier = Modifier.height(4.dp))

        SettingsActionItem(
            title = strings.t(F.blockedKeywords),
            summary = strings.t(F.blockedKeywordsSummary, preferences.websiteBlockerKeywords.size),
            onClick = { showKeywordsSheet = true },
            icon = ZenithIcons.Description,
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

@Composable
fun ForegroundNotificationStatusSelector(
    selectedMode: ForegroundNotificationStatusMode,
    onModeChange: (ForegroundNotificationStatusMode) -> Unit,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
