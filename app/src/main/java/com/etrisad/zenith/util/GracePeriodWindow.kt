package com.etrisad.zenith.util

/**
 * Pure helpers for the grace period window ("HH:mm" start/end, may cross midnight).
 */
object GracePeriodWindow {
    private const val DAY_MINUTES = 24 * 60

    fun parseMinutes(time: String): Int? = try {
        val (h, m) = time.split(":").map { it.trim().toInt() }
        if (h in 0..23 && m in 0..59) h * 60 + m else null
    } catch (_: Exception) {
        null
    }

    fun format(minutes: Int): String {
        val normalized = ((minutes % DAY_MINUTES) + DAY_MINUTES) % DAY_MINUTES
        return "%02d:%02d".format(normalized / 60, normalized % 60)
    }

    /** Window length in minutes; 0 if either time is invalid or both are equal. */
    fun durationMinutes(start: String, end: String): Int {
        val s = parseMinutes(start) ?: return 0
        val e = parseMinutes(end) ?: return 0
        return ((e - s) + DAY_MINUTES) % DAY_MINUTES
    }

    fun isValid(start: String, end: String, maxMinutes: Int): Boolean =
        durationMinutes(start, end) in 1..maxMinutes

    /**
     * New window after the user picks [newStart]. If the current end no longer makes a valid
     * window, the end moves with the start, keeping the previous length (capped at [maxMinutes]).
     *
     * Previously the new start was checked against the old end and rejected, so with a two-hour
     * cap the window could only be moved in awkward two-hour hops (#127).
     */
    fun withStart(newStart: String, currentStart: String, currentEnd: String, maxMinutes: Int): Pair<String, String>? {
        val startMin = parseMinutes(newStart) ?: return null
        if (isValid(newStart, currentEnd, maxMinutes)) return newStart to currentEnd
        val length = keptLength(currentStart, currentEnd, maxMinutes)
        return newStart to format(startMin + length)
    }

    /** Mirror of [withStart] for when the user picks [newEnd]: the start follows if needed. */
    fun withEnd(newEnd: String, currentStart: String, currentEnd: String, maxMinutes: Int): Pair<String, String>? {
        val endMin = parseMinutes(newEnd) ?: return null
        if (isValid(currentStart, newEnd, maxMinutes)) return currentStart to newEnd
        val length = keptLength(currentStart, currentEnd, maxMinutes)
        return format(endMin - length) to newEnd
    }

    private fun keptLength(start: String, end: String, maxMinutes: Int): Int =
        durationMinutes(start, end).coerceIn(1, maxMinutes)
}
