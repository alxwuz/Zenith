package com.etrisad.zenith.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Opening a closed app again is checked at once, but its block screen must not come back over the home screen. */
class JustClosedTest {
    @Before
    fun setUp() = JustClosed.forget()

    @Test
    fun aClosingAppIsLeftAlone() {
        JustClosed.onClosed("chat", now = 0L)
        JustClosed.onInFront("chat", isRealPage = true, now = 900L)
        assertTrue("it never left", JustClosed.isClosing("chat", now = 500L))
        JustClosed.onInFront("home", isRealPage = true, now = 900L)
        JustClosed.onInFront("chat", isRealPage = false)
        assertTrue("only a pop-up of the closing app", JustClosed.isClosing("chat", now = 500L))
        assertFalse("another app is always checked", JustClosed.isClosing("game", now = 500L))
        assertFalse("it stayed open after all", JustClosed.isClosing("chat", now = 2_000L))
    }

    @Test
    fun openingItAgainIsCheckedAtOnce() {
        JustClosed.onClosed("chat", now = 0L)
        JustClosed.onInFront("home", isRealPage = true, now = 900L)
        // The block screen is gone a little later than the button was pressed.
        JustClosed.onClosed("chat", now = 250L)
        JustClosed.onInFront("chat", isRealPage = true, now = 900L)
        assertFalse(JustClosed.isClosing("chat", now = 950L))
    }

    @Test
    fun aLatePageOfAStartingAppDoesNotCount() {
        JustClosed.onClosed("chat", now = 0L)
        JustClosed.onInFront("home", isRealPage = true, now = 200L)
        JustClosed.onInFront("chat", isRealPage = true, now = 300L)
        assertTrue(JustClosed.isClosing("chat", now = 400L))
    }

    @Test
    fun anOldCloseIsNotRemembered() {
        JustClosed.onClosed("chat", now = 0L)
        assertEquals("chat", JustClosed.current(now = 100L))
        assertNull(JustClosed.current(now = 5_000L))
    }
}
