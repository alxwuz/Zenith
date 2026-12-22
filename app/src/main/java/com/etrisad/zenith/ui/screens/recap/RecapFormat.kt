package com.etrisad.zenith.ui.screens.recap

import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.AppStringsHolder
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

internal fun formatHoursMinutes(ms: Long): String {
    val minutes = (ms / 60_000L).coerceAtLeast(0L)
    return "${minutes / 60}h ${(minutes % 60).toString().padStart(2, '0')}m"
}

internal fun formatHoursDecimal(ms: Long): String {
    val tenths = (ms / 360_000L).coerceAtLeast(0L)
    return "${tenths / 10}.${tenths % 10}"
}

internal fun formatShort(ms: Long): String {
    val minutes = (ms / 60_000L).coerceAtLeast(0L)
    return if (minutes >= 60) "${minutes / 60}h ${(minutes % 60).toString().padStart(2, '0')}m" else "${minutes}m"
}

internal fun hourLabel(hour: Int): String {
    val h = ((hour % 24) + 24) % 24
    val suffix = if (h < 12) "AM" else "PM"
    val display = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return "$display $suffix"
}

internal fun weekdayName(index: Int): String =
    DayOfWeek.of(((index % 7) + 7) % 7 + 1).getDisplayName(TextStyle.FULL, Locale.getDefault())

internal fun percentMore(a: Long, b: Long): Int =
    if (b <= 0L || a <= 0L) -1 else ((a - b) * 100f / b).roundToInt()

internal fun daysLabel(days: Int): String = AppStringsHolder.current.count(days, StringKey.Text.oneDay, StringKey.Text.manyDays)

internal fun appsLabel(apps: Int): String = AppStringsHolder.current.count(apps, StringKey.Text.oneApp, StringKey.Text.manyApps)
