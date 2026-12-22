package com.etrisad.zenith.worker

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.etrisad.zenith.R
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.usageBetween
import com.etrisad.zenith.util.DateTimeUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

class NotificationInsightsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (com.etrisad.zenith.crash.SafeMode.isEnabled(applicationContext)) return Result.success()
        val type = inputData.getString(KEY_INSIGHT_TYPE) ?: return Result.failure()
        // A plain period starts counting when the last run ended, so the hour would creep later every time.
        when (type) {
            TYPE_DAILY_RECAP -> scheduleDailyRecap(applicationContext)
            TYPE_WEEKLY_INSIGHT -> scheduleWeeklyInsight(applicationContext)
            TYPE_MONTHLY_RECAP -> scheduleMonthlyRecap(applicationContext)
        }
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.userPreferencesFlow.first()

        val channelId = "zenith_insights"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            if (manager.getNotificationChannel(channelId) == null) {
                val channel = NotificationChannel(channelId, AppStringsHolder.current.t(StringKey.ReelsShield.insights), NotificationManager.IMPORTANCE_DEFAULT)
                manager.createNotificationChannel(channel)
            }
        }

        val database = ZenithDatabase.getDatabase(applicationContext)
        val dailyUsageDao = database.dailyUsageDao()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        // Daily rows follow the user's day start.
        val now = System.currentTimeMillis()
        val todayStart = DateTimeUtils.getDayStartTime(now, prefs.dayStartHour, prefs.dayStartMinute)
        val cal = Calendar.getInstance().apply { timeInMillis = todayStart }

        when (type) {
            TYPE_DAILY_RECAP -> {
                if (!prefs.dailyRecapEnabled) return Result.success()

                val todayStr = dateFormat.format(cal.time)
                val yesterdayStart = DateTimeUtils.dayStartBefore(1, prefs.dayStartHour, prefs.dayStartMinute, now)
                val sameTimeYesterday = withContext(Dispatchers.IO) {
                    database.hourlyUsageDao().usageBetween("TOTAL", yesterdayStart, yesterdayStart + (now - todayStart)) ?: 0L
                }

                val todayTotal = withContext(Dispatchers.IO) {
                    dailyUsageDao.getUsageByDateAndPackage(todayStr, "TOTAL")?.usageTimeMillis ?: 0L
                }

                val shieldToday = withContext(Dispatchers.IO) {
                    dailyUsageDao.getUsageByDateAndPackage(todayStr, "SHIELD_TOTAL")?.usageTimeMillis ?: 0L
                }
                val goalToday = withContext(Dispatchers.IO) {
                    dailyUsageDao.getUsageByDateAndPackage(todayStr, "GOAL_TOTAL")?.usageTimeMillis ?: 0L
                }

                if (todayTotal <= 0 && shieldToday <= 0) return Result.success()

                val todayMinutes = todayTotal / 60000
                val shieldMinutes = shieldToday / 60000
                val goalMinutes = goalToday / 60000
                val otherMinutes = ((todayTotal - shieldToday - goalToday) / 60000).coerceAtLeast(0)

                val targetMinutes = prefs.screenTimeTargetMinutes
                val message = buildString {
                    append(AppStringsHolder.current.t(StringKey.Text.totalScreenTime, formatDuration(todayMinutes)))
                    if (targetMinutes > 0) {
                        val diff = todayMinutes - targetMinutes
                        if (diff > 0) append(AppStringsHolder.current.t(StringKey.Text.overTarget, formatDuration(diff)))
                        else append(AppStringsHolder.current.t(StringKey.Text.underTarget, formatDuration(-diff)))
                    }
                    if (sameTimeYesterday > 0) {
                        val change = DateTimeUtils.percentChange(todayTotal, sameTimeYesterday).toInt()
                        append(AppStringsHolder.current.t(StringKey.Text.vsThisTimeYesterday, if (change >= 0) "+" else "", change))
                    }
                }

                val detailLines = mutableListOf<String>()
                if (shieldMinutes > 0) detailLines.add(AppStringsHolder.current.t(StringKey.Text.blockedUsage, formatDuration(shieldMinutes)))
                if (goalMinutes > 0) detailLines.add(AppStringsHolder.current.t(StringKey.Text.goalUsage, formatDuration(goalMinutes)))
                if (otherMinutes > 0) detailLines.add(AppStringsHolder.current.t(StringKey.Text.otherUsage, formatDuration(otherMinutes)))

                val notification = NotificationCompat.Builder(applicationContext, channelId)
                    .setContentTitle(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.notifDailyFocusRecap))
                    .setContentText(message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(
                        if (detailLines.isNotEmpty()) "$message\n\n${detailLines.joinToString("\n")}" else message
                    ))
                    .setSmallIcon(R.drawable.ic_calendar)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setGroup("zenith_insights")
                    .build()

                manager.notify(NOTIFICATION_DAILY_RECAP, notification)
            }

            TYPE_WEEKLY_INSIGHT -> {
                if (!prefs.weeklyInsightEnabled) return Result.success()

                val todayStr = dateFormat.format(cal.time)
                val weekAgoCal = cal.clone() as Calendar; weekAgoCal.add(Calendar.DAY_OF_YEAR, -6)
                val weekAgoStr = dateFormat.format(weekAgoCal.time)

                val weeklyData = withContext(Dispatchers.IO) {
                    dailyUsageDao.getRecentUsage(weekAgoStr).first()
                }

                var weeklyTotal = 0L; var blockedTotal = 0L; var goalTotal = 0L; var dailyValues = mutableListOf<Long>()
                for (usage in weeklyData) {
                    when (usage.packageName) {
                        "TOTAL" -> { weeklyTotal += usage.usageTimeMillis; dailyValues.add(usage.usageTimeMillis / 60000) }
                        "SHIELD_TOTAL" -> blockedTotal += usage.usageTimeMillis
                        "GOAL_TOTAL" -> goalTotal += usage.usageTimeMillis
                        "OTHER_TOTAL" -> {}
                    }
                }

                if (weeklyTotal <= 0) return Result.success()

                val weeklyMinutes = weeklyTotal / 60000
                val avgDaily = if (dailyValues.isNotEmpty()) dailyValues.average().toInt() else 0
                val bestDay = dailyValues.maxOrNull() ?: 0
                val worstDay = dailyValues.minOrNull() ?: 0

                val title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.weeklyInsightTitle)
                val message = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.weeklyInsightMessage, formatDuration(weeklyMinutes))
                val detailLines = mutableListOf<String>()
                detailLines.add(AppStringsHolder.current.t(StringKey.Text.dailyAvg, formatDuration(avgDaily.toLong())))
                detailLines.add(AppStringsHolder.current.t(StringKey.Text.mostAndLeast, formatDuration(bestDay), formatDuration(worstDay)))
                if (blockedTotal > 0) detailLines.add(AppStringsHolder.current.t(StringKey.Text.blockedUsage, formatDuration(blockedTotal / 60000)))
                if (goalTotal > 0) detailLines.add(AppStringsHolder.current.t(StringKey.Text.goalUsage, formatDuration(goalTotal / 60000)))

                val notification = NotificationCompat.Builder(applicationContext, channelId)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText("$message\n\n${detailLines.joinToString("\n")}"))
                    .setSmallIcon(R.drawable.ic_analytics)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setGroup("zenith_insights")
                    .build()

                manager.notify(NOTIFICATION_WEEKLY_INSIGHT, notification)
            }

            TYPE_MONTHLY_RECAP -> {
                if (!prefs.recapNotificationEnabled) return Result.success()

                val startCal = cal.clone() as Calendar
                startCal.add(Calendar.MONTH, -1)
                startCal.set(Calendar.DAY_OF_MONTH, 1)
                val endCal = startCal.clone() as Calendar
                endCal.add(Calendar.MONTH, 1)
                endCal.add(Calendar.DAY_OF_MONTH, -1)

                val startStr = dateFormat.format(startCal.time)
                val endStr = dateFormat.format(endCal.time)

                val monthTotal = withContext(Dispatchers.IO) {
                    database.recapDao().periodTotal(startStr, endStr)
                }
                val monthDays = withContext(Dispatchers.IO) {
                    database.recapDao().activeDays(startStr, endStr)
                }
                if (monthTotal <= 0 || monthDays < 7) return Result.success()

                val monthName = SimpleDateFormat("MMMM", Locale.getDefault()).format(startCal.time)
                val openApp = android.app.PendingIntent.getActivity(
                    applicationContext,
                    REQUEST_MONTHLY_RECAP,
                    android.content.Intent(applicationContext, com.etrisad.zenith.MainActivity::class.java)
                        .putExtra("open_recap", true)
                        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )

                val message = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.monthlyRecapMessage, formatDuration(monthTotal / 60000), monthDays)
                val notification = NotificationCompat.Builder(applicationContext, channelId)
                    .setContentTitle(com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.notifRecapReady, monthName))
                    .setContentText(message)
                    .setStyle(NotificationCompat.BigTextStyle().bigText("$message\n\n" + com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Recap.notifScratchCard)))
                    .setSmallIcon(R.drawable.ic_calendar)
                    .setContentIntent(openApp)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setGroup("zenith_insights")
                    .build()

                manager.notify(NOTIFICATION_MONTHLY_RECAP, notification)
            }

            TYPE_MILESTONE -> {
                if (!prefs.trendMilestoneEnabled) return Result.success()

                val milestoneType = inputData.getString(KEY_MILESTONE_TYPE) ?: return Result.success()
                val value = inputData.getInt(KEY_MILESTONE_VALUE, 0)

                val title: String
                val message: String

                when (milestoneType) {
                    MILESTONE_SCREEN_TIME -> {
                        val days = value
                        title = AppStringsHolder.current.t(StringKey.Text.milestoneReached)
                        message = AppStringsHolder.current.t(StringKey.Text.youveKeptUnderYourScreenTime, days)
                    }
                    MILESTONE_STREAK -> {
                        val streakDays = value
                        title = AppStringsHolder.current.t(StringKey.Text.newBestStreak)
                        message = AppStringsHolder.current.t(StringKey.Text.newBestStreakDaysKeepThe, streakDays)
                    }
                    MILESTONE_FOCUS_HOURS -> {
                        val hours = value
                        title = AppStringsHolder.current.t(StringKey.Text.focusMilestone)
                        message = AppStringsHolder.current.t(StringKey.Text.youveAccumulatedHoursOfFocusedTime, hours)
                    }
                    else -> return Result.success()
                }

                val notification = NotificationCompat.Builder(applicationContext, channelId)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setSmallIcon(R.drawable.ic_crown)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setGroup("zenith_insights")
                    .build()

                manager.notify(NOTIFICATION_MILESTONE, notification)
            }
        }

        return Result.success()
    }

    private fun formatDuration(totalMinutes: Long): String {
        val m = totalMinutes
        return when {
            m <= 0 -> "0m"
            m < 60 -> "${m}m"
            m < 1440 -> {
                val h = m / 60
                val r = m % 60
                if (r > 0) "${h}h ${r}m" else "${h}h"
            }
            else -> {
                val d = m / 1440
                val h = (m % 1440) / 60
                if (h > 0) "${d}d ${h}h" else "${d}d"
            }
        }
    }

    companion object {
        const val KEY_INSIGHT_TYPE = "insight_type"
        const val TYPE_DAILY_RECAP = "daily_recap"
        const val TYPE_WEEKLY_INSIGHT = "weekly_insight"
        const val TYPE_MONTHLY_RECAP = "monthly_recap"
        const val TYPE_MILESTONE = "milestone"
        const val KEY_MILESTONE_TYPE = "milestone_type"
        const val KEY_MILESTONE_VALUE = "milestone_value"
        const val MILESTONE_SCREEN_TIME = "screen_time"
        const val MILESTONE_STREAK = "streak"
        const val MILESTONE_FOCUS_HOURS = "focus_hours"
        const val NOTIFICATION_DAILY_RECAP = 1001
        const val NOTIFICATION_WEEKLY_INSIGHT = 1002
        const val NOTIFICATION_MILESTONE = 1003
        const val NOTIFICATION_MONTHLY_RECAP = 1004
        private const val REQUEST_MONTHLY_RECAP = 2004

        fun scheduleDailyRecap(context: Context) {
            val constraints = Constraints.Builder().setRequiresBatteryNotLow(true).build()
            val calendar = Calendar.getInstance()
            val now = calendar.timeInMillis
            calendar.set(Calendar.HOUR_OF_DAY, 19); calendar.set(Calendar.MINUTE, 0); calendar.set(Calendar.SECOND, 0)
            if (calendar.timeInMillis <= now) calendar.add(Calendar.DAY_OF_YEAR, 1)

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "DailyRecapWorker", ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<NotificationInsightsWorker>(1, TimeUnit.DAYS)
                    .setNextScheduleTimeOverride(calendar.timeInMillis)
                    .setConstraints(constraints)
                    .setInputData(workDataOf(KEY_INSIGHT_TYPE to TYPE_DAILY_RECAP))
                    .build()
            )
        }

        fun scheduleWeeklyInsight(context: Context) {
            val constraints = Constraints.Builder().setRequiresBatteryNotLow(true).build()
            val calendar = Calendar.getInstance()
            val now = calendar.timeInMillis
            calendar.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            calendar.set(Calendar.HOUR_OF_DAY, 19); calendar.set(Calendar.MINUTE, 0); calendar.set(Calendar.SECOND, 0)
            if (calendar.timeInMillis <= now) calendar.add(Calendar.DAY_OF_YEAR, 7)

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "WeeklyInsightWorker", ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<NotificationInsightsWorker>(7, TimeUnit.DAYS)
                    .setNextScheduleTimeOverride(calendar.timeInMillis)
                    .setConstraints(constraints)
                    .setInputData(workDataOf(KEY_INSIGHT_TYPE to TYPE_WEEKLY_INSIGHT))
                    .build()
            )
        }

        fun scheduleMonthlyRecap(context: Context) {
            val constraints = Constraints.Builder().setRequiresBatteryNotLow(true).build()
            val calendar = Calendar.getInstance()
            val now = calendar.timeInMillis
            calendar.set(Calendar.DAY_OF_MONTH, 3)
            calendar.set(Calendar.HOUR_OF_DAY, 10)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            if (calendar.timeInMillis <= now) calendar.add(Calendar.MONTH, 1)

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "MonthlyRecapWorker", ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<NotificationInsightsWorker>(30, TimeUnit.DAYS)
                    .setNextScheduleTimeOverride(calendar.timeInMillis)
                    .setConstraints(constraints)
                    .setInputData(workDataOf(KEY_INSIGHT_TYPE to TYPE_MONTHLY_RECAP))
                    .build()
            )
        }

        fun scheduleMilestone(context: Context, type: String, value: Int) {
            // Streaks are counted right after midnight; wait for the morning.
            val untilMorning = java.time.Duration.between(java.time.LocalTime.now(), java.time.LocalTime.of(9, 0))
            WorkManager.getInstance(context).enqueueUniqueWork(
                "Milestone-$type", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<NotificationInsightsWorker>()
                    .setInitialDelay(untilMorning.toMillis().coerceAtLeast(0L), TimeUnit.MILLISECONDS)
                    .setInputData(workDataOf(
                        KEY_INSIGHT_TYPE to TYPE_MILESTONE,
                        KEY_MILESTONE_TYPE to type,
                        KEY_MILESTONE_VALUE to value
                    ))
                    .build()
            )
        }

    }
}
