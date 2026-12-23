package com.etrisad.zenith.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.util.dayProgress
import com.etrisad.zenith.util.readableTime
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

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
    val batteryPercent: Int? = null,
    val isCharging: Boolean = false,
    val pomodoro: AodPomodoro? = null
)

private val White = Color(0xFFF4F6FC)
private val Soft = Color(0xFFB9C4DA)
private val Track = Color(0xFF2A3348)
private val Sun = Color(0xFFFFC043)
private val Moon = Color(0xFFDDE6FF)
private val Ray = Color(0xFF7FA6FF)
private const val ARC_SHAPE = 1.62f

/** The colours of a [SkyArc]. [ground] is what lies behind it. */
data class SkyArcColors(val sun: Color, val moon: Color, val ray: Color, val track: Color, val ground: Color)

private val AodColors = SkyArcColors(Sun, Moon, Ray, Track, Color.Black)

/**
 * The always-on screen: the same sun as on Home, drawn on pure black so an OLED screen lights only the lines.
 * Without a Pomodoro the sun shows the time of day; with one it crosses the sky once per focus, and a break has a moon.
 */
@Composable
fun AodFace(state: AodState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = android.text.format.DateFormat.getTimeFormat(context)
    val clock = remember(state.now / 60_000L) {
        // "4:38 PM" is too wide for the arc: the hours and minutes say enough there.
        SimpleDateFormat(if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm", locale).format(Date(state.now))
    }
    val date = remember(state.now / 60_000L, locale) {
        SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale).format(Date(state.now))
    }
    val pomodoro = state.pomodoro
    val isMoon = pomodoro?.isBreak == true

    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        val isLandscape = maxWidth > maxHeight
        val arcWidth = minOf(maxWidth * 0.94f, maxHeight * (if (isLandscape) 0.62f else 0.5f) * ARC_SHAPE, 460.dp)

        if (pomodoro != null && !isLandscape) {
            Column(Modifier.align(Alignment.TopCenter).padding(top = maxHeight * 0.13f), horizontalAlignment = Alignment.CenterHorizontally) {
                Line(clock, 34.dp, White, FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                Line(date, 16.dp, Soft)
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(arcWidth, arcWidth / ARC_SHAPE), contentAlignment = Alignment.BottomCenter) {
                SkyArc(
                    at = if (pomodoro == null) dayProgress(state.now, state.dayStartHour)
                    else 1f - (pomodoro.remainingMillis.toFloat() / pomodoro.totalMillis.coerceAtLeast(1L)).coerceIn(0f, 1f),
                    hours = if (pomodoro == null) state.hours else emptyList(),
                    isMoon = isMoon,
                    isFaded = pomodoro?.isPaused == true
                )
                Column(Modifier.padding(bottom = arcWidth * 0.075f), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (pomodoro == null) {
                        Line(clock, arcWidth * 0.205f, White, FontWeight.Normal)
                    } else {
                        val label = when {
                            pomodoro.isPaused -> "Paused"
                            pomodoro.isLongBreak -> "Long break"
                            pomodoro.isBreak -> "Break"
                            else -> "Focus"
                        }
                        Line(label, 17.dp, if (isMoon) Moon else Sun, FontWeight.Medium)
                        val seconds = (pomodoro.remainingMillis.coerceAtLeast(0L) + 999L) / 1_000L
                        val digits = arcWidth * (if (seconds >= 6_000L) 0.16f else 0.19f)
                        Line(String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60), digits, if (pomodoro.isPaused) Soft else White, FontWeight.Normal)
                    }
                }
            }
            Spacer(Modifier.height(if (isLandscape) 2.dp else 14.dp))
            if (pomodoro == null) {
                Line(date, 20.dp, White, FontWeight.Medium)
                state.totalToday?.takeIf { it >= 60_000L }?.let {
                    Spacer(Modifier.height(6.dp))
                    Line("${readableTime(it)} on your phone today", 16.dp, Soft)
                }
            } else {
                Line(
                    if (pomodoro.isPaused) "Session ${pomodoro.session} of ${pomodoro.sessions}"
                    else "Until ${timeFormat.format(Date(state.now + pomodoro.remainingMillis))}",
                    17.dp, Soft
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(pomodoro.sessions.coerceIn(1, 12)) { index ->
                        val isNow = index == pomodoro.session - 1
                        val color = when {
                            isNow -> if (isMoon) Moon else Sun
                            index < pomodoro.session - 1 -> Soft
                            else -> Track
                        }
                        Box(Modifier.size(if (isNow) 26.dp else 8.dp, 8.dp).clip(CircleShape).background(color))
                    }
                }
            }
        }

        state.batteryPercent?.let { percent ->
            Box(Modifier.align(if (isLandscape) Alignment.TopEnd else Alignment.BottomCenter).padding(horizontal = 32.dp, vertical = if (isLandscape) 24.dp else 64.dp)) {
                Line(if (state.isCharging) "Charging, $percent %" else "$percent %", 15.dp, Soft)
            }
        }
        if (isLandscape && pomodoro != null) {
            Box(Modifier.align(Alignment.TopStart).padding(horizontal = 32.dp, vertical = 24.dp)) { Line(clock, 22.dp, White, FontWeight.Medium) }
        }
    }
}

