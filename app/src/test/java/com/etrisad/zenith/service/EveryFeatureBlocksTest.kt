package com.etrisad.zenith.service

import android.view.inputmethod.InputMethodManager
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.website.WebsiteStateHolder
import com.etrisad.zenith.ui.components.overlay.SessionUsageOverlayManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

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
        state.isGracePeriodActive = false
        state.bedtimeWhitelistedPackages = emptySet()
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
            "pomodoro" to { state.isPomodoroActive = true },
            "blocking schedule" to { state.setSchedules(listOf(schedule(ScheduleMode.BLOCK, pkg))) },
            "allow-only schedule" to { state.setSchedules(listOf(schedule(ScheduleMode.ALLOW, "com.other"))) },
            "mindful gateway" to { state.currentPreferences = UserPreferences(mindfulGatewayEnabled = true) },
        )
        for ((name, turnOn) in features) {
            reset()
            assertFalse("$name is off", blocked())
            turnOn()
            assertTrue("$name must block", blocked())
            if (name != "pomodoro") {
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

    private fun schedule(mode: ScheduleMode, name: String) =
        ScheduleEntity(id = 1, name = "All day", packageNames = listOf(name), startTime = "00:00", endTime = "24:00", mode = mode)
}
