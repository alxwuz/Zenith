package com.etrisad.zenith

import com.etrisad.zenith.ui.components.overlay.bedtimeReason
import com.etrisad.zenith.ui.components.overlay.TimeBar
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.components.focus.limitStatus
import com.etrisad.zenith.ui.components.focus.scheduleStatus
import com.etrisad.zenith.ui.components.focus.spoken
import com.etrisad.zenith.ui.components.focus.usesLeftLine
import com.etrisad.zenith.ui.components.focus.UsageRhythm
import com.etrisad.zenith.ui.components.focus.totalPace
import com.etrisad.zenith.ui.components.focus.limitPace
import com.etrisad.zenith.ui.components.focus.withUsed
import com.etrisad.zenith.ui.viewmodel.runningOutFirst
import com.etrisad.zenith.ui.components.overlay.limitReason
import com.etrisad.zenith.ui.components.overlay.limitMinutesLeft
import com.etrisad.zenith.ui.components.overlay.minuteChoices
import com.etrisad.zenith.ui.components.overlay.openTimes
import com.etrisad.zenith.ui.components.overlay.scheduleReason
import com.etrisad.zenith.ui.screens.bedtime.BedtimeSkyState
import com.etrisad.zenith.ui.screens.bedtime.bedtimeSky
import com.etrisad.zenith.ui.screens.home.yesterdayNote
import com.etrisad.zenith.util.readableTime
import com.etrisad.zenith.util.usageUntil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The words on the screens: a wrong reason or time here would be a lie to the user. */
class BlockReasonTest {
    private val minute = 60_000L
    private val now = 1_000_000 * minute
    private val limit = ShieldEntity(
        "com.chat", "Chat", timeLimitMinutes = 30, maxUsesPerPeriod = 5, refreshPeriodMinutes = 60, currentPeriodUses = 2, lastPeriodResetTimestamp = now - 48 * minute
    )

    @Test
    fun aUsedUpLimitSaysWhenItOpensAgain() {
        val today = limitReason(limit, 30 * minute, now)
        assertTrue(today.isBlocked)
        assertEquals("Done for today", today.title)
        assertEquals("Opens again at midnight", today.body)
        assertTrue(limitReason(limit, 31 * minute, now, dayStartHour = 4).body.endsWith("at 04:00"))
        assertTrue(limitReason(limit.copy(limitPeriod = LimitPeriod.WEEKLY), 30 * minute, now).body.endsWith("on Monday"))
    }

    @Test
    fun tooManyOpensIsABreak() {
        val reason = limitReason(limit.copy(currentPeriodUses = 5), 0L, now)
        assertTrue(reason.isBlocked)
        assertEquals("Opens again in 12 min", reason.body)
        assertEquals(5 to 5, reason.opens)
        assertFalse("the hour is over", limitReason(limit.copy(currentPeriodUses = 5, lastPeriodResetTimestamp = now - 61 * minute), 0L, now).isBlocked)
    }

    @Test
    fun withTimeLeftItAsks() {
        val reason = limitReason(limit, 15 * minute, now)
        assertFalse(reason.isBlocked)
        assertEquals(0.5f, reason.timeLeft, 0.001f)
        assertEquals("15 min left today", reason.title)
        assertEquals(2 to 5, reason.opens)
        assertEquals("3 opens left", limitReason(limit.copy(timeLimitMinutes = 0), 0L, now).title)
    }

    @Test
    fun theBarEmptiesAndItsNumbersAddUp() {
        assertEquals(TimeBar(0.5f, "15 min used", "30 min a day"), limitReason(limit, 15 * minute, now).bar?.copy(pace = null))
        // 14 min and 20 s: "16 min left" above it, so 14 used.
        val odd = limitReason(limit, 14 * minute + 20_000L, now)
        assertEquals("16 min left today", odd.title)
        assertEquals("14 min used", odd.bar?.start)
        val usedUp = limitReason(limit, 32 * minute, now)
        assertEquals(TimeBar(0f, "32 min used today", "30 min a day"), usedUp.bar)
        assertEquals("Daily limit reached", usedUp.alert)
        assertEquals("Weekly limit reached", limitReason(limit.copy(limitPeriod = LimitPeriod.WEEKLY), 30 * minute, now).alert)
        assertEquals("30 min a week", limitReason(limit.copy(limitPeriod = LimitPeriod.WEEKLY), 30 * minute, now).bar?.end)
        val pause = limitReason(limit.copy(currentPeriodUses = 5), 0L, now)
        assertEquals(0.2f, pause.bar!!.left, 0.001f)
        assertNull("red is only for a limit that is reached", pause.alert)
        assertNull(limitReason(limit, 15 * minute, now).alert)
    }

