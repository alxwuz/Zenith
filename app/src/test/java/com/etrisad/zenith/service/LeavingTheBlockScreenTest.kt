package com.etrisad.zenith.service

import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.view.accessibility.AccessibilityEvent
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.local.entity.ShieldEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSettings

/** Swiping home always works: the block screen goes with the app. With the accessibility service on it once stayed over the home screen for up to 13 seconds. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LeavingTheBlockScreenTest {
    private val app = ApplicationProvider.getApplicationContext<ZenithApplication>()
    private val limit = ShieldEntity("com.video", "Vidster", timeLimitMinutes = 30, lastPeriodResetTimestamp = System.currentTimeMillis())
    private val controller = Robolectric.buildService(ZenithService::class.java)
    private val service = controller.create().get()

    @After
    fun stop() {
        // The other tests share this database.
        runBlocking { app.shieldRepository.deleteShield(limit) }
        InterceptOverlayManager.activeInstance?.hideOverlay(animated = false)
        controller.destroy()
        JustClosed.forget()
        SharedMonitoringState.allShieldsCache = emptyMap()
        SharedMonitoringState.launcherPackages = emptySet()
        SharedMonitoringState.updateRestrictedPackages()
    }

    private fun install(name: String, category: String) = shadowOf(app.packageManager).run {
        installPackage(PackageInfo().apply { packageName = name; applicationInfo = ApplicationInfo().apply { packageName = name } })
        val page = ComponentName(name, "$name.Main")
        addActivityIfNotPresent(page)
        addIntentFilterForActivity(page, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(category); addCategory(Intent.CATEGORY_DEFAULT) })
        // Zenith keeps its list of apps and home screens; the one of an earlier test doesn't know these.
        com.etrisad.zenith.util.UsagePackageFilter.getSnapshot(app, forceRefresh = true)
        Unit
    }

    private fun opens(name: String) = service.onAccessibilityEvent(
        AccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply { packageName = name; className = "$name.Main" }
    )

    private fun waitFor(seconds: Int, isDone: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + seconds * 1_000L
        while (System.currentTimeMillis() < end) {
            ShadowLooper.idleMainLooper(50, java.util.concurrent.TimeUnit.MILLISECONDS)
            if (isDone()) return true
            Thread.sleep(20)
        }
        return false
    }

    @Test
    fun swipingHomeClosesIt() {
        ShadowSettings.setCanDrawOverlays(true)
        install("com.phone.home", Intent.CATEGORY_HOME)
        install("com.video", Intent.CATEGORY_LAUNCHER)
        runBlocking { app.shieldRepository.insertShield(limit) }
        ZenithService::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }.invoke(service)
        assertTrue(waitFor(5) { "com.video" in SharedMonitoringState.allShieldsCache })
        ShadowLooper.idleMainLooper()

        opens("com.video")
        assertTrue("the block screen comes", waitFor(5) { InterceptOverlayManager.isShowing })
        assertEquals("com.video", InterceptOverlayManager.currentPackage)

        // Set only now: the service reads it when it starts, and gets what an earlier test left behind.
        SharedMonitoringState.launcherPackages = setOf("com.phone.home")
        opens("com.phone.home")
        assertTrue("and goes", waitFor(3) { !InterceptOverlayManager.isShowing })

        happens("com.video", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED)
        opens("com.video")
        assertTrue("and is there again with the app", waitFor(5) { InterceptOverlayManager.isShowing })
        opens("com.video")
        assertFalse("but another page of the app changes nothing", waitFor(2) { !InterceptOverlayManager.isShowing })
    }

    /** The home button made YouTube go on in a small floating window. */
    @Test
    fun aPlayingVideoIsClosedWithoutTheHomeButton() {
        val home = ZenithService::class.java.getDeclaredMethod("goToHomeScreen").apply { isAccessible = true }
        val audio = shadowOf(app.getSystemService(android.media.AudioManager::class.java))
        audio.setIsMusicActive(true)
        home.invoke(service)
        assertTrue(shadowOf(app).nextStartedActivity.run { hasCategory(Intent.CATEGORY_HOME) && flags and Intent.FLAG_ACTIVITY_NO_USER_ACTION != 0 })
        assertTrue(shadowOf(service).globalActionsPerformed.isEmpty())
        audio.setIsMusicActive(false)
        home.invoke(service)
        assertEquals(listOf(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME), shadowOf(service).globalActionsPerformed)
    }

    /** "Bedtime is in 7 minutes" stayed when bedtime had begun or was moved. */
    @Test
    fun theWindDownNoteGoesWithTheWindDown() {
        val manager = app.getSystemService(android.app.NotificationManager::class.java)
        val update = ZenithService::class.java.getDeclaredMethod("updateBedtimeStatus", com.etrisad.zenith.data.preferences.UserPreferences::class.java).apply { isAccessible = true }
        fun at(minutes: Int) = ((java.time.LocalTime.now().toSecondOfDay() / 60 + minutes + 1440) % 1440).let { String.format(java.util.Locale.US, "%02d:%02d", it / 60, it % 60) }
        fun notes() = shadowOf(manager).allNotifications.count { it.extras.getString("android.title") == "Time for Wind Down" }
        val night = com.etrisad.zenith.data.preferences.UserPreferences(
            bedtimeEnabled = true, bedtimeNotificationEnabled = true, bedtimeStartTime = at(10), bedtimeEndTime = at(300), bedtimeDays = (1..7).toSet()
        )
        update.invoke(service, night)
        assertEquals(1, notes())
        update.invoke(service, night.copy(bedtimeStartTime = at(-10)))
        assertEquals(0, notes())
        update.invoke(service, com.etrisad.zenith.data.preferences.UserPreferences())
    }

    private fun happens(name: String, type: Int) = shadowOf(app.getSystemService(android.app.usage.UsageStatsManager::class.java)).addEvent(
        org.robolectric.shadows.ShadowUsageStatsManager.EventBuilder.buildEvent().setPackage(name).setClass("$name.Main").setTimeStamp(System.currentTimeMillis()).setEventType(type).build()
    )

    /** It took a second: the closing app still counted as visible, and only the accessibility event told about the home screen. */
    @Test
    fun aSwipeHomeIsQuick() {
        ShadowSettings.setCanDrawOverlays(true)
        install("com.phone.home", Intent.CATEGORY_HOME)
        install("com.video", Intent.CATEGORY_LAUNCHER)
        runBlocking { app.shieldRepository.insertShield(limit) }
        ZenithService::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }.invoke(service)
        assertTrue(waitFor(5) { "com.video" in SharedMonitoringState.allShieldsCache })
        SharedMonitoringState.launcherPackages = setOf("com.phone.home")

        happens("com.phone.home", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED)
        opens("com.video")
        assertTrue(waitFor(5) { InterceptOverlayManager.isShowing })
        assertFalse("the home screen the app was opened from doesn't count", waitFor(1) { !InterceptOverlayManager.isShowing })
        happens("com.video", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED)
        assertFalse(waitFor(1) { !InterceptOverlayManager.isShowing })

        // Paused, but not stopped yet, and no accessibility event.
        happens("com.video", ForegroundAppTracker.EVENT_ACTIVITY_PAUSED)
        happens("com.phone.home", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED)
        val start = System.currentTimeMillis()
        assertTrue(waitFor(3) { !InterceptOverlayManager.isShowing })
        val took = System.currentTimeMillis() - start
        assertTrue("took $took ms", took < 700)

        // Now Android tells about the home screen, and the closing app still has a window for a moment.
        shadowOf(service).setWindows(listOf(window("com.video")))
        opens("com.phone.home")
        assertFalse("it must not come back over the home screen", waitFor(1) { InterceptOverlayManager.isShowing })
        shadowOf(service).setWindows(emptyList())
        assertFalse(waitFor(2) { InterceptOverlayManager.isShowing })
    }

    /** Swiped up, held, and back into the app: it must not be open then. */
    @Test
    fun aSwipeBackIntoTheAppIsBlockedAgain() {
        ShadowSettings.setCanDrawOverlays(true)
        // The list an earlier test left behind.
        com.etrisad.zenith.util.UsagePackageFilter.getSnapshot(app, forceRefresh = true)
        install("com.phone.home", Intent.CATEGORY_HOME)
        install("com.video", Intent.CATEGORY_LAUNCHER)
        runBlocking { app.shieldRepository.insertShield(limit) }
        ZenithService::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }.invoke(service)
        assertTrue(waitFor(5) { "com.video" in SharedMonitoringState.allShieldsCache })
        SharedMonitoringState.launcherPackages = setOf("com.phone.home")
        happens("com.video", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED)
        opens("com.video")
        assertTrue(waitFor(5) { InterceptOverlayManager.isShowing })
        assertFalse(waitFor(1) { !InterceptOverlayManager.isShowing })
        // Zenith reads its list of home screens again in the background, at any moment.
        ZenithService::class.java.getDeclaredMethod("refreshLauncherCache").apply { isAccessible = true }.invoke(service)
        happens("com.phone.home", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED)
        assertTrue(waitFor(3) { !InterceptOverlayManager.isShowing })
        happens("com.phone.home", ForegroundAppTracker.EVENT_ACTIVITY_PAUSED)
        val start = System.currentTimeMillis()
        assertTrue(waitFor(3) { InterceptOverlayManager.isShowing })
        val took = System.currentTimeMillis() - start
        assertTrue("took $took ms", took < 900)

        // The same, held for three seconds.
        assertFalse(waitFor(1) { !InterceptOverlayManager.isShowing })
        happens("com.phone.home", ForegroundAppTracker.EVENT_ACTIVITY_RESUMED)
        assertTrue(waitFor(3) { !InterceptOverlayManager.isShowing })
        assertFalse(waitFor(3) { InterceptOverlayManager.isShowing })
        happens("com.phone.home", ForegroundAppTracker.EVENT_ACTIVITY_PAUSED)
        assertTrue("also after a long hold", waitFor(2) { InterceptOverlayManager.isShowing })
    }

    @Suppress("DEPRECATION")
    private fun window(name: String) = android.view.accessibility.AccessibilityWindowInfo.obtain().also {
        shadowOf(it).setType(android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION)
        shadowOf(it).setBoundsInScreen(android.graphics.Rect(0, 0, 400, 800))
        shadowOf(it).setRoot(android.view.accessibility.AccessibilityNodeInfo.obtain().apply { packageName = name })
    }
}
