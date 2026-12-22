package com.etrisad.zenith.util

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.etrisad.zenith.receiver.MidnightResetReceiver
import java.util.Calendar

object AlarmTasksSchedulingHelper {
    /** The next day start after [now], which is still today when [now] is before it. */
    internal fun nextResetTime(now: Long, dayStartHour: Int, dayStartMinute: Int): Long = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, dayStartHour)
        set(Calendar.MINUTE, dayStartMinute)
        set(Calendar.SECOND, 3)
        set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= now) add(Calendar.DATE, 1)
    }.timeInMillis

    fun scheduleMidnightResetTask(context: Context, dayStartHour: Int = 0, dayStartMinute: Int = 0) {
        val intent = Intent(context, MidnightResetReceiver::class.java).apply {
            action = MidnightResetReceiver.ACTION_START_MIDNIGHT_RESET
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context, 9104, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerAtMillis = nextResetTime(System.currentTimeMillis(), dayStartHour, dayStartMinute)
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        } catch (e: Exception) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }
}
