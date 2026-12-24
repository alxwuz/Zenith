package com.etrisad.zenith.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.util.readableTime
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** A running Pomodoro, as the always-on screen shows it. */
data class AodPomodoro(
    val remainingMillis: Long,
    val totalMillis: Long,
    val isBreak: Boolean,
    val isLongBreak: Boolean,
    val isPaused: Boolean,
    val session: Int,
    val sessions: Int
)

data class AodState(
    val now: Long,
    val dayStartHour: Int = 0,
    /** Phone time per hour of the day, starting with the hour the day starts in. */
    val hours: List<Long> = emptyList(),
    val totalToday: Long? = null,
    /** The daily target in millis, 0 without one. */
    val target: Long = 0L,
    /** What closes apps next, like "Homework at 16:00". */
    val next: String? = null,
    val batteryPercent: Int? = null,
    val isCharging: Boolean = false,
    val pomodoro: AodPomodoro? = null
)

private val Bright = Color(0xFFEAF2F0)
private val Clear = Color(0xFFD5E4E2)
private val Quiet = Color(0xFF86AEAC)
private val Faint = Color(0xFF5F8A8B)
private val Waterline = Color(0xFF2F7074)
private val Coming = Color(0xFF24575B)
private val Sun = Color(0xFFF2AE22)
private val SunDeep = Color(0xFF815C12)
private val Moon = Color(0xFFE6D9A8)
private val MoonDeep = Color(0xFF6E6748)
private val Crater = Color(0xFFC9BB86)
private const val HOUR = 3_600_000f

/** One stroke of light on the water. [width] is a part of the widest one. */
private data class Light(val width: Float, val color: Color)

/**
 * The always-on screen: the sun of Home on pure black, so an OLED screen lights only a few lines.
 * It sinks as the daily target or the focus is used up, and its light on the water is the day: one stroke for every hour, the newest on top.
 * In a Pomodoro the strokes are the sessions. A break and the night have a moon.
 */
@Composable
fun AodFace(state: AodState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val is24 = android.text.format.DateFormat.is24HourFormat(context)
    val timeFormat = android.text.format.DateFormat.getTimeFormat(context)
    val clock = remember(state.now / 60_000L, is24) { SimpleDateFormat(if (is24) "HH:mm" else "h:mm", locale).format(Date(state.now)) }
    val date = remember(state.now / 60_000L, locale) {
        SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale).format(Date(state.now))
    }
    val hour = remember(state.now / 60_000L) { Calendar.getInstance().apply { timeInMillis = state.now }.get(Calendar.HOUR_OF_DAY) }
    val pomodoro = state.pomodoro
    val isMoon = pomodoro?.isBreak ?: (hour >= 20 || hour < 6)
    val body = if (isMoon) Moon else Sun
    val deep = if (isMoon) MoonDeep else SunDeep

    // How much of the sun is over the water, 0 to 1.
    val left = if (pomodoro != null) {
        val share = (pomodoro.remainingMillis.toFloat() / pomodoro.totalMillis.coerceAtLeast(1L)).coerceIn(0f, 1f)
        // The moon of a break comes up while the sun of a focus goes down.
        if (pomodoro.isBreak) 1f - share else share
    } else 1f - ((state.totalToday ?: 0L) / (if (state.target > 0L) state.target.toFloat() else 4 * HOUR)).coerceIn(0f, 0.9f) // Like on Home it never quite goes.

    val lights = if (pomodoro != null) {
        val count = pomodoro.sessions.coerceIn(1, 8)
        List(count) { index ->
            Light(
                0.77f - 0.5f * index / count,
                when {
                    index == pomodoro.session - 1 -> body
                    index < pomodoro.session - 1 -> deep
                    else -> Coming
                }
            )
        }
    } else {
        val used = state.hours.filterIndexed { index, millis -> millis >= 60_000L && index <= (hour - state.dayStartHour + 24) % 24 }.takeLast(8).reversed()
        used.mapIndexed { index, millis -> Light((millis / HOUR).coerceIn(0.05f, 1f), lerp(body, deep, if (used.size < 2) 0f else index / 7f)) }
    }

    val first: String
    val second: String
    val third: AnnotatedString
    val fourth: String?
    if (pomodoro == null) {
        first = clock
        second = date
        third = buildAnnotatedString {
            state.totalToday?.takeIf { it >= 60_000L }?.let {
                append(readableTime(it))
                if (state.target > 0L) withStyle(SpanStyle(color = Faint)) { append(" of ${readableTime(state.target)}") }
            }
        }
        fourth = state.next
    } else {
        val seconds = (pomodoro.remainingMillis.coerceAtLeast(0L) + 999L) / 1_000L
        first = String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60)
        val until = "until ${timeFormat.format(Date(state.now + pomodoro.remainingMillis))}"
        second = when {
            pomodoro.isPaused -> "Paused"
            pomodoro.isLongBreak -> "Long break $until"
            pomodoro.isBreak -> "Break $until"
            else -> "Focus $until"
        }
        third = buildAnnotatedString {
            append("Session ${pomodoro.session}")
            withStyle(SpanStyle(color = Faint)) { append(" of ${pomodoro.sessions}") }
        }
        fourth = clock
    }

    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black)) {
        val isWide = maxWidth > maxHeight
        // On its side the words stand left and the sun right.
        val part = if (isWide) maxWidth / 2 else maxWidth
        val unit = if (isWide) minOf(maxHeight / 520, part / 400) else minOf(maxHeight / 860, maxWidth / 400)
        Water(
            left, lights, body, isMoon, isFaded = pomodoro?.isPaused == true, unit,
            Modifier.offset(x = if (isWide) part else 0.dp).width(part), horizon = if (isWide) maxHeight * 0.52f else maxHeight * 0.572f
        )
        val top = if (isWide) maxHeight * 0.16f else maxHeight * 0.155f
        Line(AnnotatedString(first), unit * (if (first.length > 5) 96f else 118f), if (pomodoro?.isPaused == true) Quiet else Bright, part, top, FontWeight.Light)
        Line(AnnotatedString(second), unit * 20f, Quiet, part, top + unit * 138f)
        Line(third, unit * 26f, Clear, part, if (isWide) top + unit * 218f else maxHeight * 0.808f)
        if (fourth != null) Line(AnnotatedString(fourth), unit * (if (pomodoro == null) 18f else 22f), Quiet, part, if (isWide) top + unit * 262f else maxHeight * 0.87f)
        state.batteryPercent?.let {
            Line(AnnotatedString(if (state.isCharging) "Charging, $it %" else "$it %"), unit * 14f, Faint, part, if (isWide) top + unit * 312f else maxHeight * 0.938f)
        }
    }
}

