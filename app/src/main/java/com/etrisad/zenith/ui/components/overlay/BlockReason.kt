package com.etrisad.zenith.ui.components.overlay

import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.model.LimitGroup
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.focus.Pace
import com.etrisad.zenith.ui.components.focus.limitPace
import com.etrisad.zenith.util.readableMinutes
import com.etrisad.zenith.util.readableTime

/** The part of the time from [start] to [end] that is over at [minute], also over midnight. */
internal fun passedPart(start: String, end: String, minute: Int): Float {
    fun minutes(time: String) = time.split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (it.getOrNull(1)?.toIntOrNull() ?: 0) }
    val length = (minutes(end) - minutes(start) + 1440) % 1440
    return if (length == 0) (minute - minutes(start) + 1440) % 1440 / 1440f else ((minute - minutes(start) + 1440) % 1440 / length.toFloat()).coerceIn(0f, 1f)
}

/** The bar below the title. [left] is the part that is left, 0 to 1; the words stand under its two ends. [pace] is only for the limit of one app. */
data class TimeBar(val left: Float, val start: String, val end: String, val pace: Pace? = null)

/** What a block screen says and shows. [timeLeft] is how high its sun stands, [opens] how often the app was opened of how many times. */
data class BlockReason(
    val title: String, val body: String, val scene: TideScene, val timeLeft: Float = 0f, val opens: Pair<Int, Int>? = null,
    /** How much of the closed time is over, 0 to 1: the way of the boat. */
    val passed: Float = 0f,
    val bar: TimeBar? = null,
    /** The one line in red, only when a limit is reached. */
    val alert: String? = null
) {
    val isBlocked: Boolean get() = scene != TideScene.OPEN
}

private fun perPeriod(shield: ShieldEntity) = "${readableMinutes(shield.timeLimitMinutes)} a ${if (shield.limitPeriod == LimitPeriod.WEEKLY) "week" else "day"}"

internal fun openedLine(used: Int, most: Int) = "Opened $used of $most ${if (most == 1) "time" else "times"}"

private fun clock(hour: Int, minute: Int): String =
    if (hour == 0 && minute == 0) "midnight" else String.format(java.util.Locale.US, "%02d:%02d", hour, minute)

private fun clock(time: String): String = time.split(":").let { parts ->
    clock((parts.getOrNull(0)?.toIntOrNull() ?: 0) % 24, parts.getOrNull(1)?.toIntOrNull() ?: 0)
}

