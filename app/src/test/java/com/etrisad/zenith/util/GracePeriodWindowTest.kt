package com.etrisad.zenith.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GracePeriodWindowTest {
    private val max = 120

    @Test
    fun durationHandlesMidnightAndInvalidInput() {
        assertEquals(30, GracePeriodWindow.durationMinutes("21:00", "21:30"))
        assertEquals(90, GracePeriodWindow.durationMinutes("23:30", "01:00"))
        assertEquals(0, GracePeriodWindow.durationMinutes("21:00", "21:00"))
        assertEquals(0, GracePeriodWindow.durationMinutes("bad", "21:00"))
        assertEquals(0, GracePeriodWindow.durationMinutes("25:00", "21:00"))
    }

    @Test
    fun validityEnforcesCap() {
        assertTrue(GracePeriodWindow.isValid("19:00", "21:00", max))
        assertFalse(GracePeriodWindow.isValid("19:00", "21:01", max))
        assertFalse(GracePeriodWindow.isValid("19:00", "19:00", max))
    }

    @Test
    fun issue127_movingStartPastOldEnd_dragsEndAlong() {
        // 19:00–21:00 saved; user picks 21:00 as the new start.
        assertEquals("21:00" to "23:00", GracePeriodWindow.withStart("21:00", "19:00", "21:00", max))
    }

    @Test
    fun issue127_reachThirtyMinuteWindowInTwoEdits() {
        val afterStart = GracePeriodWindow.withStart("21:00", "19:00", "21:00", max)!!
        val afterEnd = GracePeriodWindow.withEnd("21:30", afterStart.first, afterStart.second, max)
        assertEquals("21:00" to "21:30", afterEnd)
    }

    @Test
    fun validEditKeepsOtherEnd() {
        assertEquals("20:15" to "21:00", GracePeriodWindow.withStart("20:15", "19:00", "21:00", max))
        assertEquals("19:00" to "19:45", GracePeriodWindow.withEnd("19:45", "19:00", "21:00", max))
    }

    @Test
    fun movingEndTooFar_dragsStartAlongAcrossMidnight() {
        assertEquals("23:00" to "00:30", GracePeriodWindow.withEnd("00:30", "12:00", "13:30", max))
    }

    @Test
    fun invalidPickIsRejected() {
        assertNull(GracePeriodWindow.withStart("nope", "19:00", "21:00", max))
        assertNull(GracePeriodWindow.withEnd("24:00", "19:00", "21:00", max))
    }
}
