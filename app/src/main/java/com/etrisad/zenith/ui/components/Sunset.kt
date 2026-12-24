package com.etrisad.zenith.ui.components

import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.SeaColors
import com.etrisad.zenith.ui.theme.seaColors
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

private const val HOUR_MS = 3_600_000f

/** The sun at the sea. [foot] is the point of the horizon under it; [up] is 1 when it just stands on the water, 0 half under, -1 gone. */
fun DrawScope.drawSunset(foot: Offset, radius: Float, up: Float, colors: SeaColors, isMoon: Boolean = colors.isNight, alpha: Float = 1f, isOpenSea: Boolean = false) {
    if (up <= -1f) return
    val body = if (isMoon) colors.moon else colors.sun
    val center = Offset(foot.x, foot.y - up * radius)
    clipRect(bottom = foot.y) {
        drawCircle(body, radius, center, alpha = alpha)
        if (isMoon) CRATERS.forEach { (x, y, size) -> drawCircle(colors.crater, radius * size, center + Offset(radius * x, radius * y), alpha = alpha) }
    }
    // Its light on the water, as wide as what is left of it. Only a little where cards lie on the water, or it runs through their words.
    val seen = if (up >= 0f) 1f else sqrt(1f - up * up)
    val unit = radius / 104f
    LIGHT.take(if (isOpenSea) LIGHT.size else 2).forEach { (down, wide, high) ->
        val size = Size(radius * wide * seen, high * unit)
        drawRoundRect(body, Offset(foot.x - size.width / 2, foot.y + down * unit), size, CornerRadius(size.height / 2), alpha = alpha)
    }
}

private val CRATERS = listOf(Triple(-0.38f, -0.45f, 0.13f), Triple(0.30f, -0.62f, 0.08f), Triple(0.48f, -0.20f, 0.11f), Triple(-0.05f, 0.25f, 0.18f))
private val LIGHT = listOf(Triple(7f, 1.72f, 7f), Triple(20f, 1.28f, 7f), Triple(40f, 1.5f, 9f), Triple(66f, 1f, 9f), Triple(94f, 0.7f, 8f), Triple(124f, 0.42f, 8f))

/** How high the sun stands on Home: it sinks with every minute, is half under at the target, and never quite goes. */
fun sunHeight(usedMillis: Long, targetMillis: Long): Float {
    val target = if (targetMillis > 0) targetMillis else 4 * 3_600_000L
    val part = usedMillis.coerceAtLeast(0L) / target.toFloat()
    return if (part <= 1f) 0.6f * (1f - part) else -0.7f * (1f - exp(-(part - 1f) * 0.9f))
}

/** The width everything round the sun is measured by. */
@Composable
fun sunWidth(): Dp = LocalConfiguration.current.let { minOf(it.screenWidthDp.toFloat(), it.screenHeightDp * 0.6f, 440f).dp }

/** How far the rays of Home reach above the horizon. */
const val RAYS_HEIGHT = 0.47f
private const val SUN_RADIUS = 0.235f

/** How high it stands with an app on it: never so deep that the icon gets wet. */
fun appSunHeight(usedMillis: Long, limitMillis: Long): Float =
    if (limitMillis <= 0L) 0.6f else 0.6f - 0.15f * (usedMillis.toFloat() / limitMillis).coerceIn(0f, 1f)

/**
 * The sun sinks into the sea as the phone is used, and round it stands one ray for every hour. [now] is 0 to 1 of the day.
 * [strength] fades it. It is drawn weaker instead of put on a layer of its own: glass over it would not notice that such a layer changed.
 * [onSun] stands in the middle of the sun and gets the size it may have.
 */
@Composable
fun DaySun(hours: List<Long>, now: Float, height: Float, horizon: Float, strength: () -> Float = { 1f }, onSun: (@Composable (Dp) -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val sea = colors.seaColors
    val still = LocalReduceMotion.current
    val rise = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(if (still) 0 else 1_000, easing = FastOutSlowInEasing)) }
    val up by animateFloatAsState(height, tween(if (still) 0 else 900), label = "sun")
    val wide = with(LocalDensity.current) { sunWidth().toPx() }
    // On opening, it comes down from the sky to where it stands.
    fun upNow() = up + (0.6f - up) * (1f - rise.value)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Canvas(Modifier.fillMaxSize()) {
        val foot = Offset(size.width / 2, horizon)
        val shown = strength()
        drawSunset(foot, wide * SUN_RADIUS, upNow(), sea, alpha = shown)
        val from = wide * 0.395f
        val thick = wide * 0.02f
        // The day as one thin line, darker where it is over.
        val past = 180f * now.coerceIn(0f, 1f)
        val box = Size(from * 2, from * 2)
        val corner = foot - Offset(from, from)
        drawArc(colors.primary, 180f, past, false, corner, box, alpha = shown * 0.55f, style = Stroke(1.5.dp.toPx()))
        drawArc(colors.primary, 180f + past, 180f - past, false, corner, box, alpha = shown * 0.22f, style = Stroke(1.5.dp.toPx()))
        hours.forEachIndexed { index, used ->
            val middle = (index + 0.5f) / hours.size
            val angle = Math.PI * (1 - middle)
            fun at(distance: Float) = Offset(foot.x + (cos(angle) * distance).toFloat(), foot.y - (sin(angle) * distance).toFloat())
            val isPast = middle <= now + 0.5f / hours.size
            if (used >= 60_000L && isPast) {
                val length = wide * 0.07f * (used / HOUR_MS).coerceIn(0.1f, 1f) * rise.value
                drawLine(colors.primary, at(from), at(from + length), thick, StrokeCap.Round, alpha = shown)
            }
        }
    }
    if (onSun != null) {
        val side = sunWidth() * SUN_RADIUS * 0.7f
        Box(Modifier.offset { IntOffset(0, (horizon - upNow() * wide * SUN_RADIUS - side.toPx() / 2).roundToInt()) }.graphicsLayer { alpha = strength() }) { onSun(side) }
    }
    }
}

