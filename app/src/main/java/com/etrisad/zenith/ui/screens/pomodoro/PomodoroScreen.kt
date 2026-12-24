package com.etrisad.zenith.ui.screens.pomodoro

import com.etrisad.zenith.service.PomodoroRunner
import com.etrisad.zenith.ui.components.frostCard
import com.etrisad.zenith.ui.components.ModalBottomSheet
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.ui.components.SunsetState
import com.etrisad.zenith.ui.components.SunsetPage
import com.etrisad.zenith.ui.components.SunsetWords
import com.etrisad.zenith.ui.components.sunsetHorizon
import com.etrisad.zenith.util.readableTime
import com.etrisad.zenith.ui.components.SessionMarks
import com.etrisad.zenith.ui.viewmodel.PomodoroUiState
import androidx.compose.foundation.lazy.rememberLazyListState
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.WaitSeconds
import com.etrisad.zenith.ui.components.WaitSheet
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.focus.CardGroup
import com.etrisad.zenith.ui.components.focus.MultiAppIconGroup
import com.etrisad.zenith.ui.components.focus.PreferenceCategory
import com.etrisad.zenith.ui.components.ZenithToggleButtonGroup
import com.etrisad.zenith.util.isAccessibilityServiceEnabled
import com.etrisad.zenith.util.isNotificationListenerEnabled
import com.etrisad.zenith.ui.components.ZenithToggleOption
import com.etrisad.zenith.ui.components.focus.MultiAppPickerBottomSheet
import com.etrisad.zenith.ui.components.SharedScreenContainer
import com.etrisad.zenith.ui.components.featureContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize
import com.etrisad.zenith.ui.components.focus.SettingsToggle
import com.etrisad.zenith.ui.components.focus.ZenithDropdown
import com.etrisad.zenith.ui.viewmodel.FocusUiState
import com.etrisad.zenith.ui.viewmodel.AppInfo
import com.etrisad.zenith.ui.viewmodel.PomodoroViewModel
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PomodoroScreen(
    viewModel: PomodoroViewModel,
    innerPadding: PaddingValues,
    preferencesRepository: UserPreferencesRepository,
    sharedOrigin: String? = null,
    isAskedToEnd: Boolean = false,
    onEndAsked: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val preferences by viewModel.userPreferences.collectAsState()
    val strings = LocalAppStrings.current
    val coroutineScope = rememberCoroutineScope()

    // What is open and half filled in stays when the phone turns.
    var showAppPicker by rememberSaveable { mutableStateOf(false) }
    // Asked for on its side or upright, the question stays when the phone turns.
    var showDisableSheet by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(isAskedToEnd) {
        if (isAskedToEnd) {
            showDisableSheet = true
            onEndAsked()
        }
    }
    var showPermissionSheet by remember { mutableStateOf(false) }
    var showPresetSaveSheet by rememberSaveable { mutableStateOf(false) }
    var showPresetApplySheet by remember { mutableStateOf(false) }
    var presetNameInput by rememberSaveable { mutableStateOf("") }
    var pendingDeletePreset by remember { mutableStateOf<String?>(null) }

    val pomoContext = LocalContext.current
    val listState = rememberLazyListState()
    // "Start Focus" comes up right under "End anyway": a double tap started a new focus.
    var endedAt by remember { mutableLongStateOf(0L) }
    fun startWithPreflight() {
        if (android.os.SystemClock.uptimeMillis() - endedAt < 1_200L) return
        coroutineScope.launch { listState.scrollToItem(0) }
        if (uiState.relaxedMode) {
            viewModel.startSession()
            return
        }
        val hasOverlay = Settings.canDrawOverlays(pomoContext)
        val hasAccessibility = isAccessibilityServiceEnabled(pomoContext)
        val hasNotificationListener = isNotificationListenerEnabled(pomoContext)
        // What Zenith can do without is asked for only once.
        if (!hasOverlay || (!uiState.isOptionalAsked && (!hasAccessibility || !hasNotificationListener))) {
            showPermissionSheet = true
        } else {
            viewModel.startSession()
        }
    }

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        label = "containerColor"
    )

    val sharedKey = remember(sharedOrigin) {
        featureContainerSharedKey("pomodoro", sharedOrigin)
    }

    val sunset = pomodoroSunset(uiState)
    SharedScreenContainer(key = sharedKey, horizon = sunsetHorizon()) { isExiting ->
        SunsetPage(sunset, listState) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .sharedSkipToLookaheadSize()
                .then(if (uiState.isSessionActive) Modifier else Modifier),
            userScrollEnabled = !isExiting,
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding(),
                bottom = innerPadding.calculateBottomPadding() + 220.dp
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "status") {
                SunsetWords(sunset) {
                    if (uiState.isSessionActive) {
                        Spacer(Modifier.height(10.dp))
                        SessionMarks(uiState.currentSessionNumber, uiState.sessionCount, isMoon = uiState.isBreakActive)
                    }
                }
            }

            // Without the permission a Pomodoro asks for it when it starts. This is for one that runs already.
            if (uiState.isSessionActive && !uiState.relaxedMode) item(key = "cannot_block") { com.etrisad.zenith.ui.screens.home.CannotBlockCard() }

            if (!uiState.isSessionActive) {
                item(key = "settings") {
                    TimeSettingsCard(
                        sessionDuration = uiState.sessionDurationMinutes,
                        breakDuration = uiState.breakDurationMinutes,
                        longBreakDuration = uiState.longBreakDurationMinutes,
                        sessionCount = uiState.sessionCount,
                        sessionsBeforeLongBreak = uiState.sessionsBeforeLongBreak,
                        onSessionDurationChange = { viewModel.setSessionDurationMinutes(it) },
                        onBreakDurationChange = { viewModel.setBreakDurationMinutes(it) },
                        onLongBreakDurationChange = { viewModel.setLongBreakDurationMinutes(it) },
                        onSessionCountChange = { viewModel.setSessionCount(it) },
                        onSessionsBeforeLongBreakChange = { viewModel.setSessionsBeforeLongBreak(it) },
                        containerColor = containerColor
                    )
                }

                item(key = "stats") {
                    Column {
                        PreferenceCategory(title = strings.t(StringKey.Pomodoro.statistics))
                        PomodoroStatsSection(
                            viewModel = viewModel,
                            shape = RoundedCornerShape(24.dp)
                        )
                    }
                }
            }

            if (!uiState.isSessionActive) {
                item(key = "app_selection") {
                    AppSelectionCard(
                        allowedPackages = uiState.allowedPackages,
                        maxSelection = uiState.maxSelection,
                        blockAllowedApps = uiState.blockAllowedApps,
                        pauseable = uiState.pauseable,
                        relaxedMode = uiState.relaxedMode,
                        presetsJson = uiState.presetsJson,
                        onAppPickerClick = { showAppPicker = true },
                        onBlockAllowedAppsChange = { viewModel.setBlockAllowedApps(it) },
                        onPauseableChange = { viewModel.setPauseable(it) },
                        onRelaxedModeChange = { viewModel.setRelaxedMode(it) },
                        onMaxSelectionChange = { viewModel.setMaxSelection(it) },
                        onSavePreset = { presetNameInput = ""; showPresetSaveSheet = true },
                        onApplyPreset = { showPresetApplySheet = true },
                        onDeletePreset = { pendingDeletePreset = it },
                        onApplyPresetPackages = { viewModel.applyPreset(it) },
                        containerColor = containerColor,
                        viewModel = viewModel
                    )
                }
            }
        }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(horizontal = 24.dp)
                .padding(bottom = innerPadding.calculateBottomPadding() + 16.dp)
                .navigationBarsPadding()
        ) {
            AnimatedContent(
                targetState = uiState.isSessionActive,
                transitionSpec = {
                    (fadeIn() + expandVertically()) togetherWith
                        (fadeOut() + shrinkVertically())
                },
                label = "PomodoroButtonsMorph"
            ) { sessionActive ->
                if (!sessionActive) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ZenithButton(
                            onClick = { startWithPreflight() },
                            text = strings.t(StringKey.Pomodoro.startFocus),
                            icon = ZenithIcons.PlayArrow,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            size = ZenithButtonSize.ExtraLarge,
                            fillMaxWidth = true
                        )
                    }
                } else {
                    // On its side there is no room under the clock for a stack of buttons.
                    val isWide = LocalConfiguration.current.let { it.screenWidthDp > it.screenHeightDp }
                    val quiet = if (isWide) ZenithButtonType.Tonal else ZenithButtonType.Text
                    val buttons: @Composable (Modifier) -> Unit = { place ->
                        if (uiState.pauseable) {
                            val paused = uiState.isPaused
                            ZenithButton(
                                onClick = { if (paused) viewModel.resumeSession() else viewModel.pauseSession() },
                                modifier = place,
                                text = if (paused) strings.t(StringKey.Pomodoro.resumeSession) else strings.t(StringKey.Pomodoro.pauseSession),
                                icon = if (paused) ZenithIcons.PlayArrow else ZenithIcons.Pause,
                                type = if (paused) ZenithButtonType.Filled else ZenithButtonType.Outlined,
                                containerColor = if (paused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                                contentColor = if (paused) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                                size = ZenithButtonSize.Large,
                                fillMaxWidth = true
                            )
                        }
                        if (uiState.isBreakActive) {
                            ZenithButton(
                                onClick = { viewModel.skipToNextSession() },
                                modifier = place,
                                text = strings.t(StringKey.Pomodoro.skipBreak),
                                icon = ZenithIcons.SkipNext,
                                type = quiet,
                                size = ZenithButtonSize.Large,
                                fillMaxWidth = true
                            )
                        }
                        ZenithButton(
                            onClick = { com.etrisad.zenith.service.AodActivity.openByHand(pomoContext) },
                            modifier = place,
                            text = if (isWide) "Always-on" else "Always-on screen",
                            icon = ZenithIcons.Fullscreen,
                            type = ZenithButtonType.Tonal,
                            size = ZenithButtonSize.Large,
                            fillMaxWidth = true
                        )
                        ZenithButton(
                            onClick = { showDisableSheet = true },
                            modifier = place,
                            text = strings.t(StringKey.Pomodoro.endPomodoroSession),
                            icon = ZenithIcons.Stop,
                            type = quiet,
                            size = ZenithButtonSize.Large,
                            contentColor = MaterialTheme.colorScheme.error,
                            fillMaxWidth = true
                        )
                    }
                    if (isWide) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier.weight(1f)) }
                    else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { buttons(Modifier) }
                }
            }
        }
    }

    if (showAppPicker) {
        val pickerContext = LocalContext.current
        var installedApps by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
        LaunchedEffect(Unit) {
            installedApps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.etrisad.zenith.util.InstalledAppsCache.getLaunchableApps(pickerContext)
                    .map { AppInfo(packageName = it.packageName, appName = it.label) }
            }
        }

        var searchQuery by remember { mutableStateOf("") }
        var tempSelection by rememberSaveable(stateSaver = listSaver<Set<String>, String>({ it.toList() }, { it.toSet() })) { mutableStateOf(uiState.allowedPackages) }

        val pickerUiState = remember(installedApps, searchQuery, tempSelection) {
            FocusUiState(
                installedApps = installedApps,
                topApps = emptyList(),
                searchQuery = searchQuery,
                selectedAppsForSchedule = tempSelection
            )
        }

        MultiAppPickerBottomSheet(
            uiState = pickerUiState,
            onDismiss = { showAppPicker = false },
            onAppToggled = { pkg ->
                tempSelection = if (pkg in tempSelection) {
                    tempSelection - pkg
                } else if (tempSelection.size < uiState.maxSelection) {
                    tempSelection + pkg
                } else {
                    tempSelection
                }
            },
            onConfirm = {
                viewModel.setAllowedPackages(tempSelection)
                showAppPicker = false
            },
            onSearchQueryChange = { searchQuery = it },
            title = strings.t(StringKey.Pomodoro.selectAllowedApps),
            maxSelection = uiState.maxSelection,
            allowEmptySelection = true
        )
    }

    if (showPermissionSheet) {
        PomodoroPermissionBottomSheet(
            onDismiss = { showPermissionSheet = false },
            onStartSession = {
                showPermissionSheet = false
                viewModel.rememberOptionalAsked()
                viewModel.startSession()
            }
        )
    }

    if (showDisableSheet && uiState.isSessionActive) {
        WaitSheet(
            seconds = WaitSeconds.END_FOCUS,
            line = if (uiState.sessionCount > 1) "End the whole Pomodoro early?" else "End this focus early?",
            keep = if (uiState.isBreakActive) "Keep going" else "Keep focusing",
            anyway = "End anyway",
            onDismiss = { showDisableSheet = false },
            onConfirm = {
                endedAt = android.os.SystemClock.uptimeMillis()
                viewModel.endSession()
                showDisableSheet = false
            }
        )
    }

    pendingDeletePreset?.let { preset ->
        AlertDialog(
            onDismissRequest = { pendingDeletePreset = null },
            text = { Text("Delete this preset?") },
            dismissButton = { TextButton(onClick = { pendingDeletePreset = null }) { Text("Keep it") } },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePreset(preset)
                    pendingDeletePreset = null
                }) { Text("Delete") }
            }
        )
    }

    if (showPresetSaveSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showPresetSaveSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .navigationBarsPadding()
            ) {
                Text(
                    text = strings.t(StringKey.Pomodoro.saveAppSelection),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.t(StringKey.Pomodoro.savePresetDesc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))
                OutlinedTextField(
                    value = presetNameInput,
                    onValueChange = { presetNameInput = it },
                    placeholder = { Text(strings.t(StringKey.Pomodoro.presetPlaceholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    )
                )
                val isTaken = remember(uiState.presetsJson, presetNameInput) { presetNameInput.trim() in viewModel.getPresets() }
                if (isTaken) Text(
                    "You have a preset with this name. Saving replaces it.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 10.dp)
                )
                Spacer(modifier = Modifier.height(24.dp))
                ZenithButton(
                    onClick = {
                        if (presetNameInput.isNotBlank()) {
                            coroutineScope.launch {
                                sheetState.hide()
                                viewModel.savePreset(presetNameInput.trim())
                                showPresetSaveSheet = false
                            }
                        }
                    },
                    text = if (isTaken) "Replace it" else strings.t(StringKey.Pomodoro.savePreset),
                    icon = ZenithIcons.Save,
                    fillMaxWidth = true,
                    enabled = presetNameInput.isNotBlank()
                )
                Spacer(modifier = Modifier.height(8.dp))
                ZenithButton(
                    onClick = {
                        coroutineScope.launch {
                            sheetState.hide()
                            showPresetSaveSheet = false
                        }
                    },
                    text = strings.t(StringKey.Pomodoro.cancel),
                    type = ZenithButtonType.Text,
                    fillMaxWidth = true
                )
            }
        }
    }

    if (showPresetApplySheet) {
        val presetApplySheetState = rememberModalBottomSheetState()
        val presetsMap = remember(uiState.presetsJson) { viewModel.getPresets() }
        val presetList = remember(presetsMap) { presetsMap.toList() }
        ModalBottomSheet(
            onDismissRequest = { showPresetApplySheet = false },
            sheetState = presetApplySheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .navigationBarsPadding()
            ) {
                Text(
                    text = strings.t(StringKey.Pomodoro.applyPreset),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(16.dp))
                
                if (presetList.isEmpty()) {
                    Text(strings.t(StringKey.Pomodoro.noPresetsSaved), modifier = Modifier.padding(vertical = 32.dp))
                } else {
                    presetList.forEachIndexed { index, pair ->
                        val name = pair.first
                        val packages = pair.second
                        
                        val shape = when {
                            presetList.size == 1 -> RoundedCornerShape(24.dp)
                            index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                            index == presetList.size - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                            else -> RoundedCornerShape(8.dp)
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .clickable {
                                    coroutineScope.launch {
                                        presetApplySheetState.hide()
                                        viewModel.applyPreset(packages)
                                        showPresetApplySheet = false
                                    }
                                }
                                .frostCard(shape),
                            shape = shape,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(strings.t(StringKey.Pomodoro.appsCount, packages.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                ZenithIcon(ZenithIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (index < presetList.size - 1) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
fun TimeSettingsCard(
    sessionDuration: Int,
    breakDuration: Int,
    longBreakDuration: Int,
    sessionCount: Int,
    sessionsBeforeLongBreak: Int,
    onSessionDurationChange: (Int) -> Unit,
    onBreakDurationChange: (Int) -> Unit,
    onLongBreakDurationChange: (Int) -> Unit,
    onSessionCountChange: (Int) -> Unit,
    onSessionsBeforeLongBreakChange: (Int) -> Unit,
    containerColor: androidx.compose.ui.graphics.Color
) {
    val strings = LocalAppStrings.current
    val middleShape = RoundedCornerShape(8.dp)
    val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)

    var focusText by remember(sessionDuration) { mutableStateOf(sessionDuration.toString()) }
    var breakText by remember(breakDuration) { mutableStateOf(breakDuration.toString()) }
    var longBreakText by remember(longBreakDuration) { mutableStateOf(longBreakDuration.toString()) }

    val timeAdjustmentColor = containerColor

    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TimeAdjustmentCard(
                modifier = Modifier.weight(1f),
                title = strings.t(StringKey.Pomodoro.focus),
                value = focusText,
                saved = sessionDuration,
                onValueChange = { focusText = it; it.toIntOrNull()?.let(onSessionDurationChange) },
                shape = RoundedCornerShape(20.dp),
                containerColor = timeAdjustmentColor
            )
            TimeAdjustmentCard(
                modifier = Modifier.weight(1f),
                title = strings.t(StringKey.Pomodoro.breakLabel),
                value = breakText,
                saved = breakDuration,
                onValueChange = { breakText = it; it.toIntOrNull()?.let(onBreakDurationChange) },
                shape = RoundedCornerShape(20.dp),
                containerColor = timeAdjustmentColor
            )
            TimeAdjustmentCard(
                modifier = Modifier.weight(1f),
                title = strings.t(StringKey.Pomodoro.longBreak),
                value = longBreakText,
                saved = longBreakDuration,
                onValueChange = { longBreakText = it; it.toIntOrNull()?.let(onLongBreakDurationChange) },
                shape = RoundedCornerShape(20.dp),
                containerColor = timeAdjustmentColor
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
        CardGroup(shape = middleShape, containerColor = containerColor) {
            ToggleOptionRow(
                icon = ZenithIcons.Repeat,
                title = strings.t(StringKey.Pomodoro.sessions),
                subtitle = strings.t(StringKey.Pomodoro.sessionsSubtitle),
                options = listOf(2, 3, 4, 6, 8, 10),
                selected = sessionCount,
                onSelect = onSessionCountChange
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        CardGroup(shape = bottomShape, containerColor = containerColor) {
            ToggleOptionRow(
                icon = ZenithIcons.HourglassEmpty,
                title = strings.t(StringKey.Pomodoro.longBreakEvery),
                subtitle = strings.t(StringKey.Pomodoro.longBreakEverySubtitle),
                options = listOf(2, 3, 4, 6, 8),
                selected = sessionsBeforeLongBreak,
                onSelect = onSessionsBeforeLongBreakChange
            )
        }
    }
}

@Composable
private fun TimeAdjustmentCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    saved: Int,
    onValueChange: (String) -> Unit,
    shape: androidx.compose.ui.graphics.Shape,
    containerColor: androidx.compose.ui.graphics.Color
) {
    Surface(
        modifier = modifier.frostCard(shape),
        shape = shape,
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            BasicTextField(
                value = value,
                onValueChange = { if (it.all { c -> c.isDigit() } && it.length <= 3) onValueChange(it) },
                textStyle = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                // An empty box still has a time: the last one, shown faintly.
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.Center) {
                        if (value.isEmpty()) Text(saved.toString(), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                        field()
                    }
                }
            )
        }
    }
}

@Composable
fun ToggleOptionRow(
    icon: MaterialSymbol,
    title: String,
    subtitle: String,
    options: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(26.dp),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        val toggleOptions = remember(options) {
            options.map { ZenithToggleOption(text = "$it") }
        }
        val selectedIndex = remember(options, selected) { options.indexOf(selected).coerceAtLeast(0) }
        ZenithToggleButtonGroup(
            options = toggleOptions,
            selectedIndices = setOf(selectedIndex),
            onToggle = { index -> onSelect(options[index]) },
            size = ZenithButtonSize.Small,
            isInsideContainer = true
        )
    }
}

@Composable
fun AppSelectionCard(
    allowedPackages: Set<String>,
    maxSelection: Int,
    blockAllowedApps: Boolean,
    pauseable: Boolean,
    relaxedMode: Boolean,
    presetsJson: String,
    onAppPickerClick: () -> Unit,
    onBlockAllowedAppsChange: (Boolean) -> Unit,
    onPauseableChange: (Boolean) -> Unit,
    onRelaxedModeChange: (Boolean) -> Unit,
    onMaxSelectionChange: (Int) -> Unit,
    onSavePreset: () -> Unit,
    onApplyPreset: () -> Unit,
    onDeletePreset: (String) -> Unit,
    onApplyPresetPackages: (List<String>) -> Unit,
    containerColor: androidx.compose.ui.graphics.Color,
    viewModel: PomodoroViewModel
) {
    val strings = LocalAppStrings.current
    val topShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    val middleShape = RoundedCornerShape(8.dp)
    val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)

    Column {
        PreferenceCategory(title = strings.t(StringKey.Pomodoro.appProtection))
        CardGroup(shape = topShape, containerColor = containerColor) {
            SettingsToggle(
                title = strings.t(StringKey.Pomodoro.relaxedMode),
                description = strings.t(StringKey.Pomodoro.relaxedModeDesc),
                checked = relaxedMode,
                onCheckedChange = onRelaxedModeChange,
                icon = ZenithIcons.Spa,
                shape = topShape
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        CardGroup(shape = middleShape, containerColor = containerColor, enabled = !relaxedMode) {
            SettingsToggle(
                title = strings.t(StringKey.Pomodoro.askBeforeBreak),
                description = strings.t(StringKey.Pomodoro.askBeforeBreakDesc),
                checked = blockAllowedApps,
                onCheckedChange = onBlockAllowedAppsChange,
                icon = ZenithIcons.Lock,
                shape = middleShape,
                enabled = !relaxedMode
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        CardGroup(shape = bottomShape, containerColor = containerColor) {
            SettingsToggle(
                title = strings.t(StringKey.Pomodoro.pauseableSession),
                description = strings.t(StringKey.Pomodoro.pauseableSessionDesc),
                checked = pauseable,
                onCheckedChange = onPauseableChange,
                icon = ZenithIcons.PauseCircle,
                shape = bottomShape
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        PreferenceCategory(title = strings.t(StringKey.Pomodoro.appSelection))
        CardGroup(shape = topShape, containerColor = containerColor) {
            val context = LocalContext.current
            val selectedCount = allowedPackages.size
            
            if (selectedCount == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            ZenithIcons.Apps,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            strings.t(StringKey.Pomodoro.allowedApps),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            strings.t(StringKey.Pomodoro.allAppsBlocked),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val maxOptions = remember { listOf(3, 5, 7, 10, 15) }
                    val maxDropdownOptions = remember(strings) { maxOptions.map { "Max $it" to it } }
                    ZenithDropdown(
                        options = maxDropdownOptions,
                        selectedOption = maxSelection,
                        onOptionSelected = onMaxSelectionChange,
                        width = 80.dp
                    )
                }
            } else {
                val topAppNames = remember(allowedPackages) {
                    allowedPackages.take(2).map { pkg ->
                        try {
                            context.packageManager.getApplicationLabel(
                                context.packageManager.getApplicationInfo(pkg, 0)
                            ).toString()
                        } catch (_: Exception) { pkg }
                    }
                }
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MultiAppIconGroup(
                        packageNames = allowedPackages.toList().take(4),
                        totalCount = selectedCount,
                        size = 48.dp
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedCount == 1) "1 app selected" else strings.t(StringKey.Pomodoro.appsSelected, selectedCount),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = buildString {
                                topAppNames.forEachIndexed { index, name ->
                                    if (index > 0) append(", ")
                                    append(name)
                                }
                                if (selectedCount > 2) append(" " + strings.t(StringKey.Pomodoro.moreApps, selectedCount - 2))
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val maxOptions = remember { listOf(3, 5, 7, 10, 15) }
                    val maxDropdownOptions = remember(strings) { maxOptions.map { "Max $it" to it } }
                    ZenithDropdown(
                        options = maxDropdownOptions,
                        selectedOption = maxSelection,
                        onOptionSelected = onMaxSelectionChange,
                        width = 80.dp
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        CardGroup(shape = bottomShape, containerColor = containerColor) {
            Box(modifier = Modifier.padding(16.dp)) {
                ZenithButton(
                    onClick = onAppPickerClick,
                    text = if (allowedPackages.isEmpty()) strings.t(StringKey.Pomodoro.selectApps) else strings.t(StringKey.Pomodoro.changeSelection),
                    icon = ZenithIcons.Edit,
                    type = ZenithButtonType.Outlined,
                    size = ZenithButtonSize.Large,
                    fillMaxWidth = true
                )
            }
        }

        val presets = remember(presetsJson) { viewModel.getPresets() }
        if (presets.isNotEmpty() || allowedPackages.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            PreferenceCategory(title = strings.t(StringKey.Pomodoro.presets))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ZenithButton(
                    onClick = onSavePreset,
                    text = strings.t(StringKey.Pomodoro.saveCurrent),
                    icon = ZenithIcons.Save,
                    type = ZenithButtonType.Tonal,
                    size = ZenithButtonSize.Medium,
                    modifier = Modifier.weight(1f)
                )
                if (presets.isNotEmpty()) {
                    ZenithButton(
                        onClick = onApplyPreset,
                        text = strings.t(StringKey.Pomodoro.loadPreset),
                        icon = ZenithIcons.Download,
                        type = ZenithButtonType.Tonal,
                        size = ZenithButtonSize.Medium,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (presets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                val presetList = presets.toList()
                presetList.forEachIndexed { index, pair ->
                    val name = pair.first
                    val packages = pair.second
                    
                    val shape = when {
                        presetList.size == 1 -> RoundedCornerShape(24.dp)
                        index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                        index == presetList.size - 1 -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                        else -> RoundedCornerShape(8.dp)
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable { onApplyPresetPackages(packages) }
                            .frostCard(shape),
                        shape = shape,
                        colors = CardDefaults.cardColors(containerColor = containerColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(strings.t(StringKey.Pomodoro.appsCount, packages.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            ZenithIcon(ZenithIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            IconButton(onClick = { onDeletePreset(name) }) {
                                ZenithIcon(ZenithIcons.Delete, contentDescription = strings.t(StringKey.Pomodoro.delete), modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                    if (index < presetList.size - 1) {
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}

/** The sun goes down once per focus; in a break the moon comes up. */
@Composable
private fun pomodoroSunset(state: PomodoroUiState): SunsetState {
    val isBreak = state.isBreakActive
    val isResting = PomodoroRunner.isResting(state.breakEndTimestamp, state.sessionEndTimestamp, state.sessionDurationMinutes, PomodoroRunner.clock())
    val isLongBreak = PomodoroRunner.isLongBreak(state.currentSessionNumber, state.sessionsBeforeLongBreak, isResting)
    if (!state.isSessionActive) {
        val sessions = state.sessionCount
        val long = (sessions - 1) / state.sessionsBeforeLongBreak.coerceAtLeast(1)
        val total = sessions * state.sessionDurationMinutes + long * state.longBreakDurationMinutes + (sessions - 1 - long) * state.breakDurationMinutes
        return SunsetState("Ready to focus", "${state.sessionDurationMinutes} min", "$sessions sessions, ${readableTime(total * 60_000L)} with breaks")
    }
    val left = if (isBreak) state.remainingBreakMillis else state.remainingSessionMillis
    val total = 60_000L * when {
        isLongBreak -> state.longBreakDurationMinutes
        isBreak -> state.breakDurationMinutes
        else -> state.sessionDurationMinutes
    }
    val seconds = (left.coerceAtLeast(0L) + 999L) / 1_000L
    // Written like every other time in Zenith.
    val until = java.time.Instant.ofEpochMilli(System.currentTimeMillis() + left).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
    return SunsetState(
        label = when {
            state.isPaused -> if (isBreak) "Break paused" else "Focus paused"
            isLongBreak -> "Long break"
            isBreak -> "Break"
            else -> "Focus"
        },
        value = String.format(java.util.Locale.US, "%02d:%02d", seconds / 60, seconds % 60),
        note = if (state.isPaused) "Session ${state.currentSessionNumber} of ${state.sessionCount}" else "Until $until", isOpenSea = true,
        passed = 1f - (left.toFloat() / total.coerceAtLeast(1L)).coerceIn(0f, 1f),
        isMoon = isBreak,
        isFaded = state.isPaused
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PomodoroPermissionBottomSheet(
    onDismiss: () -> Unit,
    onStartSession: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var hasAccessibility by remember { mutableStateOf(isAccessibilityServiceEnabled(context)) }
    var hasNotificationListener by remember { mutableStateOf(isNotificationListenerEnabled(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlay = Settings.canDrawOverlays(context)
                hasAccessibility = isAccessibilityServiceEnabled(context)
                hasNotificationListener = isNotificationListenerEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val topShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
    val middleShape = RoundedCornerShape(8.dp)
    val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
    val singleShape = RoundedCornerShape(24.dp)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.Security,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = strings.t(StringKey.Pomodoro.permissionsTitle),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = strings.t(StringKey.Pomodoro.permissionsDesc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(vertical = 4.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = strings.t(StringKey.Pomodoro.required),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, bottom = 6.dp)
                )
                PomodoroPermissionItemRow(
                    title = strings.t(StringKey.Pomodoro.overlayPermission),
                    description = strings.t(StringKey.Pomodoro.overlayPermissionDesc),
                    isGranted = hasOverlay,
                    icon = ZenithIcons.Layers,
                    shape = singleShape,
                    onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.fromParts("package", context.packageName, null)
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = strings.t(StringKey.Pomodoro.optionalRecommended),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, bottom = 6.dp)
                )
                PomodoroPermissionItemRow(
                    title = strings.t(StringKey.Pomodoro.accessibilityService),
                    description = strings.t(StringKey.Pomodoro.accessibilityServiceDesc),
                    isGranted = hasAccessibility,
                    icon = ZenithIcons.AccessibilityNew,
                    shape = topShape,
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
                PomodoroPermissionItemRow(
                    title = strings.t(StringKey.Pomodoro.notificationAccess),
                    description = strings.t(StringKey.Pomodoro.notificationAccessDesc),
                    isGranted = hasNotificationListener,
                    icon = ZenithIcons.NotificationsOff,
                    shape = bottomShape,
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                )

                Spacer(modifier = Modifier.height(120.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, MaterialTheme.colorScheme.surface),
                            startY = 0f,
                            endY = 40f
                        )
                    )
                    .padding(16.dp)
                    .navigationBarsPadding()
            ) {
                val allOptionalGranted = hasAccessibility && hasNotificationListener
                ZenithButton(
                    onClick = {
                        scope.launch {
                            if (hasOverlay) {
                                sheetState.hide()
                                onStartSession()
                            } else {
                                context.startActivity(
                                    Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.fromParts("package", context.packageName, null)
                                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = when {
                        !hasOverlay -> strings.t(StringKey.Pomodoro.grantOverlayPermission)
                        allOptionalGranted -> strings.t(StringKey.Pomodoro.startFocusSession)
                        else -> strings.t(StringKey.Pomodoro.continueStartSession)
                    },
                    type = if (hasOverlay) ZenithButtonType.Filled else ZenithButtonType.Outlined,
                    fillMaxWidth = true
                )
            }
        }
    }
}

@Composable
private fun PomodoroPermissionItemRow(
    title: String,
    description: String,
    isGranted: Boolean,
    icon: MaterialSymbol,
    shape: RoundedCornerShape,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val backgroundColor by animateColorAsState(
        targetValue = if (isGranted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "pomoPermBg"
    )

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape),
        shape = shape,
        color = backgroundColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        if (isGranted) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = if (isGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            if (isGranted) {
                ZenithIcon(
                    symbol = ZenithIcons.CheckCircle,
                    contentDescription = strings.t(StringKey.Pomodoro.granted),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                ZenithIcon(
                    symbol = ZenithIcons.ChevronRight,
                    contentDescription = strings.t(StringKey.Pomodoro.openSettings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

