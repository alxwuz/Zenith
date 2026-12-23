package com.etrisad.zenith.service

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.data.local.database.DbLogBuffer
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** One failed database read in the background once closed the whole app, and blocking with it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class FailedReadTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val db = ZenithDatabase.getDatabase(context)
    private val handlerBefore = Thread.getDefaultUncaughtExceptionHandler()

    @After
    fun tearDown() {
        Thread.setDefaultUncaughtExceptionHandler(handlerBefore)
        ZenithDatabase.closeDatabase()
    }

    private fun repository() = ShieldRepository(
        db.shieldDao(), db.scheduleDao(), db.dailyUsageDao(), db.hourlyUsageDao(), db, UserPreferencesRepository(context)
    )

    /** Runs [work] and waits until the log says [text]; nothing may reach the crash handler. */
    private fun survives(text: String, work: () -> Unit) {
        DbLogBuffer.clear()
        var crash: Throwable? = null
        Thread.setDefaultUncaughtExceptionHandler { _, e -> crash = e }
        work()
        val end = System.currentTimeMillis() + 10_000
        fun logged() = DbLogBuffer.copyAll().contains(text)
        while (crash == null && !logged() && System.currentTimeMillis() < end) Thread.sleep(20)
        assertNull(crash)
        assertTrue(logged())
    }

    @Test
    fun givingBackNotificationsSurvivesIt() {
        db.openHelper.writableDatabase.execSQL("DROP TABLE intercepted_notifications")
        survives("Background work failed") { ZenithNotificationListener.restoreNotifications(context, ZenithNotificationListener.POMODORO_ID) }
    }

    @Test
    fun loadingTheLimitsSurvivesAClosedDatabase() {
        ZenithDatabase.closeDatabase()
        survives("Reading the database failed") { repository() }
    }

    @Test
    fun theScheduleListKeepsTryingInstead() = runBlocking {
        val repository = repository()
        db.openHelper.writableDatabase.execSQL("DROP TABLE schedules")
        assertNull(withTimeoutOrNull(1_000) { repository.allSchedules.first() })
    }
}
