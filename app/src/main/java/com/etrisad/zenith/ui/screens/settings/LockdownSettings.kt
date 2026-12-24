package com.etrisad.zenith.ui.screens.settings

import com.etrisad.zenith.ui.components.frostCard
import com.etrisad.zenith.ui.components.SharedScreenContainer
import com.etrisad.zenith.ui.components.appSharedElement
import com.etrisad.zenith.ui.components.featureContainerSharedKey
import com.etrisad.zenith.ui.components.sharedSkipToLookaheadSize

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.screens.bedtime.DaysSelectionCard
import com.etrisad.zenith.ui.screens.bedtime.TimePickerDialog
import com.etrisad.zenith.ui.components.ModalBottomSheet
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalTime
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

/** "at 18:00", or "tomorrow at 07:00" when that time is over today. */
internal fun lockdownEnd(end: String, now: java.time.LocalTime): String =
    if (try { java.time.LocalTime.parse(end) > now } catch (_: Exception) { true }) "at $end" else "tomorrow at $end"

/** True when [new] closes Lockdown right now although [old] does not. */
internal fun startsLockdownNow(old: UserPreferences, new: UserPreferences) = new.isInLockdown() && !old.isInLockdown()

/** Minutes until Lockdown next starts, or null when no day is picked. Days are those of [java.util.Calendar], Sunday is 1. */
internal fun minutesToLockdown(start: Int, days: Set<Int>, today: Int, now: Int): Int? =
    (0..7).firstOrNull { (today - 1 + it) % 7 + 1 in days && (it > 0 || start > now) }?.let { it * 24 * 60 + start - now }

