package com.etrisad.zenith.service

import android.view.inputmethod.InputMethodManager
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.website.WebsiteStateHolder
import com.etrisad.zenith.ui.components.overlay.SessionUsageOverlayManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** Holding the gesture bar after "Close App" once let Bedtime apps through, because only limits were checked again. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class EveryFeatureBlocksTest {
    private val app = ApplicationProvider.getApplicationContext<ZenithApplication>()
    private val state = SharedMonitoringState
    private val pkg = "com.chat"
    private val browser = "com.android.chrome"

    private val handler = OverlayActionHandler(
        shieldRepository = app.shieldRepository,
        overlayManager = InterceptOverlayManager(app, app.userPreferencesRepository),
        sessionUsageOverlayManager = SessionUsageOverlayManager(app, app.userPreferencesRepository),
        packageManager = app.packageManager,
        inputMethodManager = app.getSystemService(InputMethodManager::class.java),
        contextPkg = app.packageName,
        scope = CoroutineScope(Job()),
        goToHomeScreen = {},
        getForegroundAppName = { pkg },
        recheckShield = {},
        getTotalUsageToday = { 0L },
        getTotalGlobalUsageToday = { 0L },
    )

    @Before
    @After
    fun reset() {
        app.shieldRepository.allowedApps.clear()
        WebsiteStateHolder.currentWebsiteDomain.value = null
        state.currentPreferences = UserPreferences()
        state.isBedtimeActive = false
        state.isWindDownActive = false
        state.isPomodoroActive = false
        state.isPomodoroBlockingActive = false
        state.isGracePeriodActive = false
        state.bedtimeWhitelistedPackages = emptySet()
        state.whitelistedPackages = emptySet()
        state.pomodoroAllowedPackages = emptySet()
        state.pomodoroBlockAllowedApps = true
        state.allShieldsCache = emptyMap()
        state.setSchedules(emptyList())
    }

    private fun limits(vararg shields: ShieldEntity) {
        state.allShieldsCache = shields.associateBy { it.packageName }
        state.updateRestrictedPackages()
    }

    private fun limit(name: String, type: FocusType = FocusType.SHIELD) =
        ShieldEntity(packageName = name, appName = name, type = type, timeLimitMinutes = 30)

    private fun blocked(app: String = pkg) = handler.isBlocked(app, strict = true)

    private fun allow(name: String) { app.shieldRepository.allowedApps[name] = System.currentTimeMillis() + 60_000L }

    @Test
    fun everyFeatureNoticesAnUncoveredApp() {
        val features = mapOf<String, () -> Unit>(
            "limit" to { limits(limit(pkg)) },
            "bedtime" to { state.isBedtimeActive = true },
            "wind-down" to { state.isWindDownActive = true; state.currentPreferences = UserPreferences(bedtimeWindDownEnabled = true) },
            "pomodoro" to { state.isPomodoroActive = true; state.isPomodoroBlockingActive = true },
            "blocking schedule" to { state.setSchedules(listOf(schedule(ScheduleMode.BLOCK, pkg))) },
            "allow-only schedule" to { state.setSchedules(listOf(schedule(ScheduleMode.ALLOW, "com.other"))) },
            "mindful gateway" to { state.currentPreferences = UserPreferences(mindfulGatewayEnabled = true) },
        )
        for ((name, turnOn) in features) {
            reset()
            assertFalse("$name is off", blocked())
            turnOn()
            assertTrue("$name must block", blocked())
            if (name != "pomodoro" && name != "bedtime") { // these two don't care about minutes granted elsewhere
                allow(pkg)
                assertFalse("$name must respect allowed time", blocked())
            }
        }
    }

    @Test
    fun websitesAreCoveredToo() {
        WebsiteStateHolder.currentWebsiteDomain.value = "m.reddit.com"
        assertFalse(blocked(browser))
        limits(limit("zenith-web:reddit.com"))
        assertTrue(blocked(browser))
        allow("zenith-web:reddit.com")
        assertFalse(blocked(browser))
        reset()
        WebsiteStateHolder.currentWebsiteDomain.value = "m.reddit.com"
        state.setSchedules(listOf(schedule(ScheduleMode.BLOCK, "zenith-web:reddit.com")))
        assertTrue(blocked(browser))
    }

    @Test
    fun allowedAppsGoalsAndGracePeriodStayFree() {
        state.isBedtimeActive = true
        state.bedtimeWhitelistedPackages = setOf(pkg)
        assertFalse(blocked())
        reset()
        limits(limit(pkg, FocusType.GOAL))
        assertFalse("goals never block", blocked())
        reset()
        limits(limit(pkg), limit("zenith-web:reddit.com"))
        state.isGracePeriodActive = true
        assertFalse(blocked())
        WebsiteStateHolder.currentWebsiteDomain.value = "reddit.com"
        assertFalse(blocked(browser))
    }

    @Test
    fun aPausedPomodoroFreesAppsButNotTheirLimits() {
        state.isPomodoroActive = true // paused: active, but not blocking
        assertFalse(blocked())
        limits(limit(pkg))
        assertTrue(blocked())
    }

    @Test
    fun aJustDeletedScheduleDoesNotHideTheNextOne() {
        val gone = schedule(ScheduleMode.BLOCK, pkg).copy(id = 41)
        val stays = schedule(ScheduleMode.BLOCK, pkg).copy(id = 42)
        state.setSchedules(listOf(gone, stays))
        state.activeSchedules = listOf(stays)
        assertTrue(blocked())
    }

    @Test
    fun anAllowedBrowserMayOpenAnySite() {
        val ways = mapOf<String, () -> Unit>(
            "bedtime" to { state.isBedtimeActive = true; state.bedtimeWhitelistedPackages = setOf(browser) },
            "always allowed" to { state.isBedtimeActive = true; state.whitelistedPackages = setOf(browser) },
            "pomodoro" to { state.isPomodoroActive = true; state.isPomodoroBlockingActive = true; state.pomodoroBlockAllowedApps = false; state.pomodoroAllowedPackages = setOf(browser) },
            "allow-only schedule" to { state.setSchedules(listOf(schedule(ScheduleMode.ALLOW, browser))) },
        )
        for ((name, turnOn) in ways) {
            reset()
            turnOn()
            WebsiteStateHolder.currentWebsiteDomain.value = "wikipedia.org"
            assertFalse(name, blocked(browser))
            if (!state.isPomodoroActive) {
                limits(limit("zenith-web:wikipedia.org"))
                assertTrue("$name: the site's own limit still counts", blocked(browser))
            }
        }
    }

    @Test
    fun preinstalledBrowsersAreNotFreeAtNight() {
        val preinstalled = "com.sec.android.app.sbrowser"
        shadowOf(app.packageManager).installPackage(android.content.pm.PackageInfo().apply {
            packageName = preinstalled
            applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = preinstalled; flags = android.content.pm.ApplicationInfo.FLAG_SYSTEM }
        })
        state.systemAppCache.clear()
        state.isBedtimeActive = true
        assertTrue(blocked(preinstalled))
        reset()
        state.isPomodoroActive = true; state.isPomodoroBlockingActive = true
        assertTrue(blocked(preinstalled))
    }

    /** Swiping home from the lock screen left the always-on screen alive in the background, and with it nothing was blocked. */
    @Test
    fun leavingTheAlwaysOnScreenBringsBlockingBack() {
        state.isPomodoroActive = true; state.isPomodoroBlockingActive = true
        val aod = Robolectric.buildActivity(PomodoroAodActivity::class.java).create().start().resume()
        assertFalse(blocked())
        shadowOf(app.getSystemService(android.app.KeyguardManager::class.java)).setKeyguardLocked(true)
        aod.pause().stop()
        assertTrue(blocked())
        aod.destroy()
    }

    /** The monitor used to stop at screen-off when only the block list was in use, and nothing was blocked after unlocking. */
    @Test
    fun theMonitorStaysForTheBlockList() {
        runBlocking {
            app.userPreferencesRepository.setBlockingMode(BlockingMode.BLACKLIST)
            app.userPreferencesRepository.setBlacklistedPackages(setOf(pkg))
        }
        val service = Robolectric.buildService(AppUsageMonitorService::class.java).create()
        repeat(100) { if (state.currentPreferences?.blacklistedPackages != setOf(pkg)) { Thread.sleep(20); ShadowLooper.idleMainLooper() } }
        app.sendBroadcast(android.content.Intent(android.content.Intent.ACTION_SCREEN_OFF))
        ShadowLooper.idleMainLooper()
        assertFalse(shadowOf(service.get()).isStoppedBySelf)
        service.destroy()
        assertTrue("blocking may not wait for a monitor that is gone", AppStateHolder.isScreenOn.value)
        state.blockingMode = BlockingMode.WHITELIST
        state.blacklistedPackages = emptySet()
    }

    private fun schedule(mode: ScheduleMode, name: String) =
        ScheduleEntity(id = 1, name = "All day", packageNames = listOf(name), startTime = "00:00", endTime = "24:00", mode = mode)
}
