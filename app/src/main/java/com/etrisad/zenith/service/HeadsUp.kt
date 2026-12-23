package com.etrisad.zenith.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import com.etrisad.zenith.R

/** One silent line two minutes before an app closes, so the end is no surprise. It goes away by itself. */
object HeadsUp {
    const val BEFORE_MILLIS = 2 * 60_000L
    /** Shorter times are over before anyone forgets them. */
    const val SHORTEST_MILLIS = 5 * 60_000L
    private const val CHANNEL = "zenith_heads_up"
    private const val ID = 3010

    fun show(context: Context, appName: String) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Two minutes left", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "A silent line before an app closes"
                setSound(null, null)
                enableVibration(false)
            }
        )
        val notification = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_snooze)
            .setContentTitle("2 minutes left in $appName")
            .setAutoCancel(true)
            .setTimeoutAfter(BEFORE_MILLIS)
            .build()
        try {
            manager.notify(ID, notification)
        } catch (_: Exception) {}
    }
}
