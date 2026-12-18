package com.etrisad.zenith.util

import org.junit.Assert.assertEquals
import org.junit.Test

class UsageOverridesTest {
    private val base = ScreenUsageHelper.UsageResult(
        appUsageMap = mapOf("a" to 10_000L, "b" to 5_000L),
        hourlyUsageMap = emptyMap(),
        sessionCounts = emptyMap(),
        totalGlobalUsage = 15_000L
    )

    @Test
    fun overrideReplacesAppTimeAndAdjustsTotal() {
        val r = applyUsageOverrides(base, mapOf("a" to 60_000L, "c" to 1_000L))
        assertEquals(mapOf("a" to 60_000L, "b" to 5_000L, "c" to 1_000L), r.appUsageMap)
        assertEquals(66_000L, r.totalGlobalUsage)
    }

    @Test
    fun loweringNeverMakesTotalNegative() {
        assertEquals(0L, applyUsageOverrides(base.copy(totalGlobalUsage = 0L), mapOf("a" to 0L)).totalGlobalUsage)
    }
}
