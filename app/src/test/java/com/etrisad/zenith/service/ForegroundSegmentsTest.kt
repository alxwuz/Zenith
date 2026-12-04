package com.etrisad.zenith.service

import android.app.usage.UsageEvents.Event
import org.junit.Assert.assertEquals
import org.junit.Test

class ForegroundSegmentsTest {
    private val tracked = { pkg: String -> pkg != "launcher" }
    private fun ev(pkg: String?, t: Long, type: Int) = UsageEventLite(pkg, t, type, null)
    private fun run(events: List<UsageEventLite>, last: Long = 100, now: Long = 1000, carry: Boolean = true) =
        foregroundSegments(events, last, now, carry, tracked)

    @Test fun simpleSessionIsClippedToLastSync() =
        assertEquals(listOf(Triple("a", 100L, 300L)), run(listOf(ev("a", 50, Event.ACTIVITY_RESUMED), ev("a", 300, Event.ACTIVITY_PAUSED))))

    @Test fun pauseWithoutResumeCountsFromLastSync() =
        assertEquals(listOf(Triple("yt", 100L, 600L)), run(listOf(ev("yt", 600, Event.ACTIVITY_PAUSED))))

    @Test fun pauseWithoutResumeIsDroppedWhenWindowDoesNotReachLastSync() =
        assertEquals(emptyList<Triple<String, Long, Long>>(), run(listOf(ev("yt", 600, Event.ACTIVITY_PAUSED)), carry = false))

    @Test fun pauseAfterScreenOffIsNotCarried() =
        assertEquals(emptyList<Triple<String, Long, Long>>(), run(listOf(ev(null, 90, Event.SCREEN_NON_INTERACTIVE), ev("yt", 600, Event.ACTIVITY_PAUSED))))

    @Test fun lockScreenEndsSession() =
        assertEquals(listOf(Triple("a", 200L, 250L)), run(listOf(ev("a", 200, Event.ACTIVITY_RESUMED), ev(null, 250, Event.KEYGUARD_SHOWN))))

    @Test fun launcherEndsSessionAndOpenSessionRunsToNow() =
        assertEquals(
            listOf(Triple("a", 200L, 300L), Triple("b", 400L, 1000L)),
            run(listOf(ev("a", 200, Event.ACTIVITY_RESUMED), ev("launcher", 300, Event.ACTIVITY_RESUMED), ev("b", 400, Event.ACTIVITY_RESUMED)))
        )
}
