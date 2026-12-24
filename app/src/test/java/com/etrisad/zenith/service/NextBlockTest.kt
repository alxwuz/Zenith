package com.etrisad.zenith.service

import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.blur
import com.etrisad.zenith.ui.components.sunHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextBlockTest {
    private val monday = 2
    private val homework = ScheduleEntity(name = "Homework", packageNames = listOf("chat"), startTime = "16:00", endTime = "18:00", mode = ScheduleMode.BLOCK, activeDays = setOf(2, 6))
    private val nights = homework.copy(name = "Nights", startTime = "21:30", endTime = "06:30", activeDays = setOf(1, 2, 3, 4, 5, 6, 7))
    private fun next(day: Int, time: String, vararg schedules: ScheduleEntity, preferences: UserPreferences = UserPreferences()): String? {
        val (hour, minute) = time.split(":").map(String::toInt)
        return nextBlock(schedules.toList(), preferences, day, hour * 60 + minute)?.run { "$name ${this.time} ${if (isNow) "now" else "in $daysAhead"}" }
    }

    @Test
    fun findsWhatComesFirst() {
        assertNull(next(monday, "12:00"))
        assertNull(next(monday, "12:00", homework.copy(isActive = false)))
        assertEquals("Homework 16:00 in 0", next(monday, "13:26", nights, homework))
        assertEquals("Homework 18:00 now", next(monday, "16:00", nights, homework))
        assertEquals("Nights 21:30 in 0", next(monday, "18:00", nights, homework))
        assertEquals("the night belongs to the day before", "Nights 06:30 now", next(3, "05:00", nights))
        assertEquals("Friday", "Homework 16:00 in 4", next(monday, "19:00", homework))
        assertEquals("a week later", "Homework 16:00 in 7", next(monday, "19:00", homework.copy(activeDays = setOf(monday))))
    }

    @Test
    fun bedtimeCountsToo() {
        val preferences = UserPreferences(bedtimeEnabled = true, bedtimeStartTime = "20:00", bedtimeEndTime = "07:00", bedtimeDays = setOf(monday))
        assertEquals("Bedtime 20:00 in 0", next(monday, "19:00", nights, preferences = preferences))
        assertEquals("the most important one of two", "Bedtime 07:00 now", next(monday, "22:00", nights, preferences = preferences))
        assertEquals("the longer one", "Nights 06:30 now", next(monday, "22:00", homework.copy(startTime = "20:00", endTime = "23:00"), nights))
    }

    @Test
    fun theSunSinksWithEveryMinute() {
        val hour = 3_600_000L
        val heights = (0L..14L).map { sunHeight(it * hour, 4 * hour) }
        assertEquals("half under at the target", 0f, heights[4], 0.001f)
        assertTrue(heights.zipWithNext().all { (a, b) -> b < a })
        assertTrue("still a bit to see", heights.last() > -0.8f && heights.first() < 0.7f)
    }

    @Test
    fun theBlurKeepsPlainColoursAndSoftensEdges() {
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        assertTrue(blur(IntArray(100) { red }, 10, 10, 2).all { it == red })
        val soft = blur(IntArray(400) { if (it % 20 < 10) red else blue }, 20, 20, 1)
        assertEquals(red, soft[0])
        assertTrue(soft[10] != red && soft[10] != blue)
    }

    @Test
    fun aLongNameLeavesRoomForTheTime() {
        val block = NextBlock("No games and videos while I learn for school", "17:00", isNow = true, daysAhead = 0, isBedtime = false)
        assertEquals("No games and videos… until 17:00", block.line(1))
        assertEquals("Homework until 17:00", block.copy(name = "Homework").line(1))
    }
}