/** Sized in dp: a larger system font would push the time out of the arc. */
@Composable
private fun Line(text: String, size: Dp, color: Color, weight: FontWeight = FontWeight.Normal) {
    val fontSize = with(LocalDensity.current) { size.toSp() }
    Text(
        text, color = color, maxLines = 1, softWrap = false,
        style = TextStyle(fontSize = fontSize, lineHeight = fontSize * 1.16f, fontWeight = weight, letterSpacing = fontSize * (if (size > 40.dp) -0.03f else 0f), fontFeatureSettings = "tnum")
    )
}

/** The way of the sun or the moon over the sky, [at] 0 to 1, with a ray for each hour of phone time in [hours]. */
@Composable
internal fun SkyArc(at: Float, hours: List<Long>, isMoon: Boolean, isFaded: Boolean, colors: SkyArcColors = AodColors) {
    val still = LocalReduceMotion.current
    val rise = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(if (still) 0 else 1_400, easing = FastOutSlowInEasing)) }
    val smoothAt by animateFloatAsState(at, tween(if (still) 0 else 900), label = "sun")
    val body = if (isMoon) colors.moon else colors.sun

    Canvas(Modifier.fillMaxSize().graphicsLayer { if (isFaded) compositingStrategy = CompositingStrategy.Offscreen; alpha = if (isFaded) 0.5f else 1f }) {
        val radius = size.width * 0.365f
        val center = Offset(size.width / 2, size.height * 0.88f)
        fun point(day: Float, distance: Float): Offset {
            val angle = Math.PI * (1 - day)
            return Offset(center.x + (cos(angle) * distance).toFloat(), center.y - (sin(angle) * distance).toFloat())
        }
        val topLeft = Offset(center.x - radius, center.y - radius)
        val box = Size(radius * 2, radius * 2)
        val sunAt = smoothAt.coerceIn(0f, 1f) * rise.value
        val spot = point(sunAt, radius)
        val sunRadius = size.width * 0.034f

        // A soft shine around the sun, under everything else. Only on black: on a page it looks like a stain.
        val shine = sunRadius * 4.2f
        if (colors.ground == Color.Black) drawCircle(Brush.radialGradient(listOf(body.copy(alpha = 0.32f), body.copy(alpha = 0.09f), body.copy(alpha = 0f)), spot, shine), shine, spot)

        val line = Stroke(size.width * 0.0085f, cap = StrokeCap.Round)
        drawArc(colors.track, 180f, 180f, false, topLeft, box, style = line)
        drawArc(body, 180f, 180f * sunAt, false, topLeft, box, style = line)

        val foot = radius + size.width * 0.042f
        hours.forEachIndexed { index, used ->
            val middle = (index + 0.5f) / hours.size
            if (used >= 60_000L && middle <= sunAt + 0.5f / hours.size) {
                val length = size.width * 0.08f * (used / 3_600_000f).coerceIn(0.1f, 1f) * rise.value
                drawLine(colors.ray, point(middle, foot), point(middle, foot + length), size.width * 0.017f, StrokeCap.Round)
            } else {
                drawCircle(if (middle < sunAt) colors.ray else colors.track, size.width * 0.0048f, point(middle, foot))
            }
        }

        // On a plain ground a dark edge keeps the sun apart from its own path.
        if (colors.ground != Color.Transparent) drawCircle(colors.ground, sunRadius * 1.42f, spot)
        if (isMoon) {
            fun disc(middle: Offset, size: Float) = Path().apply { addOval(Rect(middle, size)) }
            val crescent = Path.combine(PathOperation.Difference, disc(spot, sunRadius * 1.25f), disc(spot + Offset(sunRadius * 0.62f, -sunRadius * 0.4f), sunRadius))
            drawPath(crescent, body)
        } else {
            drawCircle(body, sunRadius, spot)
        }
    }
}
