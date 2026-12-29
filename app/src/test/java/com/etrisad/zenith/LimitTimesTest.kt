package com.etrisad.zenith

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.components.focus.ShieldSettingsBottomSheet
import com.etrisad.zenith.ui.theme.ZenithTheme
import com.etrisad.zenith.ui.viewmodel.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import org.robolectric.shadows.ShadowLooper
import java.io.File

/** The three times to open an app for are chosen with its limit. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h900dp-xhdpi")
class LimitTimesTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()
    private var saved: Set<Int>? = null

    private fun pass(millis: Long) = repeat((millis / 50).toInt()) {
        ShadowLooper.idleMainLooper()
        compose.mainClock.advanceTimeBy(50)
    }

    private fun open(old: ShieldEntity?, isDark: Boolean = false) {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ZenithTheme(darkTheme = isDark) { ShieldSettingsBottomSheet(AppInfo("com.chat", "Chat"), 0L, old, {}) { _, _, _, _, _, _, times -> saved = times } }
        }
        pass(2_000)
    }

    private fun type(field: Int, text: String) {
        compose.onNodeWithContentDescription("Time $field in minutes").performScrollTo().performTextReplacement(text)
        pass(500)
    }

    private fun save(name: String) = ShadowDialog.getLatestDialog()?.window?.decorView?.let { sheet ->
        val picture = Bitmap.createBitmap(sheet.width, sheet.height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { sheet.draw(Canvas(picture)) }
        File("build/app-pages").apply { mkdirs() }.resolve("$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun aNewLimitSavesItsTimes() {
        open(null)
        type(1, "3")
        type(2, "3")
        save("limit-times-twice")
        compose.onNodeWithText("Set 3 different times to open it").assertExists()
        compose.onNodeWithText("Save Limit").performClick()
        pass(1_000)
        assertEquals("not with one time twice", null, saved)
        type(2, "10")
        // 20 is the most.
        type(3, "60")
        save("limit-times")
        compose.onNodeWithText("Save Limit").performClick()
        pass(2_000)
        assertEquals(setOf(3, 10, 20), saved)
    }

    @Test
    fun longerTimesWaitFirst() {
        open(ShieldEntity("com.chat", "Chat", timeLimitMinutes = 30), isDark = true)
        type(3, "20")
        save("limit-times-dark")
        compose.onNodeWithText("Save Limit").performClick()
        pass(2_000)
        assertEquals(null, saved)
        compose.onNodeWithText("Make the limit for Chat weaker?").assertExists()
    }

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 1.5f)
    fun theTimesFitASmallPhone() {
        open(null)
        repeat(3) {
            compose.onAllNodes(hasScrollAction())[0].performTouchInput {
                down(center)
                repeat(8) { moveBy(Offset(0f, -30f)) }
                up()
            }
            pass(800)
        }
        save("limit-times-small")
        compose.onNodeWithContentDescription("Time 3 in minutes").assertExists()
    }
}
