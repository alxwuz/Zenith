package com.etrisad.zenith.ui.screens.graceperiod

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FreeBreakfast
import androidx.compose.material.icons.outlined.FreeBreakfast
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.components.ConfirmBottomSheet
import com.etrisad.zenith.ui.screens.bedtime.DaysSelectionCard
import com.etrisad.zenith.ui.screens.bedtime.TimePickerDialog
import com.etrisad.zenith.ui.screens.bedtime.TimeSelectionRow
import com.etrisad.zenith.ui.viewmodel.GracePeriodViewModel
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GracePeriodScreen(
    viewModel: GracePeriodViewModel,
    innerPadding: PaddingValues
) {
    val preferences by viewModel.userPreferences.collectAsState()
    val editError by viewModel.editError.collectAsState()
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showPauseSheet by remember { mutableStateOf(false) }
    var showDisableLockSheet by remember { mutableStateOf(false) }
    var pendingDays by remember { mutableStateOf<Set<Int>?>(null) }
    var pendingStartTime by remember { mutableStateOf<String?>(null) }
    var pendingEndTime by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(editError) {
        editError?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearEditError()
        }
    }

    var currentTime by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTime = LocalTime.now()
            val nextMinute = currentTime.plusMinutes(1).withSecond(0).withNano(0)
            val delayMillis = Duration.between(currentTime, nextMinute).toMillis()
            delay(delayMillis.coerceAtLeast(1000))
        }
    }

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        label = "containerColor"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 24.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedVisibility(
                visible = !preferences.gracePeriodEnabled,
                enter = fadeIn(spring(stiffness = Spring.StiffnessLow)) +
                        expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)),
                exit = fadeOut(spring(stiffness = Spring.StiffnessLow)) +
                       shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow))
            ) {
                Column {
                    com.etrisad.zenith.ui.screens.settings.FeatureToggleCard(
                        icon = Icons.Outlined.FreeBreakfast,
                        title = AppStringsHolder.current.t(StringKey.GracePeriod.gracePeriod),
                        enabledText = AppStringsHolder.current.t(StringKey.Text.allAppsAreTemporarilyUnblocked),
                        enabled = preferences.gracePeriodEnabled,
                        onToggle = {
                            if (preferences.gracePeriodEnabled) {
                                showPauseSheet = true
                            } else {
                                viewModel.setGracePeriodEnabled(true)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            if (preferences.gracePeriodEnabled) {
                com.etrisad.zenith.ui.components.ScheduleRing(
                    startTime = runCatching { LocalTime.parse(preferences.gracePeriodStartTime) }.getOrDefault(LocalTime.of(12, 0)),
                    endTime = runCatching { LocalTime.parse(preferences.gracePeriodEndTime) }.getOrDefault(LocalTime.of(13, 0)),
                    currentTime = currentTime,
                    activeIcon = Icons.Filled.FreeBreakfast,
                    endsInLabel = AppStringsHolder.current.t(StringKey.Text.gracePeriodEndsIn)
                )

                Spacer(modifier = Modifier.height(16.dp))

                TimeSelectionRow(
                    startTime = preferences.gracePeriodStartTime,
                    endTime = preferences.gracePeriodEndTime,
                    onStartTimeClick = { showStartTimePicker = true },
                    onEndTimeClick = { showEndTimePicker = true }
                )

                Spacer(modifier = Modifier.height(4.dp))

                DaysSelectionCard(
                    selectedDays = preferences.gracePeriodDays,
                    onDaysChange = { newDays ->
                        if (preferences.gracePeriodEditLockEnabled && viewModel.canEditGracePeriod(preferences)) {
                            pendingDays = newDays
                        } else {
                            viewModel.setGracePeriodDays(newDays)
                        }
                    },
                    containerColor = containerColor,
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))

                EditLockCard(
                    lockEnabled = preferences.gracePeriodEditLockEnabled,
                    onToggle = { enabled ->
                        if (enabled) {
                            viewModel.setEditLockEnabled(true)
                        } else {
                            showDisableLockSheet = true
                        }
                    }
                )

                Spacer(modifier = Modifier.height(4.dp))
                val cooldownText = viewModel.getCooldownText(preferences)
                if (cooldownText != null) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Outlined.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.GracePeriod.settingsLocked),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.GracePeriod.nextChangeAvailable, cooldownText) + AppStringsHolder.current.t(StringKey.Text.onlyEditingTheseSettingsIsPaused),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = if (preferences.gracePeriodEditLockEnabled) {
                                AppStringsHolder.current.t(StringKey.Text.whileTheWindowIsActiveShields)
                            } else {
                                AppStringsHolder.current.t(StringKey.Text.whileTheWindowIsActiveShields2)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
        )
    }

    if (showPauseSheet) {
        ConfirmBottomSheet(
            onDismiss = { showPauseSheet = false },
            onConfirm = {
                viewModel.setGracePeriodEnabled(false)
                showPauseSheet = false
            },
            leverCount = 5,
            puzzleTimeoutSeconds = 10,
            showTimeSelection = false
        )
    }

    if (showDisableLockSheet) {
        ConfirmBottomSheet(
            onDismiss = { showDisableLockSheet = false },
            onConfirm = {
                viewModel.setEditLockEnabled(false)
                showDisableLockSheet = false
            },
            leverCount = 5,
            puzzleTimeoutSeconds = 10,
            showTimeSelection = false
        )
    }

    if (showStartTimePicker) {
        TimePickerDialog(
            initialTime = preferences.gracePeriodStartTime,
            onDismiss = { showStartTimePicker = false },
            onTimeSelected = {
                showStartTimePicker = false
                if (preferences.gracePeriodEditLockEnabled && viewModel.canEditGracePeriod(preferences)) {
                    pendingStartTime = it
                } else {
                    viewModel.setGracePeriodStartTime(it)
                }
            }
        )
    }

    if (showEndTimePicker) {
        TimePickerDialog(
            initialTime = preferences.gracePeriodEndTime,
            onDismiss = { showEndTimePicker = false },
            onTimeSelected = {
                showEndTimePicker = false
                if (preferences.gracePeriodEditLockEnabled && viewModel.canEditGracePeriod(preferences)) {
                    pendingEndTime = it
                } else {
                    viewModel.setGracePeriodEndTime(it)
                }
            }
        )
    }

    if (pendingDays != null || pendingStartTime != null || pendingEndTime != null) {
        AlertDialog(
            onDismissRequest = {
                pendingDays = null
                pendingStartTime = null
                pendingEndTime = null
            },
            title = { Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.oneChangePerWeek)) },
            text = {
                Text(
                    com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.gracePeriodSettingsCanOnly)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDays?.let { viewModel.setGracePeriodDays(it) }
                        pendingStartTime?.let { viewModel.setGracePeriodStartTime(it) }
                        pendingEndTime?.let { viewModel.setGracePeriodEndTime(it) }
                        pendingDays = null
                        pendingStartTime = null
                        pendingEndTime = null
                    }
                ) { Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.applyNow)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingDays = null
                        pendingStartTime = null
                        pendingEndTime = null
                    }
                ) { Text(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Language.cancel)) }
            }
        )
    }
}

@Composable
fun EditLockCard(
    lockEnabled: Boolean,
    onToggle: (Boolean) -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (lockEnabled) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "editLockCardColor"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (lockEnabled) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f)
                        else MaterialTheme.colorScheme.primaryContainer,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.GracePeriod.weeklyEditLock),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (lockEnabled) {
                        AppStringsHolder.current.t(StringKey.Text.onEveryChangeFreezesTheseSettings)
                    } else {
                        AppStringsHolder.current.t(StringKey.Text.offSettingsCanBeEditedAt)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = lockEnabled, onCheckedChange = onToggle)
        }
    }
}

