package com.etrisad.zenith.service

import android.app.Application
import android.content.ComponentName
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** A block screen must not wait for statistics or for an app that is still starting. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class FastDetectionTest {
    private val test = TestScope(StandardTestDispatcher())
    private var loads = 0
    private val numbers = FreshEnough(60_000L, CoroutineScope(test.coroutineContext)) { loads++ }

    @Test
    fun oldNumbersNeverMakeAnyoneWait() {
        numbers.ensure("mon", now = 0L)
        assertEquals("the first time there is nothing to show yet", 1, loads)
        numbers.ensure("mon", now = 59_000L)
        assertEquals(1, loads)

        var isFresh = false
        numbers.ensure("mon", now = 70_000L) { isFresh = true }
        numbers.ensure("mon", now = 70_001L)
        assertEquals("went on at once", 1, loads)
        test.testScheduler.advanceUntilIdle()
        assertEquals("and added up once in the background", 2, loads)
        assertTrue(isFresh)
    }

    @Test
    fun aNewDayOrWrongNumbersAreLoadedFirst() {
        numbers.ensure("mon", now = 0L)
        numbers.ensure("tue", now = 1L)
        assertEquals(2, loads)
        numbers.forget()
        numbers.ensure("tue", now = 2L)
        assertEquals(3, loads)
        numbers.ensure("tue", now = 3L, hasNumbers = false)
        assertEquals(4, loads)
    }

    @Test
    fun numbersThatWereForgottenWhileLoadingAreLoadedAgain() {
        lateinit var numbers: FreshEnough
        var loads = 0
        numbers = FreshEnough(60_000L, CoroutineScope(test.coroutineContext)) { if (++loads == 1) numbers.forget() }
        numbers.ensure("mon", now = 0L)
        numbers.ensure("mon", now = 1L)
        assertEquals(2, loads)
    }

    @Test
    fun onlyRealPagesCount() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app.packageManager).addActivityIfNotPresent(ComponentName("com.chat", "com.chat.Main"))
        val windows = ActivityWindows(app.packageManager)
        assertTrue(windows.isActivity("com.chat", "com.chat.Main"))
        assertFalse("a pop-up", windows.isActivity("com.chat", "android.widget.FrameLayout"))
        assertFalse(windows.isActivity("com.chat", ""))
    }

    @Test
    fun thereIsOneFastSpeed() {
        val speed = SharedMonitoringState.performanceConfig
        assertTrue("without the accessibility service, it looks at least every second", listOf(speed.monDefault, speed.monShieldFar, speed.monShieldVeryFar).all { it <= 1_000L })
    }
}
