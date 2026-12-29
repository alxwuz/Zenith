package com.etrisad.zenith.ui.components.overlay

import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.service.BedtimeClock
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.data.model.tightestFor
import com.etrisad.zenith.util.ScreenUsageHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** The time an app was used, read again every half minute while its block screen is open. */
@Composable
private fun rememberLiveUsage(shield: ShieldEntity, start: Long): Long {
    val app = LocalContext.current.applicationContext as ZenithApplication
    val usage by produceState(start, shield.packageName) {
        val manager = app.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        while (true) {
            value = withContext(Dispatchers.IO) {
                ScreenUsageHelper.clearCache()
                val today = ScreenUsageHelper.fetchDetailedUsageToday(
                    manager, dayStartHour = SharedMonitoringState.cachedDayStartHour, dayStartMinute = SharedMonitoringState.cachedDayStartMinute
                ).appUsageMap[shield.packageName] ?: 0L
                app.shieldRepository.usageForLimit(shield, today).coerceAtLeast(start)
            }
            delay(30_000)
        }
    }
    return usage
}

private fun nightEnd(preferences: UserPreferences?, packageName: String): String? = java.util.Calendar.getInstance().run {
    BedtimeClock.nightOverNewDay(
        preferences, packageName, get(java.util.Calendar.DAY_OF_WEEK), get(java.util.Calendar.HOUR_OF_DAY) * 60 + get(java.util.Calendar.MINUTE),
        SharedMonitoringState.cachedDayStartHour * 60 + SharedMonitoringState.cachedDayStartMinute
    )
}

/** The rare way out: a quiet line that turns into minutes, and those need a moment, so they are never a reflex. */
@Composable
private fun EmergencyMinutes(light: TideLight, count: Int, loading: Animatable<Float, AnimationVector1D>, isOpen: Boolean, onOpen: () -> Unit, onPick: (Int) -> Unit) {
    when {
        count <= 0 -> Unit
        isOpen -> MinuteButtons("Emergency: open it for", SHORT_MINUTES, light, loading, SHORT_MINUTES.size, onPick = onPick)
        else -> QuietButton("Emergency, $count left", light, onOpen)
    }
}

@Composable
fun InterceptOverlayContent(
    packageName: String,
    appName: String,
    shield: ShieldEntity,
    totalUsageToday: Long,
    totalGlobalUsageToday: Long,
    preferences: UserPreferences?,
    onAllowUse: (Int, Boolean) -> Unit,
    onCloseApp: () -> Unit
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val usage = rememberLiveUsage(shield, totalUsageToday)
    val ownReason = limitReason(
        shield, usage, now, SharedMonitoringState.cachedDayStartHour, SharedMonitoringState.cachedDayStartMinute,
        nightEnd = nightEnd(preferences, packageName)
    )
    // Apps that share a time can have less left than this app alone. Then that is what counts and what the screen shows.
    val ownMinutes = limitMinutesLeft(shield, usage)
    val group = preferences?.limitGroups.orEmpty().tightestFor(packageName, SharedMonitoringState.usedToday)
        ?.takeIf { ownMinutes == null || it.minutesLeft(SharedMonitoringState.usedToday) < ownMinutes }
    val minutesLeft = group?.minutesLeft(SharedMonitoringState.usedToday) ?: ownMinutes
    // The numbers can be older than the question: the shared time may run out while it stands here. Emergencies are for the app's own limit.
    val isGroupUsedUp = group != null && minutesLeft == 0
    val reason = when {
        group != null && isGroupUsedUp -> usedUpTogether(group.name, group.minutes, SharedMonitoringState.cachedDayStartHour, SharedMonitoringState.cachedDayStartMinute, nightEnd(preferences, packageName))
        group == null || minutesLeft == null || ownReason.isBlocked -> ownReason
        else -> ownReason.sharedWith(group, minutesLeft)
    }
    // Starts again when the time runs out while the question stands here.
    var isInEmergency by remember(reason.isBlocked) { mutableStateOf(false) }
    val loading = remember(reason.isBlocked) { Animatable(0f) }
    val choices = remember(minutesLeft) { minuteChoices(minutesLeft) }
    // In a Pomodoro, also in its breaks, and before bedtime. Read again every second: either can start while the question stands here.
    val isShort = now > 0L && (SharedMonitoringState.isPomodoroInCharge || (SharedMonitoringState.isWindDownActive && preferences?.bedtimeWindDownEnabled == true))
    val others = remember(minutesLeft, isShort) { if (isShort) emptyList() else otherMinutes(minutesLeft) }
    var isPicking by remember(reason.isBlocked) { mutableStateOf(false) }
    var picked by remember { mutableIntStateOf(10) }
    // How many load, one after the other. It stays the same when time runs out meanwhile, or the wait would start again.
    val steps = remember(reason.isBlocked) { choices.size + if (others.isEmpty()) 0 else 1 }
    val secondsToWait by remember(reason.isBlocked) { derivedStateOf { kotlin.math.ceil((1f / steps - loading.value) * OPEN_WAIT_MILLIS / 1000f).toInt() } }

    BlockScreen(
        packageName, appName, reason, onCloseApp,
        closeProgress = rememberAutoClose(if (reason.isBlocked) 3000L else OPEN_WAIT_MILLIS + QUESTION_MS, isPaused = isInEmergency || (isPicking && others.isNotEmpty()), onCloseApp), loading = { loading.value }
    ) { light ->
        if (reason.isBlocked) {
            EmergencyMinutes(light, if (isGroupUsedUp) 0 else shield.emergencyUseCount, loading, isInEmergency, { isInEmergency = true }) { onAllowUse(it, true) }
        } else if (isPicking && others.isNotEmpty()) {
            MinutePicker(others, picked, light, { picked = it }) { onAllowUse(it, false) }
        } else {
            MinuteButtons(
                if (secondsToWait > 0) "You can open it in $secondsToWait s" else "Open it for",
                choices, light, loading, steps, others.lastOrNull() ?: 0, if (others.isEmpty()) null else ({ isPicking = true })
            ) { onAllowUse(it, false) }
        }
    }
}

