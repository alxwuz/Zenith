package com.etrisad.zenith.ui.components

import com.etrisad.zenith.ui.components.focus.formatRemainingTime
import com.etrisad.zenith.ui.components.focus.formatTimeLeft
import com.etrisad.zenith.ui.components.focus.isNearlyUsedUp
import com.etrisad.zenith.util.TimeWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class LookRulesTest {
    private val minute = 60_000L

    @Test
    fun usedAndLeftAddUpToTheLimit() {
        val used = 49 * minute + 20_000L
        assertEquals("49m", formatRemainingTime(used))
        assertEquals("11m", formatTimeLeft(60 * minute - used))
    }

    @Test
    fun redMeansTenMinutesOrHalfOfAShortLimit() {
        assertTrue(isNearlyUsedUp(10 * minute, 60 * minute))
        assertFalse(isNearlyUsedUp(11 * minute, 60 * minute))
        assertFalse(isNearlyUsedUp(6 * minute, 10 * minute))
    }

    @Test
    fun chartsHaveRoundSteps() {
        assertEquals(5 * minute, chartStep(0L))
        assertEquals(30 * minute, chartStep(75 * minute))
        assertEquals(120 * minute, chartStep(5 * 60 * minute))
    }

    @Test
    fun aWindowOverMidnightCountsDownToItsEnd() {
        val night = TimeWindow(22 * 60, 7 * 60)
        assertEquals("1h 30m", windowCountdown(night, LocalTime.of(20, 30), "Ends in", "Starts in", 2).time)
        val inside = windowCountdown(night, LocalTime.of(23, 30), "Ends in", "Starts in", 2)
        assertTrue(inside.isActive)
        assertEquals("7h 30m", inside.time)
    }
}
