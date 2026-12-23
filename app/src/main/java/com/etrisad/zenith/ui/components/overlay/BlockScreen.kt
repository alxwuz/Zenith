package com.etrisad.zenith.ui.components.overlay

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.IntOffset
import com.etrisad.zenith.ui.theme.Poster
import kotlin.math.roundToInt
import android.content.res.Configuration
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.ui.components.AppIcon
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.OnSun
import com.etrisad.zenith.ui.theme.PosterColors
import kotlinx.coroutines.delay

const val HOLD_SECONDS = 5

/** Runs from 0 to 1 in real time. A normal animation is skipped when the phone's animations are off, and the wait with it. */
private suspend fun Animatable<Float, AnimationVector1D>.fillIn(millis: Long) {
    if (millis <= 0L) return Unit.also { snapTo(1f) }
    val start = SystemClock.elapsedRealtime()
    while (value < 1f) {
        snapTo(((SystemClock.elapsedRealtime() - start).toFloat() / millis).coerceIn(0f, 1f))
        delay(16)
    }
}

/**
 * The one look of every block: a flat sunset poster with the app on the sun, one sentence and one button.
 * [timeLeft] is how high the sun stands and how full its ring is; at 0 it sets. [opens] are the dots: how often it was opened, of how many.
 */
@Composable
fun BlockScreen(
    packageName: String,
    title: String,
    body: String,
    onClose: () -> Unit,
    timeLeft: Float = 0f,
    opens: Pair<Int, Int>? = null,
    isNight: Boolean = false,
    closeProgress: () -> Float = { 0f },
    actions: @Composable ColumnScope.() -> Unit = {}
) {
    val still = LocalReduceMotion.current
    val height = timeLeft.coerceIn(0f, 1f)
    val shown = remember { Animatable(if (still) 1f else 0f) }
    val sun = remember { Animatable(if (still) height else (height + 0.6f).coerceAtMost(1.2f)) }
    val bands = remember { Animatable(if (still) 1f else 0.55f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(180)) }
    LaunchedEffect(Unit) { if (!still) bands.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 90f)) }
    LaunchedEffect(height) { if (still) sun.snapTo(height) else sun.animateTo(height, spring(dampingRatio = 0.85f, stiffness = 60f)) }

    val poster = when {
        isNight -> PosterColors.night
        MaterialTheme.colorScheme.surface.luminance() < 0.5f -> PosterColors.dusk
        else -> PosterColors.day
    }
    // Taps must never reach the blocked app behind.
    val screen = Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.pointerInput(Unit) { detectTapGestures { } }.background(PosterColors.land)
    val words: @Composable (Color) -> Unit = { color ->
        Text(
            title, color = color, fontSize = 32.sp, lineHeight = 37.sp, letterSpacing = (-0.7).sp, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center, maxLines = 4, overflow = TextOverflow.Ellipsis
        )
    }
    val land: @Composable ColumnScope.() -> Unit = {
        Text(body, color = PosterColors.landText, fontSize = 18.sp, lineHeight = 25.sp, textAlign = TextAlign.Center)
        opens?.let { (used, most) -> Opens(used, most) }
        Spacer(Modifier.height(24.dp))
        CloseButton(closeProgress, onClose)
        actions()
    }

    if (LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        Row(screen) {
            Sunset(packageName, poster, isNight, sun.value, bands.value, topSpace = 0f, Modifier.weight(1f).fillMaxHeight())
            Column(
                Modifier.weight(1.2f).fillMaxHeight().verticalScroll(rememberScrollState()).navigationBarsPadding().displayCutoutPadding().padding(24.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                words(Color.White)
                Spacer(Modifier.height(10.dp))
                land()
            }
        }
    } else {
        var wordsHeight by remember { mutableFloatStateOf(0f) }
        Column(screen, horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Sunset(packageName, poster, isNight, sun.value, bands.value, topSpace = wordsHeight, Modifier.fillMaxSize())
                Box(
                    Modifier.onSizeChanged { wordsHeight = it.height.toFloat() }.verticalScroll(rememberScrollState()).statusBarsPadding()
                        .padding(start = 32.dp, end = 32.dp, top = 40.dp, bottom = 16.dp)
                ) { words(Color.White) }
            }
            Column(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 26.dp, bottom = 18.dp).widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally, content = land
            )
        }
    }
}

/** The picture. The sun carries the icon and never sinks deeper than that; without room for it only the bands stay. */
@Composable
private fun Sunset(packageName: String, poster: Poster, isNight: Boolean, height: Float, spread: Float, topSpace: Float, modifier: Modifier) {
    BoxWithConstraints(modifier.clipToBounds().background(poster.sky)) {
        val density = LocalDensity.current
        val width = constraints.maxWidth.toFloat()
        val horizon = constraints.maxHeight.toFloat()
        val gap = with(density) { 14.dp.toPx() }
        val radius = minOf(width * 0.27f, (horizon - topSpace) * 0.36f, with(density) { 118.dp.toPx() })
        val hasRoom = radius >= with(density) { 42.dp.toPx() }
        val icon = radius * 0.72f
        val lowest = icon / 2 + gap * 0.6f
        val centerY = horizon - lowest - (radius + gap * 1.8f - lowest) * height
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2, centerY)
            poster.bands.forEachIndexed { index, color -> drawCircle(color, radius + size.width * 0.17f * (poster.bands.size - index) * spread, center) }
            if (isNight) listOf(0.1f to 0.12f, 0.27f to 0.05f, 0.86f to 0.09f, 0.72f to 0.2f, 0.07f to 0.42f, 0.93f to 0.38f).forEach { (x, y) ->
                drawCircle(poster.sun, 1.7.dp.toPx(), Offset(size.width * x, size.height * y))
            }
            if (!hasRoom) return@Canvas
            drawCircle(poster.sun, radius, center)
            if (height > 0.01f) {
                val at = radius + gap
                val stroke = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
                val corner = Offset(center.x - at, center.y - at)
                drawArc(Color.White.copy(alpha = 0.3f), 0f, 360f, false, corner, Size(at * 2, at * 2), style = stroke)
                drawArc(Color.White, -90f, -360f * height.coerceAtMost(1f), false, corner, Size(at * 2, at * 2), style = stroke)
            }
        }
        if (hasRoom) {
            AppIcon(
                packageName,
                Modifier.size(with(density) { icon.toDp() }).offset { IntOffset(((width - icon) / 2).roundToInt(), (centerY - icon / 2).roundToInt()) }
            )
        }
    }
}

