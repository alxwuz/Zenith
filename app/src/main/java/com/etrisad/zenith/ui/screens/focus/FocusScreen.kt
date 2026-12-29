package com.etrisad.zenith.ui.screens.focus

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import com.etrisad.zenith.ui.components.PAGE_TOP
import com.etrisad.zenith.ui.components.focus.isShortScreen
import com.etrisad.zenith.ui.components.focus.limitStatus
import com.etrisad.zenith.ui.components.focus.LimitRow
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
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
import kotlinx.coroutines.launch
import com.etrisad.zenith.data.model.LimitGroup
import com.etrisad.zenith.service.WeakerRules
import androidx.compose.foundation.clickable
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
    LaunchedEffect(Unit) {
        if (viewModel.isLimitWanted) {
            viewModel.isLimitWanted = false
            viewModel.selectAppForFocus(null)
            isAppPickerOpen.value = true
        }
    }
    var isFabMenuExpanded by remember { mutableStateOf(false) }
    androidx.activity.compose.BackHandler(enabled = uiState.isSelectionMode) { viewModel.toggleSelectionMode() }

    var pendingDeleteShield by remember { mutableStateOf<ShieldEntity?>(null) }
    var pendingDeleteSchedule by remember { mutableStateOf<ScheduleEntity?>(null) }

    var editedGroup by remember { mutableStateOf<LimitGroup?>(null) }
    var pendingDeleteGroup by remember { mutableStateOf<LimitGroup?>(null) }
    val scope = rememberCoroutineScope()
    val gate = com.etrisad.zenith.ui.components.rememberWeakerGate()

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
            onToggleSchedule = onToggleScheduleSelection,
            groups = preferences?.limitGroups.orEmpty(),
            onEditGroup = { if (!isInLockdown) editedGroup = it else lockdownShakeTrigger++ },
            onDeleteGroup = { if (!isInLockdown) pendingDeleteGroup = it else lockdownShakeTrigger++ }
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
                    // Beside the side menu nothing is below it.
                    .padding(bottom = if (hasSideMenu) 20.dp else 110.dp),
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
                        editedGroup = LimitGroup(0L, "", emptySet(), 60)
                    },
                    icon = { ZenithIcon(ZenithIcons.Layers, contentDescription = null) },
                    text = { Text("Add shared limit") }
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
                onSave = { limit, emergency, maxUses, refresh, period, days, times ->
                    viewModel.saveFocus(
                        packageName = appInfo.packageName,
                        appName = appInfo.appName,
                        timeLimitMinutes = limit,
                        maxEmergencyUses = emergency,
                        maxUsesPerPeriod = maxUses,
                        refreshPeriodMinutes = refresh,
                        limitPeriod = period,
                        activeDays = days,
                        openMinutes = times
                    )
                }
            )
        }

        editedGroup?.takeIf { !isInLockdown }?.let { group ->
            LimitGroupSheet(
                group,
                takenNames = preferences?.limitGroups.orEmpty().filter { it.id != group.id }.map { it.name },
                onDismiss = { editedGroup = null },
                onSave = { saved ->
                    editedGroup = null
                    val old = preferences?.limitGroups?.find { it.id == saved.id }
                    gate.change(old != null && WeakerRules.weakens(old, saved), "Make ${saved.name} weaker?") {
                        scope.launch {
                            app.userPreferencesRepository.saveLimitGroup(if (old == null) saved.copy(id = System.currentTimeMillis()) else saved)
                            // It stops by itself while no rule needs it.
                            com.etrisad.zenith.service.AppUsageMonitorService.startMonitorService(app, fromForeground = true)
                        }
                    }
                }
            )
        }

        pendingDeleteGroup?.let { group ->
            WaitSheet(
                seconds = WaitSeconds.DELETE,
                line = "Delete ${group.name}?",
                keep = "Keep my shared limit",
                anyway = "Delete anyway",
                icon = ZenithIcons.Layers,
                onDismiss = { pendingDeleteGroup = null },
                onConfirm = {
                    pendingDeleteGroup = null
                    scope.launch { app.userPreferencesRepository.deleteLimitGroup(group.id) }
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
    onDismissUninstalled: (String) -> Unit,
    groups: List<LimitGroup> = emptyList(),
    onEditGroup: (LimitGroup) -> Unit = {},
    onDeleteGroup: (LimitGroup) -> Unit = {}
) {
    // Also at every change: a pause of one hour that just began must not say 1 h 1 min.
    val now by produceState(System.currentTimeMillis(), uiState.activeShields) {
        while (true) {
            value = System.currentTimeMillis()
            delay(30_000)
        }
    }
    val selecting = uiState.isSelectionMode
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            // Sideways there is no room above the Add button, so the cards end before it.
            .padding(end = if (hasSideMenu && isShortScreen) 116.dp else 0.dp)
            .padding(top = innerPadding.calculateTopPadding() + PAGE_TOP, bottom = innerPadding.calculateBottomPadding() + 190.dp)
    ) {
        val byTime = uiState.shieldSortType == ShieldSortType.REMAINING_TIME
        val day = remember(now) { java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) }
        com.etrisad.zenith.ui.screens.home.CannotBlockCard(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp))
        com.etrisad.zenith.ui.components.focus.PaceCard(uiState.activeShields, now, day, Modifier.padding(bottom = 16.dp))
        Group {
            PartTitle("Time left", if (uiState.activeShields.size < 2) null else if (byTime) "Least first" else "A to Z", start = 16.dp) {
                onShieldSortTypeChange(if (byTime) ShieldSortType.ALPHABETICAL else ShieldSortType.REMAINING_TIME)
            }
            if (uiState.activeShields.isEmpty()) Hint("Give an app a daily limit. Tap Add to pick one.")
            Column(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 10.dp)) {
                uiState.activeShields.forEach { shield ->
                    key(shield.packageName) {
                        val isSelected = selecting && shield.packageName in uiState.selectedShields
                        LimitRow(
                            shield, limitStatus(shield, now, day),
                            Modifier.clip(RoundedCornerShape(18.dp)).semantics { if (selecting) selected = isSelected }
                                .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else Color.Transparent)
                                .combinedClickable(
                                    role = androidx.compose.ui.semantics.Role.Button,
                                    onClick = { onAppClick(AppClickTarget(shield.packageName, shield.appName, null)) },
                                    onLongClick = { onAppLongClick(shield.packageName) }
                                )
                        )
                    }
                }
            }
            uiState.activeShields.filter { it.packageName in uiState.uninstalledShields }.forEach { shield ->
                UninstalledAppCard(shield.appName, { onDeleteShield(shield) }, { onDismissUninstalled(shield.packageName) }, Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        Group {
            PartTitle("Shared limits", start = 16.dp)
            if (groups.isEmpty()) Hint("One time for several apps together, like all social apps.")
            val usedToday = rememberUsedToday(groups)
            groups.forEach { group ->
                key(group.id) {
                    SwipeableItemContainer(onEdit = { onEditGroup(group) }, onDelete = { onDeleteGroup(group) }, shape = RectangleShape, enabled = !selecting) {
                        LimitGroupRow(group, usedToday, Modifier.clickable(enabled = !selecting, role = androidx.compose.ui.semantics.Role.Button) { onEditGroup(group) })
                    }
                }
            }
            if (groups.isNotEmpty()) Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(16.dp))
        Group {
            PartTitle("Schedules", start = 16.dp)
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

private val hasSideMenu: Boolean
    @Composable @androidx.compose.runtime.ReadOnlyComposable get() = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp >= 600
