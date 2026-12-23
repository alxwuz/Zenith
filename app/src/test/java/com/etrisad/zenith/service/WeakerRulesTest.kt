package com.etrisad.zenith.service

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
        assertTrue(weakens { copy(mode = ScheduleMode.ALLOW) })
    }

    @Test
    fun anAllowScheduleGetsWeakerWithMoreApps() {
        val onlyChat = nights.copy(mode = ScheduleMode.ALLOW, packageNames = listOf("chat"))
        assertTrue(weakens(onlyChat) { copy(packageNames = listOf("chat", "game")) })
        assertFalse(weakens(onlyChat) { copy(packageNames = emptyList()) })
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
}
