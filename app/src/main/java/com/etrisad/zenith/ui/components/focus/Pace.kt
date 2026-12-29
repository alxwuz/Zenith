package com.etrisad.zenith.ui.components.focus

import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.readableTime
import java.time.Instant
import java.time.ZoneId

/** Where a limit should be by now, when its time goes like the phone is usually used. */
data class Pace(
    /** The part of the limit that should still be left, 0 to 1: the place of the mark on the bar. */
    val left: Float,
    /** Like "40 min over pace". */
    val line: String,
    val isOver: Boolean
)

private fun paceOf(limit: Long, used: Long, passed: Double): Pace {
    val over = used - (limit * passed).toLong()
    val near = (limit / 20).coerceAtLeast(60_000L)
    return Pace(
        left = (1.0 - passed).toFloat(),
        line = when {
            over > near -> "${readableTime(over)} over pace"
            over < -near -> "${readableTime(-over)} under pace"
            else -> "On pace"
        },
        isOver = over > near
    )
}

/** The part of the day or the week that is usually over at [now]. */
private fun passed(period: LimitPeriod, now: Long, dayStartHour: Int, dayStartMinute: Int, rhythm: UsageRhythm): Double {
    val clock = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
    val day = rhythm.dayPassed(clock.hour * 60 + clock.minute, dayStartHour * 60 + dayStartMinute)
    // The same day as the counted time: with a day that starts at 4:00 it is still Sunday at 3:00.
    return if (period == LimitPeriod.DAILY) day else rhythm.weekPassed(DateTimeUtils.runningDay(now, dayStartHour, dayStartMinute).dayOfWeek.value, day)
}

/** Null for a daily limit, and when the week's time is used up. */
fun weekPace(
    shield: ShieldEntity, usedMillis: Long, now: Long,
    dayStartHour: Int = SharedMonitoringState.cachedDayStartHour, dayStartMinute: Int = SharedMonitoringState.cachedDayStartMinute,
    rhythm: UsageRhythm = UsageRhythm.current
): Pace? {
    val limit = shield.timeLimitMinutes * 60_000L
    if (shield.limitPeriod != LimitPeriod.WEEKLY || limit <= 0L || usedMillis >= limit) return null
    return paceOf(limit, usedMillis, passed(LimitPeriod.WEEKLY, now, dayStartHour, dayStartMinute, rhythm))
}

/** All daily or all weekly limits together, for the top of the Focus page. */
data class TotalPace(val used: Long, val limit: Long, val pace: Pace)

/** Null when no limit of this [period] counts now. Paused ones and those that are off today don't. */
fun totalPace(
    shields: List<ShieldEntity>, period: LimitPeriod, now: Long, dayOfWeek: Int,
    dayStartHour: Int = SharedMonitoringState.cachedDayStartHour, dayStartMinute: Int = SharedMonitoringState.cachedDayStartMinute,
    rhythm: UsageRhythm = UsageRhythm.current
): TotalPace? {
    val counted = shields.filter { it.limitPeriod == period && it.timeLimitMinutes > 0 && !limitStatus(it, now, dayOfWeek).isQuiet }
    if (counted.isEmpty()) return null
    val limit = counted.sumOf { it.timeLimitMinutes * 60_000L }
    val used = limit - counted.sumOf { it.remainingTimeMillis.coerceIn(0L, it.timeLimitMinutes * 60_000L) }
    return TotalPace(used, limit, paceOf(limit, used, passed(period, now, dayStartHour, dayStartMinute, rhythm)))
}
