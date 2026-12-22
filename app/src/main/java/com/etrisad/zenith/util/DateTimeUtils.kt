package com.etrisad.zenith.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateTimeUtils {
    private val dateFormatTL = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    }

    fun getDateFormat(): SimpleDateFormat =
        // The cached formatter keeps its first time zone; follow the phone when the user travels.
        dateFormatTL.get()!!.apply { timeZone = java.util.TimeZone.getDefault() }

    /** One letter per day in the phone's language, Sunday first like [Calendar.DAY_OF_WEEK]. */
    fun weekdayLetters(): List<String> = (0..6).map {
        java.time.DayOfWeek.SUNDAY.plus(it.toLong()).getDisplayName(java.time.format.TextStyle.NARROW_STANDALONE, Locale.getDefault())
    }

    fun getDayStartTime(
        now: Long = System.currentTimeMillis(),
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, dayStartHour)
            set(Calendar.MINUTE, dayStartMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayDayStart = cal.timeInMillis
        return if (now >= todayDayStart) todayDayStart
        else {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            cal.timeInMillis
        }
    }

    fun getDayStartDateString(
        now: Long = System.currentTimeMillis(),
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): String {
        val dayStart = getDayStartTime(now, dayStartHour, dayStartMinute)
        return getDateFormat().format(Date(dayStart))
    }

    /** Start of the app day that lies [days] days before the running one. */
    fun dayStartBefore(days: Int, dayStartHour: Int, dayStartMinute: Int, now: Long = System.currentTimeMillis()): Long =
        Calendar.getInstance().apply {
            timeInMillis = getDayStartTime(now, dayStartHour, dayStartMinute)
            add(Calendar.DAY_OF_YEAR, -days)
        }.timeInMillis

    /** Change in percent; any use after none counts as +100%. */
    fun percentChange(today: Long, before: Long): Float =
        if (before > 0) (today - before).toFloat() / before * 100 else if (today > 0) 100f else 0f

    /** Monday of the week that [appDay] (yyyy-MM-dd) falls in. */
    fun weekStartOf(appDay: String): String =
        java.time.LocalDate.parse(appDay).with(java.time.DayOfWeek.MONDAY).toString()

    fun getDayStartForDate(
        dateMillis: Long,
        dayStartHour: Int = 0,
        dayStartMinute: Int = 0
    ): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dateMillis
            set(Calendar.HOUR_OF_DAY, dayStartHour)
            set(Calendar.MINUTE, dayStartMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun formatDateRange(
        startMillis: Long,
        endMillis: Long,
        locale: Locale = Locale.getDefault()
    ): String {
        val startCal = Calendar.getInstance().apply { timeInMillis = startMillis }
        val endCal = Calendar.getInstance().apply { timeInMillis = endMillis }
        val dayFmt = SimpleDateFormat("d", locale)
        val dayMonthFmt = SimpleDateFormat("d MMM", locale)
        val fullFmt = SimpleDateFormat("d MMM yyyy", locale)
        val sameDay = startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR) &&
                startCal.get(Calendar.DAY_OF_YEAR) == endCal.get(Calendar.DAY_OF_YEAR)
        if (sameDay) return fullFmt.format(Date(endMillis))
        val sameMonth = startCal.get(Calendar.YEAR) == endCal.get(Calendar.YEAR) &&
                startCal.get(Calendar.MONTH) == endCal.get(Calendar.MONTH)
        return if (sameMonth) {
            "${dayFmt.format(Date(startMillis))} - ${fullFmt.format(Date(endMillis))}"
        } else {
            "${dayMonthFmt.format(Date(startMillis))} - ${fullFmt.format(Date(endMillis))}"
        }
    }
    fun isPastScheduleEnd(startMinutes: Int, endMinutes: Int, currentTotalMinutes: Int): Boolean = when {
        startMinutes == endMinutes -> false
        startMinutes < endMinutes -> currentTotalMinutes >= endMinutes
        else -> currentTotalMinutes >= endMinutes && currentTotalMinutes < startMinutes
    }
}
