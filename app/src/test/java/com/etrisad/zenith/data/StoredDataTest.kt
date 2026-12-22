package com.etrisad.zenith.data

import android.app.Notification
import android.app.NotificationManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.net.Uri
import android.os.PowerManager
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.DailyUsageEntity
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.preferences.dataStore
import com.etrisad.zenith.data.preferences.runtimeDataStore
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.service.DailyUsageWorker
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.service.UsageTotals
import com.etrisad.zenith.util.BackupUtils
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.LauncherAppsRegistry
import com.etrisad.zenith.util.ScreenUsageHelper
import com.etrisad.zenith.worker.NotificationInsightsWorker
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class StoredDataTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private lateinit var prefs: UserPreferencesRepository
    private lateinit var db: ZenithDatabase
    private lateinit var repository: ShieldRepository
    private val minute = 60_000L

    @Before
    fun setUp() {
        // The settings stores outlive a single test.
        runBlocking {
            context.dataStore.edit { it.clear() }
            context.runtimeDataStore.edit { it.clear() }
        }
        prefs = UserPreferencesRepository(context)
        db = ZenithDatabase.getDatabase(context)
        repository = ShieldRepository(
            db.shieldDao(), db.scheduleDao(), db.dailyUsageDao(), db.hourlyUsageDao(), db.websiteUsageDao(), db, prefs
        )
    }

    @After
    fun tearDown() = ZenithDatabase.closeDatabase()

    private fun shield(pkg: String) =
        ShieldEntity(packageName = pkg, appName = pkg, type = FocusType.SHIELD, timeLimitMinutes = 60)

    @Test
    fun streaksCountMoreThanTheNewestTenThousandRows() = runBlocking {
        val today = LocalDate.now()
        val rows = (1L..400L).flatMap { back ->
            (listOf("TOTAL", "app.limited") + (1..40).map { "app.$it" })
                .map { DailyUsageEntity(date = today.minusDays(back).toString(), packageName = it, usageTimeMillis = minute) }
        }
        db.dailyUsageDao().insertAll(rows)
        db.shieldDao().insertShield(
            shield("app.limited").copy(timeAdded = System.currentTimeMillis() - 401L * 24 * 60 * minute)
        )
        repository.allShields.first { it.isNotEmpty() }
        prefs.setScreenTimeTarget(120)

        val (current, best) = prefs.refreshGlobalStreak(repository)
        prefs.refreshAppStreaks(repository)

        assertTrue("global $current", current >= 400)
        assertTrue("best $best", best >= 400)
        val app = db.shieldDao().getShieldByPackageName("app.limited")!!
        assertTrue("app ${app.currentStreak}", app.currentStreak >= 400)
    }

    @Test
    fun aNewBestWeekIsAnnouncedOnceAndAFailedDayIsNotCounted() = runBlocking {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val today = LocalDate.now()
        db.dailyUsageDao().insertAll((1L..7L).map {
            DailyUsageEntity(date = today.minusDays(it).toString(), packageName = "TOTAL", usageTimeMillis = minute)
        })
        repository.isShieldsLoaded.first { it }
        prefs.setScreenTimeTarget(15)
        fun announced() = WorkManager.getInstance(context).getWorkInfosForUniqueWork("Milestone-streak").get()

        assertEquals(8 to 8, prefs.refreshGlobalStreak(repository))
        val first = announced().single().id
        prefs.refreshGlobalStreak(repository)
        assertEquals(first, announced().single().id)

        // Over today's target: today no longer counts, not even for the best streak.
        prefs.setScreenTimeTarget(1)
        useAppToday(10 * minute)
        assertEquals(0 to 7, prefs.refreshGlobalStreak(repository))
    }

    @Test
    fun theStreakMessageArrivesEvenWithTheScreenOff() = runBlocking {
        shadowOf(context.getSystemService(PowerManager::class.java)).turnScreenOn(false)
        val input = workDataOf(
            NotificationInsightsWorker.KEY_INSIGHT_TYPE to NotificationInsightsWorker.TYPE_MILESTONE,
            NotificationInsightsWorker.KEY_MILESTONE_TYPE to NotificationInsightsWorker.MILESTONE_STREAK,
            NotificationInsightsWorker.KEY_MILESTONE_VALUE to 7
        )
        val worker = TestListenableWorkerBuilder<NotificationInsightsWorker>(context).setInputData(input).build()
        val shown = shadowOf(context.getSystemService(NotificationManager::class.java))

        prefs.setTrendMilestoneEnabled(false)
        worker.doWork()
        assertEquals(0, shown.size())
        prefs.setTrendMilestoneEnabled(true)
        worker.doWork()
        assertEquals(
            "New best streak: 7 days! Keep the momentum going!",
            shown.allNotifications.single().extras.getString(Notification.EXTRA_TEXT)
        )
    }

    @Test
    fun aFailedShieldUpdateIsReportedAndNotKept() = runBlocking {
        db.shieldDao().insertShield(shield("app.a"))
        val stored = repository.allShields.first { it.isNotEmpty() }.single()
        assertTrue(repository.updateShield(stored.copy(timeLimitMinutes = 30)))
        val saved = repository.allShields.first { it.single().timeLimitMinutes == 30 }.single()
        db.openHelper.writableDatabase.execSQL("DROP TABLE shields")
        assertFalse(repository.updateShield(saved.copy(timeLimitMinutes = 5)))
        assertEquals(30, repository.getShieldByPackageName("app.a")!!.timeLimitMinutes)
    }

    @Test
    fun aBackupWithUnreadableSettingsLeavesTheDatabaseAlone() = runBlocking {
        db.shieldDao().insertShield(shield("app.a"))
        val source = File(context.cacheDir, "other.db")
        db.openHelper.writableDatabase.execSQL("VACUUM INTO '${source.path}'")
        db.shieldDao().insertShield(shield("app.b"))
        val zip = File(context.cacheDir, "backup.zip")
        ZipOutputStream(zip.outputStream()).use { out ->
            out.putNextEntry(ZipEntry("zenith_database")); out.write(source.readBytes()); out.closeEntry()
            out.putNextEntry(ZipEntry("settings.preferences_pb")); out.write(ByteArray(64) { -1 }); out.closeEntry()
        }

        assertTrue(BackupUtils.restoreDatabase(context, Uri.fromFile(zip)).isFailure)

        assertEquals(2, ZenithDatabase.getDatabase(context).shieldDao().getAllShields().first().size)
    }

    @Test
    fun totalsAreDroppedWhenANewDayStarts() {
        val before = SharedMonitoringState.cachedDayStartMinute
        try {
            SharedMonitoringState.cachedDayStartMinute = 0
            SharedMonitoringState.allShieldsCache = mapOf("app.a" to shield("app.a").copy(limitPeriod = LimitPeriod.WEEKLY))
            val totals = UsageTotals(context, repository)
            totals.weekly["app.a"] = 5 * minute
            assertEquals(5 * minute, totals.today("app.a"))
            SharedMonitoringState.cachedDayStartMinute = 1 // same effect as midnight: the day has another start
            assertEquals(0L, totals.today("app.a"))
        } finally {
            SharedMonitoringState.cachedDayStartMinute = before
            SharedMonitoringState.allShieldsCache = emptyMap()
        }
    }

    @Test
    fun theDailyJobBeforeDayStartSavesOnTheDayStillRunning() = runBlocking {
        val now = LocalTime.now()
        // A day start one hour ahead: until then it is still "yesterday" (in the last hour of the day it can't be ahead).
        val startHour = (now.hour + 1) % 24
        prefs.setDayStartTime(startHour, 0)
        SharedMonitoringState.cachedDayStartHour = startHour
        val expected = if (startHour == 0) LocalDate.now() else LocalDate.now().minusDays(1)

        val app = useAppToday(10 * minute)
        try {
            val result = TestListenableWorkerBuilder<DailyUsageWorker>(context).build().doWork()
            assertEquals(ListenableWorker.Result.success(), result)
            val rows = db.dailyUsageDao().getUsagesForDate(expected.toString())
            assertEquals(10 * minute, rows.single { it.packageName == app }.usageTimeMillis)
            assertEquals(expected.toString(), DateTimeUtils.getDayStartDateString(dayStartHour = startHour))
        } finally {
            SharedMonitoringState.cachedDayStartHour = 0
        }
    }

    private fun useAppToday(millis: Long): String {
        installLauncherApp("app.used")
        val events = shadowOf(context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager)
        val end = System.currentTimeMillis() - minute
        events.addEvent("app.used", end - millis, UsageEvents.Event.ACTIVITY_RESUMED)
        events.addEvent("app.used", end, UsageEvents.Event.ACTIVITY_PAUSED)
        ScreenUsageHelper.clearCache()
        return "app.used"
    }

    private fun installLauncherApp(pkg: String) {
        val pm = shadowOf(context.packageManager)
        val name = android.content.ComponentName(pkg, "$pkg.Main")
        pm.addActivityIfNotPresent(name)
        pm.addIntentFilterForActivity(name, android.content.IntentFilter(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_LAUNCHER)
        })
        LauncherAppsRegistry.invalidate()
    }
}
