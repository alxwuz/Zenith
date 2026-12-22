package com.etrisad.zenith.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar.FRIDAY
import java.util.Calendar.SATURDAY
import java.util.Calendar.SUNDAY

class TimeWindowTest {
    private fun m(h: Int, min: Int = 0) = h * 60 + min

    @Test fun sameDayWindow() {
        val w = TimeWindow(m(9), m(17), setOf(FRIDAY))
        assertTrue(w.isActive(FRIDAY, m(9)))
        assertTrue(w.isActive(FRIDAY, m(16, 59)))
        assertFalse(w.isActive(FRIDAY, m(17)))
        assertFalse(w.isActive(SATURDAY, m(12)))
    }

    @Test fun overnightBelongsToStartDay() {
        val fridayNight = TimeWindow(m(22), m(2), setOf(FRIDAY))
        assertTrue(fridayNight.isActive(FRIDAY, m(23)))
        assertTrue(fridayNight.isActive(SATURDAY, m(1)))   // still Friday's night
        assertFalse(fridayNight.isActive(SATURDAY, m(23))) // Saturday isn't selected
        assertFalse(fridayNight.isActive(FRIDAY, m(1)))    // Thursday's night isn't selected
        assertFalse(fridayNight.isActive(SATURDAY, m(2)))
    }

    @Test fun overnightWrapsSundayToSaturday() =
        assertTrue(TimeWindow(m(23), m(6), setOf(SATURDAY)).isActive(SUNDAY, m(3)))

    @Test fun nextStartSkipsDaysThatAreOff() {
        val fridayNight = TimeWindow(m(22), m(2), setOf(FRIDAY))
        assertEquals(120, fridayNight.minutesUntilStart(FRIDAY, m(20)))
        assertEquals(6 * 24 * 60, fridayNight.minutesUntilStart(SATURDAY, m(22)))
        assertEquals(7 * 24 * 60 - 60, fridayNight.minutesUntilStart(FRIDAY, m(23)))
        assertEquals(null, fridayNight.copy(days = emptySet()).minutesUntilStart(FRIDAY, m(20)))
    }

    @Test fun emptyWindowIsNeverActive() =
        assertFalse(TimeWindow(m(8), m(8)).isActive(FRIDAY, m(8)))

    @Test fun parsing() {
        assertEquals(m(22, 30), TimeWindow.parseMinutes("22:30"))
        assertEquals(m(7), TimeWindow.parseMinutes("7"))
        assertEquals(m(12), TimeWindow.parseMinutes("bad", default = m(12)))
    }
}
