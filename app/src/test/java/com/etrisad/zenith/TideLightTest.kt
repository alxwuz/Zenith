package com.etrisad.zenith

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import com.etrisad.zenith.ui.components.overlay.contrast
import com.etrisad.zenith.ui.components.overlay.sober
import com.etrisad.zenith.ui.components.overlay.tideLight
import com.etrisad.zenith.ui.components.overlay.TidePlace
import com.etrisad.zenith.ui.components.overlay.TideScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The block screen has the colours of the time of day. Its words must be easy to read at every single minute. */
class TideLightTest {
    @Test
    fun everyMinuteCanBeRead() {
        val hard = (0 until 1440).flatMap { minute ->
            val light = tideLight(minute)
            val sober = light.sober()
            fun check(name: String, ink: Color, ground: Color, least: Float = 4.5f) = "%02d:%02d %s %.1f".format(minute / 60, minute % 60, name, contrast(ink, ground)).takeIf { contrast(ink, ground) < least }
            listOfNotNull(
                check("sky top", light.onSky, light.top), check("sky", light.onSky, light.middle), check("sea", light.onSea, light.near),
                check("glass", light.onSea, light.glass.compositeOver(light.near)), check("button text", light.onButton, light.button),
                check("ready minutes", light.onReady, light.ready.compositeOver(light.near)), check("used up, ready minutes", sober.onReady, sober.ready.compositeOver(sober.near)),
                check("button", light.button, light.near, 3f),
                // The first words stand where the water is still half as light as at the horizon.
                check("shallow", light.onSea, lerp(light.far, light.near, 0.5f)),
                check("used up, sky", sober.onSky, sober.middle), check("used up, sea", sober.onSea, sober.near),
                check("used up, red", sober.alert, sober.near), check("used up, red, shallow", sober.alert, lerp(sober.far, sober.near, 0.5f))
            )
        }
        assertEquals("", hard.joinToString("\n"))
    }

    @Test
    fun theColoursNeverJump() {
        for (minute in 0 until 1440) {
            val a = tideLight(minute)
            val b = tideLight((minute + 1) % 1440)
            listOf(a.top to b.top, a.near to b.near, a.horizon to b.horizon).forEach { (x, y) ->
                val step = maxOf(kotlin.math.abs(x.red - y.red), kotlin.math.abs(x.green - y.green), kotlin.math.abs(x.blue - y.blue))
                assert(step < 0.6f) { "at $minute: $step" }
            }
        }
    }

    /** While minutes load the app sails over the screen, on every phone and from every place. */
    @Test
    fun theBoatCrossesTheScreen() {
        for (scene in TideScene.entries) for (width in listOf(180f, 320f, 400f, 800f)) for (room in listOf(20f, 120f, 500f)) for (passed in listOf(0f, 0.5f, 1f)) {
            val place = TidePlace(scene, passed, width, room)
            val way = (0..10).map { place.boatX(it / 10f) }
            assertEquals("never back", way.sorted(), way)
            assertTrue("$scene $width $room", way.first() - place.icon / 2 >= 0f && way.last() + place.icon / 2 <= width)
        }
        val place = TidePlace(TideScene.SUNK, 0f, 400f, 500f)
        assertTrue(place.boatX(1f) - place.boatX(0f) > 150f)
    }
}
