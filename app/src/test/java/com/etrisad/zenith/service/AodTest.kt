package com.etrisad.zenith.service

import com.etrisad.zenith.data.preferences.AodMode
import com.etrisad.zenith.data.preferences.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AodTest {
    private fun may(mode: AodMode, pomodoro: Boolean = false, bedtime: Boolean = false, battery: Int = 80, charging: Boolean = false, saver: Boolean = false) =
        AodRules.mayShow(mode, pomodoro, bedtime, battery, charging, saver)

    @Test
    fun showsOnlyWhenAskedFor() {
        assertFalse(may(AodMode.OFF, pomodoro = true))
        assertFalse(may(AodMode.POMODORO))
        assertTrue(may(AodMode.POMODORO, pomodoro = true))
        assertTrue(may(AodMode.ALWAYS))
    }

    @Test
    fun alwaysSparesTheBatteryAndTheNight() {
        assertFalse(may(AodMode.ALWAYS, bedtime = true))
        assertFalse(may(AodMode.ALWAYS, battery = 15))
        assertFalse(may(AodMode.ALWAYS, saver = true))
        assertTrue(may(AodMode.ALWAYS, battery = 5, charging = true))
        assertTrue(needsRunning(AodMode.ALWAYS))
        assertFalse(needsRunning(AodMode.OFF))
    }

    private fun needsRunning(mode: AodMode) = UserPreferences(aodMode = mode).needMonitor()

    @Test
    fun showsTheRightStepOfAPomodoro() {
        val now = 1_000_000_000L
        val focus = UserPreferences(pomodoroEnabled = true, pomodoroSessionEndTimestamp = now + 60_000L, pomodoroCurrentSessionNumber = 2)
        assertEquals(60_000L, aodPomodoro(focus, now)!!.remainingMillis)
        assertNull(aodPomodoro(focus.copy(pomodoroEnabled = false), now))
        assertEquals("waits at zero, doesn't vanish", 0L, aodPomodoro(focus, now + 61_000L)!!.remainingMillis)

        // The next focus follows the break with its full time.
        val rest = focus.copy(pomodoroBreakEndTimestamp = now + 30_000L, pomodoroSessionEndTimestamp = now + 30_000L + focus.pomodoroSessionDurationMinutes * 60_000L)
        assertTrue(aodPomodoro(rest, now)!!.isBreak)
        assertFalse(aodPomodoro(rest, now)!!.isLongBreak)
        // After session 4 the counter says 5.
        assertTrue(aodPomodoro(rest.copy(pomodoroCurrentSessionNumber = 5), now)!!.isLongBreak)
        assertFalse("a break taken early is short", aodPomodoro(focus.copy(pomodoroCurrentSessionNumber = 5, pomodoroBreakEndTimestamp = now + 30_000L), now)!!.isLongBreak)
    }
}
