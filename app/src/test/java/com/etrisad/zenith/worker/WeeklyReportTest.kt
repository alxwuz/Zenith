package com.etrisad.zenith.worker

import android.app.Notification
import android.app.NotificationManager
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.DailyUsageEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WeeklyReportTest {
    private val today = LocalDate.of(2026, 12, 27)
    private fun days(from: Long, to: Long, minutes: Long) = (from..to).associate { today.minusDays(it) to minutes }

    @Test
    fun comparesWithTheWeekBefore() {
        val before = days(8, 14, 200)
        fun first(minutes: Long) = weeklyReport(days(1, 7, minutes) + before, emptyMap(), today)?.first()
        assertEquals("2h 30m a day, 50m less than the week before", first(150))
        assertEquals("4h a day, 40m more than the week before", first(240))
        assertEquals("3h 18m a day, about the same as the week before", first(198))
    }

    @Test
    fun leavesOutTodayAndDoesNotCompareWithHalfAWeek() {
        val report = weeklyReport(days(0, 0, 900) + days(1, 7, 60) + days(8, 10, 300), days(1, 7, 10), today)
        assertEquals(listOf("1h a day", "Total: 7h", "Most: 1h | Least: 1h", "In apps with a limit: 1h 10m"), report)
        assertNull(weeklyReport(days(8, 14, 60), emptyMap(), today))
    }

    /** With the screen off at that moment, the whole week's report was skipped. */
    @Test
    fun comesWhileTheScreenIsOff(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<ZenithApplication>()
        val yesterday = LocalDate.now().minusDays(1).toString()
        ZenithDatabase.getDatabase(app).dailyUsageDao().insertDailyUsage(DailyUsageEntity(date = yesterday, packageName = "TOTAL", usageTimeMillis = 3_600_000))
        shadowOf(app.getSystemService(PowerManager::class.java)).turnScreenOn(false)
        TestListenableWorkerBuilder<NotificationInsightsWorker>(app)
            .setInputData(workDataOf(NotificationInsightsWorker.KEY_INSIGHT_TYPE to NotificationInsightsWorker.TYPE_WEEKLY_INSIGHT))
            .build().doWork()
        val shown = shadowOf(app.getSystemService(NotificationManager::class.java)).getNotification(NotificationInsightsWorker.NOTIFICATION_WEEKLY_INSIGHT)
        assertEquals("1h a day", shown?.extras?.getString(Notification.EXTRA_TEXT))
    }
}
