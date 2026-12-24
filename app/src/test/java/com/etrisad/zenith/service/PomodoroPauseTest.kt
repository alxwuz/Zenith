package com.etrisad.zenith.service

import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.ZenithApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A pause was only kept in memory: when Android closed Zenith, the time jumped ahead and blocking was back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], instrumentedPackages = ["pomodoro.pause.test"])
class PomodoroPauseTest {
    private val app = ApplicationProvider.getApplicationContext<ZenithApplication>()
    private val settings = app.userPreferencesRepository
    private val state = SharedMonitoringState

    @After
    fun restart() {
        state.isPomodoroPaused = false
        state.pomodoroPauseTimestamp = 0L
        PomodoroRunner.forgetPause()
    }

    @Test
    fun aPauseSurvivesARestart() = runBlocking {
        val end = System.currentTimeMillis() + 20 * 60_000L
        settings.setPomodoroEnabled(true)
        settings.setPomodoroProgress(session = 1, breakEnd = 0L, sessionEnd = end)
        PomodoroRunner.pause(settings)
        val pausedAt = state.pomodoroPauseTimestamp

        restart()
        PomodoroRunner.restorePause(settings.userPreferencesFlow.first { it.pomodoroPausedAt > 0L && it.pomodoroEnabled })
        assertTrue(state.isPomodoroPaused)
        assertEquals("the clock stands still", pausedAt, PomodoroRunner.clock(now = end))

        settings.setPomodoroPausedAt(System.currentTimeMillis() - 5 * 60_000L)
        PomodoroRunner.resume(settings)
        val now = settings.userPreferencesFlow.first()
        assertFalse(state.isPomodoroPaused)
        assertEquals(0L, now.pomodoroPausedAt)
        assertTrue("five minutes later", now.pomodoroSessionEndTimestamp - end in 5 * 60_000L..5 * 60_000L + 5_000L)

        PomodoroRunner.pause(settings)
        PomodoroRunner.stop(app)
        restart()
        PomodoroRunner.restorePause(settings.userPreferencesFlow.first { !it.pomodoroEnabled && it.pomodoroPausedAt == 0L })
        assertFalse("a stopped one is not paused", state.isPomodoroPaused)
    }

    /** The focus stands still in a break taken early. Skipping the rest of that break must not take or give focus time. */
    @Test
    fun skippingAnEarlyBreakKeepsTheFocus() = runBlocking {
        val now = System.currentTimeMillis()
        settings.setPomodoroEnabled(true)
        // 10 minutes of focus left, and 4 of the break.
        settings.setPomodoroProgress(session = 1, breakEnd = now + 4 * 60_000L, sessionEnd = now + 14 * 60_000L)
        settings.userPreferencesFlow.first { it.pomodoroBreakEndTimestamp == now + 4 * 60_000L }
        PomodoroRunner.skipBreak(app)
        val after = settings.userPreferencesFlow.first { it.pomodoroBreakEndTimestamp == 0L }
        assertEquals(10.0, (after.pomodoroSessionEndTimestamp - System.currentTimeMillis()) / 60_000.0, 0.1)
        PomodoroRunner.stop(app)
    }
}
