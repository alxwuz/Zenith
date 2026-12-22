package com.etrisad.zenith.ui.sky

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.etrisad.zenith.ui.theme.isDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.Calendar
import kotlin.math.roundToInt
import kotlin.math.sin

/** A finished picture and what moves on it. */
private class PaintedSky(val image: ImageBitmap, val lightX: Float?, val warm: Boolean, val horizon: Float, val stars: Float)

/** Paints on background threads and keeps the last few pictures, so coming back to a page costs nothing. */
private object SkyGallery {
    private val done = LruCache<Any, PaintedSky>(4)

    private fun key(size: IntSize, scene: SkyScene): Any = Triple(size, (scene.hour * 12).roundToInt(), Triple(scene.horizon, (scene.moonPhase * 30).roundToInt(), scene.dimmed))

    fun ready(size: IntSize, scene: SkyScene): PaintedSky? = done[key(size, scene)]

    suspend fun paint(size: IntSize, scene: SkyScene): PaintedSky = ready(size, scene) ?: withContext(Dispatchers.Default) {
        val painter = SkyPainter(size.width, size.height, scene)
        val pixels = IntArray(size.width * size.height)
        coroutineScope { (0 until size.height).chunked(24).map { rows -> async { painter.paintRows(pixels, rows.first(), rows.last() + 1) } }.awaitAll() }
        val image = Bitmap.createBitmap(pixels, size.width, size.height, Bitmap.Config.ARGB_8888).asImageBitmap()
        PaintedSky(image, painter.lightPathX, painter.elevation > -1.5f, scene.horizon, painter.starlight).also { done.put(key(size, scene), it) }
    }
}

/** The hour as the sky needs it: 13.5 is half past one. */
fun hourOf(millis: Long): Float = Calendar.getInstance().run { timeInMillis = millis; get(Calendar.HOUR_OF_DAY) + get(Calendar.MINUTE) / 60f }

/** 0 new, 0.5 full: days since a known new moon over the length of a moon month. */
fun moonPhaseOf(millis: Long): Float = ((millis - 947_182_440_000L) / 86_400_000.0 / 29.530588853 % 1.0).toFloat()

/**
 * The living landscape for a given [hour] of the day. It is painted once and then only shimmers: waves flash on the
 * light path and a few stars twinkle, about 20 times a second and only while the page is really in front.
 */
@Composable
fun Sky(hour: Float, modifier: Modifier = Modifier, horizon: Float = 0.7f, moonPhase: Float = moonPhaseOf(System.currentTimeMillis())) {
    BoxWithConstraints(modifier.clipToBounds().background(remember((hour * 12).roundToInt()) { placeholder(hour) })) {
        val full = IntSize(constraints.maxWidth, constraints.maxHeight)
        if (full.width <= 0 || full.height <= 0) return@BoxWithConstraints
        // shortcut: at most 1080 pixels wide, raise when tablets matter.
        val shrink = minOf(1f, 1080f / full.width)
        val size = IntSize((full.width * shrink).roundToInt(), (full.height * shrink).roundToInt())
        val scene = SkyScene((hour + 24f) % 24f, moonPhase, horizon, dimmed = isDarkTheme) // a bright noon would glare in dark mode

        var shown by remember { mutableStateOf(SkyGallery.ready(size, scene)) }
        var before by remember { mutableStateOf<PaintedSky?>(null) }
        val fade = remember { Animatable(1f) }
        LaunchedEffect(size, (scene.hour * 12).roundToInt(), horizon, scene.dimmed) {
            if (shown != null) delay(140) // while a sheet is still growing the old picture is stretched
            val next = SkyGallery.paint(size, scene)
            if (next === shown) return@LaunchedEffect
            before = shown
            fade.snapTo(0f)
            shown = next
            fade.animateTo(1f, tween(if (before == null) 260 else 900))
            before = null
        }

        var time by remember { mutableFloatStateOf(0f) }
        val owner = LocalLifecycleOwner.current
        LaunchedEffect(owner) {
            owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (!android.animation.ValueAnimator.areAnimatorsEnabled()) return@repeatOnLifecycle
                while (true) { withFrameMillis { time = it % 3_600_000L / 1000f }; delay(45) }
            }
        }
        Canvas(Modifier.fillMaxSize()) {
            before?.let { picture(it, 1f) }
            shown?.let { picture(it, fade.value); shimmer(it, time, fade.value) }
        }
    }
}

