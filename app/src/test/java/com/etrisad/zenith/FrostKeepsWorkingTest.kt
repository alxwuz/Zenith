package com.etrisad.zenith

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.components.backdrop
import com.etrisad.zenith.ui.components.behindGlass
import com.etrisad.zenith.ui.components.frosted
import com.etrisad.zenith.ui.components.overBackdrop
import com.etrisad.zenith.ui.components.rememberBackdrop
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The frosted glass draws, also after Android threw its pictures away to save memory. It once went round in circles until the app closed. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w400dp-h800dp-xhdpi")
class FrostKeepsWorkingTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun itComesBackAfterThePhoneNeededMemory() {
        lateinit var layers: List<GraphicsLayer>
        compose.setContent {
            val sky = rememberBackdrop()
            val page = rememberGraphicsLayer()
            layers = listOf(page, sky.picture, sky.blurred, sky.edges)
            Box(Modifier.fillMaxSize().behindGlass(page)) {
                Box(Modifier.fillMaxSize().backdrop(sky).background(Color.Yellow))
                Box(Modifier.padding(40.dp).size(200.dp).clip(RectangleShape).overBackdrop(sky))
            }
            Box(Modifier.size(300.dp, 64.dp).frosted(page, Color.White, softEdge = true))
        }
        val window = compose.activity.window.decorView
        fun draw() = compose.runOnUiThread { window.draw(Canvas(Bitmap.createBitmap(window.width, window.height, Bitmap.Config.ARGB_8888))) }
        compose.waitForIdle()
        draw()
        repeat(3) {
            // Asked for again on its own, not from the page that drew it.
            layers.forEach { layer -> compose.runOnUiThread { throwAway(layer); runBlocking { layer.toImageBitmap() } } }
            draw()
        }
    }

    /** What Android does with a picture that was not on the screen for a while. */
    private fun throwAway(layer: GraphicsLayer) {
        val inside = GraphicsLayer::class.java.declaredFields.first { it.name == "impl" }.apply { isAccessible = true }.get(layer)
        inside.javaClass.methods.first { it.name == "discardDisplayList" }.invoke(inside)
    }
}
