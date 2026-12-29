package com.etrisad.zenith.service

import org.junit.Assert.assertEquals
import com.etrisad.zenith.ui.screens.home.ShieldTrouble
import com.etrisad.zenith.ui.screens.home.shieldTrouble
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.preferences.UserPreferences
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Only a weaker rule has to wait. */
class WeakerRulesTest {
    private val nights = ScheduleEntity(
        name = "Nights", packageNames = listOf("chat", "game"), startTime = "22:00", endTime = "07:00", mode = ScheduleMode.BLOCK, activeDays = setOf(2, 3)
    )

    private fun weakens(old: ScheduleEntity = nights, change: ScheduleEntity.() -> ScheduleEntity) = WeakerRules.weakens(old, old.change())

    @Test
    fun aStricterOrEqualScheduleIsQuick() {
        assertFalse(weakens { copy(name = "Sleep", interceptNotifications = true) })
        assertFalse(weakens { copy(startTime = "21:00", endTime = "08:00") })
        assertFalse(weakens { copy(activeDays = setOf(2, 3, 4), packageNames = packageNames + "video") })
        assertFalse(weakens { copy(maxEmergencyUses = 0) })
    }

    @Test
    fun aWeakerScheduleWaits() {
        assertTrue(weakens { copy(startTime = "22:01") })
        assertTrue(weakens { copy(endTime = "06:59") })
        assertTrue("moved to the afternoon", weakens { copy(startTime = "13:00", endTime = "14:00") })
        assertTrue("nothing left of it", weakens { copy(endTime = "22:00") })
        assertTrue(weakens { copy(activeDays = setOf(2, 4)) })
        assertTrue(weakens { copy(packageNames = listOf("game")) })
        assertTrue(weakens { copy(maxEmergencyUses = 9) })
        assertTrue("lets notifications through", weakens(nights.copy(interceptNotifications = true)) { copy(interceptNotifications = false) })
        assertTrue("the closed apps would be the open ones", weakens { copy(mode = ScheduleMode.ALLOW) })
        assertFalse("everything but maps closes more", weakens { copy(mode = ScheduleMode.ALLOW, packageNames = listOf("maps")) })
    }

    @Test
    fun anAllowScheduleGetsWeakerWithMoreApps() {
        val onlyChat = nights.copy(mode = ScheduleMode.ALLOW, packageNames = listOf("chat"))
        assertTrue(weakens(onlyChat) { copy(packageNames = listOf("chat", "game")) })
        assertFalse(weakens(onlyChat) { copy(packageNames = emptyList()) })
        assertTrue(weakens(onlyChat) { copy(mode = ScheduleMode.BLOCK, packageNames = listOf("game")) })
    }

    @Test
    fun bedtime() {
        val old = UserPreferences(
            bedtimeEnabled = true, bedtimeStartTime = "22:00", bedtimeEndTime = "07:00", bedtimeDays = setOf(1, 2),
            bedtimeWindDownEnabled = true, bedtimeWhitelistedPackages = setOf("music")
        )
        fun weaker(new: UserPreferences) = WeakerRules.weakensBedtime(old, new)
        assertFalse(weaker(old.copy(bedtimeStartTime = "21:30", bedtimeDays = setOf(1, 2, 3), bedtimeWhitelistedPackages = emptySet())))
        assertTrue(weaker(old.copy(bedtimeStartTime = "23:00")))
        assertTrue(weaker(old.copy(bedtimeEndTime = "06:00")))
        assertTrue(weaker(old.copy(bedtimeDays = setOf(1))))
        assertTrue(weaker(old.copy(bedtimeWindDownEnabled = false)))
        assertTrue(weaker(old.copy(bedtimeWhitelistedPackages = setOf("music", "chat"))))
    }

    @Test
    fun aLimitGetsWeaker() {
        val limit = ShieldEntity("chat", "Chat", timeLimitMinutes = 30, maxUsesPerPeriod = 5, refreshPeriodMinutes = 60, maxEmergencyUses = 3, activeDays = setOf(1, 2, 3))
        fun weaker(minutes: Int = 30, opens: Int = 5, emergencies: Int = 3, refresh: Int = 60, period: LimitPeriod = LimitPeriod.DAILY, days: Set<Int> = limit.activeDays) =
            WeakerRules.weakens(limit, minutes, opens, emergencies, refresh, period, days)
        assertFalse(weaker())
        assertTrue(weaker(minutes = 31))
        assertTrue("no minutes at all means no time limit", weaker(minutes = 0))
        assertFalse(weaker(minutes = 5, opens = 1, emergencies = 0, refresh = 120, days = setOf(1, 2, 3, 4)))
        assertTrue(weaker(opens = 6))
        assertTrue(weaker(emergencies = 4))
        assertTrue(weaker(refresh = 30))
        assertFalse("30 minutes a week are stricter than 30 a day", weaker(period = LimitPeriod.WEEKLY))
        assertTrue(weaker(minutes = 31, period = LimitPeriod.WEEKLY))
        val weekly = limit.copy(limitPeriod = LimitPeriod.WEEKLY, timeLimitMinutes = 70)
        fun daily(minutes: Int) = WeakerRules.weakens(weekly, minutes, 5, 3, 60, LimitPeriod.DAILY, limit.activeDays)
        assertTrue("a used-up week would open again every day", daily(10))
        fun times(vararg minutes: Int) = WeakerRules.weakens(limit, 30, 5, 3, 60, LimitPeriod.DAILY, limit.activeDays, minutes.toSet())
        assertTrue("longer opens", times(2, 5, 20))
        assertFalse(times(3, 10, 15))
        assertTrue("today taken out", weaker(minutes = 5, days = setOf(1, 2, 4)))
    }

