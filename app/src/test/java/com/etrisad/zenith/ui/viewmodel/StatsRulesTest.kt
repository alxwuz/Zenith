package com.etrisad.zenith.ui.viewmodel

import com.etrisad.zenith.data.model.AppCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsRulesTest {
    private val hour = 3_600_000L

    @Test fun averagesCountFromFirstRecordedDayToToday() {
        val month = (1L..31L).toList()
        assertEquals((18L..24L).toList(), countedDays(month, firstRecorded = 18L, now = 24L))
        assertTrue(countedDays(month, firstRecorded = null, now = 24L).isEmpty())
    }

    @Test fun weeksBeforeDataAreDropped() {
        val has = { it: Int -> it > 0 }
        assertEquals(listOf(listOf(1), listOf(0), listOf(2)), dropEmptyWeeks(listOf(listOf(0), listOf(1), listOf(0), listOf(2)), has))
        assertEquals(listOf(listOf(0)), dropEmptyWeeks(listOf(listOf(0), listOf(0)), has))
        assertTrue(dropEmptyWeeks(emptyList<List<Int>>(), has).isEmpty())
    }

    @Test fun veryIntenseNeedsAnHourOnAverage() {
        assertFalse(isHeavyUse(listOf(29_000L)))
        assertFalse(isHeavyUse(listOf(hour, 60_000L)))
        assertTrue(isHeavyUse(listOf(hour, 2 * hour)))
        assertFalse(isHeavyUse(emptyList()))
    }

    @Test fun takenCategoryNames() {
        val mine = AppCategory("custom_1", "Music", "", "star", isCustom = true)
        val all = AppCategory.assignable + mine
        assertTrue(isCategoryNameTaken("social", all, null))
        assertTrue(isCategoryNameTaken(" MUSIC ", all, null))
        assertTrue(isCategoryNameTaken("Leisure", all, mine.id))
        assertFalse(isCategoryNameTaken("music", all, mine.id))
        assertFalse(isCategoryNameTaken("Books", all, null))
        // A built-in name stays taken while that category goes by another one.
        val renamed = listOf(AppCategory.SOCIAL.copy(label = "Friends"))
        assertTrue(isCategoryNameTaken("Social", renamed, null))
        assertFalse(isCategoryNameTaken("Social", renamed, AppCategory.SOCIAL.id))
    }

    @Test fun axisUsesOneUnit() {
        for (longest in listOf(5 * 60_000L, hour + hour / 2, 5 * hour)) {
            val step = chartStep(longest)
            assertTrue(step * 3 >= longest)
            val units = (1..3).map { axisLabel(step * it, step).last() }.toSet()
            assertEquals(1, units.size)
        }
    }

    @Test fun trendSaysMoreOrLess() {
        assertEquals("19% less", weekTrend(81, 100))
        assertEquals("19% more", weekTrend(119, 100))
        assertEquals("The same", weekTrend(100, 100))
        assertEquals("No 7-day average", weekTrend(5, 0))
    }

    /** On the first day the heatmap said 0 while the rest of the page already had some minutes. */
    @Test fun theHeatmapKnowsToday() {
        val day = 24 * 3_600_000L
        val utc = java.time.ZoneId.of("UTC")
        val live = DailyUsage(date = 10 * day, totalTime = 180_000L, isLive = true)
        val yesterday = DailyUsage(date = 9 * day, totalTime = 60_000L)
        fun totals(history: List<DailyUsage>, period: List<Long> = listOf(9 * day, 10 * day)) = withToday(history, live, period, utc).map { it.totalTime }
        assertEquals(listOf(180_000L), totals(emptyList()))
        assertEquals("the database is behind", listOf(60_000L, 180_000L), totals(listOf(yesterday, live.copy(totalTime = 90_000L))))
        assertEquals("another month", listOf(60_000L), totals(listOf(yesterday), listOf(9 * day)))
    }

    @Test fun theQuietLineCountsBackFromYesterday() {
        // The first is today, then yesterday and so on. In hours, the target is 3.
        fun line(vararg hours: Int) = targetStreakLine(hours.mapIndexed { ago, used -> DailyUsage(date = 100L - ago, totalTime = used * hour, isLive = ago == 0) }, 3 * hour)
        assertEquals("Target met 3 days in a row", line(1, 2, 3, 1, 4, 2))
        assertEquals("one day is no row", null, line(1, 2, 5, 1))
        assertEquals("today is over the target", null, line(4, 2, 2, 2))
        assertEquals("a day without time was not measured", "Target met 2 days in a row", line(0, 2, 2, 0, 2))
        assertEquals("Target met 20 or more days in a row", line(1, *IntArray(20) { 2 }))
        assertEquals(null, targetStreakLine(emptyList(), 0L))
        val day = 24 * hour
        val month = (0L..20L).map { DailyUsage(date = 100 * day - it * day, totalTime = hour, isLive = it == 0L) }
        assertEquals("days before the target was set don't count", "Target met 2 days in a row", targetStreakLine(month, 3 * hour, since = 98 * day + 5 * hour))
    }
}
