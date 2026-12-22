package com.etrisad.zenith.util

import java.util.Calendar

/**
 * A daily window such as 22:00-07:00 on chosen weekdays (Calendar.DAY_OF_WEEK values), shared by
 * bedtime, wind-down, grace period, lockdown, Do Not Disturb and schedules so they all agree.
 *
 * A window that crosses midnight belongs to the day it starts: 01:00 on Saturday is inside
 * Friday's 22:00-02:00. Equal start and end means the window is empty.
 */
data class TimeWindow(val startMinutes: Int, val endMinutes: Int, val days: Set<Int> = ALL_DAYS) {

    fun isActive(dayOfWeek: Int, minuteOfDay: Int): Boolean = when {
        startMinutes == endMinutes -> false
        startMinutes < endMinutes -> dayOfWeek in days && minuteOfDay in startMinutes until endMinutes
        minuteOfDay >= startMinutes -> dayOfWeek in days
        minuteOfDay < endMinutes -> previousDay(dayOfWeek) in days
        else -> false
    }

    fun isActive(cal: Calendar): Boolean =
        isActive(cal.get(Calendar.DAY_OF_WEEK), cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE))

    fun isActiveNow(nowMillis: Long = System.currentTimeMillis()): Boolean =
        isActive(Calendar.getInstance().apply { timeInMillis = nowMillis })

    /** Minutes until the next start on a chosen day; null when no day is chosen. */
    fun minutesUntilStart(dayOfWeek: Int, minuteOfDay: Int): Int? =
        (0..7).firstOrNull { ahead -> (ahead > 0 || startMinutes > minuteOfDay) && (dayOfWeek - 1 + ahead) % 7 + 1 in days }
            ?.let { ahead -> ahead * 24 * 60 + startMinutes - minuteOfDay }

    companion object {
        val ALL_DAYS: Set<Int> = (Calendar.SUNDAY..Calendar.SATURDAY).toSet()

        fun previousDay(dayOfWeek: Int): Int = if (dayOfWeek == Calendar.SUNDAY) Calendar.SATURDAY else dayOfWeek - 1

        /** "HH:mm" to minutes after midnight; [default] when the hour can't be read. */
        fun parseMinutes(time: String, default: Int = 0): Int {
            val parts = time.split(":")
            val hours = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: return default
            return hours * 60 + (parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0)
        }

        fun of(start: String, end: String, days: Set<Int>, defaultStart: Int = 0, defaultEnd: Int = 0) =
            TimeWindow(parseMinutes(start, defaultStart), parseMinutes(end, defaultEnd), days)
    }
}
