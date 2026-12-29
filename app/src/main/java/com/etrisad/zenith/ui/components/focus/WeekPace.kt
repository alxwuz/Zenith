package com.etrisad.zenith.ui.components.focus

import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.readableTime
import java.time.DayOfWeek
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Where a weekly limit should be by now, when its time is spread evenly from Monday to Monday. */
data class WeekPace(
    /** The part of the limit that should still be left, 0 to 1: the place of the mark on the bar. */
    val left: Float,
    /** Like "40 min over pace". */
    val line: String,
    val isOver: Boolean
)

/** Null for a daily limit, and when the week's time is used up. */
fun weekPace(
    shield: ShieldEntity, usedMillis: Long, now: Long,
    dayStartHour: Int = SharedMonitoringState.cachedDayStartHour, dayStartMinute: Int = SharedMonitoringState.cachedDayStartMinute
): WeekPace? {
    val limit = shield.timeLimitMinutes * 60_000L
    if (shield.limitPeriod != LimitPeriod.WEEKLY || limit <= 0L || usedMillis >= limit) return null
    // The same Monday as the counted time: a week starts when its first day does.
    val monday = DateTimeUtils.runningDay(now, dayStartHour, dayStartMinute).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val start = monday.atTime(dayStartHour, dayStartMinute).atZone(ZoneId.systemDefault())
    val from = start.toInstant().toEpochMilli()
    val passed = ((now - from).toDouble() / (start.plusWeeks(1).toInstant().toEpochMilli() - from)).coerceIn(0.0, 1.0)
    val over = usedMillis - (limit * passed).toLong()
    val near = (limit / 50).coerceAtLeast(60_000L)
    return WeekPace(
        left = (1.0 - passed).toFloat(),
        line = when {
            over > near -> "${readableTime(over)} over pace"
            over < -near -> "${readableTime(-over)} under pace"
            else -> "On pace"
        },
        isOver = over > near
    )
}
