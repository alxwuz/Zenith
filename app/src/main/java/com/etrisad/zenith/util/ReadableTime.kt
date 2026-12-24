package com.etrisad.zenith.util

/** "1 h 59 min", "24 min" or "under 1 min". [roundUp] is for time that is left, so it never says 0 too early. */
fun readableTime(millis: Long, roundUp: Boolean = false): String {
    val minutes = if (roundUp) (millis + 59_999L) / 60_000L else millis / 60_000L
    return if (minutes <= 0L) (if (millis > 0L) "under 1 min" else "0 min") else readableMinutes(minutes.toInt())
}

fun readableMinutes(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> "$rest min"
        rest == 0 -> "$hours h"
        else -> "$hours h $rest min"
    }
}
