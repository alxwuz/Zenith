package com.etrisad.zenith.ui.screens.settings

import com.etrisad.zenith.ui.sky.SkyText
import com.etrisad.zenith.ui.sky.SkyHero
import com.etrisad.zenith.ui.components.verticalScrollWithIndicator
import androidx.compose.foundation.rememberScrollState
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

/** Runs [action], or tells the user why not while Lockdown hours are running. A change that does not [loosens] anything is always fine. */
fun UserPreferences.unlessLockdown(context: android.content.Context, loosens: Boolean = true, action: () -> Unit) {
    if (loosens && isInLockdown()) {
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

    val scrollState = rememberScrollState()
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScrollWithIndicator(scrollState)
                .padding(horizontal = 16.dp)
                .padding(
                    bottom = innerPadding.calculateBottomPadding() + 24.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SkyHero(18.1f, innerPadding.calculateTopPadding(), { scrollState.value }) {
                if (preferences.lockdownEnabled) {
                    val countdown = com.etrisad.zenith.ui.components.windowCountdown(
                        com.etrisad.zenith.util.TimeWindow.of(preferences.lockdownStartTime, preferences.lockdownEndTime, preferences.lockdownDays, 22 * 60, 7 * 60),
                        currentTime, AppStringsHolder.current.t(StringKey.Text.lockdownEndsIn), AppStringsHolder.current.t(StringKey.Text.lockdownStartsIn),
                    )
                    SkyText(countdown.label, countdown.time)
                } else SkyText(AppStringsHolder.current.t(StringKey.Lockdown.lockdown), AppStringsHolder.current.t(StringKey.Home.isOff))
            }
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
                    Text(
                        text = AppStringsHolder.current.t(StringKey.Lockdown.duringLockdownHours),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            if (preferences.lockdownEnabled) {
                val toastContext = androidx.compose.ui.platform.LocalContext.current
                val inLockdownNow = remember(preferences, currentTime) {
                    preferences.isInLockdown()
                }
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

                Spacer(modifier = Modifier.height(1.dp))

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
                    shape = RoundedCornerShape(0.dp)
                )

                Spacer(modifier = Modifier.height(1.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 28.dp, bottomEnd = 28.dp),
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
