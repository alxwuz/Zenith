package com.etrisad.zenith.util

import java.util.Calendar

/** How much of the day is over, from 0 to 1, when a day starts at [dayStartHour]. */
fun dayProgress(now: Long, dayStartHour: Int): Float {
    val calendar = Calendar.getInstance().apply { timeInMillis = now }
    val minute = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    return ((minute - dayStartHour * 60 + 1440) % 1440) / 1440f
}

/** The part of a day's [hours] (by clock hour) that was over at the same time of day; the running hour counts for its share. */
fun usageUntil(hours: Map<Int, Long>, progress: Float, dayStartHour: Int): Long {
    val passed = progress * 24
    return (0 until 24).sumOf { index ->
        ((hours[(dayStartHour + index) % 24] ?: 0L) * (passed - index).coerceIn(0f, 1f)).toLong()
    }
}