@Composable
private fun RowScope.LockdownTimeTile(label: String, time: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.weight(1f).clip(shape).frostCard(shape).background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClickLabel = "Change", onClick = onClick).padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(time, style = MaterialTheme.typography.headlineLarge, maxLines = 1, softWrap = false)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StartLockdownSheet(end: String, onStart: () -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                "Lockdown starts now and ends $end. Your limits, schedules and settings stay as they are until then.",
                style = MaterialTheme.typography.titleLarge, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(bottom = 24.dp)
            )
            ZenithButton(onClick = onStart, text = "Start now", size = ZenithButtonSize.Large, fillMaxWidth = true)
            ZenithButton(onClick = onDismiss, text = "Not now", type = ZenithButtonType.Text, size = ZenithButtonSize.Large, fillMaxWidth = true)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LockdownSettings(
    preferences: UserPreferences,
    innerPadding: PaddingValues,
    preferencesRepository: UserPreferencesRepository,
    sharedOrigin: String? = null
) {
    val coroutineScope = rememberCoroutineScope()
    var showStartTimePicker by remember { mutableStateOf(false) }
    var showEndTimePicker by remember { mutableStateOf(false) }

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

    // A change that would start Lockdown right now, waiting for a yes.
    var asked by remember { mutableStateOf<Pair<String, suspend () -> Unit>?>(null) }
    fun change(new: UserPreferences, apply: suspend () -> Unit) {
        if (startsLockdownNow(preferences, new)) asked = lockdownEnd(new.lockdownEndTime, java.time.LocalTime.now()) to apply
        else coroutineScope.launch { apply() }
    }

    asked?.let { (end, apply) ->
        StartLockdownSheet(
            end = end,
            onStart = {
                asked = null
                coroutineScope.launch { apply() }
            },
            onDismiss = { asked = null }
        )
    }

    val sharedKey = remember(sharedOrigin) {
        featureContainerSharedKey("lockdown", sharedOrigin)
    }

    SharedScreenContainer(key = sharedKey) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .sharedSkipToLookaheadSize()
                .verticalScroll(rememberScrollState())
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
                    LockdownToggleCard(
                        enabled = preferences.lockdownEnabled,
                        switchModifier = Modifier.appSharedElement(
                            key = com.etrisad.zenith.ui.components.featureSwitchSharedKey("lockdown"),
                            zIndexInOverlay = com.etrisad.zenith.ui.components.AppSharedTransition.Z_HERO_CHROME,
                            alwaysActive = true,
                            animatedVisibilityScopeOverride = this@AnimatedVisibility
                        ),
                        onToggle = {
                            change(preferences.copy(lockdownEnabled = !preferences.lockdownEnabled)) {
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

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LockdownTimeTile("Starts", preferences.lockdownStartTime) {
                        if (inLockdownNow) {
                            android.widget.Toast.makeText(toastContext, "Cannot change time during lockdown", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            showStartTimePicker = true
                        }
                    }
                    LockdownTimeTile("Ends", preferences.lockdownEndTime) {
                        if (inLockdownNow) {
                            android.widget.Toast.makeText(toastContext, "Cannot change time during lockdown", android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            showEndTimePicker = true
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                DaysSelectionCard(
                    selectedDays = preferences.lockdownDays,
                    onDaysChange = { days ->
                        if (inLockdownNow) {
                            android.widget.Toast.makeText(
                                toastContext,
                                "Cannot change days during lockdown",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            change(preferences.copy(lockdownDays = days)) { preferencesRepository.setLockdownDays(days) }
                        }
                    },
                    containerColor = containerColor,
                    shape = RoundedCornerShape(8.dp)
                )

                Spacer(modifier = Modifier.height(4.dp))
                Card(
                    modifier = Modifier.fillMaxWidth().frostCard(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)),
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ZenithIcon(
                            ZenithIcons.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "During lockdown hours, nothing that loosens your blocks can be changed. Lockdown itself can only be switched off after its hours.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                ZenithButton(
                    onClick = {
                        coroutineScope.launch { preferencesRepository.setLockdownEnabled(false) }
                    },
                    text = if (inLockdownNow) "Locked until ${preferences.lockdownEndTime}" else "Disable Lockdown",
                    enabled = !inLockdownNow,
                    icon = ZenithIcons.Lock,
                    type = ZenithButtonType.Text,
                    size = ZenithButtonSize.Large,
                    contentColor = MaterialTheme.colorScheme.error,
                    fillMaxWidth = true
                )
            }
        }
    }

    if (showStartTimePicker) {
        TimePickerDialog(
            initialTime = preferences.lockdownStartTime,
            otherTime = preferences.lockdownEndTime,
            onDismiss = { showStartTimePicker = false },
            onTimeSelected = {
                change(preferences.copy(lockdownStartTime = it)) { preferencesRepository.setLockdownStartTime(it) }
                showStartTimePicker = false
            }
        )
    }

    if (showEndTimePicker) {
        TimePickerDialog(
            initialTime = preferences.lockdownEndTime,
            otherTime = preferences.lockdownStartTime,
            onDismiss = { showEndTimePicker = false },
            onTimeSelected = {
                change(preferences.copy(lockdownEndTime = it)) { preferencesRepository.setLockdownEndTime(it) }
                showEndTimePicker = false
            }
        )
    }
}

@Composable
fun LockdownToggleCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    switchModifier: Modifier = Modifier
) {
    val containerColor by animateColorAsState(
        targetValue = if (enabled) MaterialTheme.colorScheme.primaryContainer
                      else MaterialTheme.colorScheme.surfaceContainerLow,
        label = "toggleCardColor"
    )

    Card(
        modifier = Modifier.fillMaxWidth().frostCard(RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .padding(20.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(
                        if (enabled) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f)
                        else MaterialTheme.colorScheme.primaryContainer,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lockdown",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (enabled) "Editing is restricted during lockdown hours" else "Currently disabled",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                modifier = switchModifier,
                thumbContent = {
                    val thumbSize by animateDpAsState(
                        targetValue = if (enabled) 28.dp else 24.dp,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
                        label = "thumb_size"
                    )
                    val iconColor by animateColorAsState(
                        targetValue = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                        animationSpec = spring(stiffness = Spring.StiffnessMedium),
                        label = "switch_icon_color"
                    )
                    Box(
                        modifier = Modifier.size(thumbSize),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = enabled,
                            transitionSpec = {
                                (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                 scaleIn(initialScale = 0.5f, animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMediumLow)))
                                    .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                            scaleOut(targetScale = 0.5f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                            },
                            label = "switch_icon_anim"
                        ) { isChecked ->
                            ZenithIcon(
                                symbol = if (isChecked) ZenithIcons.Check else ZenithIcons.Close,
                                contentDescription = null,
                                modifier = Modifier.size(if (isChecked) 18.dp else 16.dp),
                                tint = iconColor
                            )
                        }
                    }
                }
            )
        }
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

    val (label, remainingText, progressValue) = remember(currentTime, startTime, endTime, isLockdown, selectedDays) {
        if (isLockdown) {
            val totalDuration = if (endTime.isAfter(startTime)) {
                Duration.between(startTime, endTime)
            } else {
                Duration.ofHours(24).minus(Duration.between(endTime, startTime))
            }
            val elapsed = if (currentTime.isAfter(startTime)) {
                Duration.between(startTime, currentTime)
            } else {
                Duration.between(startTime, LocalTime.MAX).plus(Duration.between(LocalTime.MIDNIGHT, currentTime))
            }
            val remaining = totalDuration.minus(elapsed)
            val hours = remaining.toHours()
            val minutes = remaining.toMinutes() % 60
            Triple(
                "Lockdown ends in",
                if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m",
                (elapsed.toMinutes().toFloat() / totalDuration.toMinutes().toFloat()).coerceIn(0f, 1f)
            )
        } else {
            val wait = minutesToLockdown(startTime.toSecondOfDay() / 60, selectedDays, todayCalDay, currentTime.toSecondOfDay() / 60)
            if (wait == null) Triple("No day is picked", "Never", 0f)
            else {
                val hours = wait / 60
                val minutes = wait % 60
                Triple(
                    "Lockdown starts in",
                    if (hours >= 24) "${hours / 24}d ${hours % 24}h" else if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m",
                    1f - (wait / (24f * 60)).coerceIn(0f, 1f)
                )
            }
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progressValue,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "LockdownProgress"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "lockdown_wavy")
    val waveAmplitude by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "amplitude"
    )
    val iconScale by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iconScale"
    )

    val density = LocalDensity.current
    val strokeWidthPx = remember(density) { with(density) { 4.dp.toPx() } }
    val accentColor = if (isLockdown) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(240.dp)
            .padding(16.dp)
    ) {
        CircularWavyProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.fillMaxSize(),
            color = accentColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
            stroke = Stroke(width = strokeWidthPx),
            trackStroke = Stroke(width = strokeWidthPx),
            amplitude = { waveAmplitude },
            wavelength = 48.dp
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ZenithIcon(
                symbol = if (isLockdown) ZenithIcons.Lock else ZenithIcons.Schedule,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier
                    .size(32.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = remainingText,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
