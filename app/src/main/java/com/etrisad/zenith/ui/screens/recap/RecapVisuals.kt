package com.etrisad.zenith.ui.screens.recap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.flow.first
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt

internal object RecapClock {
    private val epoch = System.nanoTime()
    fun seconds(frameNanos: Long): Double = (frameNanos - epoch) / 1_000_000_000.0
}

@Stable
internal class RecapTime {
    var frameNanos by mutableLongStateOf(System.nanoTime())
    val seconds: Double get() = RecapClock.seconds(frameNanos)

    val sway: Float get() = (seconds % 3600.0).toFloat()
}

@Composable
internal fun rememberRecapTime(running: Boolean = true, held: () -> Boolean = { false }): RecapTime {
    val time = remember { RecapTime() }
    val isHeld by rememberUpdatedState(held)
    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (true) {
            if (isHeld()) snapshotFlow { isHeld() }.first { !it }
            withInfiniteAnimationFrameNanos { time.frameNanos = it }
        }
    }
    return time
}

internal fun easeOutCubic(t: Float): Float = 1f - (1f - t) * (1f - t) * (1f - t)
internal fun easeInCubic(t: Float): Float = t * t * t
internal fun easeInOutCubic(t: Float): Float =
    if (t < 0.5f) 4f * t * t * t else 1f - (-2f * t + 2f).let { it * it * it } / 2f

internal fun easeOutBack(t: Float, overshoot: Float = 1.5f): Float {
    val c3 = overshoot + 1f
    val x = t - 1f
    return 1f + c3 * x * x * x + overshoot * x * x
}

internal fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

internal fun stagger(progress: Float, index: Int, count: Int, length: Float = 0.55f): Float {
    if (count <= 1) return progress.coerceIn(0f, 1f)
    val start = index * (1f - length) / (count - 1)
    return ((progress - start) / length).coerceIn(0f, 1f)
}


internal val RecapGiantFontSize = 178.dp

@Stable
internal class GiantRow(word: String, filled: Boolean) {
    var word by mutableStateOf(word)

    val fill = Animatable(if (filled) 1f else 0f)
    var side by mutableFloatStateOf(1f)

    suspend fun slideOut(durationMs: Int = 520) {
        side = -1f
        fill.animateTo(0f, tween(durationMs, easing = FastOutSlowInEasing))
    }

    suspend fun slideIn(newWord: String = word, durationMs: Int = 900) {
        if (fill.value <= 0.001f) {
            word = newWord
        } else if (newWord != word) {
            slideOut()
            word = newWord
        }
        side = 1f
        fill.animateTo(1f, tween(durationMs, easing = FastOutSlowInEasing))
    }
}

@Stable
internal class GiantTextState(word: String, val half: Int = 4, filledRows: IntRange = 0..0) {
    val rows: List<GiantRow> = (-half..half).map { GiantRow(word, it in filledRows) }
    fun row(index: Int): GiantRow = rows[index + half]

    val rotation = Animatable(0f)

    val centerX = Animatable(CardColumnCenterX)

    val offsetY = Animatable(0f)
    val scale = Animatable(1f)
    val alpha = Animatable(1f)

    var color: () -> Color = { Color(0xFF272727) }

    var fontFamily: FontFamily = FontFamily.Default

    companion object {
        const val CardColumnCenterX = 0.5f
    }
}

private class GiantWordCache(private val measurer: TextMeasurer) {
    class Word(val image: ImageBitmap, val tileWidth: Float, val drawSize: IntSize, val capCenterY: Float)

    private val words = HashMap<String, Word>()

    fun get(
        word: String,
        fontPx: Float,
        density: Density,
        family: FontFamily
    ): Word = words.getOrPut("$word|${family.hashCode()}") {
        val renderScale = 0.5f
        val sizePx = fontPx * renderScale
        val style = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Bold,
            fontSize = (sizePx / density.density / density.fontScale).sp,
            letterSpacing = (-0.03).em,
            color = Color.White
        )
        val layout = measurer.measure(word, style, softWrap = false, maxLines = 1, overflow = TextOverflow.Visible)
        val w = layout.size.width.coerceAtLeast(1)
        val h = layout.size.height.coerceAtLeast(1)
        val image = ImageBitmap(w, h)
        CanvasDrawScope().draw(
            density,
            LayoutDirection.Ltr,
            Canvas(image),
            Size(w.toFloat(), h.toFloat())
        ) {
            drawText(layout)
        }
        val capCenter = layout.firstBaseline - 0.71f * sizePx / 2f
        Word(
            image = image,
            tileWidth = (w + sizePx * 0.22f) / renderScale,
            drawSize = IntSize((w / renderScale).roundToInt(), (h / renderScale).roundToInt()),
            capCenterY = capCenter / renderScale
        )
    }
}

