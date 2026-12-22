package com.etrisad.zenith.service

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.graphics.drawable.toBitmap
import com.etrisad.zenith.R
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.InterceptedNotificationEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import com.etrisad.zenith.util.TimeWindow

class ZenithNotificationListener : NotificationListenerService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private lateinit var database: ZenithDatabase
    private var cachedActiveSchedules: List<com.etrisad.zenith.data.local.entity.ScheduleEntity>? = null
    private var lastScheduleCacheTime = 0L
    private var preferencesJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        database = ZenithDatabase.getDatabase(this)
        preferencesJob = serviceScope.launch {
            UserPreferencesRepository(applicationContext).userPreferencesFlow.collectLatest { prefs ->
                SharedMonitoringState.privatePackages = prefs.privatePackages
                SharedMonitoringState.notificationInterceptionEnabled = prefs.notificationInterceptionEnabled
                SharedMonitoringState.notificationExcludedPackages = prefs.notificationExcludedPackages
                SharedMonitoringState.storeInterceptedNotificationContent = prefs.storeInterceptedNotificationContent
            }
        }
    }

    private suspend fun getActiveSchedulesCached(): List<com.etrisad.zenith.data.local.entity.ScheduleEntity> {
        val now = System.currentTimeMillis()
        val cached = cachedActiveSchedules
        if (cached != null && now - lastScheduleCacheTime < 60000) {
            return cached
        }
        val schedules = database.scheduleDao().getActiveSchedules()
        cachedActiveSchedules = schedules
        lastScheduleCacheTime = now
        return schedules
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return
        if (!SharedMonitoringState.notificationInterceptionEnabled) return
        if (SharedMonitoringState.isNotificationExcluded(sbn.packageName)) return
        if (!AppStateHolder.isScreenOn.value) {
            return
        }

        serviceScope.launch {
            if (SharedMonitoringState.isPomodoroActive &&
                !SharedMonitoringState.isPomodoroPaused &&
                !SharedMonitoringState.isPomodoroRelaxedMode
            ) {
                val pkg = sbn.packageName
                val isAllowed = pkg in SharedMonitoringState.pomodoroAllowedPackages ||
                    pkg in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES ||
                    SharedMonitoringState.isBlockingExempt(pkg)
                if (!isAllowed) {
                    holdNotification(sbn, POMODORO_SCHEDULE_ID)
                    return@launch
                }
            }

            val activeSchedules = getActiveSchedulesCached()
            for (schedule in activeSchedules) {
                if (!schedule.interceptNotifications || schedule.mode != ScheduleMode.BLOCK) continue
                val isCurrentlyActive = TimeWindow.of(schedule.startTime, schedule.endTime, schedule.activeDays).isActiveNow()

                if (isCurrentlyActive && schedule.packageNames.contains(sbn.packageName)) {
                    holdNotification(sbn, schedule.id)
                    return@launch
                }
            }
        }
    }

    /** Saves the notification before hiding it, so a failed save never loses a message. */
    private suspend fun holdNotification(sbn: StatusBarNotification, scheduleId: Long) {
        val extras = if (SharedMonitoringState.storeInterceptedNotificationContent) sbn.notification.extras else null
        database.interceptedNotificationDao().insert(
            InterceptedNotificationEntity(
                packageName = sbn.packageName,
                title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
                text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
                timestamp = System.currentTimeMillis(),
                scheduleId = scheduleId
            )
        )
        cancelNotification(sbn.key)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
    }

    override fun onDestroy() {
        super.onDestroy()
        cachedActiveSchedules = null
        preferencesJob?.cancel()
        serviceScope.cancel()
    }

    companion object {
        private const val POMODORO_SCHEDULE_ID = -1L

        fun restorePomodoroNotifications(context: Context) = restoreNotifications(context, POMODORO_SCHEDULE_ID)

        /** Gives back what was held for every schedule that is no longer running, also after a restart. */
        suspend fun restoreEndedSchedules(context: Context) {
            val database = ZenithDatabase.getDatabase(context)
            val running = database.scheduleDao().getActiveSchedules()
                .filter { TimeWindow.of(it.startTime, it.endTime, it.activeDays).isActiveNow() }
                .map { it.id }
            (database.interceptedNotificationDao().getScheduleIds() - running.toSet() - POMODORO_SCHEDULE_ID)
                .forEach { restoreNotifications(context, it) }
        }

        fun restoreNotifications(context: Context, scheduleId: Long) {
            val database = ZenithDatabase.getDatabase(context)
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            
            CoroutineScope(Dispatchers.IO).launch {
                val prefs = UserPreferencesRepository(context).userPreferencesFlow.first()
                val excluded = prefs.privatePackages + prefs.notificationExcludedPackages
                if (excluded.isNotEmpty()) {
                    database.interceptedNotificationDao().deleteByPackages(excluded.toList())
                }
                val notifications = database.interceptedNotificationDao()
                    .getNotificationsByScheduleId(scheduleId)
                    .filterNot { it.packageName in excluded }

                if (notifications.isEmpty()) {
                    database.interceptedNotificationDao().deleteByScheduleId(scheduleId)
                    return@launch
                }

                val channelId = "zenith_restored_notifications"
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    val channel = NotificationChannel(
                        channelId,
                        AppStringsHolder.current.t(StringKey.Text.restoredNotifications),
                        NotificationManager.IMPORTANCE_DEFAULT
                    )
                    notificationManager.createNotificationChannel(channel)
                }

                notifications.forEach { intercepted ->
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(intercepted.packageName)
                    val pendingIntent = if (launchIntent != null) {
                        PendingIntent.getActivity(context, intercepted.id.toInt(), launchIntent, PendingIntent.FLAG_IMMUTABLE)
                    } else null

                    val appName = try {
                        val ai = context.packageManager.getApplicationInfo(intercepted.packageName, 0)
                        context.packageManager.getApplicationLabel(ai).toString()
                    } catch (e: Exception) {
                        intercepted.packageName
                    }

                    val appIcon = try {
                        val drawable = context.packageManager.getApplicationIcon(intercepted.packageName)
                        if (drawable is BitmapDrawable) {
                            drawable.bitmap
                        } else {
                            val bitmap = Bitmap.createBitmap(
                                drawable.intrinsicWidth.coerceAtLeast(1),
                                drawable.intrinsicHeight.coerceAtLeast(1),
                                Bitmap.Config.ARGB_8888
                            )
                            val canvas = Canvas(bitmap)
                            drawable.setBounds(0, 0, canvas.width, canvas.height)
                            drawable.draw(canvas)
                            bitmap
                        }
                    } catch (e: Exception) {
                        null
                    }

                    val builder = NotificationCompat.Builder(context, channelId)
                        .setContentTitle(intercepted.title ?: appName)
                        .setContentText(intercepted.text)
                        .setSubText(appName)
                        .setSmallIcon(R.drawable.ic_notifications)
                        .setLargeIcon(appIcon)
                        .setAutoCancel(true)
                        .setWhen(intercepted.timestamp)
                        .setShowWhen(true)
                        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                        .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                        .setGroup("zenith_restored")
                    
                    pendingIntent?.let { builder.setContentIntent(it) }

                    // The tag keeps row ids from replacing Zenith's own notifications.
                    notificationManager.notify("restored", intercepted.id.toInt(), builder.build())
                }
                database.interceptedNotificationDao().deleteByScheduleId(scheduleId)
            }
        }
    }
}
