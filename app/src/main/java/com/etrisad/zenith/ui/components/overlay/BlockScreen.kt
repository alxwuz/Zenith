package com.etrisad.zenith.ui.components.overlay

import android.content.res.Configuration
import android.os.SystemClock
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.ui.components.AppIcon
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay

/** Emergency minutes come after one short wait, so they are never a reflex. */
const val EMERGENCY_WAIT_MILLIS = 5000L

/** A tap that was meant for the app must not land on the minutes that just came up. */
private const val SETTLE_MILLIS = 500L

/** Runs from 0 to 1 in real time. A normal animation is skipped when the phone's animations are off, and the wait with it. */
private suspend fun Animatable<Float, AnimationVector1D>.fillIn(millis: Long) {
    if (millis <= 0L) return Unit.also { snapTo(1f) }
    val start = SystemClock.elapsedRealtime()
    while (value < 1f) {
        snapTo(((SystemClock.elapsedRealtime() - start).toFloat() / millis).coerceIn(0f, 1f))
        delay(16)
    }
}

/** The light of now. In tests and pictures another [LocalTideMinute] can be set. */
val LocalTideMinute = androidx.compose.runtime.staticCompositionLocalOf<Int?> { null }

@Composable
fun rememberTideMinute(): Int {
    val fixed = LocalTideMinute.current
    val minute by produceState(fixed ?: minuteOfDay(), fixed) {
        while (fixed == null) {
            delay(30_000)
            value = minuteOfDay()
        }
    }
    return minute
}

/**
 * The one look of every block: the sea rises over the app. While it may still be opened the app is seen over the water, otherwise the sky covers it.
 * What stands at the horizon is the reason, the height of the sun is the time that is left, and the colours are the time of the day.
 */
@Composable
fun BlockScreen(
    packageName: String,
    appName: String,
    reason: BlockReason,
    onClose: () -> Unit,
    closeProgress: () -> Float = { 0f },
    actions: @Composable ColumnScope.(TideLight) -> Unit = {}
) {
    val still = LocalReduceMotion.current
    val minute = rememberTideMinute()
    val light = remember(minute) { tideLight(minute) }
    val left = reason.timeLeft.coerceIn(0f, 1f)
    val shown = remember { Animatable(if (still) 1f else 0f) }
    val tide = remember { Animatable(if (still) 1f else 0f) }
    val sun = remember { Animatable(if (still) left else (left + 0.35f).coerceAtMost(1f)) }
    val rock = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(80)) }
    LaunchedEffect(Unit) { tide.animateTo(1f, tween(if (still) 0 else 420, easing = FastOutSlowInEasing)) }
    LaunchedEffect(left) { if (still) sun.snapTo(left) else sun.animateTo(left, tween(900, easing = FastOutSlowInEasing)) }
    LaunchedEffect(reason.scene) {
        if (!still && reason.scene == TideScene.BOAT) listOf(1.5f, -1.5f, 1f, 0f).forEach { rock.animateTo(it, tween(1_600)) }
    }

    val isWide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // Taps must never reach the blocked app behind.
    val screen = Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.pointerInput(Unit) { detectTapGestures { } }
    val isOpen = reason.scene == TideScene.OPEN

    @Composable
    fun Sky(free: Float, modifier: Modifier) = Box(
        modifier.clipToBounds().drawBehind {
            drawTideSky(light, minute, isOpen, free)
            if (isOpen) drawTideSun(light, sun.value)
        }
    )

    /** The water, with what stands at its edge. It gets the room it needs for the buttons, the sky gets the rest: the way out is never squeezed. */
    fun Modifier.sea(buttons: Dp, room: () -> Float) = drawBehind {
        drawTideSea(light)
        if (isOpen) drawTideGlitter(light, sun.value) else drawTideScene(reason.scene, light, room(), depth = size.height - buttons.toPx(), rock.value)
    }

    @Composable
    fun Buttons() = Column(Modifier.fillMaxWidth().widthIn(max = 520.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        actions(light)
        CloseButton(light, closeProgress, onClose)
    }

    if (isWide) {
        Row(screen) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                var skyHeight by remember { mutableFloatStateOf(0f) }
                Sky(0f, Modifier.fillMaxWidth().weight(1.6f).onSizeChanged { skyHeight = it.height.toFloat() })
                Box(Modifier.fillMaxWidth().weight(1f).sea(buttons = 20.dp) { skyHeight * 0.9f })
            }
            Column(
                Modifier.weight(1.3f).fillMaxHeight().background(light.near).navigationBarsPadding().displayCutoutPadding().padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // The words can be moved, the way out always stays in sight.
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Words(packageName, appName, reason, light.onSea, icon = 40.dp, title = 26.sp)
                }
                Spacer(Modifier.height(12.dp))
                Buttons()
            }
        }
        return
    }

    BoxWithConstraints(screen) {
        val full = maxHeight
        val isTight = full / LocalConfiguration.current.fontScale < 600.dp
        var skyHeight by remember { mutableFloatStateOf(0f) }
        var wordsHeight by remember { mutableFloatStateOf(0f) }
        Column(Modifier.fillMaxSize().graphicsLayer { if (isOpen) translationY = (1f - tide.value) * size.height * 0.3f }) {
            Box(Modifier.weight(1f).fillMaxWidth().onSizeChanged { skyHeight = it.height.toFloat() }, contentAlignment = Alignment.TopCenter) {
                Sky(if (isOpen) 0f else wordsHeight, Modifier.fillMaxSize())
                if (!isOpen) {
                    Column(
                        Modifier.onSizeChanged { wordsHeight = it.height.toFloat() }.verticalScroll(rememberScrollState()).statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) { Words(packageName, appName, reason, light.onSky, icon = if (isTight) 48.dp else 72.dp, title = if (isTight) 28.sp else 38.sp) }
                }
            }
            Column(
                Modifier.fillMaxWidth().heightIn(min = full * (if (isOpen) 0.5f else 0.36f), max = if (isOpen) full * 0.85f else full).sea(buttons = 190.dp) { skyHeight - wordsHeight },
                verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (isOpen) {
                    Column(
                        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = if (isTight) 48.dp else 62.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) { Words(packageName, appName, reason, light.onSea, icon = if (isTight) 36.dp else 56.dp, title = if (isTight) 24.sp else 32.sp) }
                }
                else Spacer(Modifier.height(if (isTight) 12.dp else 40.dp))
                Box(Modifier.navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp)) { Buttons() }
            }
        }
    }
}

