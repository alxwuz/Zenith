package com.etrisad.zenith.service

import com.etrisad.zenith.data.preferences.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar.FRIDAY
import java.util.Calendar.MONDAY
import java.util.Calendar.SATURDAY
import java.util.Calendar.SUNDAY
import java.util.Calendar.TUESDAY

class BedtimeClockTest {
    private fun at(day: Int, time: String, start: String = "22:00", end: String = "07:00", days: Set<Int> = setOf(MONDAY), isOn: Boolean = true): String {
        val (hour, minute) = time.split(":").map(String::toInt)
        val status = BedtimeClock.status(
            UserPreferences(bedtimeEnabled = isOn, bedtimeStartTime = start, bedtimeEndTime = end, bedtimeDays = days), day, hour * 60 + minute
        )
        return when { status.isBedtime -> "bedtime"; status.isWindDown -> "wind down"; else -> "day" }
    }

    @Test
    fun startsAndEndsOnTheMinute() {
        assertEquals("day", at(MONDAY, "21:29"))
        assertEquals("wind down", at(MONDAY, "21:30"))
        assertEquals("wind down", at(MONDAY, "21:59"))
        assertEquals("bedtime", at(MONDAY, "22:00"))
        assertEquals("the night belongs to Monday", "bedtime", at(TUESDAY, "06:59"))
        assertEquals("day", at(TUESDAY, "07:00"))
        assertEquals("day", at(TUESDAY, "22:30"))
        assertEquals("day", at(MONDAY, "06:00"))
        assertEquals("day", at(MONDAY, "23:00", isOn = false))
    }

    @Test
    fun worksAroundMidnightAndTheWeekend() {
        assertEquals("bedtime", at(SUNDAY, "03:00", days = setOf(SATURDAY)))
        assertEquals("day", at(SATURDAY, "03:00", days = setOf(SATURDAY)))
        assertEquals("wind down of Saturday's 00:10 starts on Friday", "wind down", at(FRIDAY, "23:50", start = "00:10", days = setOf(SATURDAY)))
        assertEquals("bedtime", at(SATURDAY, "00:10", start = "00:10", days = setOf(SATURDAY)))
        assertEquals("day", at(SATURDAY, "23:50", start = "00:10", days = setOf(SATURDAY)))
    }
}
