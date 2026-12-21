package com.etrisad.zenith.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.TimeZone

class HourSplitAndLauncherTest {
    private fun millis(iso: String) = Instant.parse(iso).toEpochMilli()

    @Test fun hoursSplitOnTheLocalClock() {
        val before = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata")) // UTC+5:30
            // 23:40 local ends at local midnight (18:30 UTC), not at 19:00 UTC.
            assertEquals(millis("2026-12-04T18:30:00Z"), nextHourStart(millis("2026-12-04T18:10:00Z")))
            assertEquals(millis("2026-12-04T19:30:00Z"), nextHourStart(millis("2026-12-04T18:30:00Z")))
        } finally {
            TimeZone.setDefault(before)
        }
    }

    @Test fun appsWithHomeInTheirNameAreNotLaunchers() {
        val before = SharedMonitoringState.launcherPackages
        try {
            SharedMonitoringState.launcherPackages = setOf("com.miui.home")
            assertTrue(SharedMonitoringState.isLauncherPackage("com.miui.home"))
            assertFalse(SharedMonitoringState.isLauncherPackage("com.playrix.homescapes"))
        } finally {
            SharedMonitoringState.launcherPackages = before
        }
    }
}
