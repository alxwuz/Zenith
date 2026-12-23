package com.etrisad.zenith.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.theme.SeaColors
import com.etrisad.zenith.ui.theme.seaColors
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The sky and the sea behind a page. They stand still: cards move over them and show them frosted.
 * [frosted] is made once per page kind, size and theme, so a page full of glass costs no more than a page full of pictures.
 */
@Stable
class Landscape(val size: IntSize, val horizon: Float, private val hasSun: Boolean, private val colors: SeaColors, private val density: Density) {
    private val width = size.width.toFloat()
    private val height = size.height.toFloat()
    private val waves = WAVES.map { (at, high, start) -> wave(horizon + (height - horizon) * at, high * density.density, start) }

    val frosted: ImageBitmap = soften()

    fun DrawScope.drawSharp() {
        drawRect(colors.sky, size = Size(width, height))
        drawRect(colors.sea, Offset(0f, horizon), Size(width, (height - horizon).coerceAtLeast(0f)))
        waves.forEachIndexed { index, path -> drawPath(path, if (index % 2 == 0) colors.light else colors.deep) }
        if (hasSun) drawSunset(Offset(width * 0.79f, horizon), 46.dp.toPx(), up = 0.1f, colors)
    }

    private fun wave(top: Float, high: Float, start: Float) = Path().apply {
        moveTo(0f, height + 1f)
        for (i in 0..STEPS) {
            val x = i / STEPS.toFloat()
            lineTo(x * width, top + high * sin(2 * PI * (1.6 * x + start)).toFloat())
        }
        lineTo(width, height + 1f)
        close()
    }

    /** Blurred with a faint sharp copy over it, like all the glass here. */
    private fun soften(): ImageBitmap {
        val small = ImageBitmap((size.width / SCALE).coerceAtLeast(1), (size.height / SCALE).coerceAtLeast(1))
        CanvasDrawScope().draw(density, LayoutDirection.Ltr, Canvas(small), Size(width / SCALE, height / SCALE)) {
            scale(1f / SCALE, 1f / SCALE, pivot = Offset.Zero) { drawSharp() }
        }
        val w = small.width
        val h = small.height
        val sharp = IntArray(w * h).also { small.asAndroidBitmap().getPixels(it, 0, w, 0, 0, w, h) }
        val soft = blur(sharp, w, h, (4.5f * density.density / SCALE).roundToInt().coerceAtLeast(1))
        for (i in soft.indices) soft[i] = mix(soft[i], sharp[i], 0.3f)
        return Bitmap.createBitmap(soft, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    private companion object {
        const val SCALE = 4
        const val STEPS = 48
        val WAVES = listOf(Triple(0.17f, 7f, 0.05f), Triple(0.40f, 9f, 0.55f), Triple(0.62f, 8f, 0.25f), Triple(0.84f, 9f, 0.80f))
    }
}

private fun mix(a: Int, b: Int, share: Float): Int {
    fun part(shift: Int) = (((a shr shift) and 0xFF) * (1 - share) + ((b shr shift) and 0xFF) * share).roundToInt() shl shift
    return (0xFF shl 24) or part(16) or part(8) or part(0)
}

/** Three quick box blurs, first along the rows and then along the columns: close to a real soft blur. */
internal fun blur(pixels: IntArray, width: Int, height: Int, radius: Int): IntArray {
    fun pass(from: IntArray, to: IntArray, lines: Int, length: Int, step: Int, next: Int) {
        val count = 2 * radius + 1
        for (line in 0 until lines) {
            val first = line * next
            var r = 0; var g = 0; var b = 0
            fun at(i: Int) = from[first + i.coerceIn(0, length - 1) * step]
            for (i in -radius..radius) at(i).let { r += (it shr 16) and 0xFF; g += (it shr 8) and 0xFF; b += it and 0xFF }
            for (i in 0 until length) {
                to[first + i * step] = (0xFF shl 24) or ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
                val old = at(i - radius); val new = at(i + radius + 1)
                r += ((new shr 16) and 0xFF) - ((old shr 16) and 0xFF)
                g += ((new shr 8) and 0xFF) - ((old shr 8) and 0xFF)
                b += (new and 0xFF) - (old and 0xFF)
            }
        }
    }
    var from = pixels.copyOf()
    var to = IntArray(pixels.size)
    repeat(3) {
        pass(from, to, height, width, 1, width)
        pass(to, from, width, height, width, 1)
    }
    return from
}

/** Keeps the landscapes of one window, so going back to a page doesn't paint it again. */
@Stable
class Landscapes(private val size: IntSize, private val colors: SeaColors, private val density: Density) {
    private val made = HashMap<Pair<Int, Boolean>, Landscape>()
    fun at(horizon: Float, hasSun: Boolean): Landscape = made.getOrPut(horizon.roundToInt() to hasSun) { Landscape(size, horizon, hasSun, colors, density) }
}

private val LocalLandscapes = staticCompositionLocalOf<Landscapes?> { null }

/** Null where there is no landscape: in sheets, and on screens over other apps. */
val LocalLandscape = staticCompositionLocalOf<Landscape?> { null }

/** A picture with a moving sun in it, where the still [LocalLandscape] is not enough. Then cards blur that one. */
val LocalBehind = staticCompositionLocalOf<androidx.compose.ui.graphics.layer.GraphicsLayer?> { null }

/** Where the sea begins on pages without a big sun. */
val HORIZON = 126.dp

/** From the top bar to the first card, so it starts at the water. */
val PAGE_TOP = 62.dp

@Composable
fun ProvideLandscapes(size: IntSize, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme.seaColors
    val density = LocalDensity.current
    val all = remember(size, colors, density) { if (size.width == 0 || size.height == 0) null else Landscapes(size, colors, density) }
    CompositionLocalProvider(LocalLandscapes provides all) { Sea(content = content) }
}

/** Everything in [content] lies over a sea that begins [horizon] below the status bar. */
@Composable
fun Sea(horizon: Dp = HORIZON, hasSun: Boolean = false, content: @Composable () -> Unit) {
    val y = with(LocalDensity.current) { (horizon + WindowInsets.statusBars.asPaddingValues().calculateTopPadding()).toPx() }
    CompositionLocalProvider(LocalLandscape provides LocalLandscapes.current?.at(y, hasSun), content = content)
}

/** What a page stands on. */
fun Modifier.pageGround(): Modifier = composed {
    val landscape = LocalLandscape.current ?: return@composed background(MaterialTheme.colorScheme.background)
    var place by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { place = it.positionInRoot() }.clipToBounds().drawBehind {
        translate(-place.x, -place.y) { with(landscape) { drawSharp() } }
    }
}

/** Under a see-through card: what lies behind it, frosted. */
fun Modifier.frostCard(shape: Shape): Modifier = composed {
    val landscape = LocalLandscape.current ?: return@composed this
    LocalBehind.current?.takeIf { canBlur }?.let { return@composed clip(shape).frosted(it, androidx.compose.ui.graphics.Color.Transparent) }
    var place by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { place = it.positionInRoot() }.clip(shape).drawBehind {
        translate(-place.x, -place.y) { drawImage(landscape.frosted, dstSize = landscape.size) }
    }
}