/** One dot for every time the app may be opened; the full ones are used. */
@Composable
private fun Opens(used: Int, most: Int) {
    if (most !in 2..10) return
    Row(
        Modifier.padding(top = 16.dp).semantics(mergeDescendants = true) { contentDescription = "Opened $used of $most times" },
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        repeat(most) { Box(Modifier.size(11.dp).clip(CircleShape).background(if (it < used) Color.White else Color.White.copy(alpha = 0.22f))) }
    }
}

/** The quiet way out of a block: one line that turns into [choices] when it is tapped. */
@Composable
fun MoreChoices(label: String, isOpen: Boolean, onOpen: () -> Unit, choices: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.85f, stiffness = 380f)), horizontalAlignment = Alignment.CenterHorizontally) {
        if (isOpen) choices() else {
            Box(
                Modifier.padding(top = 6.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onOpen).heightIn(min = 52.dp).padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) { Text(label, color = PosterColors.landText, fontSize = 16.sp, fontWeight = FontWeight.Medium) }
        }
    }
}

@Composable
private fun CloseButton(progress: () -> Float, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(PosterColors.button)
            // Fills up while the app is about to close by itself.
            .drawBehind { drawRect(Color.White.copy(alpha = 0.45f), size = Size(size.width * progress(), size.height)) }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("Close", color = OnSun, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun BlockNote(text: String) {
    Text(
        text, color = PosterColors.landText, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 20.dp, bottom = 12.dp)
    )
}

/** One row, or rows of two when the text is too large for that. */
@Composable
private fun MinuteGrid(minutes: List<Int>, box: @Composable RowScope.(index: Int, minutes: Int) -> Unit) {
    val perRow = if (minutes.size > 3 && LocalConfiguration.current.fontScale > 1.15f) 2 else 4
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        minutes.withIndex().chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { box(it.index, it.value) } }
        }
    }
}

/** Minutes to open the app for. Longer times take a moment before they can be tapped. */
@Composable
fun MinuteButtons(minutes: List<Int>, onPick: (Int) -> Unit) {
    MinuteGrid(minutes) { index, value ->
            val ready = remember(value) { Animatable(if (index == 0) 1f else 0f) }
            LaunchedEffect(value) { ready.fillIn(index * 3000L) }
            MinuteBox(value, { if (ready.value < 1f) ready.value else 0f }, isReady = ready.value >= 1f, Modifier.weight(1f).clickable(enabled = ready.value >= 1f, role = Role.Button) { onPick(value) })
    }
}

/** Emergency minutes: they have to be held, so they are never a reflex. */
@Composable
fun HoldMinuteButtons(minutes: List<Int>, onPick: (Int) -> Unit) {
    val picked by rememberUpdatedState(onPick)
    MinuteGrid(minutes) { _, value ->
            val held = remember(value) { Animatable(0f) }
            var isPressed by remember(value) { mutableStateOf(false) }
            LaunchedEffect(isPressed) {
                if (isPressed) {
                    held.fillIn(HOLD_SECONDS * 1000L)
                    picked(value)
                } else {
                    held.animateTo(0f, tween(200))
                }
            }
            MinuteBox(
                value, { held.value }, isReady = true,
                Modifier.weight(1f).semantics { role = Role.Button }.pointerInput(value) {
                    detectTapGestures(onPress = {
                        isPressed = true
                        tryAwaitRelease()
                        isPressed = false
                    })
                }
            )
    }
}

@Composable
private fun MinuteBox(minutes: Int, fill: () -> Float, isReady: Boolean, modifier: Modifier) {
    Box(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .then(modifier)
            .drawBehind { drawRect(Color.White.copy(alpha = 0.22f), size = Size(size.width * fill(), size.height)) }
            .border(1.5.dp, Color.White.copy(alpha = if (isReady) 0.45f else 0.2f), RoundedCornerShape(16.dp))
            .heightIn(min = 54.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("$minutes min", color = Color.White.copy(alpha = if (isReady) 1f else 0.6f), fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

/** Closes the app by itself after a moment. Returns how full the close button is. Stands still while [isPaused]. */
@Composable
fun rememberAutoClose(waitMillis: Long, isPaused: Boolean, onClose: () -> Unit): () -> Float {
    val progress = remember { Animatable(0f) }
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(isPaused, waitMillis) {
        progress.snapTo(0f)
        if (isPaused) return@LaunchedEffect
        delay(waitMillis)
        progress.fillIn(5000L)
        close()
    }
    return { progress.value }
}
