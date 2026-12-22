package com.etrisad.zenith.data

import android.app.Notification
import android.app.NotificationManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.net.Uri
import android.os.Looper
import android.os.PowerManager
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.DailyUsageEntity
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.HourlyUsageEntity
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.entity.WebsiteUsageEntity
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.preferences.dataStore
import com.etrisad.zenith.data.preferences.runtimeDataStore
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.service.DailyUsageWorker
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.service.UsageSyncManager
import com.etrisad.zenith.service.UsageTotals
import com.etrisad.zenith.ui.screens.profile.ProfileViewModel
import com.etrisad.zenith.ui.viewmodel.UsageHistoryManager
import com.etrisad.zenith.ui.viewmodel.trySave
import com.etrisad.zenith.util.BackupUtils
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.LauncherAppsRegistry
import com.etrisad.zenith.util.ScreenUsageHelper
import com.etrisad.zenith.worker.NotificationInsightsWorker
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowToast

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

    /** Starts the app day an hour from now, so "today" is still yesterday's date (except in the last hour of the day). */
    private suspend fun startDayInAnHour(): LocalDate {
        val hour = (LocalTime.now().hour + 1) % 24
        prefs.setDayStartTime(hour, 0)
        SharedMonitoringState.cachedDayStartHour = hour
        return if (hour == 0) LocalDate.now() else LocalDate.now().minusDays(1)
    }

    private fun daily(date: LocalDate, pkg: String, minutes: Long) =
        DailyUsageEntity(date = date.toString(), packageName = pkg, usageTimeMillis = minutes * minute)

    @Test
    fun trendComparesWithYesterdayUpToTheSameTime() = runBlocking {
        val day = LocalDate.of(2026, 12, 4)
        fun at(hour: Int, min: Int) = day.atTime(hour, min).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        assertNull(repository.getUsageBetweenTimes("TOTAL", at(0, 0), at(9, 30)))
        repository.insertHourlyUsage(listOf(8 to 20L, 9 to 40L, 20 to 60L).map { (hour, min) ->
            HourlyUsageEntity(date = day.toString(), hour = hour, packageName = "TOTAL", usageTimeMillis = min * minute)
        })
        // All of 08:00-09:00 and half of the next hour; the evening does not count yet.
        assertEquals(40 * minute, repository.getUsageBetweenTimes("TOTAL", at(0, 0), at(9, 30)))
        assertEquals(-25f, DateTimeUtils.percentChange(30 * minute, 40 * minute))
        assertEquals(100f, DateTimeUtils.percentChange(minute, 0L))
    }

    @Test
    fun beforeTheDayStartTheRunningDayIsStillYesterday() = runBlocking {
        val today = startDayInAnHour()
        db.dailyUsageDao().insertAll(listOf(daily(today, "TOTAL", 50), daily(today.minusDays(1), "TOTAL", 70)))
        val scope = CoroutineScope(Dispatchers.Default)
        try {
            val history = UsageHistoryManager(context, repository, prefs, scope).fullUsageHistory.first { it.isNotEmpty() }
            assertEquals(listOf(today.toString() to true, today.minusDays(1).toString() to false), history.take(2).map { it.date to it.isLive })
            assertEquals(today.toString(), SharedMonitoringState.appDay())
        } finally {
            scope.cancel()
            SharedMonitoringState.cachedDayStartHour = 0
        }
    }

    @Test
    fun theDailyRecapArrivesWithTheScreenOff() = runBlocking {
        val today = startDayInAnHour()
        SharedMonitoringState.cachedDayStartHour = 0
        db.dailyUsageDao().insertAll(listOf(daily(today, "TOTAL", 50)))
        shadowOf(context.getSystemService(PowerManager::class.java)).turnScreenOn(false)
        TestListenableWorkerBuilder<NotificationInsightsWorker>(context)
            .setInputData(workDataOf(NotificationInsightsWorker.KEY_INSIGHT_TYPE to NotificationInsightsWorker.TYPE_DAILY_RECAP))
            .build().doWork()
        val shown = shadowOf(context.getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertTrue(shown.extras.getString(Notification.EXTRA_TEXT)!!.startsWith("Total screen time: 50m"))
    }

    @Test
    fun aScheduleThatCannotBeSavedDoesNotCrash() = runBlocking {
        db.openHelper.writableDatabase.execSQL("DROP TABLE schedules")
        val saved = async(Dispatchers.Default) {
            trySave(context) { repository.insertSchedule(ScheduleEntity(name = "Work", packageNames = listOf("app.a"), startTime = "09:00", endTime = "10:00", mode = ScheduleMode.BLOCK)) }
        }
        while (!saved.isCompleted) { shadowOf(Looper.getMainLooper()).idle(); delay(10) }
        assertFalse(saved.await())
        assertEquals("Could not save your change", ShadowToast.getTextOfLatestToast())
    }

    @Test
    fun lifetimeTotalsKeepGrowingDuringTheDay() = runBlocking {
        val today = LocalDate.now()
        db.dailyUsageDao().insertAll(listOf(daily(today.minusDays(1), "app.a", 60), daily(today, "app.a", 10)))
        val profile = ProfileViewModel(context, repository, prefs)
        assertEquals(70 * minute, profile.uiState.first { !it.isLoading && it.lifetimeTotal > 0 }.lifetimeTotal)
        db.dailyUsageDao().insertAll(listOf(daily(today, "app.a", 25)))
        profile.refresh()
        assertEquals(85 * minute, withTimeout(10_000) { profile.uiState.first { it.lifetimeTotal != 70 * minute } }.lifetimeTotal)
    }

    @Test
    fun websiteStreaksCountTheirOwnUsage() = runBlocking {
        val today = LocalDate.now()
        val site = "zenith-web:example.com"
        (0L..5L).forEach {
            val minutes = if (it == 4L) 90L else 10L // over the 60 minute limit four days ago
            repository.insertWebsiteUsage(WebsiteUsageEntity(date = today.minusDays(it).toString(), domain = "example.com", usageTimeMillis = minutes * minute, lastUpdated = 0L))
        }
        db.shieldDao().insertShield(shield(site).copy(isWebsite = true, url = "example.com", timeAdded = System.currentTimeMillis() - 5 * 24 * 60 * minute))
        repository.allShields.first { it.isNotEmpty() }
        prefs.refreshWebStreaks(repository)
        assertEquals(4, db.shieldDao().getShieldByPackageName(site)!!.currentStreak)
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
        WorkManagerTestInitHelper.initializeTestWorkManager(context) // the job plans its own next run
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

    @Test
    fun websiteTimeIsNotAddedOnTopOfItsBrowser() = runBlocking {
        val app = useAppToday(10 * minute)
        val hour = java.time.Instant.ofEpochMilli(System.currentTimeMillis() - 2 * minute).atZone(ZoneId.systemDefault())
        db.hourlyUsageDao().insertAll(listOf(
            HourlyUsageEntity(date = hour.toLocalDate().toString(), hour = hour.hour, packageName = "zenith-web:site.com", usageTimeMillis = 9 * minute)
        ))

        UsageSyncManager(context, repository, prefs).syncUsageData(from = System.currentTimeMillis() - 30 * minute)

        val rows = db.dailyUsageDao().getUsagesForDate(LocalDate.now().toString()).associate { it.packageName to it.usageTimeMillis }
        assertEquals(10 * minute, rows[app])
        assertEquals(10 * minute, rows["TOTAL"])
    }

    @Test
    fun aBackupKeepsBestStreaksAndProfilePictures() = runBlocking {
        // Written to disk by hand: the app's own store keeps the folder of whichever test ran first.
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO)
        val made = File(context.cacheDir, "made.preferences_pb")
        androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(scope = scope, produceFile = { made })
            .edit { it[androidx.datastore.preferences.core.intPreferencesKey("pomodoro_best_streak")] = 7 }
        made.copyTo(File(context.filesDir, "datastore/runtime_state.preferences_pb"), overwrite = true)
        val picture = File(context.filesDir, "profile/avatar_1.jpg").apply { parentFile!!.mkdirs(); writeText("me") }
        val zip = Uri.fromFile(File(context.cacheDir, "full.zip"))
        BackupUtils.backupDatabase(context, zip).getOrThrow()

        context.runtimeDataStore.edit { it.clear() }
        picture.delete()
        BackupUtils.restoreDatabase(context, zip).getOrThrow()

        assertEquals(7, prefs.userPreferencesFlow.first().pomodoroBestStreak)
        assertEquals("me", picture.readText())
    }

    @Test
    fun aNewBedtimeDoesNotStartWithAStreakAndASavedOneKeepsGrowing() = runBlocking {
        prefs.setBedtimeDays((1..7).toSet())
        prefs.setBedtimeStartTime("00:00")
        prefs.setBedtimeEndTime("00:01")
        prefs.setBedtimeEnabled(true)
        prefs.refreshBedtimeStreak()
        // Only tonight can count, never the nights before bedtime was turned on.
        assertTrue(prefs.userPreferencesFlow.first().bedtimeCurrentStreak <= 1)

        context.runtimeDataStore.edit {
            it[androidx.datastore.preferences.core.intPreferencesKey("bedtime_mode_streak_current")] = 40
            it[androidx.datastore.preferences.core.stringPreferencesKey("bedtime_count_from")] = LocalDate.now().minusDays(2).toString()
        }
        prefs.refreshBedtimeStreak()
        prefs.refreshBedtimeStreak() // a second look must not count the same nights again
        val streak = prefs.userPreferencesFlow.first().bedtimeCurrentStreak
        assertTrue("was $streak", streak in 42..43)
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
