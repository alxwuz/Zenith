package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterExitState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.manager.GitHubUpdateManager
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.CategorySettingsBottomSheet
import com.etrisad.zenith.ui.components.LocalSharedTransitionAnimationScope
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.settingsCategoryContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize
import com.etrisad.zenith.data.remote.model.GitHubRelease
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.service.UsageSyncManager
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.viewmodel.FocusViewModel
import com.etrisad.zenith.ui.viewmodel.FocusViewModelFactory
import com.etrisad.zenith.util.BackupUtils
import com.etrisad.zenith.worker.BackupManager
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@Composable
fun SettingsCategoryScreen(
    category: String,
    preferencesRepository: UserPreferencesRepository,
    navController: NavController,
    innerPadding: PaddingValues,
    performanceBackInterceptor: MutableState<() -> Boolean> = remember { mutableStateOf({ false }) }
) {
    val preferences by preferencesRepository.userPreferencesFlow.collectAsState(initial = UserPreferences())
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val app = context.applicationContext as ZenithApplication

    val backupManager = remember { BackupManager(context) }
    val updateManager = remember { GitHubUpdateManager(context) }

    var showUpdateSheet by remember { mutableStateOf(false) }
    var showWhatsNewSheet by remember { mutableStateOf(false) }
    var whatsNewRelease by remember { mutableStateOf<GitHubRelease?>(null) }
    var showRestoreSheet by remember { mutableStateOf(false) }
    var showCategorySettingsSheet by remember { mutableStateOf(false) }
    var showRecordedWebsitesSheet by remember { mutableStateOf(false) }
    var recordedWebsites by remember { mutableStateOf<List<String>>(emptyList()) }
    var latestRelease by remember { mutableStateOf<GitHubRelease?>(null) }
    var backupMetadata by remember { mutableStateOf<BackupUtils.BackupMetadata?>(null) }
    var pendingRestoreUri by remember { mutableStateOf<android.net.Uri?>(null) }

    val goalCount by produceState(initialValue = 0) {
        app.shieldRepository.allShields.collect { shields ->
            value = shields.count { it.type == FocusType.GOAL }
        }
    }

    val focusViewModel: FocusViewModel = viewModel(
        factory = FocusViewModelFactory(
            context = context,
            shieldRepository = app.shieldRepository,
            preferencesRepository = preferencesRepository
        )
    )

    val focusUiState by focusViewModel.uiState.collectAsState()

    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream"),
        onResult = { uri ->
            uri?.let {
                coroutineScope.launch {
                    try {
                        UsageSyncManager(context, app.shieldRepository, app.userPreferencesRepository).syncUsageData(force = true)
                    } catch (_: Exception) {}

                    BackupUtils.backupDatabase(context, it).onSuccess {
                        preferencesRepository.setLastBackupTimestamp(System.currentTimeMillis())
                        Toast.makeText(
                            context,
                            com.etrisad.zenith.i18n.BaseStrings.english(com.etrisad.zenith.i18n.StringKey.Hub.backupSuccessful),
                            Toast.LENGTH_SHORT
                        ).show()
                    }.onFailure { e ->
                        Toast.makeText(
                            context,
                            String.format(
                                com.etrisad.zenith.i18n.BaseStrings.english(com.etrisad.zenith.i18n.StringKey.Hub.backupFailed),
                                e.message ?: ""
                            ),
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
                            com.etrisad.zenith.i18n.BaseStrings.english(com.etrisad.zenith.i18n.StringKey.Hub.invalidBackup),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    )

    val performanceApplyAction = remember { mutableStateOf<() -> Unit>({}) }
    var perfSelectedLevel by remember(preferences.performanceLevel) { mutableStateOf(preferences.performanceLevel) }
    var perfBackPressedOnce by remember { mutableStateOf(false) }

    if (category.lowercase() == "performance") {
        val hasPerfUnsavedChanges = perfSelectedLevel != preferences.performanceLevel

        LaunchedEffect(perfSelectedLevel) {
            if (hasPerfUnsavedChanges) perfBackPressedOnce = false
        }

        LaunchedEffect(hasPerfUnsavedChanges) {
            performanceBackInterceptor.value = {
                if (hasPerfUnsavedChanges) {
                    if (perfBackPressedOnce) {
                        perfBackPressedOnce = false
                        false
                    } else {
                        perfBackPressedOnce = true
                        Toast.makeText(context, "Apply settings first before leaving", Toast.LENGTH_SHORT).show()
                        true
                    }
                } else {
                    false
                }
            }
        }

        BackHandler(enabled = hasPerfUnsavedChanges) {
            if (perfBackPressedOnce) {
                perfBackPressedOnce = false
                navController.popBackStack()
            } else {
                perfBackPressedOnce = true
                Toast.makeText(context, "Apply settings first before leaving", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val categoryScrollState = rememberScrollState()

    val animScope = LocalSharedTransitionAnimationScope.current
    val isExiting = animScope?.transition?.targetState == EnterExitState.PostExit
    val categorySharedKey = remember(category) {
        settingsCategoryContainerSharedKey(category.lowercase())
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(if (isExiting) -1f else 1f)
            .appSharedBounds(
                key = categorySharedKey,
                zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                animatePlaceholderSize = false,
                enter = AppSharedTransition.containerEnter,
                exit = AppSharedTransition.containerExit
            )
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .sharedSkipToLookaheadSize()
                .verticalScroll(categoryScrollState)
                .padding(horizontal = 16.dp)
                .padding(
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 100.dp
                )
        ) {
            when (category.lowercase()) {
                "features" -> FeaturesSettings(
                        preferences = preferences,
                        onTotalUsagePillEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setTotalUsagePillEnabled(enabled) } },
                        onForegroundNotificationStatusModeChange = { mode -> coroutineScope.launch { preferencesRepository.setForegroundNotificationStatusMode(mode) } },
                        onSessionUsageOverlayEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setSessionUsageOverlayEnabled(enabled) } },
                        onSessionUsageOverlaySizeChange = { size -> coroutineScope.launch { preferencesRepository.setSessionUsageOverlaySize(size) } },
                        onSessionUsageOverlayOpacityChange = { opacity -> coroutineScope.launch { preferencesRepository.setSessionUsageOverlayOpacity(opacity) } },
                        onUsageGlimpseEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setUsageGlimpseEnabled(enabled) } },
                        onMindfulGatewayEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setMindfulGatewayEnabled(enabled) } },
                        onMindfulGatewayDefaultsSave = { maxUses, refreshMinutes, maxEmergencyUses, remindersEnabled, strictModeEnabled, pausePointEnabled, endOverlayEnabled, autoQuitEnabled ->
                            coroutineScope.launch {
                                preferencesRepository.setMindfulGatewayDefaults(
                                    maxUses, refreshMinutes, maxEmergencyUses,
                                    remindersEnabled, strictModeEnabled,
                                    pausePointEnabled, endOverlayEnabled, autoQuitEnabled
                                )
                                app.shieldRepository.applyMindfulGatewayDefaults(
                                    maxUses, refreshMinutes, maxEmergencyUses,
                                    remindersEnabled, strictModeEnabled,
                                    pausePointEnabled, endOverlayEnabled, autoQuitEnabled
                                )
                            }
                        },
                        onEarlyKickEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setEarlyKickEnabled(enabled) } },
                        onInterceptAudioFocusEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setInterceptAudioFocusEnabled(enabled) } },
                        onBatteryStatsResetEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setBatteryStatsResetEnabled(enabled) } },
                        onWeeklyInsightEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setWeeklyInsightEnabled(enabled) } },
                        onTrendMilestoneEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setTrendMilestoneEnabled(enabled) } },
                        onIncentiveLockEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setIncentiveLockEnabled(enabled) } },
                        onIncentiveLockDisableRequest = { coroutineScope.launch { preferencesRepository.setIncentiveLockDisableRequestTimestamp(System.currentTimeMillis()) } },
                        onIncentiveLockCancelDisableRequest = { coroutineScope.launch { preferencesRepository.setIncentiveLockDisableRequestTimestamp(0L) } },
                        onNavigateToGracePeriod = { navController.navigate(Screen.GracePeriod.createRoute(AppSharedTransition.ORIGIN_SETTINGS_FEATURES)) },
                        onWebsiteAutoTrackingEnabledChange = { enabled -> coroutineScope.launch { preferencesRepository.setWebsiteAutoTrackingEnabled(enabled) } },
                        onWebsiteBlockerBlockAdultChange = { enabled -> coroutineScope.launch { preferencesRepository.setWebsiteBlockerBlockAdult(enabled) } },
                        onWebsiteBlockerKeywordsChange = { keywords -> coroutineScope.launch { preferencesRepository.setWebsiteBlockerKeywords(keywords) } },
                        onNavigateToLockdown = { navController.navigate(Screen.Lockdown.createRoute(AppSharedTransition.ORIGIN_SETTINGS_FEATURES)) },
                        onNavigateToTamperProtection = { navController.navigate(Screen.TamperProtection.createRoute(AppSharedTransition.ORIGIN_SETTINGS_FEATURES)) },
                        onNavigateToPomodoro = { navController.navigate(Screen.Pomodoro.createRoute(AppSharedTransition.ORIGIN_SETTINGS_FEATURES)) },
                        onNavigateToPausePoint = { navController.navigate(Screen.PausePoint.createRoute(AppSharedTransition.ORIGIN_SETTINGS_FEATURES)) },
                        onNavigateToReelsShield = { navController.navigate(Screen.ReelsShield.createRoute(AppSharedTransition.ORIGIN_SETTINGS_FEATURES)) },
                        onNavigateToAppCategories = { navController.navigate(Screen.AppCategories.createRoute(AppSharedTransition.ORIGIN_SETTINGS_FEATURES)) },
                        onEditCategories = { showCategorySettingsSheet = true },
                        goalCount = goalCount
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
                        onAnimationDurationScaleChange = { scale -> coroutineScope.launch { preferencesRepository.setAnimationDurationScale(scale) } },
                        onHeroGradientBallsChange = { enabled -> coroutineScope.launch { preferencesRepository.setHeroGradientBallsEnabled(enabled) } },
                        onHeroBallsIdleAnimationChange = { enabled -> coroutineScope.launch { preferencesRepository.setHeroBallsIdleAnimationEnabled(enabled) } },
                        onHeroAmbientGlowScaleChange = { scale -> coroutineScope.launch { preferencesRepository.setHeroAmbientGlowScale(scale) } },
                        onNavigateToGSFlexCustomizer = { navController.navigate(Screen.GSFlexCustomizer.createRoute(AppSharedTransition.ORIGIN_SETTINGS_APPEARANCE)) },
                        onNavigateToOverlayAppearance = { navController.navigate(Screen.OverlayAppearance.createRoute(AppSharedTransition.ORIGIN_SETTINGS_APPEARANCE)) },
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
                            com.etrisad.zenith.i18n.BaseStrings.english(com.etrisad.zenith.i18n.StringKey.Hub.backupStarted),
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
                                preferencesRepository = preferencesRepository,
                                shieldRepository = app.shieldRepository,
                                scope = coroutineScope,
                                context = app
                            )
                        },
                        onAccessibilityLimitedModeChange = { enabled ->
                            SharedMonitoringState.accessibilityLimitedMode = enabled
                            coroutineScope.launch { preferencesRepository.setAccessibilityLimitedMode(enabled) }
                        },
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
                                    app.shieldRepository.purgeNotificationData(newlyExcluded)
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
                    "performance" -> {
                        PerformanceSettings(
                            preferences = preferences,
                            selectedLevel = perfSelectedLevel,
                            onSelectLevel = { level -> perfSelectedLevel = level },
                            preferencesRepository = preferencesRepository,
                            coroutineScope = coroutineScope,
                            onDisableTrackingAtUnusedHoursChange = { enabled -> coroutineScope.launch { preferencesRepository.setDisableTrackingAtUnusedHours(enabled) } },
                            onDisableTrackingStartHourChange = { hour -> coroutineScope.launch { preferencesRepository.setDisableTrackingStartHour(hour) } },
                            onDisableTrackingEndHourChange = { hour -> coroutineScope.launch { preferencesRepository.setDisableTrackingEndHour(hour) } },
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        PerformanceTuningPanel(
                            preferences = preferences,
                            selectedLevel = perfSelectedLevel,
                            onSelectedLevelChange = { perfSelectedLevel = it },
                            onApplyCustomSettings = { config ->
                                coroutineScope.launch {
                                    preferencesRepository.applyPerformanceSettings(config)
                                }
                            },
                            onSetPerformanceLevel = { level ->
                                coroutineScope.launch {
                                    preferencesRepository.setPerformanceLevel(level)
                                }
                            },
                            onRegisterApplyAction = { action -> performanceApplyAction.value = action },
                            onResetPerfMonDelays = { coroutineScope.launch { preferencesRepository.resetPerfMonDelays() } },
                            onAccessibilityRequiredChange = { required -> coroutineScope.launch { preferencesRepository.setAccessibilityRequired(required) } },
                            preferencesRepository = preferencesRepository,
                        )
                    }
                }
            }

        if (category.lowercase() == "performance") {
            ExtendedFloatingActionButton(
                onClick = { performanceApplyAction.value.invoke() },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(
                        bottom = innerPadding.calculateBottomPadding() + 24.dp,
                        end = 24.dp
                    ),
                icon = { ZenithIcon(ZenithIcons.Check, contentDescription = null) },
                text = { Text("Apply Settings") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        }

        if (showWhatsNewSheet && whatsNewRelease != null) {
            val isDarkWhatsNew = when (preferences.themeConfig) {
                com.etrisad.zenith.data.preferences.ThemeConfig.FOLLOW_SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
            }
            com.etrisad.zenith.ui.components.UpdateBottomSheet(
                release = whatsNewRelease!!,
                useExpressiveColors = preferences.expressiveColors,
                isDark = isDarkWhatsNew,
                isWhatsNew = true,
                onDismiss = { showWhatsNewSheet = false },
                onUpdate = {}
            )
        }

        if (showUpdateSheet && latestRelease != null) {
            val isDark = when (preferences.themeConfig) {
                com.etrisad.zenith.data.preferences.ThemeConfig.FOLLOW_SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
                com.etrisad.zenith.data.preferences.ThemeConfig.LIGHT -> false
                com.etrisad.zenith.data.preferences.ThemeConfig.DARK -> true
            }
            com.etrisad.zenith.ui.components.UpdateBottomSheet(
                release = latestRelease!!,
                useExpressiveColors = preferences.expressiveColors,
                isDark = isDark,
                onDismiss = { showUpdateSheet = false },
                onUpdate = {
                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, latestRelease!!.htmlUrl.toUri())
                    context.startActivity(intent)
                    showUpdateSheet = false
                }
            )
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
                                com.etrisad.zenith.i18n.BaseStrings.english(com.etrisad.zenith.i18n.StringKey.Hub.restoreSuccessful),
                                Toast.LENGTH_LONG
                            ).show()
                            BackupUtils.restartApp(context)
                        }.onFailure { e ->
                            Toast.makeText(
                                context,
                                String.format(
                                    com.etrisad.zenith.i18n.BaseStrings.english(com.etrisad.zenith.i18n.StringKey.Hub.restoreFailed),
                                    e.message ?: ""
                                ),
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
        if (showCategorySettingsSheet) {
            CategorySettingsBottomSheet(
                existingCategory = null,
                onDismiss = { showCategorySettingsSheet = false },
                onSave = { name, description, iconKey, colorArgb ->
                    showCategorySettingsSheet = false
                },
                onDelete = null
            )
        }
    }
}