/** The horizon, what is left of the sun over it, and its light on the water. */
@Composable
private fun Water(left: Float, lights: List<Light>, body: Color, isMoon: Boolean, isFaded: Boolean, unit: Dp, modifier: Modifier, horizon: Dp) {
    val still = LocalReduceMotion.current
    val rise = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(if (still) 0 else 1_400, easing = FastOutSlowInEasing)) }
    val height by animateFloatAsState(left, tween(if (still) 0 else 900), label = "sun")
    val strength = if (isFaded) 0.5f else 1f
    Canvas(modifier.fillMaxSize()) {
        val u = unit.toPx()
        val y = horizon.toPx()
        val middle = size.width / 2
        val radius = 100 * u
        drawLine(Waterline, Offset(middle - 172 * u, y), Offset(middle + 172 * u, y), 1.5f * u, StrokeCap.Round)
        clipRect(bottom = y - 5 * u) {
            val center = Offset(middle, y + radius - 2 * radius * height * rise.value)
            drawCircle(body, radius, center, alpha = strength)
            if (isMoon) listOf(Triple(-0.38f, -0.45f, 0.13f), Triple(0.30f, -0.62f, 0.08f), Triple(0.48f, -0.20f, 0.11f), Triple(-0.05f, 0.25f, 0.18f)).forEach { (x, down, r) ->
                drawCircle(Crater, radius * r, center + Offset(radius * x, radius * down), alpha = strength)
            }
        }
        var at = y + 17 * u
        lights.forEachIndexed { index, light ->
            val thick = (5f + 3f * index / 7f) * u
            val wide = (240 * u * light.width * rise.value).coerceAtLeast(thick)
            // A little to the side now and then, like light on moving water.
            val aside = listOf(0f, -3f, 4f, -5f, 6f, -5f, 5f, -3f)[index % 8] * u
            drawRoundRect(light.color, Offset(middle + aside - wide / 2, at - thick / 2), Size(wide, thick), CornerRadius(thick / 2), alpha = strength)
            at += (15f + 1.8f * index) * u
        }
    }
}

/** Sized in dp: a larger system font would push the lines into each other. */
@Composable
private fun Line(text: AnnotatedString, size: Dp, color: Color, width: Dp, top: Dp, weight: FontWeight = FontWeight.Normal) {
    val fontSize = with(LocalDensity.current) { size.toSp() }
    Box(Modifier.offset(y = top).width(width)) {
        Text(
            text, Modifier.width(width), color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            style = TextStyle(fontSize = fontSize, lineHeight = fontSize * 1.16f, fontWeight = weight, letterSpacing = fontSize * (if (size > 40.dp) -0.025f else 0f), fontFeatureSettings = "tnum")
        )
    }
}