fun limitReason(
    shield: ShieldEntity,
    usageMillis: Long,
    now: Long,
    dayStartHour: Int = 0,
    dayStartMinute: Int = 0,
    /** The end of bedtime, when the new day starts in it. */
    nightEnd: String? = null
): BlockReason {
    val weekly = shield.limitPeriod == LimitPeriod.WEEKLY
    val limit = shield.timeLimitMinutes * 60_000L
    if (limit > 0 && usageMillis >= limit) {
        return BlockReason(
            title = "Done for ${if (weekly) "this week" else "today"}",
            body = "Opens again " + (if (weekly) "on Monday" else "at ${nightEnd?.let(::clock) ?: clock(dayStartHour, dayStartMinute)}"),
            scene = TideScene.SUNK,
            bar = TimeBar(0f, "${readableTime(usageMillis)} used ${if (weekly) "this week" else "today"}", perPeriod(shield)),
            alert = "${if (weekly) "Weekly" else "Daily"} limit reached"
        )
    }
    val uses = effectivePeriodUses(shield.currentPeriodUses, shield.lastPeriodResetTimestamp, shield.refreshPeriodMinutes, now)
    if (uses >= shield.maxUsesPerPeriod) {
        val wait = (shield.lastPeriodResetTimestamp + shield.refreshPeriodMinutes * 60_000L - now).coerceAtLeast(0L)
        return BlockReason(
            title = "Take a break",
            body = "Opens again in ${readableTime(wait, roundUp = true)}",
            scene = TideScene.SAILING,
            passed = if (shield.refreshPeriodMinutes > 0) 1f - (wait / (shield.refreshPeriodMinutes * 60_000f)).coerceIn(0f, 1f) else 0f,
            opens = uses to shield.maxUsesPerPeriod,
            bar = if (shield.refreshPeriodMinutes > 0) TimeBar(
                (wait / (shield.refreshPeriodMinutes * 60_000f)).coerceIn(0f, 1f), openedLine(uses, shield.maxUsesPerPeriod), "${readableMinutes(shield.refreshPeriodMinutes)} break"
            ) else null
        )
    }
    val opens = uses to shield.maxUsesPerPeriod
    val question = "Do you want to open it?"
    if (limit <= 0) {
        val open = shield.maxUsesPerPeriod - uses
        return BlockReason("$open ${if (open == 1) "open" else "opens"} left", question, TideScene.OPEN, 1f - uses.toFloat() / shield.maxUsesPerPeriod, opens,
            bar = TimeBar(1f - uses.toFloat() / shield.maxUsesPerPeriod, openedLine(uses, shield.maxUsesPerPeriod), ""))
    }
    val left = limit - usageMillis
    return BlockReason("${readableTime(left, roundUp = true)} left ${if (weekly) "this week" else "today"}", question, TideScene.OPEN, left.toFloat() / limit, opens,
        // What is left is rounded up, so what is used is the rest of it.
        bar = TimeBar(left.toFloat() / limit, "${readableTime(limit - (left + 59_999L) / 60_000L * 60_000L)} used", perPeriod(shield), limitPace(shield, usageMillis, now, dayStartHour, dayStartMinute)))
}

