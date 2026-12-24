package com.etrisad.zenith.service

import com.etrisad.zenith.data.preferences.UserPreferences
import java.util.Calendar

/** Whether it is bedtime, or the half hour before it. Both services ask here, on every app that opens and at every full minute. */
object BedtimeClock {
    private const val WIND_DOWN_MINUTES = 30
    private const val DAY = 1440

    data class Status(val isBedtime: Boolean, val isWindDown: Boolean)

    fun status(preferences: UserPreferences, dayOfWeek: Int, minuteOfDay: Int): Status {
        if (!preferences.bedtimeEnabled) return Status(isBedtime = false, isWindDown = false)
        val start = minutes(preferences.bedtimeStartTime, 22 * 60)
        val end = minutes(preferences.bedtimeEndTime, 7 * 60)
        val length = (end - start + DAY) % DAY
        // How long ago the last evening started, and which day that was.
        val sinceStart = (minuteOfDay - start + DAY) % DAY
        val eveningDay = if (minuteOfDay >= start) dayOfWeek else before(dayOfWeek)
        val isBedtime = sinceStart < length && eveningDay in preferences.bedtimeDays
        val untilStart = (start - minuteOfDay + DAY) % DAY
        val nextEveningDay = if (minuteOfDay < start) dayOfWeek else dayOfWeek % 7 + 1
        val isWindDown = !isBedtime && untilStart in 1..WIND_DOWN_MINUTES && nextEveningDay in preferences.bedtimeDays
        return Status(isBedtime, isWindDown)
    }

    fun now(preferences: UserPreferences): Status = Calendar.getInstance().run {
        status(preferences, get(Calendar.DAY_OF_WEEK), get(Calendar.HOUR_OF_DAY) * 60 + get(Calendar.MINUTE))
    }

    /** True when bedtime or wind down began or ended since the services last looked. */
    fun hasChanged(preferences: UserPreferences): Boolean = now(preferences).let {
        it.isBedtime != SharedMonitoringState.isBedtimeActive || it.isWindDown != SharedMonitoringState.isWindDownActive
    }

    /** For the notification at the start of wind down, which can also come late: after a change, or when the phone slept. */
    fun windDownLine(preferences: UserPreferences?, minuteOfDay: Int = Calendar.getInstance().run { get(Calendar.HOUR_OF_DAY) * 60 + get(Calendar.MINUTE) }): String {
        val left = minutesUntilBedtime(preferences, minuteOfDay)
        return if (left == 1) "Bedtime is in 1 minute." else "Bedtime is in $left minutes. Get ready for bed."
    }

    /** The notification goes by itself when bedtime starts. */
    fun minutesUntilBedtime(preferences: UserPreferences?, minuteOfDay: Int = Calendar.getInstance().run { get(Calendar.HOUR_OF_DAY) * 60 + get(Calendar.MINUTE) }): Int =
        (minutes(preferences?.bedtimeStartTime.orEmpty(), 22 * 60) - minuteOfDay + DAY) % DAY

    /** A new day opens a used-up app again, but not into the night: then it is the end of bedtime. Null when the new day starts outside of it. */
    fun nightOverNewDay(preferences: UserPreferences?, packageName: String, dayOfWeek: Int, minuteOfDay: Int, dayStart: Int): String? {
        if (preferences == null || packageName in preferences.bedtimeWhitelistedPackages) return null
        val newDay = if (minuteOfDay < dayStart) dayOfWeek else dayOfWeek % 7 + 1
        return preferences.bedtimeEndTime.takeIf { status(preferences, newDay, dayStart).isBedtime }
    }

    private fun before(day: Int) = if (day == 1) 7 else day - 1

    private fun minutes(time: String, fallback: Int): Int {
        val parts = time.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: return fallback
        return (hour * 60 + (parts.getOrNull(1)?.toIntOrNull() ?: 0)) % DAY
    }
}
