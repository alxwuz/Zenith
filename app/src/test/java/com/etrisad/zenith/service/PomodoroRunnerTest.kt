package com.etrisad.zenith.service

import com.etrisad.zenith.data.preferences.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PomodoroRunnerTest {
    private val minute = 60_000L
    private val end = 1_000 * minute
    private val running = UserPreferences(
        pomodoroEnabled = true, pomodoroSessionEndTimestamp = end, pomodoroCurrentSessionNumber = 1, pomodoroSessionCount = 4,
        pomodoroSessionDurationMinutes = 25, pomodoroBreakDurationMinutes = 5, pomodoroLongBreakDurationMinutes = 15,
        pomodoroSessionsBeforeLongBreak = 2
    )

    @Test
    fun nothingChangesBeforeTheFocusEnds() {
        assertNull(PomodoroRunner.progress(running, end - 1))
        assertNull(PomodoroRunner.progress(running.copy(pomodoroEnabled = false), end))
    }

    @Test
    fun afterTheFocusComesABreakAndTheNextFocus() {
        val next = PomodoroRunner.progress(running, end)!!
        assertEquals(PomodoroRunner.Progress(2, end + 5 * minute, end + 30 * minute, listOf(1), false), next)
    }

    /** With the app closed nothing moved it on. The next look finds the right place, not a restart. */
    @Test
    fun itCatchesUpAfterSleepingThroughABreak() {
        val next = PomodoroRunner.progress(running, end + 31 * minute)!!
        assertEquals(3, next.session)
        assertEquals("long break after every second focus", end + 45 * minute, next.breakEnd)
        assertEquals(listOf(1, 2), next.finishedSessions)
    }

    @Test
    fun itEndsAfterTheLastFocus() {
        assertTrue(PomodoroRunner.progress(running.copy(pomodoroCurrentSessionNumber = 4), end)!!.isOver)
        assertEquals(listOf(1, 2, 3, 4), PomodoroRunner.progress(running, end * 2)!!.finishedSessions)
        assertFalse(PomodoroRunner.progress(running, end)!!.isOver)
    }

    /** A break taken early in the first focus was called a long one. */
    @Test
    fun onlyTheBreakAfterTheRightFocusIsLong() {
        assertTrue(PomodoroRunner.isLongBreak(3, 2, isResting = true))
        assertFalse(PomodoroRunner.isLongBreak(2, 2, isResting = true))
        assertFalse(PomodoroRunner.isLongBreak(1, 4, isResting = false))
        assertFalse(PomodoroRunner.isLongBreak(5, 4, isResting = false))
    }
}
