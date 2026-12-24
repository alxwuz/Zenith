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
}
