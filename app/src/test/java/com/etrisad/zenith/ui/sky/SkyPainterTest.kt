package com.etrisad.zenith.ui.sky

import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

class SkyPainterTest {
    private fun paint(w: Int, h: Int, scene: SkyScene) = IntArray(w * h).also { px ->
        val painter = SkyPainter(w, h, scene)
        (0 until h).chunked(32).parallelStream().forEach { painter.paintRows(px, it.first(), it.last() + 1) }
    }

    private fun brightness(px: IntArray) = px.sumOf { ((it shr 16 and 255) + (it shr 8 and 255) + (it and 255)).toLong() } / px.size

    @Test
    fun noonIsBrightAndMidnightIsDark() {
        val noon = brightness(paint(90, 100, SkyScene(12f)))
        val night = brightness(paint(90, 100, SkyScene(0f)))
        assertTrue("noon $noon, night $night", noon > 3 * night)
    }

    /** Opt-in: writes the landscape at several hours, to look at. */
    @Test
    fun pictures() {
        val dir = File(System.getProperty("screenshot.dir") ?: return, "sky").apply { mkdirs() }
        val hours = System.getProperty("sky.hours")?.split(",")?.map { it.toFloat() } ?: listOf(0f, 5f, 6.2f, 8f, 12f, 16f, 17.8f, 18.6f, 20f)
        val w = 822; val h = 900
        hours.forEach { hour ->
            val started = System.nanoTime()
            val px = paint(w, h, SkyScene(hour, dimmed = System.getProperty("sky.dim") != null))
            println("SKY $hour ${(System.nanoTime() - started) / 1_000_000} ms")
            ImageIO.write(BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).apply { setRGB(0, 0, w, h, px, 0, w) }, "png", File(dir, "sky-%05.2f.png".format(hour)))
        }
    }
}
