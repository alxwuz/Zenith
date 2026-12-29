package com.etrisad.zenith.ui.components.overlay

import com.etrisad.zenith.ui.components.focus.TimeLeftBar
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ColorFilter
import android.content.res.Configuration
import android.os.SystemClock
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.etrisad.zenith.ui.components.AppIcon
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay

/** Emergency minutes load too, so they are never a reflex. */
const val EMERGENCY_WAIT_MILLIS = 5000L

/** A tap that was meant for the app must not land on the minutes that just came up. */
private const val SETTLE_MILLIS = 500L

/** Runs from 0 to 1 in real time. A normal animation is skipped when the phone's animations are off, and the wait with it. */
internal suspend fun Animatable<Float, AnimationVector1D>.fillIn(millis: Long) {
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
 * The one look of every block: sky and sea over the whole screen, with the app on a boat.
 * [loading] is how far a wait for minutes is: the app sails over the screen with it.
 * What stands at the horizon is the reason, the height of the sun is the time that is left, and the colours are the time of the day.
 */
@Composable
fun BlockScreen(
    packageName: String,
    appName: String,
    reason: BlockReason,
    onClose: () -> Unit,
    closeProgress: () -> Float = { 0f },
    loading: () -> Float = { 0f },
    actions: @Composable ColumnScope.(TideLight) -> Unit = {}
) {
    val still = LocalReduceMotion.current
    val minute = rememberTideMinute()
    val light = remember(minute, reason.scene) { tideLight(minute).let { if (reason.scene == TideScene.SUNK) it.sober() else it } }
    val left = reason.timeLeft.coerceIn(0f, 1f)
    val shown = remember { Animatable(if (still) 1f else 0f) }
    val tide = remember { Animatable(if (still) 1f else 0f) }
    val sun = remember { Animatable(if (still) left else (left + 0.35f).coerceAtMost(1f)) }
    val sail = { if (still) 0f else loading() }
    val waves = rememberDrift()
    // The sea moves on under a boat that sails.
    val drift = { waves() + sail() }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(80)) }
    LaunchedEffect(Unit) { tide.animateTo(1f, tween(if (still) 0 else 420, easing = FastOutSlowInEasing)) }
    LaunchedEffect(left) { if (still) sun.snapTo(left) else sun.animateTo(left, tween(900, easing = FastOutSlowInEasing)) }

    val isWide = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // Taps must never reach the blocked app behind.
    val screen = Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }.pointerInput(Unit) { detectTapGestures { } }

    @Composable
    fun Buttons() = Column(Modifier.fillMaxWidth().widthIn(max = 520.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        actions(light)
        CloseButton(light, closeProgress, onClose)
    }

    if (isWide) {
        Row(screen) {
            Column(Modifier.weight(1f).fillMaxHeight()) {
                var place by remember { mutableStateOf<TidePlace?>(null) }
                TideAir(packageName, reason, light, minute, { sun.value }, drift, sail, free = 0f, Modifier.fillMaxWidth().weight(1.9f)) { place = it }
                Box(Modifier.fillMaxWidth().weight(1f).drawBehind { place?.let { drawTideSea(light, it, sun.value, drift(), sail()) } })
            }
            Column(
                Modifier.weight(1.3f).fillMaxHeight().background(light.near).navigationBarsPadding().displayCutoutPadding().padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // The words can be moved, the way out always stays in sight.
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    Title(reason.title, light.onSea, 28.sp)
                    reason.bar?.let { TimeLeft(it, light.onSea, Modifier.padding(top = 10.dp, bottom = 8.dp)) }
                    Words(appName, reason, light, body = 18.sp)
                }
                Spacer(Modifier.height(16.dp))
                Buttons()
            }
        }
        return
    }

    // The sky is there at once, so nothing of the app is seen; only the picture rises.
    BoxWithConstraints(screen.background(light.top)) {
        val full = maxHeight
        val isTight = full / LocalConfiguration.current.fontScale < 600.dp
        var place by remember { mutableStateOf<TidePlace?>(null) }
        var titleHeight by remember { mutableFloatStateOf(0f) }
        Column(Modifier.fillMaxSize().graphicsLayer { translationY = (1f - tide.value) * size.height * 0.08f }) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                TideAir(packageName, reason, light, minute, { sun.value }, drift, sail, free = titleHeight, Modifier.fillMaxSize()) { place = it }
                Box(
                    Modifier.onSizeChanged { titleHeight = it.height.toFloat() }.verticalScroll(rememberScrollState()).statusBarsPadding()
                        .padding(start = 24.dp, end = 24.dp, top = if (isTight) 16.dp else 48.dp, bottom = 12.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Title(reason.title, light.onSky, if (isTight) 30.sp else 40.sp)
                        reason.bar?.let { TimeLeft(it, light.onSky, Modifier.padding(top = if (isTight) 8.dp else 18.dp), isTight) }
                    }
                }
            }
            // The water gets the room it needs for the words and buttons, the sky gets the rest: the way out is never squeezed.
            Column(
                Modifier.fillMaxWidth().heightIn(min = full * 0.44f, max = full * 0.88f)
                    .drawBehind { place?.let { drawTideSea(light, it, sun.value, drift(), sail()) } },
                verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(start = 24.dp, end = 24.dp, top = if (isTight) 50.dp else 62.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { Words(appName, reason, light, body = if (isTight) 20.sp else 24.sp) }
                Box(Modifier.navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 24.dp)) { Buttons() }
            }
        }
    }
}

