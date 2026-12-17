package com.etrisad.zenith.util

import org.junit.Assert.assertEquals
import org.junit.Test

class WeekStartTest {
    @Test fun mondayIsItsOwnWeekStart() = assertEquals("2026-12-14", DateTimeUtils.weekStartOf("2026-12-14"))
    @Test fun sundayBelongsToPreviousMonday() = assertEquals("2026-12-14", DateTimeUtils.weekStartOf("2026-12-20"))
    @Test fun crossesYearBoundary() = assertEquals("2026-12-28", DateTimeUtils.weekStartOf("2027-01-02"))

    @Test fun earlyHoursBeforeDayStartStayOnPreviousDay() {
        // 01:30 on Tue 2026-12-15 with a 04:00 day start is still Monday's app day.
        val cal = java.util.Calendar.getInstance().apply { set(2026, java.util.Calendar.DECEMBER, 15, 1, 30, 0) }
        assertEquals("2026-12-14", DateTimeUtils.getDayStartDateString(cal.timeInMillis, 4, 0))
    }
}
