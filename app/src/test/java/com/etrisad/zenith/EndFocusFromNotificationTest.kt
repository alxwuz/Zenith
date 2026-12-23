package com.etrisad.zenith

import androidx.activity.ComponentActivity
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.work.Configuration
import androidx.work.WorkManager
import com.etrisad.zenith.ui.screens.MainScreen
import com.etrisad.zenith.ui.theme.ZenithTheme
import com.etrisad.zenith.ui.viewmodel.FocusViewModel
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** Stop in the notification can be the first thing that starts the app: then there are no pages to go to yet. */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w400dp-h900dp-xhdpi")
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class EndFocusFromNotificationTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aColdStartOpensTheQuestion() {
        val app = compose.activity.application as ZenithApplication
        if (!WorkManager.isInitialized()) WorkManager.initialize(app, Configuration.Builder().build())
        runBlocking {
            app.userPreferencesRepository.setAccessibilityRequired(false)
            app.userPreferencesRepository.setOnboardingStatsCompleted(true)
            app.userPreferencesRepository.setOnboardingUpdateCompleted(true)
            app.userPreferencesRepository.setPomodoroEnabled(true)
            app.userPreferencesRepository.setPomodoroProgress(session = 1, breakEnd = 0L, sessionEnd = System.currentTimeMillis() + 17 * 60_000L)
        }
        var asked = 0
        val home = HomeViewModel(app, app.shieldRepository, app.userPreferencesRepository)
        val focus = FocusViewModel(app, app.shieldRepository, app.userPreferencesRepository)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ZenithTheme {
                MainScreen(
                    home, focus, app.shieldRepository, app.userPreferencesRepository, WindowSizeClass.calculateFromSize(DpSize(400.dp, 900.dp)),
                    isAskedToEndFocus = asked == 0, onEndFocusAsked = { asked++ }
                )
            }
        }
        repeat(40) {
            Thread.sleep(40)
            ShadowLooper.idleMainLooper()
            compose.mainClock.advanceTimeBy(100)
        }
        compose.onNodeWithText("End this focus early?").assertExists()
        assertEquals("asks once", 1, asked)
    }
}
