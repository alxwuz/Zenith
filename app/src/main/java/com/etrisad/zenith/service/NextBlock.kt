package com.etrisad.zenith.service

import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.preferences.UserPreferences

/** What closes apps next, or now. */
data class NextBlock(val name: String, val time: String, val isNow: Boolean, val daysAhead: Int, val isBedtime: Boolean)

/** [dayOfWeek] is 1 (Sunday) to 7. Bedtime counts like a schedule, but while it is on it comes first: it closes the most. Then the one that ends last. Null when nothing is planned. */
fun nextBlock(schedules: List<ScheduleEntity>, preferences: UserPreferences, dayOfWeek: Int, minuteOfDay: Int): NextBlock? {
    val bedtime = ScheduleEntity(
        id = BEDTIME, name = "Bedtime", packageNames = emptyList(), startTime = preferences.bedtimeStartTime, endTime = preferences.bedtimeEndTime,
        mode = ScheduleMode.BLOCK, activeDays = preferences.bedtimeDays
    )
    val all = schedules.filter { it.isActive } + listOfNotNull(bedtime.takeIf { preferences.bedtimeEnabled })
    return all.mapNotNull { schedule ->
        val parsed = ParsedSchedule.from(schedule)
        if (parsed.isOn(dayOfWeek, minuteOfDay)) return@mapNotNull (if (schedule.id == BEDTIME) -DAY_MINUTES * 2 else parsed.minutesLeft(minuteOfDay) * -1 - 1) to NextBlock(schedule.name, schedule.endTime, true, 0, schedule.id == BEDTIME)
        val days = (0..7).firstOrNull { ahead -> (dayOfWeek - 1 + ahead) % 7 + 1 in schedule.activeDays && (ahead > 0 || parsed.startMinutes > minuteOfDay) } ?: return@mapNotNull null
        days * DAY_MINUTES + parsed.startMinutes - minuteOfDay to NextBlock(schedule.name, schedule.startTime, false, days, schedule.id == BEDTIME)
    }.minByOrNull { it.first }?.second
}

private const val BEDTIME = -77L
private const val DAY_MINUTES = 1440

private val DAYS = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")

/** "Homework at 16:00". [today] is a day of [java.util.Calendar]. A long name gives way: the time is what counts. */
fun NextBlock.line(today: Int): String {
    val short = if (name.length > 22) name.take(20).trimEnd() + "…" else name
    return when {
        isNow -> "$short until $time"
        daysAhead == 0 -> "$short at $time"
        daysAhead == 1 -> "$short tomorrow"
        else -> "$short on ${DAYS[(today - 1 + daysAhead) % 7]}"
    }
}
