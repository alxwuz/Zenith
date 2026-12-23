package com.etrisad.zenith.ui.components.overlay

import android.content.res.Configuration
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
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
import com.etrisad.zenith.ui.theme.SkyColors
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
 * The one look of every block: a sky with the app and the reason, and land with the buttons.
 * [timeLeft] is how high the sun stands: 1 for all of the time left, 0 when it is used up and the sun has set.
 */
@Composable
fun BlockScreen(
    packageName: String,
    appName: String,
    title: String,
    body: String,
    onClose: () -> Unit,
    timeLeft: Float = 0f,
    isNight: Boolean = false,
    closeProgress: () -> Float = { 0f },
    actions: @Composable ColumnScope.() -> Unit = {}
) {
    val reduceMotion = LocalReduceMotion.current
    val height = timeLeft.coerceIn(0f, 1f)
    val shown = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val sun = remember { Animatable(if (reduceMotion) height else (height + 0.7f).coerceAtMost(1.3f)) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(180)) }
    LaunchedEffect(height) { sun.animateTo(height, tween(if (reduceMotion) 0 else 1100, easing = FastOutSlowInEasing)) }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    // Little room, or very large text: the words get all of the sky.
    val isTight = !isLandscape && configuration.screenHeightDp / configuration.fontScale < 600
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val sky = Brush.verticalGradient(
        when {
            isNight -> SkyColors.night
            isDark -> SkyColors.sunsetNight
            else -> SkyColors.sunsetDay
        }.let { if (isTight && !isNight) listOf(it[0], it[1], it[1]) else it }
    )
    val drawSky: DrawScope.() -> Unit = {
        drawRect(sky)
        val radius = (size.minDimension * 0.19f).coerceAtMost(76.dp.toPx())
        val center = Offset(size.width * (if (isLandscape) 0.82f else 0.5f), size.height - sun.value * size.height * 0.2f)
        if (!isTight) clipRect { if (isNight) moon(Offset(size.width * 0.76f, size.height * 0.72f), radius * 0.62f) else drawCircle(SkyColors.glow, radius, center) }
    }

    val message: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier.verticalScroll(rememberScrollState())) {
            AppIcon(packageName, Modifier.size(if (isTight) 36.dp else 56.dp))
            Spacer(Modifier.height(if (isTight) 10.dp else 20.dp))
            Text(
                title, color = Color.White, fontSize = if (isTight) 22.sp else 36.sp, lineHeight = if (isTight) 26.sp else 41.sp, letterSpacing = (-0.8).sp,
                fontWeight = FontWeight.Medium, maxLines = 4, overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(if (isTight) 6.dp else 14.dp))
            Text(body, color = Color.White.copy(alpha = 0.9f), fontSize = if (isTight) 14.sp else 18.sp, lineHeight = if (isTight) 19.sp else 26.sp)
        }
    }
    val buttons: @Composable ColumnScope.() -> Unit = {
        CloseButton("Close $appName", closeProgress, onClose)
        actions()
    }

    // Taps must never reach the blocked app behind.
    val screen = Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.pointerInput(Unit) { detectTapGestures { } }
    if (isLandscape) {
        Row(screen.background(SkyColors.land)) {
            Box(Modifier.weight(1.2f).fillMaxHeight().drawBehind(drawSky)) {
                message(Modifier.displayCutoutPadding().statusBarsPadding().padding(horizontal = 32.dp, vertical = 20.dp))
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(24.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally, content = buttons
            )
        }
    } else {
        Column(screen.background(SkyColors.land), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.weight(1f).fillMaxWidth().drawBehind(drawSky)) {
                message(Modifier.statusBarsPadding().padding(start = 32.dp, end = 32.dp, top = if (isTight) 16.dp else 44.dp))
            }
            Column(
                Modifier
                    .fillMaxWidth()
                    .drawBehind { if (!isNight && !isTight) reflection(sun.value) }
                    .navigationBarsPadding()
                    .padding(start = 24.dp, end = 24.dp, top = if (isTight) 16.dp else 84.dp, bottom = if (isTight) 14.dp else 28.dp)
                    .widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally, content = buttons
            )
        }
    }
}

private fun DrawScope.moon(center: Offset, radius: Float) {
    fun disc(at: Offset, r: Float) = Path().apply { addOval(androidx.compose.ui.geometry.Rect(at, r)) }
    val shadow = disc(center + Offset(radius * 0.45f, -radius * 0.28f), radius * 0.88f)
    drawPath(Path().apply { op(disc(center, radius), shadow, PathOperation.Difference) }, SkyColors.moon)
    listOf(0.12f to 0.66f, 0.3f to 0.8f, 0.52f to 0.62f, 0.9f to 0.52f, 0.44f to 0.9f).forEach { (x, y) ->
        drawCircle(SkyColors.moon, 1.6.dp.toPx(), Offset(size.width * x, size.height * y), alpha = 0.7f)
    }
}

/** The sun on the water; it fades while the sun is high. */
private fun DrawScope.reflection(sunHeight: Float) {
    val strength = 1f - sunHeight.coerceIn(0f, 1f) * 0.6f
    listOf(58f to 0.75f, 40f to 0.5f, 22f to 0.3f).forEachIndexed { index, (half, alpha) ->
        val y = (20 + index * 17).dp.toPx()
        drawLine(
            SkyColors.glow, Offset(size.width / 2 - half.dp.toPx(), y), Offset(size.width / 2 + half.dp.toPx(), y),
            strokeWidth = 5.dp.toPx(), cap = StrokeCap.Round, alpha = alpha * strength
        )
    }
}

@Composable
private fun CloseButton(text: String, progress: () -> Float, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(SkyColors.button)
            // Fills up while the app is about to close by itself.
            .drawBehind { drawRect(Color.White.copy(alpha = 0.45f), size = Size(size.width * progress(), size.height)) }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = OnSun, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun BlockNote(text: String) {
    Text(
        text, color = SkyColors.landText, fontSize = 15.sp, lineHeight = 21.sp, textAlign = TextAlign.Center,
        modifier = Modifier.padding(top = 22.dp, bottom = 12.dp)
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
fun HoldMinuteButtons(minutes: List<Int>, onHoldingChange: (Boolean) -> Unit, onPick: (Int) -> Unit) {
    val holdingChanged by rememberUpdatedState(onHoldingChange)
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
                        holdingChanged(true)
                        tryAwaitRelease()
                        isPressed = false
                        holdingChanged(false)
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
