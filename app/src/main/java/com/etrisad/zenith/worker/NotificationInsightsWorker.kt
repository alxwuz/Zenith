package com.etrisad.zenith.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.*
import com.etrisad.zenith.R
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.util.DateTimeUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.*
import java.util.concurrent.TimeUnit

class NotificationInsightsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (com.etrisad.zenith.crash.SafeMode.isEnabled(applicationContext)) return Result.success()
        val type = inputData.getString(KEY_INSIGHT_TYPE) ?: return Result.failure()
        val prefsRepo = UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.userPreferencesFlow.first()

        val channelId = "zenith_insights"
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            if (manager.getNotificationChannel(channelId) == null) {
                val channel = NotificationChannel(channelId, "Insights", NotificationManager.IMPORTANCE_DEFAULT)
                manager.createNotificationChannel(channel)
            }
        }

        val database = ZenithDatabase.getDatabase(applicationContext)
        val dailyUsageDao = database.dailyUsageDao()

        when (type) {

            TYPE_WEEKLY_INSIGHT -> {
                if (!prefs.weeklyInsightEnabled) return Result.success()

                val today = LocalDate.parse(DateTimeUtils.getDayStartDateString(System.currentTimeMillis(), prefs.dayStartHour, prefs.dayStartMinute))
                val records = withContext(Dispatchers.IO) {
                    dailyUsageDao.getUsageBetween(today.minusDays(14).toString(), today.minusDays(1).toString()).first()
                }
                fun minutes(name: String) = records.filter { it.packageName == name }.associate { LocalDate.parse(it.date) to it.usageTimeMillis / 60000 }
                val report = weeklyReport(minutes("TOTAL"), minutes("SHIELD_TOTAL"), today) ?: return Result.success()

                val notification = NotificationCompat.Builder(applicationContext, channelId)
                    .setContentTitle("Weekly Insight")
                    .setContentText(report.first())
                    .setStyle(NotificationCompat.BigTextStyle().bigText(report.joinToString("\n")))
                    .setSmallIcon(R.drawable.ic_analytics)
                    .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                    .setAutoCancel(true)
                    .setGroup("zenith_insights")
                    .build()

                manager.notify(NOTIFICATION_WEEKLY_INSIGHT, notification)
            }

        }

        return Result.success()
    }

    companion object {
        const val KEY_INSIGHT_TYPE = "insight_type"
        const val TYPE_WEEKLY_INSIGHT = "weekly_insight"
        const val NOTIFICATION_WEEKLY_INSIGHT = 1002

        private const val WORK_NAME = "WeeklyReportWorker"

        /** Asked at every start of the app. The first plan stays: a new one would count its delay from the old start and come too early. */
        fun scheduleWeeklyInsight(context: Context) {
            val constraints = Constraints.Builder().setRequiresBatteryNotLow(true).build()
            val calendar = Calendar.getInstance()
            val now = calendar.timeInMillis
            calendar.set(Calendar.DAY_OF_WEEK, Calendar.SUNDAY)
            calendar.set(Calendar.HOUR_OF_DAY, 19); calendar.set(Calendar.MINUTE, 0); calendar.set(Calendar.SECOND, 0)
            if (calendar.timeInMillis <= now) calendar.add(Calendar.DAY_OF_YEAR, 7)

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<NotificationInsightsWorker>(7, TimeUnit.DAYS)
                    .setInitialDelay(calendar.timeInMillis - now, TimeUnit.MILLISECONDS)
                    .setConstraints(constraints)
                    .setInputData(workDataOf(KEY_INSIGHT_TYPE to TYPE_WEEKLY_INSIGHT))
                    .build()
            )
        }

        fun cancelAll(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        }
    }
}

/**
 * The lines of the weekly report: the seven full days before [today], compared with the seven before those. Minutes by day.
 * Null without any use. It only compares when both weeks have at least five days; a new phone says nothing about a trend.
 */
internal fun weeklyReport(total: Map<LocalDate, Long>, limited: Map<LocalDate, Long>, today: LocalDate): List<String>? {
    fun Map<LocalDate, Long>.week(ago: Long) = (1L..7L).mapNotNull { this[today.minusDays(it + 7 * ago)] }
    val week = total.week(0)
    val before = total.week(1)
    if (week.sum() <= 0) return null
    val average = week.average().toLong()
    val change = average - before.average().let { if (it.isNaN()) 0L else it.toLong() }
    val trend = when {
        week.size < 5 || before.size < 5 -> ""
        change <= -5 -> ", ${formatDuration(-change)} less than the week before"
        change >= 5 -> ", ${formatDuration(change)} more than the week before"
        else -> ", about the same as the week before"
    }
    val inLimits = limited.week(0).sum()
    return listOfNotNull(
        "${formatDuration(average)} a day$trend",
        "Total: ${formatDuration(week.sum())}",
        "Most: ${formatDuration(week.max())} | Least: ${formatDuration(week.min())}",
        if (inLimits > 0) "In apps with a limit: ${formatDuration(inLimits)}" else null
    )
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
