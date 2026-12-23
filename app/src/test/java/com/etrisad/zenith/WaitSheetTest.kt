package com.etrisad.zenith

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.etrisad.zenith.ui.components.WaitSheet
import com.etrisad.zenith.ui.theme.ZenithTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h900dp-xhdpi")
class WaitSheetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()
    private val answers = mutableListOf<String>()

    private fun pass(millis: Long) = repeat((millis / 50).toInt()) {
        ShadowLooper.idleMainLooper()
        compose.mainClock.advanceTimeBy(50)
    }

    private fun open(choosePause: Boolean) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ZenithTheme { WaitSheet(2, "Delete it?", "Keep it", "Delete anyway", { answers += "keep" }, { answers += "yes $it" }, choosePause = choosePause) }
        }
        pass(4_000)
    }

    @Test
    fun theFirstAnswerCounts() {
        open(choosePause = false)
        compose.onNodeWithText("Keep it").performClick()
        pass(50)
        compose.onNodeWithText("Delete anyway").performClick()
        pass(2_000)
        assertEquals(listOf("keep"), answers)
    }

    @Test
    fun aDoubleTapPausesOnce() {
        open(choosePause = true)
        compose.onNodeWithText("Delete anyway").performClick()
        pass(500)
        compose.onNodeWithText("6 hours").performClick()
        pass(50)
        compose.onNodeWithText("6 hours").performClick()
        pass(2_000)
        assertEquals(listOf("yes 6"), answers)
    }
}
