package com.etrisad.zenith.service

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.data.preferences.ForegroundNotificationStatusMode

data class ActiveFocusSummary(
    val goals: Int,
    val shields: Int,
    val schedules: Int
)

object NotificationStatusFormatter {
    fun format(
        mode: ForegroundNotificationStatusMode,
        dailyUsageMillis: Long,
        activeFocusSummary: ActiveFocusSummary
    ): String {
        return when (mode) {
            ForegroundNotificationStatusMode.DAILY_USAGE ->
                AppStringsHolder.current.t(StringKey.Text.usageToday, formatDuration(dailyUsageMillis))
            ForegroundNotificationStatusMode.ACTIVE_FOCUS ->
                formatActiveFocus(activeFocusSummary)
            ForegroundNotificationStatusMode.DEFAULT ->
                AppStringsHolder.current.t(StringKey.Text.protectingYourFocus)
        }
    }

    fun formatDuration(millis: Long): String {
        val totalMinutes = (millis.coerceAtLeast(0L) / 60000L).toInt()
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60

        return when {
            hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
            hours > 0 -> "${hours}h"
            else -> "${minutes}m"
        }
    }

    private fun formatActiveFocus(summary: ActiveFocusSummary): String {
        val parts = buildList {
            if (summary.goals > 0) add(AppStringsHolder.current.count(summary.goals, StringKey.Text.oneGoal, StringKey.Text.manyGoals))
            if (summary.shields > 0) add(AppStringsHolder.current.count(summary.shields, StringKey.Text.oneShield, StringKey.Text.manyShields))
            if (summary.schedules > 0) add(AppStringsHolder.current.count(summary.schedules, StringKey.Text.oneSchedule, StringKey.Text.manySchedules))
        }

        return if (parts.isEmpty()) {
            AppStringsHolder.current.t(StringKey.Text.noActiveFocusRules)
        } else {
            AppStringsHolder.current.t(StringKey.Text.activeFocus, parts.joinToString(", "))
        }
    }
}
