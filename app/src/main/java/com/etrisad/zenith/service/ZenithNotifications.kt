package com.etrisad.zenith.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import com.etrisad.zenith.R
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey

/** Notifications both monitoring services post, kept in one place so they behave the same. */
internal object ZenithNotifications {
    const val GOAL_CHANNEL_ID = "zenith_goal_channel"
    private const val BEDTIME_CHANNEL_ID = "zenith_bedtime_channel"
    private const val WIND_DOWN_NOTIFICATION_ID = 2006

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)

    fun ensureGoalChannel(context: Context) {
        val manager = manager(context)
        if (manager.getNotificationChannel(GOAL_CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(GOAL_CHANNEL_ID, "Goal Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = AppStringsHolder.current.t(StringKey.General.notifiesAppUsageGoals)
            }
        )
    }

    fun ensureBedtimeChannel(context: Context) {
        val manager = manager(context)
        if (manager.getNotificationChannel(BEDTIME_CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(BEDTIME_CHANNEL_ID, "Bedtime & Wind Down", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = AppStringsHolder.current.t(StringKey.General.notificationsBedtimeWindDown)
            }
        )
    }

    fun sendGoalReached(context: Context, appName: String, packageName: String) {
        ensureGoalChannel(context)
        val notification = NotificationCompat.Builder(context, GOAL_CHANNEL_ID)
            .setContentTitle("Goal Achieved!")
            .setContentText("You've reached your target usage for $appName. Keep it up!")
            .setSmallIcon(R.drawable.ic_flag)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        try {
            manager(context).notify(packageName.hashCode(), notification)
        } catch (_: Exception) {}
    }

    fun sendWindDown(context: Context) {
        ensureBedtimeChannel(context)
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val pendingIntent = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, BEDTIME_CHANNEL_ID)
            .setContentTitle("Time for Wind Down")
            .setContentText("Bedtime is in 30 minutes. Prepare and get ready for bed.")
            .setSmallIcon(R.drawable.ic_fire_department_outlined)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setGroup("zenith_bedtime")
            .build()
        try {
            manager(context).notify(WIND_DOWN_NOTIFICATION_ID, notification)
        } catch (_: Exception) {}
    }
}
