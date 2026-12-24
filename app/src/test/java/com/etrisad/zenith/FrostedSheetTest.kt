package com.etrisad.zenith

import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.etrisad.zenith.ui.components.AlertDialog
import com.etrisad.zenith.ui.components.ModalBottomSheet
import com.etrisad.zenith.ui.theme.ZenithTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

@OptIn(ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FrostedSheetTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aSheetBlursThePageBehindIt() {
        compose.setContent {
            ZenithTheme { ModalBottomSheet({}, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { Text("Hello") } }
        }
        compose.onNodeWithText("Hello").assertExists()
        compose.waitForIdle()
        val window = ShadowDialog.getLatestDialog().window!!.attributes
        assertTrue(window.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND != 0)
        assertEquals(12, window.blurBehindRadius)
    }

    @Test
    fun aDialogBlursThePageBehindIt() {
        compose.setContent { ZenithTheme { AlertDialog({}, confirmButton = { Text("OK") }, text = { Text("Hello") }) } }
        compose.onNodeWithText("Hello").assertExists()
        compose.waitForIdle()
        assertEquals(12, ShadowDialog.getLatestDialog().window!!.attributes.blurBehindRadius)
    }
}
