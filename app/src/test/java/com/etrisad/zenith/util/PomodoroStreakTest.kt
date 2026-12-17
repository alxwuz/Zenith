package com.etrisad.zenith.util

import org.junit.Assert.assertEquals
import org.junit.Test

class PomodoroStreakTest {

    @Test
    fun `first completed day starts a one day streak`() {
        assertEquals(1, PomodoroStreak.nextStreak(0, "", "2026-11-13"))
    }

    @Test
    fun `consecutive days grow the streak`() {
        assertEquals(4, PomodoroStreak.nextStreak(3, "2026-11-12", "2026-11-13"))
    }

    @Test
    fun `more sessions on the same day do not double count`() {
        assertEquals(7, PomodoroStreak.nextStreak(7, "2026-11-13", "2026-11-13"))
    }

    @Test
    fun `a missed day resets the streak`() {
        assertEquals(1, PomodoroStreak.nextStreak(12, "2026-11-10", "2026-11-13"))
        assertEquals(1, PomodoroStreak.nextStreak(12, "not-a-date", "2026-11-13"))
    }

    @Test
    fun `month and year boundaries keep the streak`() {
        assertEquals(9, PomodoroStreak.nextStreak(8, "2026-10-31", "2026-11-01"))
        assertEquals(3, PomodoroStreak.nextStreak(2, "2025-12-31", "2026-01-01"))
    }

    @Test
    fun `effective streak stays alive until a full day is missed`() {
        assertEquals(5, PomodoroStreak.effectiveStreak(5, "2026-11-13", "2026-11-13"))
        assertEquals(5, PomodoroStreak.effectiveStreak(5, "2026-11-12", "2026-11-13"))
        assertEquals(0, PomodoroStreak.effectiveStreak(5, "2026-11-11", "2026-11-13"))
        assertEquals(0, PomodoroStreak.effectiveStreak(0, "2026-11-13", "2026-11-13"))
    }

    @Test
    fun `projected streak previews the next session reward`() {
        assertEquals(6, PomodoroStreak.projectedStreak(5, "2026-11-12", "2026-11-13"))
        assertEquals(5, PomodoroStreak.projectedStreak(5, "2026-11-13", "2026-11-13"))
        assertEquals(1, PomodoroStreak.projectedStreak(5, "2026-11-10", "2026-11-13"))
        assertEquals(1, PomodoroStreak.projectedStreak(0, "", "2026-11-13"))
    }
}