@Composable
private fun ColumnScope.Words(packageName: String, appName: String, reason: BlockReason, ink: Color, icon: Dp, title: TextUnit) {
    AppIcon(packageName, Modifier.size(icon))
    Text(
        appName, Modifier.padding(top = 8.dp), color = ink, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium,
        textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis
    )
    Text(
        reason.title, Modifier.padding(top = 6.dp), color = ink, fontSize = title, lineHeight = title * 1.12f, letterSpacing = title * -0.02f, fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis
    )
    Text(reason.body, Modifier.padding(top = 6.dp), color = ink, fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    reason.opens?.takeIf { !reason.isBlocked }?.let { (used, most) -> Opens(used, most, ink) }
}

/** One dot for every time the app may be opened; the full ones are used. */
@Composable
private fun Opens(used: Int, most: Int, ink: Color) {
    if (most !in 2..99) return
    Row(
        Modifier.padding(top = 10.dp).clearAndSetSemantics { contentDescription = "Opened $used of $most times" },
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        if (most <= 8) repeat(most) { Box(Modifier.size(9.dp).clip(CircleShape).then(if (it < used) Modifier.background(ink) else Modifier.border(1.5.dp, ink, CircleShape))) }
        Text("opened $used of $most", color = ink, fontSize = 14.sp, modifier = Modifier.padding(start = 2.dp))
    }
}

@Composable
private fun CloseButton(light: TideLight, progress: () -> Float, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 66.dp)
            .clip(CircleShape)
            .background(light.button)
            // Fills up while the app is about to close by itself.
            .drawBehind { drawRect(light.onButton.copy(alpha = 0.16f), size = Size(size.width * progress(), size.height)) }
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("Close", color = light.onButton, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun QuietButton(label: String, light: TideLight, onClick: () -> Unit) {
    Box(
        Modifier.padding(bottom = 8.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).heightIn(min = 52.dp).padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = light.onSea, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline) }
}

@Composable
fun TideNote(text: String, light: TideLight) {
    Text(text, Modifier.padding(bottom = 18.dp), color = light.onSea, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
}

/** Minutes to open the app for, all in one bar of glass. With [waitMillis] it fills up first and can be tapped once it is full. */
@Composable
fun MinuteBar(label: String, minutes: List<Int>, light: TideLight, waitMillis: Long = 0L, onPick: (Int) -> Unit) {
    val ready = remember(waitMillis) { Animatable(0f) }
    LaunchedEffect(waitMillis) { ready.fillIn(waitMillis.coerceAtLeast(SETTLE_MILLIS)) }
    val isReady = ready.value >= 1f
    val isLarge = LocalConfiguration.current.fontScale > 1.25f
    Column(Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.9f, stiffness = 500f)).padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, Modifier.padding(bottom = 8.dp), color = light.onSea, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        val shape = if (isLarge) RoundedCornerShape(28.dp) else CircleShape
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 60.dp).clip(shape).background(light.glass)
                .drawBehind { if (waitMillis > 0L && ready.value < 1f) drawRect(light.onSea.copy(alpha = 0.14f), size = Size(size.width * ready.value, size.height)) }
                .border(1.dp, light.onSea.copy(alpha = 0.22f), shape),
            verticalAlignment = Alignment.CenterVertically
        ) {
            minutes.forEachIndexed { index, value ->
                if (index > 0) Box(Modifier.size(1.5.dp, 28.dp).background(light.onSea.copy(alpha = 0.25f)))
                Box(
                    Modifier.weight(1f).fillMaxHeight().heightIn(min = 60.dp).clickable(enabled = isReady, role = Role.Button) { onPick(value) },
                    contentAlignment = Alignment.Center
                ) {
                    val alpha = if (isReady || waitMillis == 0L) 1f else 0.6f
                    Text(
                        if (isLarge) "$value\nmin" else "$value min", color = light.onSea.copy(alpha = alpha), fontSize = 18.sp, lineHeight = 21.sp,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2
                    )
                }
            }
        }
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