private fun placeholder(hour: Float): Brush {
    val (top, low) = SkyPainter.quickColors((hour + 24f) % 24f)
    return Brush.verticalGradient(listOf(Color(top), Color(low)))
}

private fun DrawScope.picture(sky: PaintedSky, alpha: Float) =
    drawImage(sky.image, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha = alpha, filterQuality = FilterQuality.Medium)

private fun DrawScope.shimmer(sky: PaintedSky, time: Float, alpha: Float) {
    fun wobble(i: Int, salt: Int) = ((i * 7919 + salt * 104729) % 997) / 997f
    sky.lightX?.let { x ->
        val water = size.height * (1f - sky.horizon)
        val tint = if (sky.warm) Color(0xFFFFF1D6) else Color(0xFFE4EDFF)
        repeat(46) { i ->
            val depth = wobble(i, 3).let { it * it * 0.9f + 0.015f }
            val spread = (0.010f + 0.050f * depth) * size.height
            val side = (wobble(i, 5) + wobble(i, 11) - 1f)
            val pulse = sin(time * (0.7f + 1.5f * wobble(i, 7)) + i * 2.4f)
            if (pulse <= 0.15f) return@repeat
            val length = (0.004f + 0.034f * depth) * size.height * (0.5f + 0.8f * wobble(i, 13)) * (0.6f + 0.4f * pulse)
            val thick = (0.0010f + 0.0032f * depth) * size.height
            val centre = Offset(x * size.width + side * spread * 1.7f + sin(time * 0.35f + i) * spread * 0.12f, size.height * sky.horizon + water * depth)
            drawOval(tint.copy(alpha = 0.62f * alpha * (pulse - 0.15f) * (1f - 0.55f * kotlin.math.abs(side))), centre - Offset(length / 2, thick / 2), Size(length, thick))
        }
    }
    if (sky.stars > 0.3f) repeat(12) { i ->
        val pulse = sin(time * (0.5f + wobble(i, 17)) + i * 1.9f).coerceAtLeast(0f)
        val at = Offset(wobble(i, 19) * size.width, wobble(i, 23) * size.height * sky.horizon * 0.62f)
        drawCircle(Color.White.copy(alpha = 0.55f * alpha * sky.stars * pulse * pulse), (0.6f + 0.6f * wobble(i, 29)) * density, at)
    }
}

/** Tells the page header how much of it lies over a sky: 1 all of it, 0 none. */
@Stable
class SkyBar {
    var share by mutableFloatStateOf(0f)
        private set
    private var owner: Any? = null
    fun set(who: Any, value: Float) { owner = who; share = value }
    fun leave(who: Any) { if (owner === who) { owner = null; share = 0f } }
}

val LocalSkyBar = staticCompositionLocalOf { SkyBar() }

/** How much room a sky takes: the whole view on pages about time, less of the same view on lists, only sky behind the header elsewhere. */
enum class SkySize { TALL, SHORT, STRIP }

/**
 * The first thing on a scrolling page: a sky from edge to edge, with [content] written into it below the header.
 * It leaves with the page, but slower inside its own frame, which gives the landscape depth. Its lower edge is the
 * rounded top of the page itself. [sidePadding] is what the page pads its content with, so the sky can undo it.
 */
