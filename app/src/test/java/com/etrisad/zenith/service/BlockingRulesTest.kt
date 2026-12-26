package com.etrisad.zenith.service

import com.etrisad.zenith.data.model.LimitGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.entity.emergencyUsesAfterSave
import androidx.datastore.preferences.core.edit
import com.etrisad.zenith.data.preferences.dataStore
import com.etrisad.zenith.data.preferences.BlockListDefaults
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.preferences.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl

/** The rules that must keep working: every kind of block says "blocked", and allowed apps stay free. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BlockingRulesTest {
    private val app = ApplicationProvider.getApplicationContext<ZenithApplication>()
    private val state = SharedMonitoringState
    private val pkg = "com.chat"
    private val rechecked = mutableListOf<String>()
    private val almostOver = mutableListOf<String>()
    private var usedToday = 0L
    private var appTimes = emptyMap<String, Long>()

    private val overlays = InterceptOverlayManager(app, app.userPreferencesRepository)
    private val handler = OverlayActionHandler(
        shieldRepository = app.shieldRepository,
        overlayManager = overlays,
        packageManager = app.packageManager,
        inputMethodManager = app.getSystemService(InputMethodManager::class.java),
        contextPkg = app.packageName,
        scope = CoroutineScope(Job()),
        goToHomeScreen = {},
        getForegroundAppName = { pkg },
        recheckShield = { rechecked += it },
        getTotalUsageToday = { 0L },
        getTotalGlobalUsageToday = { usedToday },
        onAlmostOver = { almostOver += it },
        loadUsedToday = { appTimes },
    )

    @Before
    @After
    fun reset() {
        // A block screen of the test before must be gone.
        ShadowLooper.idleMainLooper()
        InterceptOverlayManager.activeInstance?.hideOverlay(animated = false, recordCooldown = false)
        ShadowLooper.idleMainLooper()
        rechecked.clear()
        JustClosed.forget()
        usedToday = 0L
        app.shieldRepository.allowedApps.clear()
        app.shieldRepository.blockListStates.clear()
        state.currentPreferences = UserPreferences()
        state.isBedtimeActive = false
        state.isWindDownActive = false
        state.isPomodoroActive = false
        state.isPomodoroRelaxedMode = false
        state.isPomodoroPaused = false
        state.isPomodoroBreakActive = false
        state.pomodoroRestUntil = 0L
        state.pomodoroAllowedPackages = emptySet()
        state.pomodoroBlockAllowedApps = true
        state.bedtimeWhitelistedPackages = emptySet()
        state.whitelistedPackages = emptySet()
        state.blacklistedPackages = emptySet()
        state.blockingMode = BlockingMode.WHITELIST
        state.allShieldsCache = emptyMap()
        schedules()
    }

    private fun schedules(vararg list: ScheduleEntity) {
        state.activeSchedules = list.toList()
        state.parsedSchedulesCache = list.map(ParsedSchedule::from)
        state.updateRestrictedPackages()
    }

    private fun allDay(mode: ScheduleMode, app: String, goal: String? = null) = ScheduleEntity(
        id = 1, name = "All day", packageNames = listOf(app), startTime = "00:00", endTime = "24:00",
        mode = mode, linkedGoalPackageName = goal
    )

    private fun blocked(name: String = pkg) = handler.checkSchedules(name)

    @Test
    fun nothingIsBlockedWithoutARule() = assertFalse(blocked())

    @Test
    fun aBlockScreenDoesNotComeBackWhileItsAppCloses() {
        state.isBedtimeActive = true
        assertTrue(blocked())
        JustClosed.onClosed(pkg)
        assertFalse(blocked())
        assertTrue("other apps are still blocked", blocked("com.other"))
        JustClosed.forget()
        assertTrue(blocked())
    }

    @Test
    fun aLongerTimeSaysWhenItIsAlmostOver() {
        fun minutes(count: Long) = org.robolectric.shadows.ShadowLooper.idleMainLooper(count, java.util.concurrent.TimeUnit.MINUTES)
        handler.grantUse(pkg, 15)
        minutes(12)
        assertEquals(0, almostOver.size)
        minutes(2)
        assertEquals(1, almostOver.size)
        // A short time ends before anyone forgets it, and a new choice replaces the old one.
        handler.grantUse(pkg, 15)
        handler.grantUse(pkg, 2)
        minutes(20)
        assertEquals(1, almostOver.size)
    }

    @Test
    fun schedulesBlock() {
        schedules(allDay(ScheduleMode.BLOCK, pkg))
        assertTrue(blocked())
        assertFalse(blocked("com.other"))
        schedules(allDay(ScheduleMode.ALLOW, pkg))
        assertFalse(blocked())
        assertTrue(blocked("com.other"))
    }

    @Test
    fun ofTwoSchedulesTheLongerOneIsShown() {
        fun clock(minutes: Int) = ((java.time.LocalTime.now().toSecondOfDay() / 60 + minutes + 1440) % 1440).let { String.format(java.util.Locale.US, "%02d:%02d", it / 60, it % 60) }
        fun until(id: Long, minutes: Int) = allDay(ScheduleMode.BLOCK, pkg).copy(id = id, name = "Schedule $id", startTime = clock(-10), endTime = clock(minutes))
        fun ids() = state.parsedSchedulesCache.sortedByDescending { it.minutesLeft(java.time.LocalTime.now().toSecondOfDay() / 60) }.map { it.id }
        schedules(until(1, 20), until(2, 90), until(3, 40))
        assertTrue(blocked())
        assertEquals(listOf(2L, 3L, 1L), ids())
        // The longest one was switched off a moment ago.
        state.activeSchedules = state.activeSchedules.filter { it.id != 2L }
        assertTrue(blocked())
    }

    @Test
    fun bedtimeAndWindDownBlock() {
        state.isBedtimeActive = true
        assertTrue(blocked())
        state.bedtimeWhitelistedPackages = setOf(pkg)
        assertFalse(blocked())
        reset()
        state.currentPreferences = UserPreferences(bedtimeWindDownEnabled = true)
        state.isWindDownActive = true
        assertTrue(blocked())
    }

    /** "You can open it one more time" also stood over apps that were used up or closed by a schedule. */
    @Test
    fun windDownOpensNothingThatIsClosedAnyway() {
        fun screen(): String {
            // Set every time: the app reads its saved settings in the background, and on a slow computer they arrive in the middle of this test.
            state.currentPreferences = UserPreferences(bedtimeWindDownEnabled = true)
            state.isWindDownActive = true
            assertTrue(blocked())
            // The screen is prepared in the background, and a busy computer needs longer for it.
            val end = System.currentTimeMillis() + 10_000L
            while (!InterceptOverlayManager.isShowing && System.currentTimeMillis() < end) {
                ShadowLooper.idleMainLooper()
                Thread.sleep(10)
            }
            assertTrue(InterceptOverlayManager.isShowing)
            val kind = if (overlays.isNightScreen) "wind down" else if (InterceptOverlayManager.isScheduleOverlayShowing) "schedule" else "limit"
            overlays.hideOverlay(animated = false, recordCooldown = false)
            ShadowLooper.idleMainLooper()
            return kind
        }
        AppStateHolder.isScreenOn.value = true
        assertEquals("wind down", screen())
        val limit = ShieldEntity(packageName = pkg, appName = "Chat", timeLimitMinutes = 30, maxUsesPerPeriod = 2, refreshPeriodMinutes = 60, lastPeriodResetTimestamp = System.currentTimeMillis())
        state.allShieldsCache = mapOf(pkg to limit)
        assertEquals("wind down", screen())
        state.allShieldsCache = mapOf(pkg to limit.copy(currentPeriodUses = 2))
        assertEquals("limit", screen())
        state.allShieldsCache = mapOf(pkg to limit.copy(currentPeriodUses = 2, isPaused = true))
        assertEquals("wind down", screen())
        schedules(allDay(ScheduleMode.BLOCK, pkg))
        assertEquals("schedule", screen())
    }

    @Test
    fun pomodoroBlocks() {
        state.isPomodoroActive = true
        assertTrue(blocked())
        state.pomodoroAllowedPackages = setOf(pkg)
        state.pomodoroBlockAllowedApps = false
        assertFalse(blocked())
        state.isBedtimeActive = true
        assertTrue("an app allowed in the focus is still closed at night", blocked())
        state.isBedtimeActive = false
        schedules(allDay(ScheduleMode.BLOCK, pkg))
        assertTrue(blocked())
        state.pomodoroBlockAllowedApps = true
        handler.grantUse(pkg, 2)
        assertFalse("an emergency of the schedule is not asked about again", blocked())
        state.isBedtimeActive = true
        assertTrue(blocked())
        reset()
        state.isPomodoroActive = true
        state.isPomodoroRelaxedMode = true
        assertFalse(blocked())
    }

    /** Apps stayed closed in the break between two focus times, although Zenith says "closed while you focus". */
    @Test
    fun theBreakBetweenTwoFocusTimesFreesApps() {
        val now = 1_000_000L
        val focus = 25
        assertTrue(PomodoroRunner.isResting(now + 60_000L, now + 60_000L + focus * 60_000L, focus, now))
        assertFalse("over", PomodoroRunner.isResting(now, now + focus * 60_000L, focus, now))
        assertFalse("taken early", PomodoroRunner.isResting(now + 60_000L, now + 10 * 60_000L, focus, now))

        state.isPomodoroActive = true
        state.isPomodoroBreakActive = true
        assertTrue("a break taken early only opens the allowed apps", blocked())
        assertTrue(state.isClosedByPomodoro(pkg))
        state.pomodoroAllowedPackages = setOf(pkg)
        assertFalse(state.isClosedByPomodoro(pkg))
        state.pomodoroAllowedPackages = emptySet()
        state.pomodoroRestUntil = System.currentTimeMillis() + 60_000L
        assertFalse(blocked())
        assertFalse(state.isClosedByPomodoro(pkg))
        state.pomodoroRestUntil = System.currentTimeMillis() - 1L
        assertTrue("the break ends by itself", blocked())
        state.pomodoroRestUntil = System.currentTimeMillis() + 60_000L
        schedules(allDay(ScheduleMode.BLOCK, pkg))
        assertTrue("the other rules still count", blocked())
    }

    @Test
    fun theWindDownMessageSaysTheRealTime() {
        val evening = UserPreferences(bedtimeStartTime = "14:30")
        assertEquals("Bedtime is in 19 minutes. Get ready for bed.", BedtimeClock.windDownLine(evening, 14 * 60 + 11))
        assertEquals("Bedtime is in 1 minute.", BedtimeClock.windDownLine(evening, 14 * 60 + 29))
        assertEquals("Bedtime is in 30 minutes. Get ready for bed.", BedtimeClock.windDownLine(UserPreferences(bedtimeStartTime = "00:10"), 23 * 60 + 40))
    }

    @Test
    fun theDailyTargetBlocksOnlyOnceItIsReached() {
        state.currentPreferences = UserPreferences(blockAppsOnTargetReached = true, screenTimeTargetMinutes = 60)
        assertFalse(blocked())
        usedToday = 60 * 60_000L
        assertTrue(blocked())
    }

    private val social = LimitGroup(5L, "Social", setOf(pkg, "com.photos"), 60)
    private fun shareTime(vararg minutes: Pair<String, Int>) {
        appTimes = minutes.associate { (name, used) -> name to used * 60_000L }
        state.currentPreferences = UserPreferences(limitGroups = listOf(social))
        state.updateRestrictedPackages()
    }

    @Test
    fun aSharedLimitClosesAllItsAppsTogether() {
        shareTime(pkg to 20, "com.photos" to 40, "com.other" to 200)
        assertTrue("20 and 40 minutes make the hour", blocked())
        assertTrue(blocked("com.photos"))
        assertFalse("not in the group", blocked("com.other"))
    }

    @Test
    fun aSharedLimitWithTimeLeftClosesNothing() {
        shareTime(pkg to 20, "com.photos" to 39)
        assertFalse(blocked())
        assertFalse(blocked("com.photos"))
    }

    /** Minutes that were picked on the question screen must not outlast the shared time. */
    @Test
    fun givenMinutesEndWithTheSharedLimit() {
        shareTime("com.photos" to 60)
        app.shieldRepository.allowedApps[pkg] = System.currentTimeMillis() + 10 * 60_000L
        assertTrue(state.canCloseDuringMinutes(pkg))
        assertFalse(state.canCloseDuringMinutes("com.other"))
        assertTrue(blocked())
    }

    /** An app that came with the phone is only closed when a rule names it. A shared limit does. */
    @Test
    fun aSharedLimitNamesItsApps() {
        shareTime(pkg to 1)
        assertTrue(pkg in state.restrictedPackages)
        state.blockingMode = BlockingMode.BLACKLIST
        assertFalse("also in the mode with only picked apps", state.isBlockingExempt(pkg))
    }

    @Test
    fun aSharedLimitIsSavedAndKeptByLockdown(): Unit = runBlocking {
        val settings = app.userPreferencesRepository
        // Read as an edit: a plain read can still give the old settings.
        suspend fun saved(): List<LimitGroup> {
            var groups = emptyList<LimitGroup>()
            app.dataStore.edit { groups = LimitGroup.parse(it[androidx.datastore.preferences.core.stringPreferencesKey("limit_groups")]) }
            return groups
        }
        val odd = social.copy(name = "Me|you; and, us")
        settings.saveLimitGroup(odd)
        assertEquals(listOf(odd), saved())
        settings.setLockdownStartTime("00:00")
        settings.setLockdownEndTime("23:59")
        settings.setLockdownEnabled(true)
        settings.saveLimitGroup(odd.copy(minutes = 600))
        settings.deleteLimitGroup(odd.id)
        assertEquals(listOf(odd), saved())
        app.dataStore.edit { it.clear() }
        settings.saveLimitGroup(odd)
        settings.saveLimitGroup(odd.copy(minutes = 30))
        assertEquals(listOf(odd.copy(minutes = 30)), saved())
        settings.deleteLimitGroup(odd.id)
        assertEquals(emptyList<LimitGroup>(), saved())
        app.dataStore.edit { it.clear() }
        Unit
    }

    /** Strict Phone Lock covered the home screen too, and nobody could get out. A Pomodoro closes apps, never the phone. */
    @Test
    fun aPomodoroNeverLocksThePhone() {
        state.isPomodoroActive = true
        state.pomodoroSessionEndTimestamp = System.currentTimeMillis() + 60 * 60_000L
        state.launcherPackages = setOf("com.phone.home")
        assertTrue(blocked())
        listOf("com.phone.home", app.packageName, "com.android.settings", "com.android.systemui", "com.android.dialer").forEach {
            assertFalse(it, blocked(it))
        }
        state.launcherPackages = emptySet()
        state.pomodoroSessionEndTimestamp = 0L
    }

    /** Apps that came with the phone stay open at night, and the browser was one of them. */
    @Test
    fun aBrowserThatCameWithThePhoneIsBlockedToo() {
        val packages = org.robolectric.Shadows.shadowOf(app.packageManager)
        fun install(name: String) = packages.installPackage(android.content.pm.PackageInfo().apply {
            packageName = name
            applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = name; flags = android.content.pm.ApplicationInfo.FLAG_SYSTEM }
        })
        install("com.phone.clock")
        install("com.phone.browser")
        val page = android.content.ComponentName("com.phone.browser", "com.phone.browser.Main")
        packages.addActivityIfNotPresent(page)
        packages.addIntentFilterForActivity(page, android.content.IntentFilter(android.content.Intent.ACTION_VIEW).apply {
            addCategory(android.content.Intent.CATEGORY_BROWSABLE)
            addCategory(android.content.Intent.CATEGORY_DEFAULT)
            addDataScheme("http")
        })
        state.isBedtimeActive = true
        assertFalse(blocked("com.phone.clock"))
        assertTrue(blocked("com.phone.browser"))
    }

    /** Extra minutes from the evening used to carry on into the night. */
    @Test
    fun bedtimeEndsExtraMinutes() {
        handler.grantUse(pkg, 10)
        assertFalse(blocked())
        state.isBedtimeActive = true
        assertTrue(blocked())
    }

    @Test
    fun aPausedPomodoroFreesAppsButKeepsTheOtherRules() {
        state.isPomodoroActive = true
        state.isPomodoroPaused = true
        assertFalse(blocked())
        schedules(allDay(ScheduleMode.BLOCK, pkg))
        assertTrue(blocked())
    }

    @Test
    fun aJustDeletedScheduleDoesNotHideTheNextOne() {
        val gone = allDay(ScheduleMode.BLOCK, pkg)
        val stays = gone.copy(id = 2)
        schedules(gone, stays)
        state.activeSchedules = listOf(stays)
        assertTrue(blocked())
    }

    /** Friday 22:00-06:00 used to stop at midnight, and started early on the night before. */
    @Test
    fun aNightScheduleBelongsToTheDayItStarts() {
        val friday = ParsedSchedule.from(allDay(ScheduleMode.BLOCK, pkg).copy(startTime = "22:00", endTime = "06:00", activeDays = setOf(6)))
        assertTrue(friday.isOn(6, 23 * 60))
        assertTrue("Saturday 02:00", friday.isOn(7, 2 * 60))
        assertFalse("Friday 02:00", friday.isOn(6, 2 * 60))
        assertFalse(friday.isOn(7, 23 * 60))
    }

    @Test
    fun aPausedOrSwitchedOffLimitStaysQuiet() {
        val limit = ShieldEntity(pkg, "Chat", timeLimitMinutes = 30)
        assertTrue(handler.appliesNow(limit))
        assertFalse(handler.appliesNow(limit.copy(isPaused = true)))
        assertTrue("the pause is over", handler.appliesNow(limit.copy(isPaused = true, pauseEndTimestamp = 1L)))
        assertFalse(handler.appliesNow(limit.copy(activeDays = emptySet())))
    }

    /** Any app with "home" in its name counted as the home screen and was never blocked. */
    @Test
    fun onlyRealHomeScreensAreFree() {
        state.launcherPackages = setOf("com.phone.launcher")
        schedules(allDay(ScheduleMode.BLOCK, "com.homeshopping"))
        assertTrue(blocked("com.homeshopping"))
        assertTrue(state.isHomeScreen("com.phone.launcher"))
        state.launcherPackages = emptySet()
    }

    /** Schedules saved with a linked goal must not stop blocking now that goals are gone. */
    @Test
    fun aScheduleThatHadALinkedGoalStillBlocks() {
        schedules(allDay(ScheduleMode.BLOCK, pkg, goal = "com.duolingo"))
        assertTrue(blocked())
    }

    /** The floating timer used to end these sessions. Without it the app has to be checked again by itself. */
    @Test
    fun extraTimeRunsOut() {
        schedules(allDay(ScheduleMode.BLOCK, pkg))
        handler.grantUse(pkg, 1)
        assertFalse(blocked())
        schedules()
        ShadowLooper.idleMainLooper(61, java.util.concurrent.TimeUnit.SECONDS)
        assertNull(app.shieldRepository.allowedApps[pkg])
        assertEquals(listOf(pkg), rechecked)
    }

    /** The blocked apps list borrowed its limits from the removed Mindful Gateway. */
    @Test
    fun theBlockedAppsListStillBlocks() {
        state.blockingMode = BlockingMode.BLACKLIST
        state.blacklistedPackages = setOf(pkg)
        state.updateRestrictedPackages()
        assertTrue(state.isBlacklisted(pkg))
        assertFalse(handler.shouldBypassBlocking(pkg))
        assertFalse(state.isBlacklisted("com.other"))
        assertTrue(handler.shouldBypassBlocking("com.other"))
        assertEquals(BlockListDefaults.MAX_USES_PER_PERIOD, handler.getBlockListShield(pkg, "Chat").maxUsesPerPeriod)
    }

    /** Old goals stay in the database. Read as limits, they would block the apps people wanted to use more. */
    @Test
    fun oldGoalsAreNeverReadAsLimits() {
        val db = Room.inMemoryDatabaseBuilder(app, ZenithDatabase::class.java).allowMainThreadQueries().build()
        val dao = db.shieldDao()
        runBlocking {
            dao.insertShield(ShieldEntity("com.duolingo", "Duolingo", FocusType.GOAL, 30))
            dao.insertShield(ShieldEntity(pkg, "Chat", timeLimitMinutes = 30))
            dao.insertShield(ShieldEntity("zenith-web:site.com", "Site", timeLimitMinutes = 30, isWebsite = true))
            assertEquals(listOf(pkg), dao.getAllShields().first().map { it.packageName })
            assertNull(dao.getShieldByPackageName("com.duolingo"))
            assertFalse(dao.isAppShielded("com.duolingo").first())
            dao.insertShield(ShieldEntity("com.duolingo", "Duolingo", timeLimitMinutes = 10))
            assertNotNull("a new limit replaces the old goal", dao.getShieldByPackageName("com.duolingo"))
        }
        db.close()
    }

    /** Lockdown could be ended early, and loosened from Usage Stats, the settings or a backup. */
    @Test
    fun lockdownCannotBeSwitchedOffDuringItsHours() = runBlocking {
        val settings = app.userPreferencesRepository
        settings.setLockdownStartTime("00:00")
        settings.setLockdownEndTime("23:59")
        settings.setLockdownEnabled(true)
        settings.setLockdownEnabled(false)
        settings.setLockdownDays(emptySet())
        settings.setWhitelistedPackages(setOf(pkg))
        val locked = settings.userPreferencesFlow.first()
        assertTrue("on ${locked.lockdownEnabled}, days ${locked.lockdownDays}, ${locked.lockdownStartTime} to ${locked.lockdownEndTime}", locked.isInLockdown())
        assertFalse(pkg in locked.whitelistedPackages)
        // Clean up the way the next day would: the hours are over.
        app.dataStore.edit { it.clear() }
        settings.setLockdownEnabled(false)
        assertFalse(settings.userPreferencesFlow.first().lockdownEnabled)
    }

    /** After a restart only bedtime, Pomodoro and a few others started the monitor, so limits and schedules did nothing. */
    @Test
    fun limitsAndSchedulesStartTheMonitorAfterARestart() {
        val repository = app.shieldRepository
        val off = UserPreferences()
        fun needed(preferences: UserPreferences = off) = runBlocking { needsMonitor(preferences, repository) }
        assertFalse(needed())
        assertTrue(needed(off.copy(blockingMode = BlockingMode.BLACKLIST, blacklistedPackages = setOf(pkg))))
        assertTrue(needed(off.copy(blockAppsOnTargetReached = true, screenTimeTargetMinutes = 60)))
        assertTrue(needed(off.copy(limitGroups = listOf(social))))
        runBlocking { repository.insertSchedule(allDay(ScheduleMode.BLOCK, pkg)) }
        assertTrue(needed())
        runBlocking {
            repository.deleteSchedule(allDay(ScheduleMode.BLOCK, pkg))
            repository.insertShield(ShieldEntity(pkg, "Chat", timeLimitMinutes = 30))
            withTimeout(5000) { repository.allShields.first { it.isNotEmpty() } }
        }
        assertTrue(needed())
    }

    @Test
    fun aNewLimitStartsWithAllItsEmergencyUses() {
        assertEquals(3, emergencyUsesAfterSave(null, 3))
        val used = ShieldEntity(pkg, "Chat", timeLimitMinutes = 30, emergencyUseCount = 1, maxEmergencyUses = 3)
        assertEquals("saving again gives nothing back", 1, emergencyUsesAfterSave(used, 3))
        assertEquals(3, emergencyUsesAfterSave(used, 5))
        assertEquals(0, emergencyUsesAfterSave(used, 1))
    }

    /** Going from one blocked app to another kept the first app's block screen, with its name and its buttons. */
    @Test
    fun theBlockScreenChangesWithTheApp() {
        ShadowSettings.setCanDrawOverlays(true)
        val overlays = InterceptOverlayManager(app, app.userPreferencesRepository)
        val windows = shadowOf(app.getSystemService(WindowManager::class.java)) as ShadowWindowManagerImpl
        fun show(name: String) {
            overlays.showOverlay(name, name, ShieldEntity(name, name, timeLimitMinutes = 1), 0L, 0L, onAllowUse = { _, _ -> }, onCloseApp = {})
            ShadowLooper.idleMainLooper()
        }
        show("com.first")
        val first = windows.views.single()
        show("com.second")
        assertNotSame(first, windows.views.single())
        assertEquals("com.second", InterceptOverlayManager.currentPackage)
        overlays.hideOverlay(animated = false)
        overlays.destroy()
    }
}
