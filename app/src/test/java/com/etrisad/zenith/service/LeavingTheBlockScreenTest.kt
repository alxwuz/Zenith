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
}