/** The waves go by once, slowly, and then the picture stands still. */
@Composable
fun rememberDrift(): () -> Float {
    val still = LocalReduceMotion.current
    val drift = remember { Animatable(0f) }
    LaunchedEffect(Unit) { if (!still) drift.animateTo(1f, tween(10_000, easing = LinearOutSlowInEasing)) }
    return { drift.value }
}

/** Everything over the water: the sky, the sun or the lighthouse, and the app itself. [free] is where the title ends. */
@Composable
fun TideAir(
    packageName: String, reason: BlockReason, light: TideLight, minute: Int, sun: () -> Float, drift: () -> Float, sail: () -> Float, free: Float, modifier: Modifier, isSheet: Boolean = false, onPlace: (TidePlace) -> Unit
) = BoxWithConstraints(modifier) {
    val room = with(LocalDensity.current) { maxHeight - free.toDp() }
    val place = remember(reason.scene, reason.passed, maxWidth, room) { TidePlace(reason.scene, reason.passed, maxWidth.value, room.value, isSheet) }
    SideEffect { onPlace(place) }
    Box(
        Modifier.fillMaxSize().clipToBounds().drawBehind {
            drawTideSky(light, minute, place, free)
            drawTideBack(light, place, sun(), drift())
        }
    )
    BoatIcon(
        packageName, isGrey = reason.scene == TideScene.SUNK,
        Modifier.align(Alignment.BottomStart).offset(y = -place.iconLift.dp).size(place.icon.dp).graphicsLayer {
            translationX = (place.boatX(sail()) - place.icon / 2).dp.toPx()
            translationY = bob(drift()).dp.toPx()
        }
    )
}

/** The app must stand on its boat from the very first picture on, so its icon is not loaded in the background like everywhere else. */
@Composable
private fun BoatIcon(packageName: String, isGrey: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val icon = remember(packageName) {
        try {
            context.packageManager.getApplicationIcon(packageName).toBitmap(ICON_PIXELS, ICON_PIXELS).asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
    if (icon != null) Image(icon, contentDescription = null, modifier, colorFilter = if (isGrey) GREY else null) else AppIcon(packageName, modifier)
}

private const val ICON_PIXELS = 384
private val GREY = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.15f) })

@Composable
private fun Title(text: String, ink: Color, size: TextUnit) = Text(
    text, color = ink, fontSize = size, lineHeight = size * 1.12f, letterSpacing = size * -0.02f, fontWeight = FontWeight.Bold,
    textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis
)