internal fun Modifier.giantText(
    state: GiantTextState,
    time: RecapTime,
    measurer: TextMeasurer,
    centerY: (DrawScope.() -> Float)? = null
): Modifier = drawWithCache {
    val cache = GiantWordCache(measurer)
    val fontPx = RecapGiantFontSize.toPx()
    val capHeight = 0.71f * fontPx
    val pitch = capHeight * 1.16f
    val baseSpeed = 22.dp.toPx()
    var lastColor = Color.Unspecified
    var filter: ColorFilter? = null
    onDrawBehind {
        val planeAlpha = state.alpha.value
        if (planeAlpha <= 0.003f) return@onDrawBehind
        val color = state.color()
        if (color != lastColor) {
            lastColor = color
            filter = ColorFilter.tint(color, BlendMode.SrcIn)
        }
        val span = hypot(size.width, size.height) * 1.1f / state.scale.value.coerceAtLeast(0.2f)
        val seconds = time.seconds
        withTransform({
            translate(
                state.centerX.value * size.width,
                (centerY?.invoke(this@onDrawBehind) ?: (size.height / 2f)) + state.offsetY.value
            )
            rotate(state.rotation.value, pivot = Offset.Zero)
            scale(state.scale.value, state.scale.value, pivot = Offset.Zero)
        }) {
            state.rows.forEachIndexed { i, row ->
                val fill = row.fill.value
                if (fill <= 0.002f) return@forEachIndexed
                val index = i - state.half
                val word = cache.get(row.word, fontPx, this, state.fontFamily)
                val direction = if (index % 2 == 0) -1.0 else 1.0
                val speed = baseSpeed * (1.0 + 0.18 * ((index + 8) % 3))
                val phase = ((seconds * speed) % word.tileWidth) * direction
                val slide = (1f - easeOutCubic(fill)) * span * row.side
                val base = phase.toFloat() + slide
                val tiles = ceil((base + span / 2f) / word.tileWidth)
                var x = base - tiles * word.tileWidth
                val top = index * pitch - word.capCenterY
                while (x < span / 2f) {
                    drawImage(
                        image = word.image,
                        dstOffset = IntOffset(x.roundToInt(), top.roundToInt()),
                        dstSize = word.drawSize,
                        alpha = planeAlpha * fill,
                        colorFilter = filter
                    )
                    x += word.tileWidth
                }
            }
        }
    }
}

@Composable
internal fun OdometerText(
    text: String,
    style: TextStyle,
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: () -> Color = { style.color }
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val full = remember(text, style) { measurer.measure(text, style, softWrap = false, maxLines = 1) }
    val lefts = remember(full, text) { FloatArray(text.length) { full.getBoundingBox(it).left } }
    val glyphs = remember(text, style) {
        text.mapIndexed { index, ch -> ch to measurer.measure(ch.toString(), style, softWrap = false, maxLines = 1) }
    }
    val width = with(density) { full.size.width.toDp() }
    val height = with(density) { full.size.height.toDp() }
    Spacer(
        modifier = modifier
            .size(width, height)
            .drawWithCache {
                val lineHeight = full.size.height.toFloat()
                onDrawBehind {
                    val p = progress().coerceIn(0f, 1f)
                    val c = color()
                    glyphs.forEachIndexed { index, (ch, layout) ->
                        if (ch == ' ') return@forEachIndexed
                        val start = index * 0.55f / glyphs.size.coerceAtLeast(1)
                        val local = ((p - start) / 0.45f).coerceIn(0f, 1f)
                        val eased = easeOutCubic(local)
                        drawText(
                            textLayoutResult = layout,
                            color = c,
                            topLeft = Offset(lefts[index], (1f - eased) * lineHeight),
                            alpha = eased
                        )
                    }
                }
            }
    )
}

