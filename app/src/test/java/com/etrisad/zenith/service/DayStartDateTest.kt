package com.etrisad.zenith.service

import org.junit.Assert.assertEquals
import org.junit.Test

class DayStartDateTest {
    @Test fun midnightStartKeepsCalendarDate() = assertEquals("2026-12-04", dayStartDateOf("2026-12-04", 0, 0))
    @Test fun earlyHoursBelongToPreviousDay() = assertEquals("2026-12-03", dayStartDateOf("2026-12-04", 3, 4))
    @Test fun dayStartHourItselfIsNewDay() = assertEquals("2026-12-04", dayStartDateOf("2026-12-04", 4, 4))
    @Test fun crossesMonthBoundary() = assertEquals("2026-11-30", dayStartDateOf("2026-12-01", 2, 4))
    @Test fun shiftDateForward() = assertEquals("2027-01-01", shiftDate("2026-12-31", 1))
}
