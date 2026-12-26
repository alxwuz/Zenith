package com.etrisad.zenith.ui.viewmodel

import com.etrisad.zenith.data.model.AppCategory

/** The days an average may divide by: from the first recorded day up to now. */
internal fun countedDays(days: List<Long>, firstRecorded: Long?, now: Long): List<Long> =
    if (firstRecorded == null) emptyList() else days.filter { it in firstRecorded..now }

/** A day nothing is known about is neither a success nor part of an average. */
internal val DailyUsage.hasData: Boolean get() = totalTime > 0L || hasDatabaseRecord || hasSystemData

/** Weeks from before there was data are left out. The newest week always stays. */
internal fun <T> dropEmptyWeeks(weeks: List<List<T>>, hasData: (T) -> Boolean): List<List<T>> =
    weeks.drop(weeks.indexOfFirst { week -> week.any(hasData) }.let { if (it >= 0) it else (weeks.size - 1).coerceAtLeast(0) })

/** An app is only "very intense" with an hour or more on the days it was on top. */
internal fun isHeavyUse(topDayTimes: List<Long>): Boolean = topDayTimes.isNotEmpty() && topDayTimes.average() >= 3_600_000

/** Two categories with one name cannot be told apart. Keeping your own name is fine. */
internal fun isCategoryNameTaken(name: String, categories: List<AppCategory>, ownId: String?): Boolean {
    val wanted = name.trim()
    if (categories.any { it.id == ownId && it.label.trim().equals(wanted, ignoreCase = true) }) return false
    return (categories + AppCategory.builtIns).any { it.id != ownId && it.label.trim().equals(wanted, ignoreCase = true) }
}

/** All lines of one chart use the same unit: whole hours, or else minutes. */
internal fun axisLabel(millis: Long, stepMillis: Long): String = when {
    millis == 0L -> "0"
    stepMillis % 3_600_000L == 0L -> "${millis / 3_600_000L}h"
    else -> "${millis / 60_000L}m"
}

/** A third of the chart's height: always a round number, with room for the tallest bar. */
internal fun chartStep(longestMillis: Long): Long {
    val minutes = longestMillis * 1.05f / 60_000f / 3f
    val nice = listOf(5, 10, 15, 20, 30, 40, 60, 120, 180, 240, 300, 360, 480)
    return (nice.firstOrNull { it >= minutes } ?: 480) * 60_000L
}

/** How [today] compares with the average of the last seven days. */
internal fun weekTrend(today: Long, average: Long): String {
    if (average <= 0L) return "No 7-day average"
    val percent = Math.round((today - average) * 100f / average)
    return when {
        percent < 0 -> "${-percent}% less"
        percent > 0 -> "$percent% more"
        else -> "The same"
    }
}

/** The database is behind the running day by some minutes, and on the first day it is empty. [live] is what the rest of the page shows for today. */
internal fun withToday(history: List<DailyUsage>, live: DailyUsage?, period: List<Long>, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): List<DailyUsage> {
    fun day(millis: Long) = java.time.Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()
    if (live == null || live.totalTime <= 0L || period.none { day(it) == day(live.date) }) return history
    val (today, others) = history.partition { day(it.date) == day(live.date) }
    return others + (today.maxByOrNull { it.totalTime }?.takeIf { it.totalTime >= live.totalTime } ?: live.copy(hasDatabaseRecord = true))
}

/**
 * "Target met 5 days in a row", counted back from yesterday, or null below two days. Today is not over, so it does not count yet;
 * but once it is over the target, the row has ended. A day without any time was not measured and ends it too.
 */
internal fun targetStreakLine(history: List<DailyUsage>, targetMillis: Long, since: Long = 0L): String? {
    if (targetMillis <= 0) return null
    val days = history.sortedByDescending { it.date }
    if ((days.firstOrNull { it.isLive }?.totalTime ?: 0L) > targetMillis) return null
    // The day it was set counts.
    val past = days.filter { !it.isLive && it.date > since - 86_400_000L }
    val met = past.takeWhile { it.totalTime in 1..targetMillis }.size
    // Home only knows three weeks.
    return if (met < 2) null else "Target met $met${if (met == past.size && met >= 20) " or more" else ""} days in a row"
}