/** How long it still goes on, of the whole time from [start] to [end]. */
private fun untilBar(start: String, end: String, minute: Int): TimeBar {
    val (from, to) = listOf(start, end).map { time -> time.split(":").let { (it.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (it.getOrNull(1)?.toIntOrNull() ?: 0) } }
    val length = ((to - from + 1440) % 1440).let { if (it == 0) 1440 else it }
    // At the very end nothing is left, except when it goes on all day.
    val left = ((to - minute + 1440) % 1440).let { if (it == 0 && length == 1440) length else it }.coerceAtMost(length)
    return TimeBar(left / length.toFloat(), "${readableMinutes(left)} to go", "${clock(start)} to ${clock(end)}")
}

fun scheduleReason(schedule: ScheduleEntity, targetMinutes: Int, dayStartHour: Int = 0, dayStartMinute: Int = 0, minute: Int = minuteOfDay(), nightEnd: String? = null): BlockReason = when {
    schedule.id == DAILY_TARGET_ID -> BlockReason(
        "Done for today", "Apps open again at ${nightEnd?.let(::clock) ?: clock(dayStartHour, dayStartMinute)}", TideScene.SUNK,
        bar = TimeBar(0f, "0 min left", "${readableMinutes(targetMinutes)} a day"), alert = "Daily target reached"
    )
    schedule.id <= GROUP_IDS -> usedUpTogether(schedule.name, targetMinutes, dayStartHour, dayStartMinute, nightEnd)
    schedule.mode == ScheduleMode.ALLOW -> BlockReason(schedule.name, "Only the apps you picked are open until ${clock(schedule.endTime)}", TideScene.SAILING, passed = passedPart(schedule.startTime, schedule.endTime, minute), bar = untilBar(schedule.startTime, schedule.endTime, minute))
    // Not "opens again": the app can have its own limit that is used up.
    else -> BlockReason(schedule.name, "Ends at ${clock(schedule.endTime)}", TideScene.SAILING, passed = passedPart(schedule.startTime, schedule.endTime, minute), bar = untilBar(schedule.startTime, schedule.endTime, minute))
}

/** The id of the made-up schedule that stands for the reached daily target. */
const val DAILY_TARGET_ID = -999L

/** At and below this are the made-up schedules that stand for a used-up shared limit. */
private const val GROUP_IDS = -1000L

fun groupScheduleId(group: LimitGroup): Long = GROUP_IDS - group.id

/** The minutes a day that [schedule] stands for: those of its shared limit, or the daily target. */
fun minutesADay(schedule: ScheduleEntity, preferences: UserPreferences?): Int =
    preferences?.limitGroups?.find { groupScheduleId(it) == schedule.id }?.minutes ?: preferences?.screenTimeTargetMinutes ?: 0

/** No apps of this shared limit open any more today. */
fun usedUpTogether(name: String, minutes: Int, dayStartHour: Int, dayStartMinute: Int, nightEnd: String?) = BlockReason(
    "Done for today", "$name opens again at ${nightEnd?.let(::clock) ?: clock(dayStartHour, dayStartMinute)}", TideScene.SUNK,
    bar = TimeBar(0f, "0 min left", "${readableMinutes(minutes)} a day together"), alert = "Shared limit reached"
)

/** The same question, but about the time that the apps of [group] have left together. */
fun BlockReason.sharedWith(group: LimitGroup, minutesLeft: Int): BlockReason {
    val left = (minutesLeft / group.minutes.toFloat()).coerceIn(0f, 1f)
    return copy(title = "${readableMinutes(minutesLeft)} left today", timeLeft = left, bar = TimeBar(left, group.name, "${readableMinutes(group.minutes)} a day together"))
}

/** How long all choices of minutes load together. They come one after the other, the longest at the end. The same at every opening: a longer wait felt too long. */
const val OPEN_WAIT_MILLIS = 5_000L

fun bedtimeReason(startTime: String, endTime: String, minute: Int = minuteOfDay()) =
    BlockReason("Bedtime", "Opens again at ${clock(endTime)}", TideScene.ANCHORED, passed = passedPart(startTime, endTime, minute), bar = untilBar(startTime, endTime, minute))

fun windDownReason(startTime: String, wasUsed: Boolean) = BlockReason(
    title = "Bedtime at ${clock(startTime)}",
    body = if (wasUsed) "You already opened it once" else "You can open it one more time",
    scene = if (wasUsed) TideScene.ANCHORED else TideScene.OPEN,
    timeLeft = 0.3f
)

/** How often the app was opened in the running period; an old period counts as 0. */
fun effectivePeriodUses(uses: Int, periodStart: Long, periodMinutes: Int, now: Long): Int =
    if (periodMinutes > 0 && now - periodStart > periodMinutes * 60_000L) 0 else uses

/** Rounded up like "3 min left" above it. Null without a time limit. */
fun limitMinutesLeft(shield: ShieldEntity, usageMillis: Long): Int? =
    if (shield.timeLimitMinutes <= 0) null else ((shield.timeLimitMinutes * 60_000L - usageMillis + 59_999L) / 60_000L).toInt().coerceAtLeast(1)

/** The longest time to open an app for at once. One visit is mostly 3 to 7 minutes, so this is plenty for a video. */
const val MAX_OPEN_MINUTES = 20

/** The ways out that should stay short: an emergency, an early break and the last minutes before bedtime. The question starts with these too. */
val SHORT_MINUTES = listOf(2, 5)

/** The times under "Other": every minute up to 10, then bigger steps. Never more than what is left. Empty when the short ones say it all. */
fun otherMinutes(minutesLeft: Int?): List<Int> {
    val most = (minutesLeft ?: MAX_OPEN_MINUTES).coerceAtMost(MAX_OPEN_MINUTES)
    return if (most <= SHORT_MINUTES.last()) emptyList() else ((1..10) + listOf(12, 15, MAX_OPEN_MINUTES)).filter { it < most } + most
}

/** The choices that fit in the time that is left. */
fun minuteChoices(minutesLeft: Int?, all: List<Int> = SHORT_MINUTES): List<Int> {
    if (minutesLeft == null) return all
    val left = minutesLeft.coerceAtLeast(1)
    return (all.filter { it < left } + left.coerceAtMost(all.last())).distinct()
}
