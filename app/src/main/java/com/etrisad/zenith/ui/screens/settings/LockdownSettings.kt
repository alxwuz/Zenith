package com.etrisad.zenith.ui.screens.settings

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.components.ConfirmBottomSheet
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.screens.bedtime.DaysSelectionCard
import com.etrisad.zenith.ui.screens.bedtime.TimePickerDialog
import com.etrisad.zenith.ui.screens.bedtime.TimeSelectionRow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalTime

/** Runs [action], or tells the user why not while Lockdown hours are running. */
fun UserPreferences.unlessLockdown(context: android.content.Context, action: () -> Unit) {
    if (isInLockdown()) {
        android.widget.Toast.makeText(context, AppStringsHolder.current.t(StringKey.Text.lockedDuringLockdownHours), android.widget.Toast.LENGTH_SHORT).show()
    } else action()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LockdownSettings(
    preferences: UserPreferences,
    innerPadding: PaddingValues,
    preferencesRepository: UserPreferencesRepository
) {
    val coroutineScope = rememberCoroutineScope()
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }
    var showDisableSheet by remember { mutableStateOf(false) }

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
                visible = !preferences.lockdownEnabled,
                enter = fadeIn(spring(stiffness = Spring.StiffnessLow)) +
                        expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow)),
                exit = fadeOut(spring(stiffness = Spring.StiffnessLow)) +
                       shrinkVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow))
            ) {
                Column {
                    FeatureToggleCard(
                        icon = Icons.Outlined.Lock,
                        title = AppStringsHolder.current.t(StringKey.Lockdown.lockdown),
                        enabledText = AppStringsHolder.current.t(StringKey.Text.editingIsRestrictedDuringLockdownHours),
                        enabled = preferences.lockdownEnabled,
                        onToggle = {
                            coroutineScope.launch {
                                preferencesRepository.setLockdownEnabled(!preferences.lockdownEnabled)
                            }
                        }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            if (preferences.lockdownEnabled) {
                val toastContext = androidx.compose.ui.platform.LocalContext.current
                val inLockdownNow = remember(preferences, currentTime) {
                    preferences.isInLockdown()
                }
                LockdownStatus(
                    startTimeStr = preferences.lockdownStartTime,
                    endTimeStr = preferences.lockdownEndTime,
                    currentTime = currentTime,
                    selectedDays = preferences.lockdownDays
                )

                Spacer(modifier = Modifier.height(16.dp))

                TimeSelectionRow(
                    startTime = preferences.lockdownStartTime,
                    endTime = preferences.lockdownEndTime,
                    onStartTimeClick = {
                        if (inLockdownNow) {
                            android.widget.Toast.makeText(
                                toastContext,
                                AppStringsHolder.current.t(StringKey.Text.cannotChangeTimeDuringLockdown),
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            showStartTimePicker = true
                        }
                    },
                    onEndTimeClick = {
                        if (inLockdownNow) {
                            android.widget.Toast.makeText(
                                toastContext,
                                AppStringsHolder.current.t(StringKey.Text.cannotChangeTimeDuringLockdown),
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            showEndTimePicker = true
                        }
                    }
                )

                Spacer(modifier = Modifier.height(4.dp))

                DaysSelectionCard(
                    selectedDays = preferences.lockdownDays,
                    onDaysChange = { days ->
                        if (inLockdownNow) {
                            android.widget.Toast.makeText(
                                toastContext,
                                AppStringsHolder.current.t(StringKey.Text.cannotChangeDaysDuringLockdown),
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            coroutineScope.launch {
                                preferencesRepository.setLockdownDays(days)
                            }
                        }
                    },
                    containerColor = containerColor,
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                    colors = CardDefaults.cardColors(containerColor = com.etrisad.zenith.ui.theme.flatTileColor),
            border = com.etrisad.zenith.ui.theme.hairlineBorder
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
                            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Lockdown.duringLockdownHours),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                ZenithButton(
                    onClick = {
                        if (inLockdownNow) {
                            android.widget.Toast.makeText(
                                toastContext,
                                AppStringsHolder.current.t(StringKey.Text.lockdownCanOnlyBeTurnedOff),
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            showDisableSheet = true
                        }
                    },
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Lockdown.disableLockdown),
                    icon = Icons.Outlined.Lock,
                    type = ZenithButtonType.Text,
                    size = ZenithButtonSize.Large,
                    contentColor = MaterialTheme.colorScheme.error,
                    fillMaxWidth = true
                )
            }
        }
    }

    if (showDisableSheet) {
        ConfirmBottomSheet(
            onDismiss = { showDisableSheet = false },
            onConfirm = {
                coroutineScope.launch {
                    preferencesRepository.setLockdownEnabled(false)
                }
                showDisableSheet = false
            },
            leverCount = 5,
            puzzleTimeoutSeconds = 10,
            showTimeSelection = false
        )
    }

    if (showStartTimePicker) {
        TimePickerDialog(
            initialTime = preferences.lockdownStartTime,
            onDismiss = { showStartTimePicker = false },
            onTimeSelected = {
                coroutineScope.launch {
                    preferencesRepository.setLockdownStartTime(it)
                }
                showStartTimePicker = false
            }
        )
    }

    if (showEndTimePicker) {
        TimePickerDialog(
            initialTime = preferences.lockdownEndTime,
            onDismiss = { showEndTimePicker = false },
            onTimeSelected = {
                coroutineScope.launch {
                    preferencesRepository.setLockdownEndTime(it)
                }
                showEndTimePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LockdownStatus(
    startTimeStr: String,
    endTimeStr: String,
    currentTime: LocalTime,
    selectedDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
) {
    val startTime = try { LocalTime.parse(startTimeStr) } catch (_: Exception) { LocalTime.of(22, 0) }
    val endTime = try { LocalTime.parse(endTimeStr) } catch (_: Exception) { LocalTime.of(7, 0) }

    val todayCalDay = remember(currentTime) {
        java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
    }
    val yesterdayCalDay = remember(currentTime) {
        val c = java.util.Calendar.getInstance()
        c.add(java.util.Calendar.DATE, -1)
        c.get(java.util.Calendar.DAY_OF_WEEK)
    }
    val inTimeWindow = if (endTime.isAfter(startTime)) {
        currentTime.isAfter(startTime) && currentTime.isBefore(endTime)
    } else {
        currentTime.isAfter(startTime) || currentTime.isBefore(endTime)
    }
    val isLockdown = if (endTime.isAfter(startTime)) {
        todayCalDay in selectedDays && inTimeWindow
    } else {
        if (currentTime.isAfter(startTime)) {
            todayCalDay in selectedDays
        } else if (currentTime.isBefore(endTime)) {
            yesterdayCalDay in selectedDays
        } else {
            false
        }
    }

    com.etrisad.zenith.ui.components.ScheduleRing(
        startTime = startTime,
        endTime = endTime,
        currentTime = currentTime,
        isActive = isLockdown,
        activeIcon = Icons.Outlined.Lock,
        endsInLabel = AppStringsHolder.current.t(StringKey.Text.lockdownEndsIn),
        startsInLabel = AppStringsHolder.current.t(StringKey.Text.lockdownStartsIn),
        activeColor = MaterialTheme.colorScheme.error
    )
}
