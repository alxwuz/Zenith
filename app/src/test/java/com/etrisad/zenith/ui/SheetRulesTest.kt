package com.etrisad.zenith.ui

import com.etrisad.zenith.ui.components.focus.MAX_EMERGENCY_USES
import com.etrisad.zenith.ui.components.focus.MAX_OPENINGS
import com.etrisad.zenith.ui.components.focus.freeScheduleName
import com.etrisad.zenith.ui.components.focus.limitProblem
import com.etrisad.zenith.ui.components.focus.sameTimes
import com.etrisad.zenith.ui.components.focus.typedCount
import com.etrisad.zenith.ui.screens.settings.countShownPicks
import com.etrisad.zenith.ui.screens.settings.minutesToLockdown
import com.etrisad.zenith.util.InstalledAppsCache.CachedAppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SheetRulesTest {
    @Test
    fun numberFieldsStopAtTheLargestValue() {
        assertEquals("10", typedCount("9", "99", MAX_EMERGENCY_USES))
        assertEquals("10", typedCount("10", "100", MAX_EMERGENCY_USES))
        assertEquals("99", typedCount("99", "999", MAX_OPENINGS))
        assertEquals("", typedCount("5", "", MAX_OPENINGS))
        assertEquals("5", typedCount("5", "5a", MAX_OPENINGS))
        // An old huge number can be deleted digit by digit.
        assertEquals("99999999", typedCount("999999999", "99999999", MAX_OPENINGS))
    }

    @Test
    fun aScheduleGetsAFreeName() {
        assertEquals("My schedule", freeScheduleName(listOf("Homework")))
        assertEquals("My schedule 2", freeScheduleName(listOf("My Schedule")))
        assertEquals("My schedule 3", freeScheduleName(listOf("My schedule", "My schedule 2")))
    }

    @Test
    fun sameStartAndEndIsNoSchedule() {
        assertEquals(true, sameTimes(12, 0, 12, 0))
        assertEquals(false, sameTimes(12, 0, 12, 1))
    }

    @Test
    fun aLimitSaysWhyItCantBeSaved() {
        assertEquals("Set more than 0 minutes", limitProblem(0, 5, null, null, true))
        assertEquals("At least 1 opening", limitProblem(30, 0, null, null, true))
        assertEquals("A day has 24 hours", limitProblem(99 * 60, 5, null, null, true))
        assertNull(limitProblem(30 * 60, 5, null, null, true, isDaily = false))
        assertEquals("At least 1 opening", limitProblem(30, 0, 30, 5, true))
        assertEquals("Nothing changed yet", limitProblem(30, 5, 30, 5, false))
        // A limit on openings only, saved earlier, can still be edited.
        assertNull(limitProblem(0, 4, 0, 5, true))
        assertNull(limitProblem(30, 5, null, null, true))
    }

    @Test
    fun lockdownCountsOnlyPickedDays() {
        assertNull(minutesToLockdown(22 * 60, emptySet(), 1, 600))
        assertEquals(60, minutesToLockdown(22 * 60, setOf(1), 1, 21 * 60))
        assertEquals(24 * 60 + 60, minutesToLockdown(22 * 60, setOf(2), 1, 21 * 60))
        // Today's start is over, so it is a week away.
        assertEquals(7 * 24 * 60 - 60, minutesToLockdown(22 * 60, setOf(1), 1, 23 * 60))
    }

    @Test
    fun onlyAppsTheListShowsAreCounted() {
        val apps = listOf(
            CachedAppInfo("com.chat", "Chat", isSystemApp = false, category = 0),
            CachedAppInfo("com.clock", "Clock", isSystemApp = true, category = 0),
            CachedAppInfo("com.phone.launcher", "Home", isSystemApp = true, category = 0, hasLauncher = false),
        )
        assertEquals(2, countShownPicks(apps, setOf("com.chat", "com.clock", "com.phone.launcher", "com.gone")))
        assertEquals(0, countShownPicks(apps, setOf("com.phone.launcher")))
    }
}
