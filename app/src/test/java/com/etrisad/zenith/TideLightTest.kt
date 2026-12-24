package com.etrisad.zenith

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.etrisad.zenith.ui.components.overlay.contrast
import com.etrisad.zenith.ui.components.overlay.tideLight
import org.junit.Assert.assertEquals
import org.junit.Test

/** The block screen has the colours of the time of day. Its words must be easy to read at every single minute. */
class TideLightTest {
    @Test
    fun everyMinuteCanBeRead() {
        val hard = (0 until 1440).flatMap { minute ->
            val light = tideLight(minute)
            fun check(name: String, ink: Color, ground: Color, least: Float = 4.5f) = "%02d:%02d %s %.1f".format(minute / 60, minute % 60, name, contrast(ink, ground)).takeIf { contrast(ink, ground) < least }
            listOfNotNull(
                check("sky top", light.onSky, light.top), check("sky", light.onSky, light.middle), check("sea", light.onSea, light.near),
                check("glass", light.onSea, light.glass.compositeOver(light.near)), check("button text", light.onButton, light.button),
                check("button", light.button, light.near, 3f), check("button on sand", light.button, light.sand, 3f)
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
}
