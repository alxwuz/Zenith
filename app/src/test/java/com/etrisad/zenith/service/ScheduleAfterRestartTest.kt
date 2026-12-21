package com.etrisad.zenith.service

import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.InterceptedNotificationEntity
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.preferences.UserPreferences
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** After a restart no in-memory state exists, so both answers must come from the database. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ScheduleAfterRestartTest {
    @Test
    fun scheduleAloneNeedsTheServiceAndEndedSchedulesGiveNotificationsBack() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = ZenithDatabase.getDatabase(context)
        val prefs = UserPreferences(
            bedtimeEnabled = false, eyeCareEnabled = false, usageGlimpseEnabled = false,
            pomodoroEnabled = false, reelsShieldEnabled = false
        )
        assertFalse(AppUsageMonitorService.isNeeded(context, prefs))

        // Runs all day, every day, so its notification must stay held.
        db.scheduleDao().insertSchedule(
            ScheduleEntity(id = 7, name = "Work", packageNames = listOf("com.chat"), startTime = "00:00", endTime = "24:00", mode = ScheduleMode.BLOCK)
        )
        assertTrue(AppUsageMonitorService.isNeeded(context, prefs))

        val dao = db.interceptedNotificationDao()
        listOf(7L, 8L, -1L).forEach {
            dao.insert(InterceptedNotificationEntity(packageName = "com.chat", title = "from $it", text = null, timestamp = 1, scheduleId = it))
        }
        ZenithNotificationListener.restoreEndedSchedules(context)
        withTimeout(10_000) { while (8L in dao.getScheduleIds()) delay(20) }

        assertEquals(setOf(7L, -1L), dao.getScheduleIds().toSet())
        val shown = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications
        assertEquals(listOf("from 8"), shown.map { it.extras.getString("android.title") })
    }
}