/** How much is left, as a bar with its numbers. */
@Composable
private fun TimeLeft(bar: TimeBar, ink: Color, modifier: Modifier, isTight: Boolean = false) = Column(modifier.widthIn(max = 420.dp).semantics(mergeDescendants = true) {}) {
    TimeLeftBar(bar.left, height = 14.dp, color = ink, track = ink.copy(alpha = 0.18f), mark = bar.pace?.left, markColor = ink)
    // On a small screen with large letters these two stay on one line, or they would cover the app.
    val size = 15.sp / if (isTight) LocalConfiguration.current.fontScale.coerceAtLeast(1f) else 1f
    val lines = if (isTight) 1 else 2
    Row(Modifier.fillMaxWidth().padding(top = if (isTight) 5.dp else 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(bar.start, Modifier.weight(1f), color = ink, fontSize = size, lineHeight = size * 1.27f, maxLines = lines, fontWeight = FontWeight.Medium)
        if (bar.end.isNotEmpty()) Text(bar.end, color = ink, fontSize = size, lineHeight = size * 1.27f, maxLines = lines, fontWeight = FontWeight.Medium, textAlign = TextAlign.End)
    }
    // On a small screen the mark on the bar is enough.
    if (bar.pace != null && !isTight) Text(bar.pace.line, Modifier.fillMaxWidth().padding(top = 2.dp), color = ink, fontSize = size, lineHeight = size * 1.27f, fontWeight = FontWeight.Bold)
}

/** Whose turn it is and when it opens again. */
@Composable
private fun Words(appName: String, reason: BlockReason, light: TideLight, body: TextUnit) {
    val ink = light.onSea
    Text(appName, Modifier.padding(top = 2.dp), color = ink, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
    Text(reason.alert ?: reason.body, Modifier.padding(top = 4.dp), color = if (reason.alert != null) light.alert else ink, fontSize = body, lineHeight = body * 1.2f, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    val note = if (reason.alert != null) reason.body else reason.opens?.takeIf { !reason.isBlocked && it.second in 2..99 && reason.bar?.end != "" }?.let { (used, most) -> openedLine(used, most) }
    if (note != null) Text(note, Modifier.padding(top = 6.dp), color = ink, fontSize = 16.sp, lineHeight = 21.sp, textAlign = TextAlign.Center)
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

/**
 * Minutes to open the app for, all in one bar of glass. With [waitMillis] it fills up first and can be tapped once it is full.
 * With [steps] the choices load one after the other instead, and each can be tapped as soon as the bar has filled its part.
 * [steps] is how many there were at the start: when time runs out meanwhile there can be fewer, and what has loaded stays loaded.
 */
@Composable
fun MinuteBar(label: String, minutes: List<Int>, light: TideLight, waitMillis: Long = 0L, ready: Animatable<Float, AnimationVector1D> = remember { Animatable(0f) }, steps: Int = 0, onPick: (Int) -> Unit) {
    LaunchedEffect(waitMillis) { ready.fillIn(waitMillis.coerceAtLeast(SETTLE_MILLIS)) }
    // How much of the bar is filled, 0 to 1.
    val filled = { if (steps > 0) (ready.value * steps / minutes.size).coerceAtMost(1f) else ready.value }
    val loaded by remember(ready, steps, minutes) { derivedStateOf { if (ready.value >= 1f) minutes.size else if (steps > 0) (ready.value * steps).toInt() else 0 } }
    // Nothing jumps: the filled part fades away once all are there, and a choice lights up softly.
    val fill by animateFloatAsState(if (loaded < minutes.size) 1f else 0f, tween(250), label = "fill")
    val isLarge = LocalConfiguration.current.fontScale > 1.25f
    Column(Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.9f, stiffness = 500f)).padding(bottom = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, Modifier.padding(bottom = 8.dp), color = light.onSea, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        val shape = if (isLarge) RoundedCornerShape(28.dp) else CircleShape
        Row(
            Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 60.dp).clip(shape).background(light.glass)
                .drawBehind { if (waitMillis > 0L) drawRect(light.onSea.copy(alpha = 0.14f * fill), size = Size(size.width * filled(), size.height)) }
                .border(1.dp, light.onSea.copy(alpha = 0.22f), shape),
            verticalAlignment = Alignment.CenterVertically
        ) {
            minutes.forEachIndexed { index, value ->
                val isReady = index < loaded
                if (index > 0) Box(Modifier.size(1.5.dp, 28.dp).background(light.onSea.copy(alpha = 0.25f)))
                Box(
                    Modifier.weight(1f).fillMaxHeight().heightIn(min = 60.dp).clickable(enabled = isReady, role = Role.Button) { onPick(value) },
                    contentAlignment = Alignment.Center
                ) {
                    val alpha by animateFloatAsState(if (isReady || waitMillis == 0L) 1f else 0.6f, tween(250), label = "ready")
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
