package com.etrisad.zenith.ui.viewmodel

import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.service.BedtimeClock
import java.util.Calendar

/** Nights that began before [until] (yyyy-MM-dd) had these times. Kept so a new time does not rewrite old nights. */
data class OldBedtime(val until: String, val start: String, val end: String)

fun bedtimeOfNight(night: String, log: List<OldBedtime>, start: String, end: String): Pair<String, String> =
    log.filter { it.until > night }.minByOrNull { it.until }?.let { it.start to it.end } ?: (start to end)

/** The first change of a day counts: its old times are the ones the nights before really had. */
fun withOldBedtime(log: List<OldBedtime>, today: String, start: String, end: String): List<OldBedtime> =
    if (log.any { it.until == today }) log else (log + OldBedtime(today, start, end)).takeLast(30)

fun encodeOldBedtimes(log: List<OldBedtime>): String = log.joinToString(";") { "${it.until},${it.start},${it.end}" }

fun decodeOldBedtimes(text: String): List<OldBedtime> = text.split(";").mapNotNull { entry ->
    entry.split(",").takeIf { it.size == 3 }?.let { OldBedtime(it[0], it[1], it[2]) }
}

private fun clock(time: String, hour: Int): Pair<Int, Int> {
    val parts = time.split(":")
    return (parts.getOrNull(0)?.toIntOrNull() ?: hour) to (parts.getOrNull(1)?.toIntOrNull() ?: 0)
}

/** Start and end of the night that begins on the date of [day]. */
fun bedtimeNight(day: Calendar, start: String, end: String): Pair<Long, Long> {
    val (startH, startM) = clock(start, 22)
    val (endH, endM) = clock(end, 7)
    fun at(hour: Int, minute: Int, daysLater: Int) = (day.clone() as Calendar).apply {
        add(Calendar.DAY_OF_YEAR, daysLater)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val crosses = endH * 60 + endM <= startH * 60 + startM
    return at(startH, startM, 0) to at(endH, endM, if (crosses) 1 else 0)
}

fun bedtimeMinutes(start: String, end: String): Int {
    val (startH, startM) = clock(start, 22)
    val (endH, endM) = clock(end, 7)
    return ((endH * 60 + endM) - (startH * 60 + startM) + 1440) % 1440
}

/** What the page says under "Turn on" when turning on would close apps at once. */
fun closesNowLine(preferences: UserPreferences, dayOfWeek: Int, minuteOfDay: Int): String? =
    if (BedtimeClock.status(preferences.copy(bedtimeEnabled = true), dayOfWeek, minuteOfDay).isBedtime) {
        "Your apps would close right now, until ${preferences.bedtimeEndTime}."
    } else null