    @Test
    fun theBarOfBedtimeGoesOverMidnight() {
        assertEquals(TimeBar(0.75f, "6 h to go", "23:00 to 07:00"), bedtimeReason("23:00", "07:00", 60).bar)
        assertEquals(1f, bedtimeReason("23:00", "07:00", 23 * 60).bar!!.left, 0.001f)
        assertEquals("nothing is left at the end", 0f, bedtimeReason("23:00", "07:00", 7 * 60).bar!!.left, 0.001f)
        assertEquals("16:00 to midnight", bedtimeReason("16:00", "00:00", 17 * 60).bar?.end)
    }

    @Test
    fun theChoicesNeverGiveMoreThanIsLeft() {
        assertEquals(listOf(2, 5), minuteChoices(null))
        assertEquals(listOf(2, 5), minuteChoices(45))
        assertEquals(listOf(2, 5), minuteChoices(5))
        assertEquals(listOf(1), minuteChoices(0))
        assertEquals("3 min left offers 3", 3, limitMinutesLeft(limit.copy(timeLimitMinutes = 3), 15_000L))
        assertEquals(listOf(2, 3), minuteChoices(3))
        val own = listOf(3, 10, 20)
        assertEquals(own, minuteChoices(null, own))
        assertEquals(own, minuteChoices(45, own))
        assertEquals(listOf(3, 10, 12), minuteChoices(12, own))
        assertEquals(listOf(2), minuteChoices(2, own))
    }

    @Test
    fun theShortTimesAreNeverLongerThanTheOwnOnes() {
        assertEquals(listOf(2, 5), openTimes(setOf(3, 10, 20), isShort = true))
        assertEquals(listOf(2), openTimes(setOf(1, 2, 3), isShort = true))
        assertEquals(listOf(3, 10, 20), openTimes(setOf(10, 3, 20), isShort = false))
    }

    @Test
    fun aLimitHasThreeDifferentTimes() {
        fun times(vararg typed: String) = com.etrisad.zenith.ui.components.focus.openMinutes(typed.toList())
        assertEquals(listOf(3, 10, 20), times("10", "3", "20")?.toList())
        assertEquals("one twice", null, times("5", "5", "10"))
        assertEquals("one missing", null, times("2", "", "10"))
        assertEquals(null, times("0", "5", "10"))
        assertEquals("too long", null, times("2", "5", "21"))
    }

    @Test
    fun limitsShowTheirState() {
        fun status(shield: ShieldEntity) = limitStatus(shield.copy(currentPeriodUses = 0), now, 2)
        assertEquals("24 min", status(limit.copy(remainingTimeMillis = 24 * minute)).value)
        assertEquals("Limit reached", status(limit.copy(remainingTimeMillis = 0L)).value)
        assertEquals("Paused", status(limit.copy(isPaused = true)).value)
        assertEquals("Off", status(limit.copy(activeDays = setOf(3))).value)
        assertEquals("Break for 12 min", limitStatus(limit.copy(currentPeriodUses = 5, remainingTimeMillis = 20 * minute), now, 2).copy(pace = null).spoken())
        assertEquals("24 min left of 30 min", status(limit.copy(remainingTimeMillis = 24 * minute)).copy(pace = null).spoken())
        assertEquals("3 of 5 opens left, 1 emergency", usesLeftLine(limit.copy(emergencyUseCount = 1), now))
        assertEquals("Break", limitStatus(limit.copy(currentPeriodUses = 5, remainingTimeMillis = 20 * minute), now, 2).value)
    }

    @Test
    fun aClosedAppNeverHasAFullBar() {
        val onlyOpens = limit.copy(timeLimitMinutes = 0, currentPeriodUses = 5)
        assertEquals("Break", limitStatus(onlyOpens, now, 2).value)
        assertEquals(1f, limitStatus(onlyOpens, now, 2).used, 0.001f)
    }

    @Test
    fun aLimitShowsTheTimeOfTodayNotAnOldOne() {
        val stale = limit.copy(remainingTimeMillis = 0L, currentPeriodUses = 0)
        assertEquals("20 min", limitStatus(stale.withUsed(10 * minute), now, 2).value)
        assertEquals("Limit reached", limitStatus(stale.withUsed(31 * minute), now, 2).value)
        val weekly = limit.copy(limitPeriod = LimitPeriod.WEEKLY, remainingTimeMillis = 5 * minute)
        assertEquals("18 min", limitStatus(weekly.withUsed(12 * minute), now, 2).value)
    }