/** What a page with a big sun shows: at the top the time, under it the sun on its way down, or the moon on its way up. */
data class SunsetState(
    val label: String,
    val value: String,
    val note: String? = null,
    /** 0 to 1. */
    val passed: Float = 0f,
    /** The moon comes up instead of the sun going down. */
    val isMoon: Boolean = false,
    val isFaded: Boolean = false,
    /** No cards on the water. */
    val isOpenSea: Boolean = false
)

/** Room for the words, more with large letters and less on a phone that lies on its side. */
@Composable
private fun sunsetText(): Dp = min(80.dp + sunWidth() * 0.25f + 90.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f), (LocalConfiguration.current.screenHeightDp * 0.4f).dp)

/** Below the status bar: the top bar, the words, and the whole sun. */
@Composable
fun sunsetHorizon(): Dp = 64.dp + sunsetText() + sunWidth() * 0.54f

/** The sun gets quieter while cards come over it, so they stay easy to read. */
@Composable
fun rememberStepBack(list: LazyListState): () -> Float {
    val way = with(LocalDensity.current) { 260.dp.toPx() }
    return remember(list, way) { { 1f - 0.65f * if (list.firstVisibleItemIndex > 0) 1f else (list.firstVisibleItemScrollOffset / way).coerceIn(0f, 1f) } }
}

/** A page with a big sun that stands still while the [content] moves over it as frosted glass. */
@Composable
fun SunsetPage(state: SunsetState, list: LazyListState, content: @Composable () -> Unit) {
    val sky = rememberBackdrop()
    Box(Modifier.fillMaxSize().backdrop(sky).pageGround()) { SunsetSun(state, rememberStepBack(list)) }
    CompositionLocalProvider(LocalBehind provides sky, content = content)
}

@Composable
private fun SunsetSun(state: SunsetState, shown: () -> Float) {
    val sea = MaterialTheme.colorScheme.seaColors
    val still = LocalReduceMotion.current
    val passed by animateFloatAsState(state.passed.coerceIn(0f, 1f), tween(if (still) 0 else 900), label = "sunset")
    val strength by animateFloatAsState(if (state.isFaded) 0.45f else 1f, label = "faded")
    val horizon = LocalLandscape.current?.horizon ?: return
    val wide = with(LocalDensity.current) { sunWidth().toPx() }
    Canvas(Modifier.fillMaxSize()) {
        val up = if (state.isMoon) 2f * passed - 1f else 1f - 2f * passed
        drawSunset(Offset(size.width / 2, horizon), wide * 0.265f, up, sea, isMoon = state.isMoon || sea.isNight, alpha = strength * shown(), isOpenSea = state.isOpenSea)
    }
}

/** The words over the sun, as tall as the sky. */
@Composable
fun SunsetWords(state: SunsetState, modifier: Modifier = Modifier, marks: @Composable ColumnScope.() -> Unit = {}) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.height(sunsetText() + sunWidth() * 0.54f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(state.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
            val size = with(LocalDensity.current) { (sunWidth() * (if (state.value.length > 8) 0.13f else if (state.value.length > 5) 0.17f else 0.22f)).toSp() }
            Text(
                state.value, maxLines = 1, softWrap = false, color = colors.onSurface,
                style = TextStyle(fontSize = size, lineHeight = size * 1.12f, fontWeight = FontWeight.Bold, letterSpacing = size * -0.03f, fontFeatureSettings = "tnum")
            )
            if (state.note != null) Text(state.note, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
            marks()
        }
    }
}

/** Large bold numbers with small units. They are big already, so large letters don't make them bigger. */
@Composable
fun bigTime(millis: Long): AnnotatedString = LocalDensity.current.run { bigTime(millis, 62.dp.toSp(), 25.dp.toSp()) }

private fun bigTime(millis: Long, large: TextUnit, small: TextUnit): AnnotatedString = buildAnnotatedString {
    val number = SpanStyle(fontSize = large, fontWeight = FontWeight.Bold, letterSpacing = (-2).sp)
    val unit = SpanStyle(fontSize = small, fontWeight = FontWeight.Medium)
    val minutes = millis / 60_000L
    if (minutes >= 60) {
        withStyle(number) { append("${minutes / 60}") }
        withStyle(unit) { append("\u2009h\u2002") }
    }
    withStyle(number) { append("${minutes % 60}") }
    withStyle(unit) { append("\u2009min") }
}
