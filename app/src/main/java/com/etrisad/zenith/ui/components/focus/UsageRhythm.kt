package com.etrisad.zenith.ui.components.focus

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.etrisad.zenith.data.local.entity.HourlyUsageEntity
import java.time.LocalDate

/**
 * When the phone is usually used: [hours] is the part of a day's use in each hour of the clock, [days] the part of a week's use from Monday to Sunday.
 * Both add up to 1. Only the shape counts, not how much it was: the limit says how much.
 */
class UsageRhythm(val hours: List<Double>, val days: List<Double>) {

    /** The part of a day's use that is usually over at [minute] of the clock, for a day that starts at [startMinute]. */
    fun dayPassed(minute: Int, startMinute: Int): Double {
        fun until(at: Int) = hours.take(at / 60).sum() + (hours.getOrNull(at / 60) ?: 0.0) * (at % 60) / 60
        val passed = until(minute) - until(startMinute)
        return (if (minute >= startMinute) passed else passed + 1.0).coerceIn(0.0, 1.0)
    }

    /** The same for a week. [weekday] is 1 for Monday to 7 for Sunday, and [dayPassed] of it is over. */
    fun weekPassed(weekday: Int, dayPassed: Double): Double = (days.take(weekday - 1).sum() + days[weekday - 1] * dayPassed).coerceIn(0.0, 1.0)

    companion object {
        /** Without a history: the same every day, evenly from 7:00 to 23:00. */
        val EVEN = UsageRhythm(List(24) { if (it in 7..22) 1.0 / 16 else 0.0 }, List(7) { 1.0 / 7 })

        /** What the screens use. It is learned again once a day. */
        var current by mutableStateOf(EVEN)

        /** How many days back it looks. Older hours are not kept. */
        const val DAYS = 21L
        private const val LEAST_MILLIS = 10 * 60_000L

        /** Learns from the totals of whole days. With few days it stays close to [EVEN], so one odd day can't bend it much. */
        fun learn(totals: List<HourlyUsageEntity>): UsageRhythm {
            val byDay = totals.filter { it.hour in 0..23 }.groupBy { it.date }.filterValues { day -> day.sumOf { it.usageTimeMillis } >= LEAST_MILLIS }
            if (byDay.isEmpty()) return EVEN
            // Every day counts the same: a day with much use must not decide alone.
            val hours = DoubleArray(24)
            byDay.values.forEach { day ->
                val total = day.sumOf { it.usageTimeMillis }.toDouble()
                day.forEach { hours[it.hour] += it.usageTimeMillis / total / byDay.size }
            }
            val sums = byDay.entries.groupBy({ LocalDate.parse(it.key).dayOfWeek.value }, { day -> day.value.sumOf { it.usageTimeMillis }.toDouble() })
            val usual = sums.values.flatten().average()
            val weekdays = (1..7).map { sums[it]?.average() ?: usual }
            fun trust(seen: Double, enough: Double) = seen / (seen + enough)
            val hourTrust = trust(byDay.size.toDouble(), 5.0)
            val dayTrust = trust(byDay.size / 7.0, 2.0)
            return UsageRhythm(
                hours.mapIndexed { hour, part -> part * hourTrust + EVEN.hours[hour] * (1 - hourTrust) },
                weekdays.mapIndexed { day, part -> part / weekdays.sum() * dayTrust + EVEN.days[day] * (1 - dayTrust) }
            )
        }
    }
}
