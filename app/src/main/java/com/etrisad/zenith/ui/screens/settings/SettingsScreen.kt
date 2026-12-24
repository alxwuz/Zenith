package com.etrisad.zenith.ui.screens.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.etrisad.zenith.BuildConfig
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.manager.GitHubUpdateManager
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.preferences.ThemeConfig
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.remote.model.GitHubRelease
import com.etrisad.zenith.ui.components.settingsCategoryContainerSharedKey
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.util.DiagnosticReportUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.etrisad.zenith.service.WeakerRules
import com.etrisad.zenith.ui.components.overlay.minuteOfDay
import com.etrisad.zenith.ui.components.rememberWeakerGate
import com.etrisad.zenith.ui.icons.ZenithIcons

@Composable
fun SettingsScreen(
    preferencesRepository: UserPreferencesRepository,
    innerPadding: PaddingValues,
    navController: NavController,
    onOpenPermissions: () -> Unit,
    permissionsMissing: Boolean = false,
) {
    val preferences by preferencesRepository.userPreferencesFlow.collectAsState(initial = UserPreferences())
    val strings = com.etrisad.zenith.i18n.LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext as ZenithApplication
    
    val gate = rememberWeakerGate()
    val updateManager = remember { GitHubUpdateManager(context) }
    var checkingForUpdate by remember { mutableStateOf(false) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var showChangelogSheet by remember { mutableStateOf(false) }
    var latestRelease by remember { mutableStateOf<GitHubRelease?>(null) }
    var allReleases by remember { mutableStateOf<List<GitHubRelease>>(emptyList()) }
    var showWhitelistSheet by remember { mutableStateOf(false) }
    var showAppExclusionsSheet by remember { mutableStateOf(false) }
    var showDiagnosticSheet by remember { mutableStateOf(false) }
    var diagnosticTargetUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var diagnosticDisplayName by remember { mutableStateOf<String?>(null) }
    var diagnosticExporting by remember { mutableStateOf(false) }
    var diagnosticError by remember { mutableStateOf<String?>(null) }
    var diagnosticSuccess by remember { mutableStateOf(false) }
    var diagnosticUnderstood by remember { mutableStateOf(false) }

    val diagnosticFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
        onResult = { uri ->
            uri?.let {
                diagnosticTargetUri = it
                diagnosticDisplayName = DiagnosticReportUtils.getDisplayName(context, it) ?: "diagnostic.zip"
                diagnosticError = null
                diagnosticSuccess = false
            }
        }
    )

    LaunchedEffect(Unit) {
        if (BuildConfig.SHOW_UPDATES && preferences.checkUpdateOnStart) {
            coroutineScope.launch {
                when (val result = updateManager.checkForUpdates()) {
                    is GitHubUpdateManager.UpdateResult.NewUpdate -> {
                        latestRelease = result.release
                    }
                    else -> {}
                }
            }
        }
    }

    val onCheckForUpdate: () -> Unit = {
        if (BuildConfig.SHOW_UPDATES && !checkingForUpdate) {
            coroutineScope.launch {
                checkingForUpdate = true
                when (val result = updateManager.checkForUpdates()) {
                    is GitHubUpdateManager.UpdateResult.NewUpdate -> {
                        latestRelease = result.release
                        showUpdateSheet = true
                    }
                    is GitHubUpdateManager.UpdateResult.NoUpdate -> {
                        Toast.makeText(context, strings.t(com.etrisad.zenith.i18n.StringKey.Hub.upToDate), Toast.LENGTH_SHORT).show()
                    }
                    is GitHubUpdateManager.UpdateResult.Error -> {
                        Toast.makeText(
                            context,
                            strings.t(com.etrisad.zenith.i18n.StringKey.Hub.updateFailed, result.message),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                checkingForUpdate = false
            }
        }
    }

    val onViewChangelog: () -> Unit = {
        if (BuildConfig.SHOW_UPDATES) {
            coroutineScope.launch {
                val releases = updateManager.fetchAllReleases()
                if (!releases.isNullOrEmpty()) {
                    allReleases = releases
                    showChangelogSheet = true
                } else if (releases != null) {
                    Toast.makeText(context, strings.t(com.etrisad.zenith.i18n.StringKey.Hub.noUpdateNotes), Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, strings.t(com.etrisad.zenith.i18n.StringKey.Hub.changelogFailed), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + 34.dp,
                bottom = innerPadding.calculateBottomPadding() + 100.dp
            )
        ) {
            item {
                latestRelease?.let { release ->
                    SettingsActionItem(
                        title = "Update available",
                        summary = "Version ${release.tagName.removePrefix("v")} is ready",
                        onClick = { showUpdateSheet = true },
                        icon = ZenithIcons.Update,
                        shape = RoundedCornerShape(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            item {
                GeneralSettings(
                    preferences = preferences,
                    onSetTarget = { minutes, blocks ->
                        gate.change(WeakerRules.weakensTarget(preferences, minutes, blocks), "Make your daily target weaker?") {
                            coroutineScope.launch { preferencesRepository.setScreenTimeTarget(minutes, blocks) }
                        }
                    },
                    onSetEmergencyRecharge = { minutes ->
                        gate.change(WeakerRules.weakensRecharge(preferences.emergencyRechargeDurationMinutes, minutes), "Get emergency uses back faster?") {
                            coroutineScope.launch { preferencesRepository.setEmergencyRechargeDuration(minutes) }
                        }
                    },
                    onSetDayStartTime = { hour, minute ->
                        gate.refuseOr(
                            WeakerRules.startsNewDay(preferences.dayStartHour * 60 + preferences.dayStartMinute, hour * 60 + minute, minuteOfDay()),
                            onRefused = { Toast.makeText(context, "That would start a new day right now. Try again later today.", Toast.LENGTH_LONG).show() }
                        ) {
                            gate.change(hour != preferences.dayStartHour || minute != preferences.dayStartMinute, "Move the start of your day?") {
                                coroutineScope.launch { preferencesRepository.setDayStartTime(hour, minute) }
                            }
                        }
                    },
                    onSetBlockingMode = { mode ->
                        gate.change(mode == BlockingMode.BLACKLIST && preferences.blockingMode != mode, "Block only the apps you pick?") {
                            coroutineScope.launch { preferencesRepository.setBlockingMode(mode) }
                        }
                    },
                    onShowWhitelistSheetChange = { showWhitelistSheet = it },
                    onShowAppExclusionsSheetChange = { showAppExclusionsSheet = it },
                    onOpenPermissions = onOpenPermissions,
                    permissionsMissing = permissionsMissing
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.theming))
                val hasWallpaperColours = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
                ThemeSelector(
                    selectedTheme = preferences.themeConfig,
                    onThemeChange = { theme -> coroutineScope.launch { preferencesRepository.setThemeConfig(theme) } },
                    shape = if (hasWallpaperColours) RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp) else RoundedCornerShape(24.dp)
                )
                if (hasWallpaperColours) {
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsToggle(
                        title = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.dynamicColor),
                        description = strings.t(com.etrisad.zenith.i18n.StringKey.Appearance.dynamicColorDesc),
                        checked = preferences.dynamicColor,
                        onCheckedChange = { enabled -> coroutineScope.launch { preferencesRepository.setDynamicColor(enabled) } },
                        icon = ZenithIcons.Palette,
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                PreferenceCategory(title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.categories))

                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.features),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.featuresSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("Features")) },
                    icon = ZenithIcons.AutoFixHigh,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                    containerSharedKey = remember { settingsCategoryContainerSharedKey("features") }
                )
                
                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.privacy),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.privacySummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("Privacy")) },
                    icon = ZenithIcons.Security,
                    shape = RoundedCornerShape(8.dp),
                    containerSharedKey = remember { settingsCategoryContainerSharedKey("privacy") }
                )

                Spacer(modifier = Modifier.height(4.dp))
                SettingsActionItem(
                    title = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.data),
                    summary = strings.t(com.etrisad.zenith.i18n.StringKey.Hub.dataSummary),
                    onClick = { navController.navigate(Screen.SettingsCategory.createRoute("Data Management")) },
                    icon = ZenithIcons.Storage,
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                    containerSharedKey = remember { settingsCategoryContainerSharedKey("data management") }
                )

            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
                AboutSettings(
                    checkUpdateOnStart = preferences.checkUpdateOnStart,
                    onCheckUpdateOnStartChange = { enabled -> coroutineScope.launch { preferencesRepository.setCheckUpdateOnStart(enabled) } },
                    isCheckingForUpdate = checkingForUpdate,
                    onCheckForUpdate = onCheckForUpdate,
                    onViewChangelog = onViewChangelog,
                    onExportDiagnostics = {
                        diagnosticError = null
                        diagnosticSuccess = false
                        diagnosticExporting = false
                        showDiagnosticSheet = true
                    },
                )
            }
        }
    }

    if (showUpdateSheet && latestRelease != null) {
        val isDark = when (preferences.themeConfig) {
            ThemeConfig.FOLLOW_SYSTEM -> isSystemInDarkTheme()
            ThemeConfig.LIGHT -> false
            ThemeConfig.DARK -> true
        }
        com.etrisad.zenith.ui.components.UpdateBottomSheet(
            release = latestRelease!!,
            isDark = isDark,
            onDismiss = { showUpdateSheet = false },
            onUpdate = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(latestRelease!!.htmlUrl))
                context.startActivity(intent)
                showUpdateSheet = false
            }
        )
    }

    if (showChangelogSheet && allReleases.isNotEmpty()) {
        val isDark = when (preferences.themeConfig) {
            ThemeConfig.FOLLOW_SYSTEM -> isSystemInDarkTheme()
            ThemeConfig.LIGHT -> false
            ThemeConfig.DARK -> true
        }
        com.etrisad.zenith.ui.components.ChangelogBottomSheet(
            releases = allReleases,
            isDark = isDark,
            title = "Changelog History",
            subtitle = "All release versions and updates",
            onDismiss = { showChangelogSheet = false }
        )
    }

    if (showWhitelistSheet) {
        val isBlacklist = preferences.blockingMode == BlockingMode.BLACKLIST
        WhitelistBottomSheet(
            initialWhitelisted = if (isBlacklist) preferences.blacklistedPackages else preferences.whitelistedPackages,
            title = if (isBlacklist) "Blocked Apps" else "Apps that skip limits",
            subtitle = if (isBlacklist) "These apps can be closed, and so can every app with its own limit or schedule."
                       else "Still counted in stats, but never closed.",
            autoSelectSystemApps = !isBlacklist,
            onDismiss = { showWhitelistSheet = false },
            onSave = { packages ->
                val isWeaker = if (isBlacklist) !packages.containsAll(preferences.blacklistedPackages) else !preferences.whitelistedPackages.containsAll(packages)
                gate.change(isWeaker, if (isBlacklist) "Block fewer apps?" else "Let more apps skip your limits?") {
                    coroutineScope.launch {
                        if (isBlacklist) preferencesRepository.setBlacklistedPackages(packages)
                        else preferencesRepository.setWhitelistedPackages(packages)
                    }
                }
                showWhitelistSheet = false
            }
        )
    }

    if (showAppExclusionsSheet) {
        AppExclusionsBottomSheet(
            initialPrivateApps = preferences.privatePackages,
            initialUsageOnlyApps = preferences.excludedFromTrackingPackages,
            onDismiss = { showAppExclusionsSheet = false },
            onSave = { privateApps, usageOnlyApps ->
                gate.change(
                    WeakerRules.weakensExclusions(preferences, privateApps, usageOnlyApps),
                    if (preferences.privatePackages.containsAll(privateApps)) "Hide more apps from your daily target?" else "Make apps private? Their limits and history get deleted."
                ) {
                    applyAppExclusions(
                        privateApps = privateApps,
                        usageOnlyApps = usageOnlyApps,
                        preferencesRepository = preferencesRepository,
                        shieldRepository = app.shieldRepository,
                        scope = coroutineScope,
                        context = app
                    )
                }
                showAppExclusionsSheet = false
            }
        )
    }

    if (showDiagnosticSheet) {
        DiagnosticExportBottomSheet(
            targetDisplayName = diagnosticDisplayName,
            isExporting = diagnosticExporting,
            exportError = diagnosticError,
            exportSuccess = diagnosticSuccess,
            understandChecked = diagnosticUnderstood,
            onUnderstandChange = { diagnosticUnderstood = it },
            onPickFile = { diagnosticFileLauncher.launch(DiagnosticReportUtils.defaultFileName()) },
            onExport = {
                val target = diagnosticTargetUri ?: return@DiagnosticExportBottomSheet
                if (diagnosticExporting || !diagnosticUnderstood) return@DiagnosticExportBottomSheet
                coroutineScope.launch {
                    diagnosticExporting = true
                    diagnosticError = null
                    try {
                        val prefs = preferencesRepository.userPreferencesFlow.first()
                        DiagnosticReportUtils.export(context, target, prefs, userConfirmed = diagnosticUnderstood)
                            .onSuccess {
                                diagnosticExporting = false
                                diagnosticSuccess = true
                            }
                            .onFailure { e ->
                                diagnosticExporting = false
                                diagnosticError = e.message ?: "Export failed"
                                Toast.makeText(context, "Export failed. Please try again.", Toast.LENGTH_LONG).show()
                            }
                    } catch (e: Exception) {
                        diagnosticExporting = false
                        diagnosticError = e.message ?: "Export failed"
                    }
                }
            },
            onOpenGitHub = {
                val intent = android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(DiagnosticReportUtils.GITHUB_ISSUES_URL)
                )
                context.startActivity(intent)
            },
            onDismiss = {
                if (!diagnosticExporting) showDiagnosticSheet = false
            }
        )
    }
}
