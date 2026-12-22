package com.etrisad.zenith.ui.screens.settings

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.verticalScrollWithIndicator
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.service.UsageSyncManager
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.util.BackupUtils
import com.etrisad.zenith.worker.BackupManager
import kotlinx.coroutines.launch

@Composable
fun SettingsCategoryScreen(
    category: String,
    preferencesRepository: UserPreferencesRepository,
    navController: NavController,
    innerPadding: PaddingValues,
    onOpenPermissions: () -> Unit,
) {
    val preferences by preferencesRepository.userPreferencesFlow.collectAsState(initial = UserPreferences())
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val app = context.applicationContext as ZenithApplication

    val backupManager = remember { BackupManager(context) }

    var showRestoreSheet by remember { mutableStateOf(false) }
    var showRecordedWebsitesSheet by remember { mutableStateOf(false) }
    var recordedWebsites by remember { mutableStateOf<List<String>>(emptyList()) }
    var backupMetadata by remember { mutableStateOf<BackupUtils.BackupMetadata?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
        onResult = { uri ->
            uri?.let {
                coroutineScope.launch {
                    try {
                        UsageSyncManager(context, app.shieldRepository, app.userPreferencesRepository).syncUsageData()
                    } catch (_: Exception) {}

                    BackupUtils.backupDatabase(context, it).onSuccess {
                        preferencesRepository.setLastBackupTimestamp(System.currentTimeMillis())
                        Toast.makeText(
                            context,
                            AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.backupSuccessful),
                            Toast.LENGTH_SHORT
                        ).show()
                    }.onFailure { e ->
                        Toast.makeText(
                            context,
                            AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.backupFailed, e.message ?: ""),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    )

    val directoryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri ->
            uri?.let {
                context.contentResolver.takePersistableUriPermission(
                    it,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                            android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                coroutineScope.launch {
                    preferencesRepository.setBackupDirectoryUri(it.toString())
                    if (preferences.autoBackupEnabled) {
                        backupManager.scheduleBackup(preferences.backupIntervalHours, it.toString())
                    }
                }
            }
        }
    )

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let {
                coroutineScope.launch {
                    val metadata = BackupUtils.getBackupMetadata(context, it)
                    if (metadata != null) {
                        backupMetadata = metadata
                        pendingRestoreUri = it
                        showRestoreSheet = true
                    } else {
                        Toast.makeText(
                            context,
                            AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.invalidBackup),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    )

    val categoryScrollState = rememberScrollState()

    Box(
        modifier = Modifier
            .fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScrollWithIndicator(categoryScrollState)
                .padding(horizontal = 16.dp)
                .padding(
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 100.dp
                )
        ) {
            when (category.lowercase()) {
                "features" -> FeaturesSettings(
                        preferences = preferences,
                        onForegroundNotificationStatusModeChange = { mode -> coroutineScope.launch { preferencesRepository.setForegroundNotificationStatusMode(mode) } },
                        onSessionUsageOverlayEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setSessionUsageOverlayEnabled(enabled) } },
                        onSessionUsageOverlaySizeChange = { size -> coroutineScope.launch { preferencesRepository.setSessionUsageOverlaySize(size) } },
                        onSessionUsageOverlayOpacityChange = { opacity -> coroutineScope.launch { preferencesRepository.setSessionUsageOverlayOpacity(opacity) } },
                        onMindfulGatewayEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setMindfulGatewayEnabled(enabled) } },
                        onMindfulGatewayDefaultsSave = { maxUses, refreshMinutes, maxEmergencyUses, remindersEnabled, strictModeEnabled, endOverlayEnabled, autoQuitEnabled ->
                            coroutineScope.launch {
                                preferencesRepository.setMindfulGatewayDefaults(
                                    maxUses, refreshMinutes, maxEmergencyUses,
                                    remindersEnabled, strictModeEnabled,
                                    endOverlayEnabled, autoQuitEnabled
                                )
                                app.shieldRepository.applyMindfulGatewayDefaults(
                                    maxUses, refreshMinutes, maxEmergencyUses,
                                    remindersEnabled, strictModeEnabled,
                                    endOverlayEnabled, autoQuitEnabled
                                )
                            }
                        },
                        onEarlyKickEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setEarlyKickEnabled(enabled) } },
                        onInterceptAudioFocusEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setInterceptAudioFocusEnabled(enabled) } },
                        onNavigateToGracePeriod = { navController.navigate(Screen.GracePeriod.route) },
                        onWebsiteAutoTrackingEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setWebsiteAutoTrackingEnabled(enabled) } },
                        onWebsiteBlockerBlockAdultChange = { enabled -> coroutineScope.launch { preferencesRepository.setWebsiteBlockerBlockAdult(enabled) } },
                        onWebsiteBlockerKeywordsChange = { keywords -> coroutineScope.launch { preferencesRepository.setWebsiteBlockerKeywords(keywords) } },
                        onNavigateToLockdown = { navController.navigate(Screen.Lockdown.route) },
                        onNavigateToTamperProtection = { navController.navigate(Screen.TamperProtection.route) },
                        onNavigateToPomodoro = { navController.navigate(Screen.Pomodoro.route) },
                        onNavigateToReelsShield = { navController.navigate(Screen.ReelsShield.route) },
                        onNavigateToAppCategories = { navController.navigate(Screen.AppCategories.route) }
                    )
                    "appearance" -> AppearanceSettings(
                        preferences = preferences,
                        onThemeChange = { theme -> coroutineScope.launch { preferencesRepository.setThemeConfig(theme) } },
                        onFontChange = { font -> coroutineScope.launch { preferencesRepository.setFontOption(font) } },
                        onDynamicColorChange = { enabled -> coroutineScope.launch { preferencesRepository.setDynamicColor(enabled) } },
                        onExpressiveColorsChange = { enabled -> coroutineScope.launch { preferencesRepository.setExpressiveColors(enabled) } },
                        onFloatingTabBarEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setFloatingTabBarEnabled(enabled) } },
                        onHeaderInfoButtonEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setHeaderInfoButtonEnabled(enabled) } },
                        onSharedTransitionsEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setSharedTransitionsEnabled(enabled) } },
                        onHeroGradientBallsChange = { enabled -> coroutineScope.launch { preferencesRepository.setHeroGradientBallsEnabled(enabled) } },
                        onHeroBallsIdleAnimationChange = { enabled -> coroutineScope.launch { preferencesRepository.setHeroBallsIdleAnimationEnabled(enabled) } },
                        onHeroAmbientGlowScaleChange = { scale -> coroutineScope.launch { preferencesRepository.setHeroAmbientGlowScale(scale) } },
                    )
                    "data management" -> DataManagementSettings(
                        preferences = preferences,
                        onAutoBackupEnabledChange = { enabled ->
                            coroutineScope.launch {
                                preferencesRepository.setAutoBackupEnabled(enabled)
                                if (enabled && preferences.backupDirectoryUri.isNotEmpty()) {
                                    backupManager.scheduleBackup(preferences.backupIntervalHours, preferences.backupDirectoryUri)
                                } else {
                                    backupManager.cancelBackup()
                                }
                            }
                        },
                        onPickBackupDirectory = { directoryPickerLauncher.launch(null) },
                        onSetBackupInterval = { hours ->
                            coroutineScope.launch {
                                preferencesRepository.setBackupIntervalHours(hours)
                                if (preferences.autoBackupEnabled && preferences.backupDirectoryUri.isNotEmpty()) {
                                    backupManager.scheduleBackup(hours, preferences.backupDirectoryUri)
                                }
                            }
                        },
                        onBackupNow = {
                            if (preferences.backupDirectoryUri.isNotEmpty()) {
                                backupManager.runBackupNow(preferences.backupDirectoryUri)
                                Toast.makeText(
                            context,
                            AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.backupStarted),
                            Toast.LENGTH_SHORT
                        ).show()
                            }
                        },
                        onBackup = { backupLauncher.launch("zenith_backup_${System.currentTimeMillis()}.db") },
                        onRefreshOnOpenUsageStatsChange = { enabled -> coroutineScope.launch { preferencesRepository.setRefreshOnOpenUsageStats(enabled) } },
                        onRestore = { restoreLauncher.launch(arrayOf("application/octet-stream", "*/*")) }
                    )
                    "privacy" -> PrivacySettings(
                        preferences = preferences,
                        onAppExclusionsChange = { privateApps, usageOnlyApps ->
                            applyAppExclusions(
                                privateApps = privateApps,
                                usageOnlyApps = usageOnlyApps,
                                context = context,
                                preferencesRepository = preferencesRepository,
                                shieldRepository = app.shieldRepository,
                                scope = coroutineScope
                            )
                        },
                        onAccessibilityLimitedModeChange = { enabled ->
                            SharedMonitoringState.accessibilityLimitedMode = enabled
                            coroutineScope.launch { preferencesRepository.setAccessibilityLimitedMode(enabled) }
                        },
                        onAccessibilityRequiredChange = { enabled -> coroutineScope.launch { preferencesRepository.setAccessibilityRequired(enabled) } },
                        onAccessibilityActiveNotificationChange = { enabled -> coroutineScope.launch { preferencesRepository.setAccessibilityActiveNotificationEnabled(enabled) } },
                        onNotificationInterceptionEnabledChange = { enabled ->
                            SharedMonitoringState.notificationInterceptionEnabled = enabled
                            coroutineScope.launch { preferencesRepository.setNotificationInterceptionEnabled(enabled) }
                        },
                        onNotificationExcludedPackagesChange = { pkgs ->
                            val newlyExcluded = pkgs - SharedMonitoringState.notificationExcludedPackages
                            SharedMonitoringState.notificationExcludedPackages = pkgs
                            coroutineScope.launch {
                                preferencesRepository.setNotificationExcludedPackages(pkgs)
                                if (newlyExcluded.isNotEmpty()) {
                                    com.etrisad.zenith.ui.viewmodel.trySave(context) { app.shieldRepository.purgeNotificationData(newlyExcluded) }
                                }
                            }
                        },
                        onStoreInterceptedNotificationContentChange = { enabled ->
                            SharedMonitoringState.storeInterceptedNotificationContent = enabled
                            coroutineScope.launch {
                                preferencesRepository.setStoreInterceptedNotificationContent(enabled)
                                if (!enabled) {
                                    app.shieldRepository.scrubInterceptedNotificationContent()
                                }
                            }
                        },
                        onManageRecordedWebsites = {
                            showRecordedWebsitesSheet = true
                            coroutineScope.launch {
                                recordedWebsites = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                    runCatching { app.shieldRepository.getWebsiteDomains() }
                                        .getOrDefault(emptyList())
                                }
                            }
                        },
                    )
                }
            }

        if (showRestoreSheet && backupMetadata != null && pendingRestoreUri != null) {
            com.etrisad.zenith.ui.components.RestoreConfirmationBottomSheet(
                preferences = preferences,
                metadata = backupMetadata!!,
                onDismiss = {
                    showRestoreSheet = false
                    backupMetadata = null
                    pendingRestoreUri = null
                },
                onConfirm = {
                    // A restore replaces every shield and turns Lockdown off, so it waits until Lockdown ends.
                    if (preferences.isInLockdown()) {
                        Toast.makeText(context, AppStringsHolder.current.t(StringKey.Text.backupsCanOnlyBeRestoredOutside), Toast.LENGTH_SHORT).show()
                        showRestoreSheet = false
                        return@RestoreConfirmationBottomSheet
                    }
                    coroutineScope.launch {
                        val currentBackupUri = preferences.backupDirectoryUri
                        val currentBackupInterval = preferences.backupIntervalHours
                        val currentAutoBackupEnabled = preferences.autoBackupEnabled

                        BackupUtils.restoreDatabase(context, pendingRestoreUri!!).onSuccess {
                            preferencesRepository.setBackupDirectoryUri(currentBackupUri)
                            preferencesRepository.setBackupIntervalHours(currentBackupInterval)
                            preferencesRepository.setAutoBackupEnabled(currentAutoBackupEnabled)

                            if (currentAutoBackupEnabled && currentBackupUri.isNotEmpty()) {
                                backupManager.scheduleBackup(currentBackupInterval, currentBackupUri)
                            }

                            Toast.makeText(
                                context,
                                AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.restoreSuccessful),
                                Toast.LENGTH_LONG
                            ).show()
                            BackupUtils.restartApp(context)
                        }.onFailure { e ->
                            Toast.makeText(
                                context,
                                AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Hub.restoreFailed, e.message ?: ""),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    showRestoreSheet = false
                }
            )
        }

        if (showRecordedWebsitesSheet) {
            RecordedWebsitesBottomSheet(
                domains = recordedWebsites,
                onDismiss = { showRecordedWebsitesSheet = false },
                onDelete = { domain ->
                    coroutineScope.launch {
                        runCatching { app.shieldRepository.deleteWebsiteDomain(domain) }
                        recordedWebsites = recordedWebsites - domain
                    }
                }
            )
        }
    }
}
