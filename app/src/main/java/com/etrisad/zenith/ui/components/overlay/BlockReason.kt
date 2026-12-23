package com.etrisad.zenith.ui.components.overlay

import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.util.readableMinutes
import com.etrisad.zenith.util.readableTime

/** What a block screen says, and how high its sun stands. */
data class BlockReason(val title: String, val body: String, val timeLeft: Float = 0f, val isBlocked: Boolean = true)

private fun clock(hour: Int, minute: Int): String =
    if (hour == 0 && minute == 0) "midnight" else String.format(java.util.Locale.US, "%02d:%02d", hour, minute)

private fun clock(time: String): String = time.split(":").let { parts ->
    clock((parts.getOrNull(0)?.toIntOrNull() ?: 0) % 24, parts.getOrNull(1)?.toIntOrNull() ?: 0)
}

fun limitReason(
    shield: ShieldEntity,
    appName: String,
    usageMillis: Long,
    now: Long,
    dayStartHour: Int = 0,
    dayStartMinute: Int = 0
): BlockReason {
    val weekly = shield.limitPeriod == LimitPeriod.WEEKLY
    val limit = shield.timeLimitMinutes * 60_000L
    if (limit > 0 && usageMillis >= limit) {
        return BlockReason(
            title = "$appName is done for ${if (weekly) "this week" else "today"}",
            body = "You used all ${readableMinutes(shield.timeLimitMinutes)}.\nIt opens again " +
                (if (weekly) "on Monday." else "at ${clock(dayStartHour, dayStartMinute)}.")
        )
    }
    val uses = effectivePeriodUses(shield.currentPeriodUses, shield.lastPeriodResetTimestamp, shield.refreshPeriodMinutes, now)
    if (uses >= shield.maxUsesPerPeriod) {
        val wait = (shield.lastPeriodResetTimestamp + shield.refreshPeriodMinutes * 60_000L - now).coerceAtLeast(0L)
        return BlockReason(
            title = "Take a break from $appName",
            body = "You opened it ${times(uses)}.\nIt opens again in ${readableTime(wait, roundUp = true)}."
        )
    }
    val usesText = "You opened it $uses of ${shield.maxUsesPerPeriod} times."
    if (limit <= 0) return BlockReason("Open $appName?", usesText, timeLeft = 1f - uses.toFloat() / shield.maxUsesPerPeriod, isBlocked = false)
    val left = limit - usageMillis
    return BlockReason(
        title = "Open $appName?",
        body = "${readableTime(left, roundUp = true)} left ${if (weekly) "this week" else "today"}.\n$usesText",
        timeLeft = left.toFloat() / limit,
        isBlocked = false
    )
}

private fun times(count: Int) = if (count == 1) "1 time" else "$count times"

fun scheduleReason(schedule: ScheduleEntity, appName: String, targetMinutes: Int, dayStartHour: Int = 0, dayStartMinute: Int = 0): BlockReason = when {
    schedule.id == DAILY_TARGET_ID -> BlockReason(
        "That was your screen time for today",
        "You reached ${readableMinutes(targetMinutes)}.\nApps open again at ${clock(dayStartHour, dayStartMinute)}."
    )
    schedule.mode == ScheduleMode.ALLOW -> BlockReason("${schedule.name} is on", "Only the apps you picked are open until ${clock(schedule.endTime)}.")
    else -> BlockReason("${schedule.name} is on", "$appName is closed until ${clock(schedule.endTime)}.")
}

/** The id of the made-up schedule that stands for the reached daily target. */
const val DAILY_TARGET_ID = -999L

fun bedtimeReason(appName: String, endTime: String) = BlockReason("It's bedtime", "$appName opens again at ${clock(endTime)}.")

fun windDownReason(appName: String, startTime: String, wasUsed: Boolean) = BlockReason(
    title = "Bedtime starts at ${clock(startTime)}",
    body = if (wasUsed) "You already opened $appName once this evening." else "You can open $appName one more time, for a few minutes.",
    timeLeft = if (wasUsed) 0f else 0.3f,
    isBlocked = wasUsed
)

/** How often the app was opened in the running period; an old period counts as 0. */
fun effectivePeriodUses(uses: Int, periodStart: Long, periodMinutes: Int, now: Long): Int =
    if (periodMinutes > 0 && now - periodStart > periodMinutes * 60_000L) 0 else uses

/** Up to four choices that fit in the time that is left. */
fun minuteChoices(minutesLeft: Int?): List<Int> {
    val all = listOf(2, 5, 10, 20)
    if (minutesLeft == null) return all
    val left = minutesLeft.coerceAtLeast(1)
    return (all.filter { it < left } + left.coerceAtMost(20)).distinct()
}
