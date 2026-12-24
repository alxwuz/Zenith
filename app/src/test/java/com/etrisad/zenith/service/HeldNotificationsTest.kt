package com.etrisad.zenith.service

import android.app.Notification
import android.app.NotificationManager
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Notifications held by a schedule were deleted, not saved, so they never came back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HeldNotificationsTest {
    private val app = ApplicationProvider.getApplicationContext<ZenithApplication>()

    @Test
    fun aHeldNotificationComesBackWhenItsScheduleEnds() {
        val dao = ZenithDatabase.getDatabase(app).interceptedNotificationDao()
        val held = { runBlocking { dao.getScheduleIds() } }
        runBlocking {
            app.shieldRepository.insertSchedule(
                ScheduleEntity(
                    id = 7, name = "Homework", packageNames = listOf("com.chat"), startTime = "00:00", endTime = "24:00",
                    mode = ScheduleMode.BLOCK, interceptNotifications = true
                )
            )
        }
        val listener = Robolectric.buildService(ZenithNotificationListener::class.java).create().get()
        AppStateHolder.isScreenOn.value = false // most messages come while the phone lies there
        SharedMonitoringState.notificationInterceptionEnabled = true
        SharedMonitoringState.storeInterceptedNotificationContent = true
        val message = Notification.Builder(app, "chat").setContentTitle("Hello").build()
        @Suppress("DEPRECATION")
        listener.onNotificationPosted(
            StatusBarNotification("com.chat", "com.chat", 1, null, 10_001, 1, 0, message, Process.myUserHandle(), 0L)
        )
        waitFor { held() == listOf(7L) }
        val saved = { runBlocking { dao.getNotificationsByScheduleId(7).size } }
        val call = Notification.Builder(app, "chat").setContentTitle("Mum calls").setCategory(Notification.CATEGORY_CALL).build()
        @Suppress("DEPRECATION")
        listener.onNotificationPosted(StatusBarNotification("com.chat", "com.chat", 2, null, 10_001, 1, 0, call, Process.myUserHandle(), 0L))
        Thread.sleep(300)
        assertEquals("a call is never held", 1, saved())

        val shown = shadowOf(app.getSystemService(NotificationManager::class.java))
        ZenithNotificationListener.restoreEnded(app, activeScheduleIds = setOf(7L))
        Thread.sleep(300)
        assertEquals("still held while the schedule runs", listOf(7L), held())

        ZenithNotificationListener.restoreEnded(app, activeScheduleIds = emptySet())
        waitFor { held().isEmpty() }
        assertTrue(shown.allNotifications.any { it.extras.getString(Notification.EXTRA_TITLE) == "Hello" })
    }

    private fun waitFor(condition: () -> Boolean) {
        repeat(100) { if (condition()) return else Thread.sleep(50) }
        assertTrue("nothing happened within 5 seconds", condition())
    }
}
