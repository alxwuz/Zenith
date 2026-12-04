package com.etrisad.zenith.data.preferences

import org.junit.Assert.assertEquals
import org.junit.Test

class CarriedPastStreakTest {
    private val todayStart = 1_000_000_000L

    @Test fun valueWrittenTodayAlreadyCountsToday() = assertEquals(189, carriedPastStreak(190, todayStart + 5, todayStart))
    @Test fun valueFromEarlierDayIsCarriedWhole() = assertEquals(190, carriedPastStreak(190, todayStart - 5, todayStart))
    @Test fun neverNegative() = assertEquals(0, carriedPastStreak(0, todayStart + 5, todayStart))
}
