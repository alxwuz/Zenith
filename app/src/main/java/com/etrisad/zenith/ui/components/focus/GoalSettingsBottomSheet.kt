package com.etrisad.zenith.ui.components.focus

import com.etrisad.zenith.ui.components.rememberFullSheetState
import com.etrisad.zenith.ui.components.windowHeight
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.verticalScrollWithIndicator
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import coil.compose.SubcomposeAsyncImage
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.viewmodel.AppInfo
import androidx.compose.ui.graphics.Brush
import kotlinx.coroutines.launch
import androidx.compose.animation.*
import androidx.compose.animation.core.*



@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GoalSettingsBottomSheet(
    appInfo: AppInfo,
    usageToday: Long,
    existingShield: ShieldEntity?,
    onDismiss: () -> Unit,
    onSave: (Int, Boolean, Int, LimitPeriod, Boolean, Boolean) -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    val scope = rememberCoroutineScope()
    val sheetState = rememberFullSheetState()

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    val screenHeight = windowHeight()
    val initialMinutes = existingShield?.timeLimitMinutes ?: 60
    var hourText by remember { mutableStateOf((initialMinutes / 60).toString()) }
    var minuteText by remember { mutableStateOf((initialMinutes % 60).toString()) }
    var remindersEnabled by remember { mutableStateOf(existingShield?.isRemindersEnabled ?: true) }
    var goalReminderPeriodMinutes by remember { mutableIntStateOf(existingShield?.goalReminderPeriodMinutes ?: 120) }

    var selectedPeriod by remember { mutableStateOf(existingShield?.limitPeriod ?: LimitPeriod.DAILY) }
    var isHUDEnabled by remember { mutableStateOf(existingShield?.isHUDEnabled ?: true) }
    var isGoalOverlayEnabled by remember { mutableStateOf(existingShield?.isGoalOverlayEnabled ?: true) }

    val goalReminderOptions = listOf(
        AppStringsHolder.current.t(StringKey.Text.everyHour) to 60,
        AppStringsHolder.current.t(StringKey.Text.everyHours, 2) to 120,
        AppStringsHolder.current.t(StringKey.Text.everyHours, 4) to 240,
        AppStringsHolder.current.t(StringKey.Text.everyHours, 8) to 480,
        AppStringsHolder.current.t(StringKey.Text.onceADay) to 1440
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val isWebsite = appInfo.packageName.startsWith("zenith-web:")
                        val settingsIconShape = appIconShape(isWebsite)
                        SubcomposeAsyncImage(
                            model = "app-icon://${appInfo.packageName}",
                            contentDescription = null,
                            modifier = Modifier
                                .size(72.dp)
                                .then(
                                    if (isWebsite) Modifier.background(
                                        MaterialTheme.colorScheme.surfaceVariant,
                                        settingsIconShape
                                    ) else Modifier
                                )
                                .clip(settingsIconShape),
                            contentScale = ContentScale.Crop,
                            error = {
                                Box(
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(settingsIconShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        if (isWebsite) Icons.Outlined.Language else Icons.Outlined.Android,
                                        contentDescription = null,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = appInfo.appName,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.goalSettings),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.todayFormatremainingtimeUsagetoday, formatRemainingTime(usageToday)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScrollWithIndicator(rememberScrollState())
                            .padding(horizontal = 16.dp)
                    ) {
                        val topShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
                        val middleShape = RoundedCornerShape(0.dp)
                        val bottomShape = RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 28.dp, bottomEnd = 28.dp)

                        Spacer(modifier = Modifier.height(24.dp))

                        TimeLimitEditor(
                            period = selectedPeriod,
                            onPeriodChange = { selectedPeriod = it },
                            hourText = hourText,
                            minuteText = minuteText,
                            onTimeChange = { hours, minutes -> hourText = hours; minuteText = minutes },
                            presets = if (selectedPeriod == LimitPeriod.DAILY) listOf(30, 60, 120, 240) else listOf(120, 300, 600, 1200),
                        )

                Spacer(modifier = Modifier.height(24.dp))

                PreferenceCategory(title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.nudges))

                CardGroup(shape = RoundedCornerShape(28.dp), containerColor = containerColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.etrisad.zenith.ui.theme.RowIcon(Icons.Outlined.Alarm)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.remindOfGoal),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.dailyTargetNudges),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ZenithDropdown(
                            options = goalReminderOptions,
                            selectedOption = goalReminderPeriodMinutes,
                            onOptionSelected = { goalReminderPeriodMinutes = it },
                            width = 160.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                PreferenceCategory(title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.settings))

                CardGroup(shape = topShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.goalReminders),
                        description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.receiveNotificationsToReach),
                        checked = remindersEnabled,
                        onCheckedChange = { remindersEnabled = it },
                        icon = Icons.Outlined.NotificationsActive,
                        shape = topShape
                    )
                }

                Spacer(modifier = Modifier.height(1.dp))

                CardGroup(shape = middleShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.floatingHud),
                        description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.showRemainingTimePill),
                        checked = isHUDEnabled,
                        onCheckedChange = { isHUDEnabled = it },
                        icon = Icons.Outlined.Timer,
                        shape = middleShape
                    )
                }

                Spacer(modifier = Modifier.height(1.dp))

                CardGroup(shape = bottomShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.goalOverlay),
                        description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.showAnInApp),
                        checked = isGoalOverlayEnabled,
                        onCheckedChange = { isGoalOverlayEnabled = it },
                        icon = Icons.Outlined.Flag,
                        shape = bottomShape
                    )
                }

                Spacer(modifier = Modifier.height(120.dp))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(24.dp)
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(MaterialTheme.colorScheme.surface, Color.Transparent)
                                )
                            )
                    )
                }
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
                val goalMinutes = ((hourText.toIntOrNull() ?: 0) * 60 + (minuteText.toIntOrNull() ?: 0))
                    .coerceAtMost(if (selectedPeriod == LimitPeriod.DAILY) 1440 else 10080)
                ZenithButton(
                    enabled = goalMinutes > 0,
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onSave(
                                goalMinutes,
                                remindersEnabled,
                                goalReminderPeriodMinutes,
                                selectedPeriod,
                                isHUDEnabled,
                                isGoalOverlayEnabled
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.setGoal)
                )
            }
        }
    }
}
