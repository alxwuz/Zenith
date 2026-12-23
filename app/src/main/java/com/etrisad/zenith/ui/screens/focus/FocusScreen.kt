package com.etrisad.zenith.ui.screens.focus

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.components.AppClickTarget
import com.etrisad.zenith.ui.components.WaitSeconds
import com.etrisad.zenith.ui.components.WaitSheet
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.ui.viewmodel.FocusUiState
import com.etrisad.zenith.ui.components.Group
import com.etrisad.zenith.ui.components.PartTitle
import com.etrisad.zenith.ui.components.RowLine
import com.etrisad.zenith.ui.components.UninstalledAppCard
import com.etrisad.zenith.ui.components.focus.DayAxis
import com.etrisad.zenith.ui.components.focus.LimitRow
import com.etrisad.zenith.ui.components.focus.ScheduleRow
import com.etrisad.zenith.ui.components.focus.SwipeableItemContainer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.RectangleShape
import com.etrisad.zenith.ui.viewmodel.FocusViewModel
import com.etrisad.zenith.ui.viewmodel.ShieldSortType
import com.etrisad.zenith.ui.components.focus.*
import com.etrisad.zenith.i18n.LocalAppStrings
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FocusScreen(
    viewModel: FocusViewModel,
    innerPadding: PaddingValues,
    onAppClick: (AppClickTarget) -> Unit,
    onDeleteShield: (ShieldEntity) -> Unit,
    onDismissUninstalled: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val uiState by viewModel.uiState.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext as com.etrisad.zenith.ZenithApplication
    val preferences by app.userPreferencesRepository.userPreferencesFlow.collectAsState(initial = null)
    val isInLockdown = preferences?.isInLockdown() ?: false

    var lockdownShakeTrigger by remember { mutableIntStateOf(0) }

    val isAppPickerOpen = remember { mutableStateOf(false) }
    var isFabMenuExpanded by remember { mutableStateOf(false) }

    var pendingDeleteShield by remember { mutableStateOf<ShieldEntity?>(null) }
    var pendingDeleteSchedule by remember { mutableStateOf<ScheduleEntity?>(null) }

    val fabProgress by animateFloatAsState(
        targetValue = if (isFabMenuExpanded) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = 150f),
        label = "fabProgress"
    )

    val rotation = fabProgress * 45f

    val onEditShield = remember(viewModel) { { it: ShieldEntity -> viewModel.editShield(it) } }
    val onEditSchedule = remember(viewModel) { { it: ScheduleEntity -> viewModel.editSchedule(it) } }
    val onShieldSortTypeChange = remember(viewModel) { { it: ShieldSortType -> viewModel.onShieldSortTypeChange(it) } }
    val onToggleScheduleSelection = remember(viewModel) { { it: Long -> viewModel.toggleScheduleSelection(it) } }

    Box(modifier = Modifier.fillMaxSize()) {
        FocusScreenContent(
            uiState = uiState,
            innerPadding = innerPadding,
            onEditShield = { shield ->
                if (!isInLockdown) onEditShield(shield)
                else lockdownShakeTrigger++
            },
            onDeleteShield = { shield ->
                if (!isInLockdown) pendingDeleteShield = shield
                else lockdownShakeTrigger++
            },
            onDismissUninstalled = onDismissUninstalled,
            onEditSchedule = { schedule ->
                if (!isInLockdown) onEditSchedule(schedule)
                else lockdownShakeTrigger++
            },
            onDeleteSchedule = { schedule ->
                if (!isInLockdown) pendingDeleteSchedule = schedule
                else lockdownShakeTrigger++
            },
            onShieldSortTypeChange = onShieldSortTypeChange,
            onAppClick = { target ->
                if (!isInLockdown) {
                    if (uiState.isSelectionMode) {
                        viewModel.toggleShieldSelection(target.packageName)
                    } else {
                        onAppClick(target)
                    }
                } else lockdownShakeTrigger++
            },
            onAppLongClick = { pkg ->
                if (!isInLockdown) {
                    if (!uiState.isSelectionMode) {
                        viewModel.toggleSelectionMode()
                    }
                    viewModel.toggleShieldSelection(pkg)
                } else lockdownShakeTrigger++
            },
            onScheduleLongClick = { id ->
                if (!isInLockdown) {
                    if (!uiState.isSelectionMode) {
                        viewModel.toggleSelectionMode()
                    }
                    viewModel.toggleScheduleSelection(id)
                } else lockdownShakeTrigger++
            },
            onToggleSchedule = onToggleScheduleSelection
        )

        if (isInLockdown) {
            var isLockDetailExpanded by remember { mutableStateOf(false) }
            val shakeOffset = remember { Animatable(0f) }
            val haptic = LocalHapticFeedback.current
            LaunchedEffect(lockdownShakeTrigger) {
                if (lockdownShakeTrigger > 0) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    shakeOffset.snapTo(0f)
                    shakeOffset.animateTo(-10f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    shakeOffset.animateTo(10f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    shakeOffset.animateTo(-8f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    shakeOffset.animateTo(8f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    shakeOffset.animateTo(-5f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    shakeOffset.animateTo(5f, animationSpec = spring(stiffness = Spring.StiffnessHigh))
                    shakeOffset.animateTo(0f, animationSpec = spring(stiffness = Spring.StiffnessMedium))
                }
            }
            Card(
                onClick = { isLockDetailExpanded = !isLockDetailExpanded },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 110.dp)
                    .fillMaxWidth()
                    .offset(x = shakeOffset.value.dp),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ZenithIcon(
                            ZenithIcons.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            strings.t(StringKey.Focus.editingRestricted),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        ZenithIcon(
                            symbol = if (isLockDetailExpanded) ZenithIcons.ExpandLess else ZenithIcons.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    AnimatedVisibility(visible = isLockDetailExpanded) {
                        Column {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                strings.t(StringKey.Focus.editingRestrictedDesc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
            }
        } else {
            FloatingActionButtonMenu(
                expanded = isFabMenuExpanded,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 110.dp),
                button = {
                    ExtendedFloatingActionButton(
                        onClick = { isFabMenuExpanded = !isFabMenuExpanded },
                        modifier = Modifier.padding(end = 4.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(28.dp),
                        icon = { ZenithIcon(ZenithIcons.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.rotate(rotation)) },
                        text = { Text(if (isFabMenuExpanded) "Close" else "Add", fontWeight = FontWeight.Bold) }
                    )
                }
            ) {
                ExpressiveFabMenuItem(
                    onClick = {
                        isFabMenuExpanded = false
                        viewModel.selectAppForFocus(null)
                        isAppPickerOpen.value = true
                    },
                    icon = { ZenithIcon(ZenithIcons.Shield, contentDescription = null) },
                    text = { Text(strings.t(StringKey.Focus.addShield)) }
                )

                ExpressiveFabMenuItem(
                    onClick = {
                        isFabMenuExpanded = false
                        viewModel.openSchedulePicker()
                    },
                    icon = { ZenithIcon(ZenithIcons.Schedule, contentDescription = null) },
                    text = { Text(strings.t(StringKey.Focus.addSchedule)) }
                )
            }
        }

        if (isAppPickerOpen.value) {
            AppPickerBottomSheet(
                uiState = uiState,
                onDismiss = { isAppPickerOpen.value = false },
                onAppSelected = {
                    viewModel.selectAppForFocus(it)
                    isAppPickerOpen.value = false
                },
                onSearchQueryChange = { viewModel.onSearchQueryChange(it) },
            )
        }

        if (uiState.isScheduleSettingsOpen) {
            ScheduleSettingsBottomSheet(
                uiState = uiState,
                editingSchedule = uiState.editingSchedule,
                onDismiss = { viewModel.closeScheduleSettings() },
                onSave = { name, start, end, mode, maxEmergency, intercept, days ->
                    viewModel.saveSchedule(name, start, end, mode, maxEmergency, intercept, days)
                },
                onEditApps = {
                    viewModel.openSchedulePicker(resetSelection = false)
                }
            )
        }

        if (uiState.isSchedulePickerOpen) {
            MultiAppPickerBottomSheet(
                uiState = uiState,
                onDismiss = { viewModel.closeSchedulePicker() },
                onAppToggled = { viewModel.toggleAppSelectionForSchedule(it) },
                onConfirm = { viewModel.proceedToScheduleSettings() },
                onSearchQueryChange = { viewModel.onSearchQueryChange(it) },
            )
        }

        if (uiState.isSettingsSheetOpen && uiState.selectedAppForFocus != null && !isInLockdown) {
            val appInfo = uiState.selectedAppForFocus!!
            val existingShield = uiState.activeShields.find { it.packageName == appInfo.packageName }

            ShieldSettingsBottomSheet(
                appInfo = appInfo,
                usageToday = uiState.selectedAppUsageToday,
                existingShield = existingShield,
                onDismiss = { viewModel.closeSettingsSheet() },
                onSave = { limit, emergency, reminders, strict, endOverlay, autoQuit, maxUses, refresh, period, days ->
                    viewModel.saveFocus(
                        packageName = appInfo.packageName,
                        appName = appInfo.appName,
                        timeLimitMinutes = limit,
                        maxEmergencyUses = emergency,
                        isRemindersEnabled = reminders,
                        isStrictModeEnabled = strict,
                        isAutoQuitEnabled = autoQuit,
                        isEndOverlayEnabled = endOverlay,
                        maxUsesPerPeriod = maxUses,
                        refreshPeriodMinutes = refresh,
                        limitPeriod = period,
                        activeDays = days
                    )
                }
            )
        }

        uiState.weakerSchedule?.let { schedule ->
            WaitSheet(
                seconds = WaitSeconds.PAUSE,
                line = "Make ${schedule.name} weaker?",
                keep = "Keep it as it was",
                anyway = "Change anyway",
                icon = ZenithIcons.CalendarMonth,
                onDismiss = { viewModel.answerWeakerSchedule(isYes = false) },
                onConfirm = { viewModel.answerWeakerSchedule(isYes = true) }
            )
        }

        pendingDeleteShield?.let { shield ->
            WaitSheet(
                seconds = WaitSeconds.DELETE,
                line = "Delete the limit for ${shield.appName}?",
                keep = "Keep my limit",
                anyway = "Delete anyway",
                packageName = shield.packageName,
                onDismiss = { pendingDeleteShield = null },
                onConfirm = {
                    viewModel.deleteShield(shield)
                    pendingDeleteShield = null
                }
            )
        }

        pendingDeleteSchedule?.let { schedule ->
            WaitSheet(
                seconds = WaitSeconds.DELETE,
                line = "Delete ${schedule.name}?",
                keep = "Keep my schedule",
                anyway = "Delete anyway",
                icon = ZenithIcons.CalendarMonth,
                onDismiss = { pendingDeleteSchedule = null },
                onConfirm = {
                    viewModel.deleteSchedule(schedule)
                    pendingDeleteSchedule = null
                }
            )
        }
    }
}

@Composable
fun FocusScreenContent(
    uiState: FocusUiState,
    innerPadding: PaddingValues,
    onEditShield: (ShieldEntity) -> Unit,
    onDeleteShield: (ShieldEntity) -> Unit,
    onEditSchedule: (ScheduleEntity) -> Unit,
    onDeleteSchedule: (ScheduleEntity) -> Unit,
    onShieldSortTypeChange: (ShieldSortType) -> Unit,
    onAppClick: (AppClickTarget) -> Unit,
    onAppLongClick: (String) -> Unit,
    onScheduleLongClick: (Long) -> Unit,
    onToggleSchedule: (Long) -> Unit,
    onDismissUninstalled: (String) -> Unit
) {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    val selecting = uiState.isSelectionMode
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(top = innerPadding.calculateTopPadding() + 4.dp, bottom = innerPadding.calculateBottomPadding() + 190.dp)
    ) {
        val byTime = uiState.shieldSortType == ShieldSortType.REMAINING_TIME
        PartTitle("Limits", if (uiState.activeShields.size < 2) null else if (byTime) "Least time left" else "A to Z") {
            onShieldSortTypeChange(if (byTime) ShieldSortType.ALPHABETICAL else ShieldSortType.REMAINING_TIME)
        }
        Group {
            if (uiState.activeShields.isEmpty()) Hint("Give an app a daily limit. Tap Add to pick one.")
            uiState.activeShields.forEachIndexed { index, shield ->
                key(shield.packageName) {
                    if (index > 0) RowLine(start = 74.dp)
                    SwipeableItemContainer(onEdit = { onEditShield(shield) }, onDelete = { onDeleteShield(shield) }, shape = RectangleShape, enabled = !selecting) {
                        LimitRow(
                            shield, now,
                            onClick = { onAppClick(AppClickTarget(shield.packageName, shield.appName, null)) },
                            onLongClick = { onAppLongClick(shield.packageName) },
                            isSelected = if (selecting) shield.packageName in uiState.selectedShields else null
                        )
                    }
                    if (shield.packageName in uiState.uninstalledShields) {
                        UninstalledAppCard(shield.appName, { onDeleteShield(shield) }, { onDismissUninstalled(shield.packageName) }, Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        PartTitle("Schedules")
        Group {
            if (uiState.activeSchedules.isEmpty()) Hint("Close apps at set times, like during homework.")
            uiState.activeSchedules.forEachIndexed { index, schedule ->
                key(schedule.id) {
                    if (index > 0) RowLine(start = 16.dp)
                    SwipeableItemContainer(onEdit = { onEditSchedule(schedule) }, onDelete = { onDeleteSchedule(schedule) }, shape = RectangleShape, enabled = !selecting) {
                        ScheduleRow(
                            schedule, now,
                            onClick = { if (selecting) onToggleSchedule(schedule.id) else onEditSchedule(schedule) },
                            onLongClick = { onScheduleLongClick(schedule.id) },
                            isSelected = if (selecting) schedule.id in uiState.selectedSchedules else null
                        )
                    }
                }
            }
            if (uiState.activeSchedules.isNotEmpty()) {
                DayAxis()
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(16.dp))
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingActionButtonMenuScope.ExpressiveFabMenuItem(
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    text: @Composable () -> Unit
) {
    FloatingActionButtonMenuItem(
        onClick = onClick,
        icon = icon,
        text = text
    )
}