    @Test
    fun aWeeklyLimitSaysWhereItShouldBe() {
        val weekly = limit.copy(timeLimitMinutes = 420, limitPeriod = LimitPeriod.WEEKLY, currentPeriodUses = 0)
        fun at(day: Int, hour: Int) = java.time.LocalDate.of(2026, 6, day).atTime(hour, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        fun pace(used: Int, now: Long, dayStart: Int = 0) = limitPace(weekly, used * minute, now, dayStart, 0, UsageRhythm.EVEN)
        // 1 June 2026 is a Monday. 7 h a week is 1 h a day.
        val thursday = at(4, 0)
        assertEquals("40 min over pace", pace(220, thursday)?.line)
        assertEquals("1 h under pace", pace(120, thursday)?.line)
        assertEquals("On pace", pace(183, thursday)?.line)
        assertEquals(4 / 7f, pace(0, thursday)!!.left, 0.001f)
        assertEquals("a new week starts empty", 1f, pace(0, at(8, 0))!!.left, 0.001f)
        assertEquals("before the day starts it is still Sunday", 0f, pace(0, at(8, 3), dayStart = 4)!!.left, 0.001f)
        assertNull("used up", pace(420, thursday))
        assertEquals("3 h 20 min left of 7 h a week, 40 min over pace", limitStatus(weekly.withUsed(220 * minute), thursday, 5).spoken())
        assertEquals("40 min over pace", limitReason(weekly, 220 * minute, thursday).bar?.pace?.line)
    }

    @Test
    fun thePaceOfAllLimitsTogether() {
        val noon = java.time.LocalDate.of(2026, 6, 4).atTime(15, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        fun daily(used: Int, minutes: Int = 60) = limit.copy(timeLimitMinutes = minutes, currentPeriodUses = 0).withUsed(used * minute)
        fun total(vararg shields: ShieldEntity, period: LimitPeriod = LimitPeriod.DAILY) = totalPace(shields.toList(), period, noon, 5, 0, 0) { UsageRhythm.EVEN }
        // 15:00 is the middle of 7:00 to 23:00: half of the time should be used.
        assertEquals("30 min over pace", total(daily(60), daily(30))?.pace?.line)
        assertEquals(90 * minute, total(daily(60), daily(30))?.used)
        assertEquals("30 min under pace", total(daily(0), daily(30))?.pace?.line)
        assertEquals("a paused limit doesn't count", 30 * minute, total(daily(30), daily(60).copy(isPaused = true))?.used)
        assertNull("only daily ones", total(daily(30), period = LimitPeriod.WEEKLY))
        assertEquals("3.5 of 7 days", "On pace", total(daily(210, 420).copy(limitPeriod = LimitPeriod.WEEKLY), period = LimitPeriod.WEEKLY)?.pace?.line)
    }

    @Test
    fun thePaceLearnsFromUsualHoursAndDays() {
        // Three weeks: always in the evening from 20:00 to 21:00, and twice as long on Saturday and Sunday.
        val monday = java.time.LocalDate.of(2026, 5, 11)
        fun use(days: Int) = (0L until days).map { day ->
            com.etrisad.zenith.data.local.entity.HourlyUsageEntity(date = monday.plusDays(day).toString(), hour = 20, packageName = "TOTAL", usageTimeMillis = (if (day % 7 >= 5) 60 else 30) * minute)
        }
        fun learn(days: Int) = use(days).let { rows -> UsageRhythm.learn(rows, rows.map { it.date }.toSet(), UsageRhythm.EVEN) }
        val evening = learn(21)
        assertEquals(1.0, evening.hours.sum(), 0.0001)
        assertEquals(1.0, evening.days.sum(), 0.0001)
        assertTrue("little before the evening", evening.dayPassed(19 * 60, 0) < 0.2)
        assertTrue("much after it", evening.dayPassed(21 * 60, 0) > 0.95)
        assertTrue("the weekend gets more", evening.days[5] > evening.days[0] * 1.3)
        assertEquals("a day that starts at 4:00 ends at 4:00", 1.0, evening.dayPassed(3 * 60 + 59, 4 * 60), 0.001)
        assertEquals(0.0, evening.dayPassed(4 * 60, 4 * 60), 0.001)
        assertTrue("one day says little", learn(1).dayPassed(19 * 60, 0) > 0.5)
        assertEquals("nothing to learn from", UsageRhythm.EVEN, UsageRhythm.learn(emptyList(), emptySet(), UsageRhythm.EVEN))
    }

    /** The pace of a daily limit runs in the hours the app is usually used, and every app has its own. */
    @Test
    fun aDailyPaceIsFastWhenTheAppIsUsedMuch() {
        val monday = java.time.LocalDate.of(2026, 5, 11)
        fun use(app: String, hour: Int) = (0L until 21).map { com.etrisad.zenith.data.local.entity.HourlyUsageEntity(date = monday.plusDays(it).toString(), hour = hour, packageName = app, usageTimeMillis = 30 * minute) }
        try {
            UsageRhythm.learnAll(use("com.chat", 20) + use("com.news", 8) + use(UsageRhythm.WHOLE_PHONE, 20) + use(UsageRhythm.WHOLE_PHONE, 8))
            fun left(app: String, hour: Int) = limitPace(limit.copy(packageName = app), 0L, java.time.LocalDate.of(2026, 6, 4).atTime(hour, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli(), 0, 0)!!.left
            assertTrue("Chat waits for the evening", left("com.chat", 20) > 0.8f)
            assertTrue("and then goes fast", left("com.chat", 20) - left("com.chat", 21) > 0.8f)
            assertTrue("News is for the morning", left("com.news", 9) < 0.2f)
            assertEquals("a new app goes like the phone", 0.5f, left("com.new", 14), 0.1f)
        } finally {
            UsageRhythm.learnAll(emptyList())
        }
    }

    @Test
    fun pausedLimitsComeLast() {
        val sorted = runningOutFirst(listOf(limit.copy(packageName = "paused", isPaused = true), limit.copy(packageName = "long", remainingTimeMillis = 20 * minute), limit.copy(packageName = "short", remainingTimeMillis = minute)))
        assertEquals(listOf("short", "long", "paused"), sorted.map { it.packageName })
    }

    @Test
    fun schedulesSayWhenTheyRun() {
        val night = ScheduleEntity(id = 1, name = "Nights", packageNames = listOf("a"), startTime = "21:30", endTime = "06:30", mode = ScheduleMode.BLOCK, activeDays = setOf(1, 2))
        assertEquals("On until 06:30" to true, scheduleStatus(night, 3, 60))
        assertEquals("Starts at 21:30" to false, scheduleStatus(night, 2, 12 * 60))
        assertEquals("Tomorrow at 21:30" to false, scheduleStatus(night.copy(activeDays = setOf(4)), 3, 12 * 60))
        assertEquals("Sunday at 21:30" to false, scheduleStatus(night, 4, 12 * 60))
        assertEquals("Ends at 06:30", scheduleReason(night, 0).body)
        assertEquals("the boat is half way", 0.5f, scheduleReason(night, 0, minute = 2 * 60).passed, 0.001f)
        assertEquals(1f, scheduleReason(night, 0, minute = 12 * 60).passed, 0.001f)
    }

    @Test
    fun theBedtimeSkyKnowsDayAndNight() {
        val evening = 22 * 60
        val morning = 7 * 60
        assertEquals(BedtimeSkyState(isNight = false, passed = 1f / 3, minutesLeft = 600), bedtimeSky(evening, morning, 12 * 60))
        assertEquals(BedtimeSkyState(isNight = true, passed = 1f / 3, minutesLeft = 360), bedtimeSky(evening, morning, 60))
        assertTrue(bedtimeSky(evening, morning, evening).isNight)
        assertFalse(bedtimeSky(evening, morning, morning).isNight)
        assertTrue("a nap in the day", bedtimeSky(13 * 60, 14 * 60, 13 * 60 + 30).isNight)
    }

    @Test
    fun yesterdayIsComparedUpToTheSameTime() {
        val hours = mapOf(8 to 60 * minute, 9 to 60 * minute, 20 to 60 * minute)
        assertEquals(90 * minute, usageUntil(hours, 9.5f / 24, 0))
        assertEquals("30 min less than yesterday by now", yesterdayNote(60 * minute, 90 * minute))
        assertNull(yesterdayNote(60 * minute, 0L))
        assertEquals("1 h 59 min", readableTime(119 * minute))
        assertEquals("1 min", readableTime(1L, roundUp = true))
    }
}
