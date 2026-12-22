package com.etrisad.zenith.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class NextResetTimeTest {
    private fun at(day: Int, hour: Int, minute: Int = 0, second: Int = 0) =
        LocalDateTime.of(2026, 12, day, hour, minute, second).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun picksTheNextDayStart() {
        assertEquals(at(4, 4, 0, 3), AlarmTasksSchedulingHelper.nextResetTime(at(4, 1), 4, 0))
        assertEquals(at(5, 4, 0, 3), AlarmTasksSchedulingHelper.nextResetTime(at(4, 5), 4, 0))
        // Run by the alarm itself: must not fire again at once.
        assertEquals(at(5, 4, 0, 3), AlarmTasksSchedulingHelper.nextResetTime(at(4, 4, 0, 3), 4, 0))
        assertEquals(at(5, 0, 0, 3), AlarmTasksSchedulingHelper.nextResetTime(at(4, 13), 0, 0))
    }
}
