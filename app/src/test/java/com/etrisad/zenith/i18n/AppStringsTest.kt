package com.etrisad.zenith.i18n

import org.junit.Assert.assertEquals
import org.junit.Test

class AppStringsTest {
    @Test
    fun placeholdersAreFilledIn() {
        assertEquals("Session 2 of 4", AppStrings().t(StringKey.Pomodoro.aodSession, 2, 4))
        // A wrong argument shows the text as it is; it must never crash.
        assertEquals("Session %1\$d of %2\$d", AppStrings().t(StringKey.Pomodoro.aodSession, "x", "y"))
    }
}
