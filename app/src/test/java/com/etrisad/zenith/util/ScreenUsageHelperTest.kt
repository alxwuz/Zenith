package com.etrisad.zenith.util

import android.app.Application
import android.app.usage.UsageEvents.Event
import android.app.usage.UsageStatsManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowUsageStatsManager.EventBuilder

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ScreenUsageHelperTest {
    private lateinit var usm: UsageStatsManager

    @Before
    fun setUp() {
        usm = ApplicationProvider.getApplicationContext<Application>().getSystemService(UsageStatsManager::class.java)
        ScreenUsageHelper.clearCache()
    }

    private fun add(time: Long, pkg: String, type: Int) = shadowOf(usm).addEvent(
        EventBuilder.buildEvent().setTimeStamp(time).setPackage(pkg).setClass("$pkg.Main").setEventType(type).build()
    )

    private fun fetch() = ScreenUsageHelper.fetchDetailedUsageToday(usm).appUsageMap

    @Test
    fun refreshReadsOnlyNewEventsAndMatchesAFullReplay() {
        val base = System.currentTimeMillis() - 30 * 60_000L
        add(base, "a", Event.ACTIVITY_RESUMED)
        add(base + 5 * 60_000L, "a", Event.ACTIVITY_PAUSED)
        add(base + 6 * 60_000L, "b", Event.ACTIVITY_RESUMED)
        add(base + 10 * 60_000L, "b", Event.ACTIVITY_PAUSED)
        val readAt = System.currentTimeMillis()
        fetch()

        // Later events, arriving in time order after the first read.
        add(readAt - 1900L, "c", Event.ACTIVITY_RESUMED)
        add(readAt + 1200L, "c", Event.ACTIVITY_PAUSED)
        Thread.sleep(3400L)
        ScreenUsageHelper.refresh()
        val incremental = fetch()

        ScreenUsageHelper.clearCache()
        assertEquals(fetch(), incremental)
        assertEquals(3000L, incremental["c"])
        // Skipped within 30 minutes after midnight, where the earlier events fall on the previous day.
        if (base > DateTimeUtils.getDayStartTime(System.currentTimeMillis(), 0, 0)) {
            assertEquals(5 * 60_000L, incremental["a"])
            assertEquals(4 * 60_000L, incremental["b"])
        }
    }

    @Test
    fun eventThatBecomesQueryableLateIsStillCounted() {
        val start = System.currentTimeMillis()
        fetch()
        // Stamped before the first read finished, but only visible afterwards.
        add(start - 1500L, "late", Event.ACTIVITY_RESUMED)
        Thread.sleep(2100L)
        ScreenUsageHelper.refresh()
        assertTrue((fetch()["late"] ?: 0L) >= 3000L)
    }
}
