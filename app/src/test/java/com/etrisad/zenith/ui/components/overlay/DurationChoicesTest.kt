package com.etrisad.zenith.ui.components.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationChoicesTest {
    @Test
    fun neverOffersMoreThanIsLeftOrTheSameTwice() {
        assertEquals(listOf(2, 5, 10, 20), durationChoices(null))
        assertEquals(listOf(2, 5, 10, 20), durationChoices(60))
        assertEquals(listOf(2, 5, 10), durationChoices(10))
        assertEquals(listOf(2, 3), durationChoices(3))
        assertEquals(listOf(1), durationChoices(0))
    }
}
