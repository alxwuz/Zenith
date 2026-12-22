package com.etrisad.zenith.ui.components.focus

import com.etrisad.zenith.ui.components.rememberFullSheetState
import com.etrisad.zenith.ui.components.windowHeight
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.verticalScrollWithIndicator
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.graphics.Color
import coil.compose.SubcomposeAsyncImage
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.ui.viewmodel.AppInfo
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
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
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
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
                        val topShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                        val middleShape = RoundedCornerShape(8.dp)
                        val bottomShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 28.dp, bottomEnd = 28.dp)

                        Spacer(modifier = Modifier.height(24.dp))

                        ZenithGroupedButton(size = ZenithButtonSize.Medium) {
                            val isDaily = selectedPeriod == LimitPeriod.DAILY
                            ZenithButtonWeighted(
                                onClick = { selectedPeriod = LimitPeriod.DAILY },
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.daily),
                                type = if (isDaily) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                selected = isDaily,
                                size = ZenithButtonSize.Medium,
                                shape = RoundedCornerShape(topStart = 28.dp, bottomStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                                isLast = false,
                                isDisableWeight = true,
                                containerColor = if (isDaily) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                                contentColor = if (isDaily) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            ZenithButtonWeighted(
                                onClick = { selectedPeriod = LimitPeriod.WEEKLY },
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.weekly),
                                type = if (!isDaily) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                selected = !isDaily,
                                size = ZenithButtonSize.Medium,
                                shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp),
                                isFirst = false,
                                isDisableWeight = true,
                                containerColor = if (!isDaily) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                                contentColor = if (!isDaily) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = middleShape,
                                color = containerColor
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.hours),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    BasicTextField(
                                        value = hourText,
                                        onValueChange = { newValue ->
                                            if (newValue.all { it.isDigit() } && newValue.length <= 2) {
                                                hourText = newValue
                                            }
                                        },
                                        textStyle = MaterialTheme.typography.displayLarge.copy(
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = middleShape,
                                color = containerColor
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.minutes),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    BasicTextField(
                                        value = minuteText,
                                        onValueChange = { newValue ->
                                            if (newValue.all { it.isDigit() } && newValue.length <= 2) {
                                                if (newValue.isEmpty() || (newValue.toIntOrNull() ?: 0) < 60) {
                                                    minuteText = newValue
                                                }
                                            }
                                        },
                                        textStyle = MaterialTheme.typography.displayLarge.copy(
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        ZenithGroupedButton(size = ZenithButtonSize.Small) {
                            val presets = when (selectedPeriod) {
                                LimitPeriod.DAILY -> listOf(30, 60, 120, 240)
                                LimitPeriod.WEEKLY -> listOf(120, 300, 600, 1200)
                            }
                            presets.forEachIndexed { index, preset ->
                                val isPresetSelected = ((hourText.toIntOrNull() ?: 0) * 60 + (minuteText.toIntOrNull() ?: 0)) == preset
                                val pShape = when(index) {
                                    0 -> RoundedCornerShape(bottomStart = 28.dp, topStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp)
                                    presets.lastIndex -> RoundedCornerShape(bottomEnd = 28.dp, topEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp)
                                    else -> RoundedCornerShape(8.dp)
                                }
                                ZenithButtonWeighted(
                                    onClick = {
                                        hourText = (preset / 60).toString()
                                        minuteText = (preset % 60).toString()
                                    },
                                    text = if (preset >= 60) "${preset / 60}h" else "${preset}m",
                                    type = if (isPresetSelected) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                                    size = ZenithButtonSize.Small,
                                    selected = isPresetSelected,
                                    shape = pShape,
                                    isFirst = index == 0,
                                    isLast = index == presets.lastIndex,
                                    contentScaleEnabled = false
                                )
                            }
                        }

                Spacer(modifier = Modifier.height(24.dp))

                PreferenceCategory(title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.nudges))

                CardGroup(shape = RoundedCornerShape(28.dp), containerColor = containerColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Alarm,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.remindOfGoal),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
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

                Spacer(modifier = Modifier.height(4.dp))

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

                Spacer(modifier = Modifier.height(4.dp))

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
