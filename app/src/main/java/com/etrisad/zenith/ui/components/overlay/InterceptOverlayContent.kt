package com.etrisad.zenith.ui.components.overlay

import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.util.ScreenUsageHelper
import com.etrisad.zenith.util.readableTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val EMERGENCY_MINUTES = listOf(2, 5, 10)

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

@Composable
private fun EmergencyMinutes(count: Int, isOpen: Boolean, onOpen: () -> Unit, onPick: (Int) -> Unit) {
    if (count <= 0) return
    MoreChoices("Emergency, $count left", isOpen, onOpen) {
        BlockNote("Hold for $HOLD_SECONDS seconds")
        HoldMinuteButtons(EMERGENCY_MINUTES, onPick)
    }
}

@Composable
private fun OpenMinutes(minutes: List<Int>, isOpen: Boolean, onOpen: () -> Unit, onPick: (Int) -> Unit) {
    MoreChoices("Open anyway", isOpen, onOpen) {
        BlockNote("For how long?")
        MinuteButtons(minutes, onPick)
    }
}

@Composable
private fun totalNote(preferences: UserPreferences?, totalToday: Long): String =
    if (preferences?.totalUsagePillEnabled == true) "\nScreen time today: ${readableTime(totalToday)}." else ""

@Composable
fun InterceptOverlayContent(
    packageName: String,
    appName: String,
    shield: ShieldEntity,
    totalUsageToday: Long,
    totalGlobalUsageToday: Long,
    delayDurationSeconds: Int = 0,
    preferences: UserPreferences?,
    onAllowUse: (Int, Boolean) -> Unit,
    onCloseApp: () -> Unit
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val waitUntil = if (shield.isDelayAppEnabled && shield.lastDelayStartTimestamp > 0L) shield.lastDelayStartTimestamp + delayDurationSeconds * 1000L else 0L
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            now = System.currentTimeMillis()
        }
    }
    val usage = rememberLiveUsage(shield, totalUsageToday)
    val reason = limitReason(shield, appName, usage, now, SharedMonitoringState.cachedDayStartHour, SharedMonitoringState.cachedDayStartMinute)
    val waitSeconds = ((waitUntil - now + 999) / 1000).coerceAtLeast(0L)
    val isWaiting = !reason.isBlocked && waitSeconds > 0
    var isChoosing by remember { mutableStateOf(false) }

    BlockScreen(
        packageName = packageName,
        title = reason.title,
        body = reason.body + totalNote(preferences, totalGlobalUsageToday),
        timeLeft = reason.timeLeft,
        opens = reason.opens,
        onClose = onCloseApp,
        closeProgress = rememberAutoClose(if (reason.isBlocked) 3000L else 8000L, isPaused = isChoosing || isWaiting, onCloseApp)
    ) {
        when {
            reason.isBlocked -> EmergencyMinutes(shield.emergencyUseCount, isChoosing, { isChoosing = true }) { onAllowUse(it, true) }
            isWaiting -> BlockNote("You can open it in ${waitText(waitSeconds)}")
            else -> {
                val minutesLeft = if (shield.timeLimitMinutes > 0) ((shield.timeLimitMinutes * 60_000L - usage) / 60_000L).toInt() else null
                OpenMinutes(remember(minutesLeft) { minuteChoices(minutesLeft) }, isChoosing, { isChoosing = true }) { onAllowUse(it, false) }
            }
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
    var isChoosing by remember { mutableStateOf(false) }
    val reason = scheduleReason(
        schedule, appName, preferences?.screenTimeTargetMinutes ?: 0, SharedMonitoringState.cachedDayStartHour, SharedMonitoringState.cachedDayStartMinute
    )
    BlockScreen(
        packageName = packageName,
        title = reason.title,
        body = reason.body + totalNote(preferences, totalGlobalUsageToday),
        onClose = onCloseApp,
        closeProgress = rememberAutoClose(3000L, isPaused = isChoosing, onCloseApp)
    ) {
        EmergencyMinutes(schedule.emergencyUseCount, isChoosing, { isChoosing = true }) { onAllowUse(it, true) }
    }
}

@Composable
fun BedtimeOverlayContent(packageName: String, appName: String, userPreferences: UserPreferences, onCloseApp: () -> Unit) {
    val reason = bedtimeReason(appName, userPreferences.bedtimeEndTime)
    BlockScreen(
        packageName, reason.title, reason.body,
        isNight = true,
        onClose = onCloseApp,
        closeProgress = rememberAutoClose(3000L, isPaused = false, onCloseApp)
    )
}

@Composable
fun WindDownOverlayContent(
    packageName: String,
    appName: String,
    sessionUsed: Boolean,
    userPreferences: UserPreferences,
    onAllowUse: (Int) -> Unit,
    onCloseApp: () -> Unit
) {
    val reason = windDownReason(appName, userPreferences.bedtimeStartTime, sessionUsed)
    var isChoosing by remember { mutableStateOf(false) }
    var waitSeconds by remember { mutableLongStateOf(if (sessionUsed) 0L else WIND_DOWN_WAIT_SECONDS) }
    LaunchedEffect(Unit) {
        while (waitSeconds > 0) {
            delay(1000)
            waitSeconds--
        }
    }
    BlockScreen(
        packageName = packageName,
        title = reason.title,
        body = reason.body,
        timeLeft = reason.timeLeft,
        onClose = onCloseApp,
        closeProgress = rememberAutoClose(if (sessionUsed) 3000L else 8000L, isPaused = isChoosing || waitSeconds > 0, onCloseApp)
    ) {
        if (!sessionUsed) {
            if (waitSeconds > 0) {
                BlockNote("You can open it in ${waitText(waitSeconds)}")
            } else {
                OpenMinutes(WIND_DOWN_MINUTES, isChoosing, { isChoosing = true }, onAllowUse)
            }
        }
    }
}

private const val WIND_DOWN_WAIT_SECONDS = 30L
private val WIND_DOWN_MINUTES = listOf(2, 5, 10)

/** Focus time of a Pomodoro, for an app that stays closed until the break. */
@Composable
fun PomodoroBlockedContent(packageName: String, appName: String, onCloseApp: () -> Unit) {
    val end = remember { SharedMonitoringState.pomodoroSessionEndTimestamp }
    val left = readableTime((end - System.currentTimeMillis()).coerceAtLeast(0L), roundUp = true)
    BlockScreen(
        packageName, "It's focus time",
        if (SharedMonitoringState.isPomodoroBreakActive) "$appName stays closed until the Pomodoro is over." else "$left to go. $appName stays closed.",
        onClose = onCloseApp,
        closeProgress = rememberAutoClose(3000L, isPaused = false, onCloseApp)
    )
}

private fun waitText(seconds: Long) = if (seconds >= 60) "${seconds / 60} min ${seconds % 60} s" else "$seconds s"
