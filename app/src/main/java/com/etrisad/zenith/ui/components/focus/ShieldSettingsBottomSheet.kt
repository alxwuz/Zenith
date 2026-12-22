package com.etrisad.zenith.ui.components.focus

import com.etrisad.zenith.ui.components.rememberFullSheetState
import com.etrisad.zenith.ui.components.windowHeight
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.ui.components.verticalScrollWithIndicator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.viewmodel.AppInfo
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Brush
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShieldSettingsBottomSheet(
    appInfo: AppInfo,
    usageToday: Long,
    existingShield: ShieldEntity?,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Boolean, Boolean, Boolean, Boolean, Int, Int, Boolean, LimitPeriod, Set<Int>) -> Unit
) {
    val context = LocalContext.current

    val scope = rememberCoroutineScope()
    val sheetState = rememberFullSheetState()

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    val screenHeight = windowHeight()
    val initialMinutes = existingShield?.timeLimitMinutes ?: 30
    var hourText by remember { mutableStateOf((initialMinutes / 60).toString()) }
    var minuteText by remember { mutableStateOf((initialMinutes % 60).toString()) }
    var maxEmergencyUses by remember { mutableStateOf(existingShield?.maxEmergencyUses?.toString() ?: "3") }
    var remindersEnabled by remember { mutableStateOf(existingShield?.isRemindersEnabled ?: true) }
    var strictModeEnabled by remember { mutableStateOf(existingShield?.isStrictModeEnabled ?: false) }
    var autoQuitEnabled by remember { mutableStateOf(existingShield?.isAutoQuitEnabled ?: false) }
    var endOverlayEnabled by remember { mutableStateOf(existingShield?.isEndOverlayEnabled ?: true) }
    var isDelayAppEnabled by remember { mutableStateOf(existingShield?.isDelayAppEnabled ?: false) }
    var maxUses by remember { mutableStateOf(existingShield?.maxUsesPerPeriod?.toString() ?: "5") }
    var refreshPeriodMinutes by remember { mutableIntStateOf(existingShield?.refreshPeriodMinutes ?: 60) }
    var selectedPeriod by remember { mutableStateOf(existingShield?.limitPeriod ?: LimitPeriod.DAILY) }
    var activeDays by remember { mutableStateOf(existingShield?.activeDays ?: setOf(1, 2, 3, 4, 5, 6, 7)) }

    val isPreventEdit = remember(existingShield, usageToday) {
        if (existingShield != null) {
            val limitMillis = existingShield.timeLimitMinutes * 60 * 1000L
            val used = if (existingShield.limitPeriod == LimitPeriod.WEEKLY) limitMillis - existingShield.remainingTimeMillis else usageToday
            limitMillis > 0 && used >= (limitMillis * 0.5)
        } else false
    }

    val refreshOptions = listOf(
        AppStringsHolder.current.t(StringKey.Text.everyMinutes, 30) to 30,
        AppStringsHolder.current.t(StringKey.Text.everyHour) to 60,
        AppStringsHolder.current.t(StringKey.Text.everyHours, 2) to 120,
        AppStringsHolder.current.t(StringKey.Text.everyHours, 6) to 360,
        AppStringsHolder.current.t(StringKey.Text.everyHours, 12) to 720,
        AppStringsHolder.current.t(StringKey.Text.everyHours, 24) to 1440
    )

    var isLockDetailExpanded by remember { mutableStateOf(false) }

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
                            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.shieldSettings),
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
                            presets = if (selectedPeriod == LimitPeriod.DAILY) listOf(15, 30, 60, 120) else listOf(60, 120, 300, 600),
                        )

                Spacer(modifier = Modifier.height(12.dp))
                Surface(shape = RoundedCornerShape(28.dp), color = com.etrisad.zenith.ui.theme.flatTileColor, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.padding(16.dp)) {
                        com.etrisad.zenith.ui.screens.bedtime.DaysSelector(selectedDays = activeDays, onDaysChange = { if (it.isNotEmpty()) activeDays = it })
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                PreferenceCategory(title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.limits))

                CardGroup(shape = topShape, containerColor = containerColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.etrisad.zenith.ui.theme.RowIcon(Icons.Outlined.Timer)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.timesOfUses),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.dailyOpeningLimit),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            modifier = Modifier.width(72.dp).height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                BasicTextField(
                                    value = maxUses,
                                    onValueChange = { if (it.all { char -> char.isDigit() }) maxUses = it },
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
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
                }

                Spacer(modifier = Modifier.height(1.dp))

                CardGroup(shape = middleShape, containerColor = containerColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.etrisad.zenith.ui.theme.RowIcon(Icons.Outlined.Refresh)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.refreshPeriod),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.usageResetInterval),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ZenithDropdown(
                            options = refreshOptions,
                            selectedOption = refreshPeriodMinutes,
                            onOptionSelected = { refreshPeriodMinutes = it },
                            width = 160.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(1.dp))

                CardGroup(shape = bottomShape, containerColor = containerColor) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.etrisad.zenith.ui.theme.RowIcon(Icons.Outlined.Bolt)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.emergencyUses),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.emergencyAccessUses),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            modifier = Modifier.width(72.dp).height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                BasicTextField(
                                    value = maxEmergencyUses,
                                    onValueChange = { if (it.all { char -> char.isDigit() }) maxEmergencyUses = it },
                                    textStyle = MaterialTheme.typography.titleMedium.copy(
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
                }

                Spacer(modifier = Modifier.height(24.dp))

                PreferenceCategory(title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.settings))

                CardGroup(shape = topShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.showReminders),
                        description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.getNotifiedBeforeLimit),
                        checked = remindersEnabled,
                        onCheckedChange = { remindersEnabled = it },
                        icon = Icons.Outlined.NotificationsActive,
                        shape = topShape
                    )
                }

                Spacer(modifier = Modifier.height(1.dp))

                CardGroup(shape = middleShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.strictMode),
                        description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.noExtensionsAllowedAfter),
                        checked = strictModeEnabled,
                        onCheckedChange = { strictModeEnabled = it },
                        icon = Icons.Outlined.GppGood,
                        shape = middleShape
                    )
                }

                Spacer(modifier = Modifier.height(1.dp))

                CardGroup(shape = middleShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.endOverlay),
                        description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.showShieldScreenWhen),
                        checked = endOverlayEnabled,
                        onCheckedChange = { value ->
                            endOverlayEnabled = value
                            if (!value) autoQuitEnabled = true
                        },
                        icon = Icons.Outlined.Layers,
                        shape = middleShape
                    )
                }

                Spacer(modifier = Modifier.height(1.dp))

                CardGroup(shape = middleShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.autoQuit),
                        description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.exitAppAutomaticallyWhen),
                        checked = autoQuitEnabled,
                        onCheckedChange = { value ->
                            autoQuitEnabled = value
                            if (!value) endOverlayEnabled = true
                        },
                        icon = Icons.AutoMirrored.Outlined.ExitToApp,
                        shape = middleShape
                    )
                }

                Spacer(modifier = Modifier.height(1.dp))

                CardGroup(shape = bottomShape, containerColor = containerColor) {
                    SettingsToggle(
                        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.delayApp),
                        description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.waitBeforeReopeningAfter),
                        checked = isDelayAppEnabled,
                        onCheckedChange = { isDelayAppEnabled = it },
                        icon = Icons.Outlined.History,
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

            val currentLimit = (hourText.toIntOrNull() ?: 0) * 60 + (minuteText.toIntOrNull() ?: 0)
            val currentMaxUses = maxUses.toIntOrNull() ?: 5
            val currentMaxEmergency = maxEmergencyUses.toIntOrNull() ?: 3

            val canSave = if (existingShield == null) currentLimit > 0 else {
                val edited = existingShield.copy(
                    timeLimitMinutes = currentLimit, maxUsesPerPeriod = currentMaxUses, maxEmergencyUses = currentMaxEmergency,
                    isRemindersEnabled = remindersEnabled, isStrictModeEnabled = strictModeEnabled, 
                    isAutoQuitEnabled = autoQuitEnabled, isEndOverlayEnabled = endOverlayEnabled, isDelayAppEnabled = isDelayAppEnabled,
                    refreshPeriodMinutes = refreshPeriodMinutes, limitPeriod = selectedPeriod, activeDays = activeDays
                )
                edited != existingShield && !(isPreventEdit && loosensShield(existingShield, edited))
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
                if (isPreventEdit) {
                    Card(
                        onClick = { isLockDetailExpanded = !isLockDetailExpanded },
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.settingsAreCurrentlyRestricted),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (isLockDetailExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            AnimatedVisibility(visible = isLockDetailExpanded) {
                                Column {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.shieldSettingsAreLocked),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                ZenithButton(
                    onClick = {
                        scope.launch {
                            sheetState.hide()
                            onSave(
                                currentLimit,
                                currentMaxEmergency,
                                remindersEnabled,
                                strictModeEnabled,
                                endOverlayEnabled,
                                autoQuitEnabled,
                                currentMaxUses,
                                refreshPeriodMinutes,
                                isDelayAppEnabled,
                                selectedPeriod,
                                activeDays
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Focus.saveShield),
                    enabled = canSave
                )
            }
        }
    }
}

/** True when any part of [new] makes the shield easier to get past than [old]. */
internal fun loosensShield(old: ShieldEntity, new: ShieldEntity): Boolean =
    new.timeLimitMinutes > old.timeLimitMinutes ||
        (new.timeLimitMinutes == 0 && old.timeLimitMinutes > 0) || // 0 means "no time limit"
        new.limitPeriod != old.limitPeriod ||
        !new.activeDays.containsAll(old.activeDays) ||
        new.refreshPeriodMinutes < old.refreshPeriodMinutes ||
        new.maxUsesPerPeriod > old.maxUsesPerPeriod ||
        new.maxEmergencyUses > old.maxEmergencyUses ||
        (old.isStrictModeEnabled && !new.isStrictModeEnabled) ||
        (old.isAutoQuitEnabled && !new.isAutoQuitEnabled) ||
        (!old.isEndOverlayEnabled && new.isEndOverlayEnabled) ||
        (old.isDelayAppEnabled && !new.isDelayAppEnabled) ||
        (old.isRemindersEnabled && !new.isRemindersEnabled)