@Composable
fun SkyHero(
    hour: Float,
    topPadding: Dp,
    scrolled: () -> Int,
    size: SkySize = SkySize.TALL,
    sidePadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val screen = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.toSize().toDpSize() }
    val tall = minOf(screen.width * 1.10f, screen.height * 0.54f).coerceAtLeast(topPadding + 210.dp)
    val height = when (size) {
        SkySize.TALL -> tall
        SkySize.SHORT -> topPadding + 216.dp
        SkySize.STRIP -> topPadding + 92.dp
    }
    val bar = LocalSkyBar.current
    val me = remember { Any() }
    val px = with(LocalDensity.current) { height.toPx() }
    val topPx = with(LocalDensity.current) { topPadding.toPx() }.coerceAtLeast(1f)
    LaunchedEffect(px) {
        snapshotFlow { 1f - ((scrolled() - px * 0.52f) / (px * 0.16f)).coerceIn(0f, 1f) }.collect { bar.set(me, it) }
    }
    DisposableEffect(Unit) { onDispose { bar.leave(me) } }
    Box(
        Modifier
            .layout { measurable, constraints ->
                val side = sidePadding.roundToPx()
                val placed = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + 2 * side, maxWidth = constraints.maxWidth + 2 * side))
                layout(constraints.maxWidth, placed.height) { placed.place(-side, 0) }
            }
            .height(height)
            .clipToBounds()
    ) {
        // The place never changes its scale: a lower frame shows the same picture from the waterline up.
        val waterline = 0.70f
        val lift = if (size == SkySize.SHORT) (tall * waterline - (height - SheetLip - 14.dp)).coerceAtLeast(0.dp) else 0.dp
        Box(Modifier.requiredHeight(tall).align(Alignment.TopCenter).offset(y = (tall - height) / 2 - lift).graphicsLayer { translationY = minOf(scrolled().toFloat(), px) * 0.38f }) {
            Sky(hour, Modifier.fillMaxSize(), horizon = if (size == SkySize.STRIP) 1.7f else waterline)
        }
        // Clouds can be nearly white; the words in the corner need a quiet ground, the sun does not.
        Box(Modifier.fillMaxSize().background(Brush.radialGradient(0f to Color.Black.copy(alpha = 0.26f), 1f to Color.Transparent, center = Offset(px * 0.16f, topPx * 1.7f), radius = topPx * 2.6f)))
        // The words leave before they reach the header.
        Column(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - (scrolled() / (topPx * 0.55f)).coerceIn(0f, 1f) }.padding(top = topPadding + 4.dp, start = 24.dp, end = 24.dp), content = content)
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(SheetLip)
                .background(MaterialTheme.colorScheme.background, RoundedCornerShape(topStart = SheetLip, topEnd = SheetLip))
        )
    }
}

fun LazyListState.skyScroll(): Int = if (firstVisibleItemIndex == 0) firstVisibleItemScrollOffset else Int.MAX_VALUE / 4

private val lift = Shadow(Color.Black.copy(alpha = 0.30f), blurRadius = 18f)

/** Words in the sky: what it is, the one number that matters, and at most a line or two about it. */
@Composable
fun SkyText(label: String, value: String, vararg lines: String) {
    Text(label, style = MaterialTheme.typography.titleMedium.copy(shadow = lift), color = Color.White.copy(alpha = 0.92f))
    AnimatedContent(value, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(100)) using SizeTransform(clip = false) }, label = "skyValue") {
        Text(
            it,
            style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp, lineHeight = 70.sp, letterSpacing = (-2).sp, fontWeight = FontWeight.Light, fontFeatureSettings = "tnum", shadow = lift),
            color = Color.White, maxLines = 1,
        )
    }
    lines.forEach { if (it.isNotEmpty()) SkyLine(it) }
}

@Composable
fun SkyLine(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge.copy(shadow = lift), color = Color.White.copy(alpha = 0.92f))

/** The title of a page that is about a list, not a number. */
@Composable
fun SkyTitle(text: String, line: String = "") {
    Text(text, style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Normal, shadow = lift), color = Color.White)
    if (line.isNotEmpty()) SkyLine(line)
}

private val SheetLip = 28.dp
