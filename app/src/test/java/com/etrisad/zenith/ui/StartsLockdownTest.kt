package com.etrisad.zenith.ui

import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.screens.settings.startsLockdownNow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class StartsLockdownTest {
    private val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    private fun time(offset: Int) = "%02d:00".format((hour + offset + 24) % 24)

    @Test
    fun askOnlyWhenTheChangeClosesItNow() {
        val off = UserPreferences(lockdownEnabled = true, lockdownStartTime = time(-1), lockdownEndTime = time(2), lockdownDays = emptySet())
        val on = off.copy(lockdownDays = (1..7).toSet())
        assertTrue(startsLockdownNow(off, on))
        assertTrue(startsLockdownNow(on.copy(lockdownEnabled = false), on))
        assertTrue(startsLockdownNow(on.copy(lockdownStartTime = time(1)), on))
        assertFalse(startsLockdownNow(off, off.copy(lockdownStartTime = time(1), lockdownDays = (1..7).toSet())))
        assertFalse(startsLockdownNow(on, on))
    }

    @Test
    fun saysWhenItEndsTomorrow() {
        val evening = java.time.LocalTime.of(19, 0)
        assertEquals("at 22:00", com.etrisad.zenith.ui.screens.settings.lockdownEnd("22:00", evening))
        assertEquals("tomorrow at 07:00", com.etrisad.zenith.ui.screens.settings.lockdownEnd("07:00", evening))
    }
}
