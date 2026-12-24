package com.etrisad.zenith.service

import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PomodoroNotificationTest {
    /** One tap on Stop used to end the focus. It has to open the question in the app. */
    @Test
    fun stopOnlyAsks() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        PomodoroNotificationHelper.updateNotification(
            context = app, isSessionActive = true, isBreakActive = false, isPaused = false, remainingMillis = 600_000L, currentSession = 1, totalSessions = 4, pauseable = true
        )
        val notification = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
        val stop = shadowOf(notification.actions.single { it.title == "Stop" }.actionIntent)
        assertTrue(stop.isActivity)
        assertTrue(stop.savedIntent.getBooleanExtra(MainActivity.EXTRA_END_FOCUS, false))
        assertTrue("opening the app must not ask", !shadowOf(notification.contentIntent).savedIntent.hasExtra(MainActivity.EXTRA_END_FOCUS))
    }
}
