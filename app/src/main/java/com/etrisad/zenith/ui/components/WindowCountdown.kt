package com.etrisad.zenith.ui.components

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.util.TimeWindow
import java.time.LocalTime
import java.util.Calendar

/** Whether a daily window is open now, and what to say about it: "Starts in" and "8h 21m". */
class WindowCountdown(val isActive: Boolean, val label: String, val time: String)

/** The countdown of Lockdown, Grace Period and Bedtime. */
fun windowCountdown(
    window: TimeWindow,
    now: LocalTime,
    endsInLabel: String,
    startsInLabel: String = AppStringsHolder.current.t(StringKey.Text.startsIn),
    dayOfWeek: Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK),
): WindowCountdown {
    val minute = now.hour * 60 + now.minute
    val day = 24 * 60
    val isActive = window.isActive(dayOfWeek, minute)
    // The end can lie past midnight, so it is counted around the clock.
    val left = if (isActive) (window.endMinutes - minute + day) % day else window.minutesUntilStart(dayOfWeek, minute)
    val text = left?.let {
        listOfNotNull("${it / day}d".takeIf { _ -> it >= day }, "${it % day / 60}h".takeIf { _ -> it >= 60 }, "${it % 60}m".takeIf { _ -> it < day }).joinToString(" ")
    } ?: "–"
    return WindowCountdown(isActive, if (isActive) endsInLabel else startsInLabel, text)
}