@Composable
fun ScheduleOverlayContent(
    packageName: String,
    appName: String,
    schedule: ScheduleEntity,
    totalGlobalUsageToday: Long,
    preferences: UserPreferences?,
    onAllowUse: (Int, Boolean) -> Unit,
    onCloseApp: () -> Unit
) {
    var isInEmergency by remember { mutableStateOf(false) }
    val loading = remember { Animatable(0f) }
    val reason = scheduleReason(
        schedule, minutesADay(schedule, preferences), SharedMonitoringState.cachedDayStartHour, SharedMonitoringState.cachedDayStartMinute,
        rememberTideMinute(), nightEnd = nightEnd(preferences, packageName)
    )
    BlockScreen(packageName, appName, reason, onCloseApp, closeProgress = rememberAutoClose(3000L, isPaused = isInEmergency, onCloseApp), loading = { loading.value }) { light ->
        EmergencyMinutes(light, schedule.emergencyUseCount, loading, isInEmergency, { isInEmergency = true }) { onAllowUse(it, true) }
    }
}

@Composable
fun BedtimeOverlayContent(packageName: String, appName: String, userPreferences: UserPreferences, onCloseApp: () -> Unit) {
    BlockScreen(
        packageName, appName, bedtimeReason(userPreferences.bedtimeStartTime, userPreferences.bedtimeEndTime, rememberTideMinute()), onCloseApp,
        closeProgress = rememberAutoClose(3000L, isPaused = false, onCloseApp)
    )
}

@Composable
fun WindDownOverlayContent(
    packageName: String,
    appName: String,
    sessionUsed: Boolean,
    minutesLeft: Int?,
    userPreferences: UserPreferences,
    onAllowUse: (Int) -> Unit,
    onCloseApp: () -> Unit
) {
    val choices = minuteChoices(minutesLeft)
    val steps = remember { choices.size }
    // Kept here, so it goes on when the phone is turned.
    val minutesLoading = remember { Animatable(0f) }
    var waitSeconds by remember { mutableLongStateOf(if (sessionUsed) 0L else WIND_DOWN_WAIT_SECONDS) }
    val loading = remember { Animatable(0f) }
    LaunchedEffect(Unit) { if (!sessionUsed) loading.fillIn(WIND_DOWN_WAIT_SECONDS * 1000) }
    LaunchedEffect(Unit) {
        while (waitSeconds > 0) {
            delay(1000)
            waitSeconds--
        }
    }
    BlockScreen(
        packageName, appName, windDownReason(userPreferences.bedtimeStartTime, sessionUsed), onCloseApp,
        closeProgress = rememberAutoClose(if (sessionUsed) 3000L else OPEN_WAIT_MILLIS + QUESTION_MS, isPaused = waitSeconds > 0, onCloseApp), loading = { loading.value }
    ) { light ->
        when {
            sessionUsed -> Unit
            waitSeconds > 0 -> TideNote("You can open it in $waitSeconds s", light)
            else -> MinuteButtons("Open it for", choices, light, minutesLoading, steps, onPick = onAllowUse)
        }
    }
}

private const val WIND_DOWN_WAIT_SECONDS = 30L

/** Time to choose before "Close" starts to fill. A screen that only says no needs less. */
private const val QUESTION_MS = 15_000L
