package com.etrisad.zenith.ui.viewmodel

import com.etrisad.zenith.util.DateTimeUtils
import java.time.LocalDate
import java.time.ZoneId

/** First and last day of the month or year that lies [offset] periods back. */
internal fun StatsRange.dates(offset: Int, today: LocalDate = LocalDate.now()): Pair<LocalDate, LocalDate> = when (this) {
    StatsRange.MONTHLY -> today.withDayOfMonth(1).minusMonths(offset.toLong()).let { it to it.plusMonths(1).minusDays(1) }
    StatsRange.YEARLY -> today.withDayOfYear(1).minusYears(offset.toLong()).let { it to it.plusYears(1).minusDays(1) }
}

/** The same days as the "yyyy-MM-dd" keys used in the database. */
internal fun StatsRange.dateKeys(offset: Int): Pair<String, String> =
    dates(offset).let { (start, end) -> start.toString() to end.toString() }

internal fun StatsRange.label(offset: Int): String =
    dates(offset).let { (start, end) -> DateTimeUtils.formatDateRange(start.millis(), end.millis()) }

internal fun StatsRange.dayMillis(offset: Int): List<Long> =
    dates(offset).let { (start, end) -> (0 until start.until(end.plusDays(1), java.time.temporal.ChronoUnit.DAYS)).map { start.plusDays(it).millis() } }

private fun LocalDate.millis(): Long = atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