    @Test
    fun aTargetIsOnlyARuleWhileItClosesApps() {
        val target = UserPreferences(screenTimeTargetMinutes = 120, blockAppsOnTargetReached = true)
        assertTrue(WeakerRules.weakensTarget(target, 180, true))
        assertTrue(WeakerRules.weakensTarget(target, 0, true))
        assertTrue(WeakerRules.weakensTarget(target, 60, false))
        assertFalse(WeakerRules.weakensTarget(target, 60, true))
        assertFalse(WeakerRules.weakensTarget(target.copy(blockAppsOnTargetReached = false), 600, false))
    }

    @Test
    fun withoutAnyRuleNothingHasToWait() {
        val limit = ShieldEntity("chat", "Chat", timeLimitMinutes = 30)
        assertFalse(WeakerRules.exist(UserPreferences(), emptyList(), emptyList()))
        assertTrue(WeakerRules.exist(UserPreferences(), listOf(limit), emptyList()))
        assertTrue(WeakerRules.exist(UserPreferences(bedtimeEnabled = true), emptyList(), emptyList()))
        assertTrue("not read yet", WeakerRules.exist(UserPreferences(), null, emptyList()))
    }

    @Test
    fun homeSaysWhatIsBroken() {
        assertEquals(null, shieldTrouble(mayWatch = true, mayCover = true, accessibilityWasOn = false, isAccessibilityOn = false))
        assertEquals(null, shieldTrouble(mayWatch = true, mayCover = true, accessibilityWasOn = true, isAccessibilityOn = true))
        assertEquals(ShieldTrouble.SLOW, shieldTrouble(mayWatch = true, mayCover = true, accessibilityWasOn = true, isAccessibilityOn = false))
        assertEquals(ShieldTrouble.CANNOT_BLOCK, shieldTrouble(mayWatch = true, mayCover = false, accessibilityWasOn = true, isAccessibilityOn = false))
        assertEquals(ShieldTrouble.CANNOT_BLOCK, shieldTrouble(mayWatch = false, mayCover = true, accessibilityWasOn = false, isAccessibilityOn = true))
    }

    @Test
    fun theOtherSettings() {
        assertTrue(WeakerRules.weakensRecharge(60, 30))
        assertTrue("0 is never", WeakerRules.weakensRecharge(0, 1440))
        assertFalse(WeakerRules.weakensRecharge(60, 0))
        assertFalse(WeakerRules.weakensRecharge(60, 60))

        val target = UserPreferences(screenTimeTargetMinutes = 60, blockAppsOnTargetReached = true, excludedFromTrackingPackages = setOf("maps"))
        assertFalse(WeakerRules.weakensExclusions(target, emptySet(), setOf("maps")))
        assertTrue(WeakerRules.weakensExclusions(target, emptySet(), setOf("maps", "chat")))
        assertFalse("only the target cares", WeakerRules.weakensExclusions(target.copy(blockAppsOnTargetReached = false), emptySet(), setOf("chat")))
        assertTrue(WeakerRules.weakensExclusions(UserPreferences(), setOf("chat"), emptySet()))
    }

    /** With a new start of the day at noon, everything was free again at 14:00. */
    @Test
    fun movingTheDayDoesNotGiveANewOne() {
        assertTrue(WeakerRules.startsNewDay(0, 12 * 60, 14 * 60))
        assertTrue(WeakerRules.startsNewDay(4 * 60, 13 * 60, 14 * 60))
        assertFalse("a few hours of the night", WeakerRules.startsNewDay(0, 4 * 60, 15 * 60))
        assertFalse("back to midnight", WeakerRules.startsNewDay(4 * 60, 0, 15 * 60))
        assertFalse("later today", WeakerRules.startsNewDay(0, 12 * 60, 10 * 60))
        assertFalse(WeakerRules.startsNewDay(0, 0, 10 * 60))
    }

    @Test
    fun aSharedLimitGetsWeakerWithMoreTimeOrFewerApps() {
        val old = com.etrisad.zenith.data.model.LimitGroup(1L, "Social", setOf("a", "b"), 60)
        assertFalse(WeakerRules.weakens(old, old.copy(name = "Apps", minutes = 30, packages = setOf("a", "b", "c"))))
        assertTrue(WeakerRules.weakens(old, old.copy(minutes = 61)))
        assertTrue(WeakerRules.weakens(old, old.copy(packages = setOf("a", "c"))))
    }
}
