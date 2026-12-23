package com.etrisad.zenith.ui.components

import androidx.compose.foundation.background
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.theme.DayColors
import com.etrisad.zenith.ui.theme.DayHills
import com.etrisad.zenith.ui.theme.NightColors
import com.etrisad.zenith.ui.theme.NightHills
import kotlin.math.PI
import kotlin.math.sin

/**
 * Quiet, flat hills behind every page. They stand still: pages and cards move over them, and the cards show them frosted.
 * [frosted] is drawn once per size and theme, so a page full of glass costs no more than a page full of pictures.
 */
@Stable
class Landscape(val size: IntSize, private val ground: Color, private val hills: List<Color>, density: Density) {
    private val ridges = RIDGES.map { it.path(Size(size.width.toFloat(), size.height.toFloat())) }
    val frosted: ImageBitmap = ImageBitmap((size.width / SCALE).coerceAtLeast(1), (size.height / SCALE).coerceAtLeast(1)).also { image ->
        val small = Size(image.width.toFloat(), image.height.toFloat())
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(image), small) {
            drawRect(ground)
            val spread = 7.dp.toPx() / SCALE
            RIDGES.forEachIndexed { index, ridge ->
                val path = ridge.path(small)
                // Laid over each other a little higher and lower: a soft edge without a blur.
                for (step in 0 until SOFT_STEPS) {
                    translate(top = spread * (2f * step / (SOFT_STEPS - 1) - 1f)) { drawPath(path, hills[index], alpha = 1f / (SOFT_STEPS - step)) }
                }
                // And a faint sharp one, like all the glass here.
                drawPath(path, hills[index], alpha = 0.3f)
            }
        }
    }

    fun DrawScope.drawSharp() {
        drawRect(ground, size = Size(this@Landscape.size.width.toFloat(), this@Landscape.size.height.toFloat()))
        ridges.forEachIndexed { index, path -> drawPath(path, hills[index]) }
    }

    private class Ridge(val height: Float, val waves: List<Triple<Float, Float, Float>>) {
        /** Each wave is how often it goes up in one width, how high, and where it starts. */
        fun path(size: Size) = Path().apply {
            moveTo(0f, size.height * 1.1f)
            for (i in 0..STEPS) {
                val x = i / STEPS.toFloat()
                lineTo(x * size.width, size.height * (height + waves.sumOf { (often, high, start) -> high * sin(2 * PI * (often * x + start)) }.toFloat()))
            }
            lineTo(size.width, size.height * 1.1f)
            close()
        }
    }

    private companion object {
        const val SCALE = 4
        const val STEPS = 60
        const val SOFT_STEPS = 7
        val RIDGES = listOf(
            Ridge(0.47f, listOf(Triple(0.8f, 0.030f, 0.10f), Triple(1.7f, 0.010f, 0.40f))),
            Ridge(0.62f, listOf(Triple(0.7f, 0.034f, 0.62f), Triple(1.9f, 0.008f, 0.15f))),
            Ridge(0.79f, listOf(Triple(0.9f, 0.026f, 0.30f), Triple(2.1f, 0.006f, 0.70f)))
        )
    }
}

/** Null where there is no landscape: in sheets, and on screens over other apps. */
val LocalLandscape = staticCompositionLocalOf<Landscape?> { null }

@Composable
fun rememberLandscape(size: IntSize): Landscape? {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    return remember(size, colors.background, colors.primary) { if (size.width == 0 || size.height == 0) null else Landscape(size, colors.background, hillsOf(colors), density) }
}

private fun hillsOf(colors: ColorScheme): List<Color> = when (colors.background) {
    DayColors.background -> DayHills
    NightColors.background -> NightHills
    // With wallpaper colours.
    else -> listOf(0.10f, 0.20f, 0.32f).map { lerp(colors.background, colors.primaryContainer, it * 2.4f) }
}

/** What a page stands on. */
fun Modifier.pageGround(): Modifier = composed {
    val landscape = LocalLandscape.current ?: return@composed background(MaterialTheme.colorScheme.background)
    var place by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { place = it.positionInRoot() }.clipToBounds().drawBehind {
        translate(-place.x, -place.y) { with(landscape) { drawSharp() } }
    }
}

/** Under a see-through card: the hills behind it, frosted. */
fun Modifier.frostCard(shape: Shape): Modifier = composed {
    val landscape = LocalLandscape.current ?: return@composed this
    var place by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { place = it.positionInRoot() }.clip(shape).drawBehind {
        translate(-place.x, -place.y) { drawImage(landscape.frosted, dstSize = landscape.size) }
    }
}
