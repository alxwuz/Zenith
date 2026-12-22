package com.etrisad.zenith.ui

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.screens.home.TimeProfileItem
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class TimeProfileItemTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theChipShowsWordsNotTheTranslationKey() {
        compose.setContent { TimeProfileItem(StringKey.Text.earlyBird, 0, 1) {} }
        compose.onNodeWithText("Early Bird").assertIsDisplayed()
    }
}
