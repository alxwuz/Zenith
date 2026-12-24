package com.etrisad.zenith.ui.components.overlay

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import java.util.Calendar
import kotlin.random.Random

/** What stands at the sea tells why an app is closed. */
enum class TideScene {
    /** The app may still be opened: it is seen over the water, and the sun is as high as there is time left. */
    OPEN,

    /** The time is used up: the sun lies under water. */
    SUNK,

    /** Closed until a certain time. */
    LIGHTHOUSE,

    /** Bedtime. */
    BOAT
}

/** The light of one time of the day. The height of the sun never says how late it is, only these colours do. */
data class TideLight(
    val top: Color, val middle: Color, val horizon: Color,
    val far: Color, val near: Color,
    val sun: Color, val land: Color, val foam: Color, val sand: Color,
    /** 0 by day, 1 at night. */
    val dark: Float
) {
    val onSky: Color = readable(listOf(top, middle))
    val onSea: Color = readable(listOf(near, glass(near).compositeOver(near)))
    val onSand: Color = readable(listOf(sand))
    val button: Color = if (onSea == INK) Color(0xFF14525C) else lerp(Color(0xFFFBE3D5), Color(0xFFA9DDD6), ((dark - 0.35f) / 0.65f).coerceIn(0f, 1f))
    val onButton: Color = readable(listOf(button))

    /** See-through, so the bar takes the colour of the water. */
    val glass: Color get() = glass(near)
    val isMoon: Boolean get() = dark > 0.6f
}

private val INK = Color(0xFF0B2A33)
private val PAPER = Color(0xFFFFFFFF)

private fun glass(ground: Color) = if (ground.luminance() > 0.25f) Color.White.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.12f)

internal fun contrast(a: Color, b: Color): Float {
    val (low, high) = listOf(a.luminance(), b.luminance()).sorted()
    return (high + 0.05f) / (low + 0.05f)
}

/** Dark or white, whatever is easier to read on all of [grounds]. */
private fun readable(grounds: List<Color>): Color = listOf(INK, PAPER).maxBy { ink -> grounds.minOf { contrast(ink, it) } }

private fun light(top: Long, middle: Long, horizon: Long, far: Long, near: Long, sun: Long, land: Long, foam: Long, sand: Long, dark: Float) =
    TideLight(Color(top), Color(middle), Color(horizon), Color(far), Color(near), Color(sun), Color(land), Color(foam), Color(sand), dark)

private val NIGHT = light(0xFF111734, 0xFF1B2650, 0xFF2F4575, 0xFF1D4764, 0xFF0D333E, 0xFFF2D37C, 0xFF0A1129, 0xFFA9DDD6, 0xFF27304A, 1f)
private val DAWN = light(0xFF3B4078, 0xFF6B4F80, 0xFFF0A48C, 0xFF8A6E86, 0xFF24525F, 0xFFF9B04A, 0xFF39406A, 0xFFFFE0D0, 0xFF6B5A6E, 0.35f)
private val MORNING = light(0xFFC3DAE6, 0xFFE7E1E0, 0xFFFBD5BD, 0xFFDCC6BE, 0xFF8CC2C0, 0xFFF9B53C, 0xFF6F9AA0, 0xFFFFFFFF, 0xFFF3E2C6, 0f)
private val MIDDAY = light(0xFF8FCBE8, 0xFFBFE3EF, 0xFFE6F4F2, 0xFF62B3BD, 0xFF90C9C9, 0xFFF7B500, 0xFF3F8286, 0xFFFFFFFF, 0xFFF3E2C6, 0f)
private val AFTERNOON = light(0xFFA3CBE2, 0xFFDBE3DE, 0xFFFBE3BC, 0xFF6FB0B5, 0xFF8EC4C2, 0xFFF5AB14, 0xFF4A7F7F, 0xFFFFF8E8, 0xFFF3E2C6, 0f)
private val GOLDEN = light(0xFFB9BFDD, 0xFFF0CDBB, 0xFFFBC48C, 0xFFC79E92, 0xFF83B3B6, 0xFFF8A51E, 0xFF55707F, 0xFFFFF0DC, 0xFFF0D7B8, 0f)
private val EVENING = light(0xFF2E2C59, 0xFF5C3F6E, 0xFFE8805F, 0xFF7A5A70, 0xFF153F50, 0xFFFF9A2E, 0xFF2A2547, 0xFFFFC79A, 0xFF5A4660, 0.3f)
private val TWILIGHT = light(0xFF1D2047, 0xFF38305F, 0xFF7C5577, 0xFF41476A, 0xFF11394A, 0xFFF6BE5C, 0xFF181A3A, 0xFFD9CBC2, 0xFF3C3957, 0.7f)

/** By the minute of the day. Between two of them the colours change slowly. */
private val DAY = listOf(
    0 to NIGHT, 330 to NIGHT, 385 to DAWN, 405 to DAWN, 435 to MORNING, 540 to MORNING, 720 to MIDDAY, 870 to MIDDAY, 980 to AFTERNOON,
    1040 to AFTERNOON, 1080 to GOLDEN, 1100 to GOLDEN, 1125 to EVENING, 1200 to EVENING, 1260 to TWILIGHT, 1335 to NIGHT, 1440 to NIGHT
)

fun tideLight(minuteOfDay: Int): TideLight {
    val minute = minuteOfDay.coerceIn(0, 1439)
    val next = DAY.indexOfFirst { it.first > minute }
    val (from, a) = DAY[next - 1]
    val (to, b) = DAY[next]
    if (a === b) return a
    // Light and dark text change places in the middle; so do the colours, quickly, or the text would stand on a muddy grey.
    val even = (minute - from).toFloat() / (to - from)
    val t = if ((a.dark == 0f) != (b.dark == 0f)) if (even < 0.5f) even * 0.2f else 1f - (1f - even) * 0.2f else even
    return TideLight(
        lerp(a.top, b.top, t), lerp(a.middle, b.middle, t), lerp(a.horizon, b.horizon, t), lerp(a.far, b.far, t), lerp(a.near, b.near, t),
        lerp(a.sun, b.sun, t), lerp(a.land, b.land, t), lerp(a.foam, b.foam, t), lerp(a.sand, b.sand, t), a.dark + (b.dark - a.dark) * t
    )
}

fun minuteOfDay(): Int = Calendar.getInstance().run { get(Calendar.HOUR_OF_DAY) * 60 + get(Calendar.MINUTE) }

/** How much something belongs to this time: it comes and goes within 40 minutes. */
private fun presence(minute: Int, from: Int, to: Int): Float {
    val length = (to - from + 1440) % 1440
    val since = (minute - from + 1440) % 1440
    if (since > length) return 0f
    return (minOf(since, length - since) / 40f).coerceIn(0f, 1f)
}

private fun path(data: String): Path = PathParser().parsePathString(data).toPath()
private val HEADLAND by lazy { path("M0 0V-17C22 -27 40 -30 58 -22C76 -13 92 -9 128 0Z") }
private val CLOUD by lazy { path("M0 24a12 12 0 0 1 14 -12a20 20 0 0 1 37 -4a15 15 0 0 1 23 9a9 9 0 0 1 4 16H6A10 10 0 0 1 0 24z") }
private val GULL by lazy { path("M-9 0q5 -6 9 0q4 -6 9 0") }
private val ROCK by lazy { path("M-62 10C-44 -18 -22 -24 0 -22C30 -26 48 -10 66 10Z") }
private val TOWER by lazy { path("M-21 -20L-13 -128H13L21 -20Z") }
private val STRIPES by lazy { path("M-19 -46L-17.2 -70H17.2L19 -46ZM-15.6 -92L-13.9 -115H13.9L15.6 -92Z") }
private val ROOF by lazy { path("M-15 -153L0 -170L15 -153Z") }
private val STAYS by lazy { path("M-4 -132L-66 -20M-4 -132L72 -24") }
private val SAIL by lazy { path("M-5 -44C14 -50 38 -48 56 -40C40 -34 12 -33 -5 -35Z") }
private val HULL by lazy { path("M-78 -20H82C70 6 48 14 0 14C-46 14 -66 4 -78 -20Z") }

/** Draws in dp round the point ([x], [y]). */
private inline fun DrawScope.at(x: Float, y: Float, scale: Float = 1f, turn: Float = 0f, crossinline draw: DrawScope.() -> Unit) {
    val unit = 1.dp.toPx() * scale
    withTransform({
        translate(x, y)
        if (turn != 0f) rotate(turn, Offset.Zero)
        scale(unit, unit, Offset.Zero)
    }) { draw() }
}

private fun DrawScope.bar(color: Color, x: Float, y: Float, width: Float, height: Float, alpha: Float = 1f, corner: Float = height / 2) =
    drawRoundRect(color, Offset(x, y), Size(width, height), CornerRadius(corner), alpha = alpha)

private fun wisp(width: Float, height: Float) = Path().apply {
    cubicTo(width * 0.25f, -height * 0.4f, width * 0.42f, -height * 1.5f, width * 0.62f, -height)
    cubicTo(width * 0.72f, -height * 0.6f, width * 0.88f, -height * 0.3f, width, 0f)
    quadraticTo(width * 0.5f, height * 0.35f, 0f, 0f)
    close()
}

private class Star(val x: Float, val y: Float, val size: Float, val alpha: Float)

private val STARS = Random(11).run { List(46) { Star(nextFloat(), nextFloat(), 0.8f + nextFloat() * 0.9f, 0.4f + nextFloat() * 0.5f) } }

/**
 * The sky, with the horizon at the lower edge. With [isAppSeen] only the last part over the water is painted.
 * Nothing of the hour is drawn above [free], where the words stand.
 */
fun DrawScope.drawTideSky(light: TideLight, minute: Int, isAppSeen: Boolean, free: Float) {
    val u = 1.dp.toPx()
    val horizon = size.height
    if (isAppSeen) {
        val glow = minOf(210 * u, horizon)
        drawRect(
            Brush.verticalGradient(
                0f to light.top.copy(alpha = 0f), 0.4f to light.top.copy(alpha = 0.62f), 0.72f to light.middle.copy(alpha = 0.95f), 1f to light.horizon,
                startY = horizon - glow, endY = horizon
            ),
            Offset(0f, horizon - glow), Size(size.width, glow)
        )
    } else drawRect(Brush.verticalGradient(0f to light.top, 0.6f to light.middle, 1f to light.horizon, endY = horizon))

    // Distances to the horizon in dp; what would touch the words is left out.
    fun fits(up: Float) = horizon - up * u > free
    fun x(of400: Float) = size.width * of400 / 400f
    fun gull(x: Float, up: Float, scale: Float, alpha: Float) {
        if (fits(up + 8)) at(x(x), horizon - up * u, scale) { drawPath(GULL, lerp(light.land, light.foam, if (light.dark > 0f) 0.8f else 0f), alpha, Stroke(2f / scale, cap = StrokeCap.Round)) }
    }
    fun streak(x: Float, up: Float, width: Float, height: Float, color: Color, alpha: Float) {
        if (fits(up + height * 1.5f)) at(x(x), horizon - up * u) { drawPath(wisp(width * this@drawTideSky.size.width / 400f / u, height), color, alpha) }
    }

    val stars = presence(minute, 1210, 360)
    if (stars > 0f) STARS.forEach { star ->
        val y = (if (isAppSeen) horizon - 190 * u else 14 * u).let { it + star.y * (horizon - 26 * u - it) }
        val isBesideTheWords = star.x < 0.09f || star.x > 0.91f
        if (y > free || isBesideTheWords) drawCircle(Color(0xFFE8EFFF), star.size * u, Offset(star.x * size.width, y), alpha = star.alpha * stars)
    }
    presence(minute, 345, 640).takeIf { it > 0f }?.let {
        streak(206f, 50f, 210f, 12f, Color.White, 0.75f * it)
        streak(-40f, 40f, 170f, 11f, Color.White, 0.7f * it)
        gull(68f, 132f, 1f, it)
        gull(96f, 148f, 0.75f, it)
        gull(108f, 120f, 0.6f, it)
    }
    presence(minute, 600, 1075).takeIf { it > 0f }?.let {
        if (fits(168f)) at(x(18f), horizon - 166 * u, 1.15f) { drawPath(CLOUD, light.foam, 0.92f * it) }
        if (fits(124f)) at(x(300f), horizon - 122 * u, 0.8f) { drawPath(CLOUD, light.foam, 0.85f * it) }
    }
    presence(minute, 1040, 1270).takeIf { it > 0f }?.let {
        val rose = lerp(light.horizon, Color(0xFFC96A78), 0.6f)
        val gold = lerp(light.horizon, Color(0xFFFFD0A0), 0.6f)
        streak(-50f, 82f, 270f, 16f, rose, 0.6f * it)
        streak(60f, 62f, 240f, 10f, gold, 0.6f * it)
        streak(206f, 112f, 250f, 14f, rose, 0.7f * it)
        gull(300f, 156f, 0.9f, it)
        gull(328f, 170f, 0.65f, it)
    }
    at(0f, horizon) { drawPath(HEADLAND, light.land) }
}

/** The sun, or the moon at night, stands over the horizon at the lower edge. [height] is what is left: 1 all of it, 0 nothing. The dots are a full one. */
fun DrawScope.drawTideSun(light: TideLight, height: Float) = at(size.width / 2, size.height) {
    val r = SUN
    val left = height.coerceIn(0f, 1f)
    clipRect(-r * 3, -r * 4, r * 3, 0f) {
        drawCircle(light.onSky, r, Offset(0f, -r), alpha = 0.55f, style = Stroke(2.6f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(0.1f, 9.1f))))
        val center = Offset(0f, r - 2 * r * left)
        drawCircle(light.sun, r, center)
        if (light.isMoon) MOON.forEach { (x, y, size) -> drawCircle(Color(0xFFDFBD62), r * size, center + Offset(x * r, y * r)) }
    }
}

/** What stands or lies at the horizon, at the upper edge. [room] is free above it and [depth] below. [turn] rocks the boat. */
fun DrawScope.drawTideScene(scene: TideScene, light: TideLight, room: Float, depth: Float, turn: Float = 0f) {
    val u = 1.dp.toPx()
    when (scene) {
        TideScene.OPEN -> Unit
        TideScene.SUNK -> at(size.width / 2, 0f) {
            val r = (depth / u).coerceIn(44f, 96f)
            fun water(down: Float) = lerp(light.far, light.near, (down / 130f).coerceIn(0f, 1f))
            clipRect(-r, 8f, r, 8f + r) {
                drawCircle(light.sun, r, Offset(0f, 8f), alpha = 0.6f)
                if (light.isMoon) listOf(Triple(-34f, 40f, 12f), Triple(32f, 52f, 9f)).forEach { (x, down, size) -> drawCircle(light.near, size, Offset(x, down), alpha = 0.3f) }
                // The swell goes over it.
                listOf(Triple(-34f, 26f, 140f), Triple(52f, 42f, 126f), Triple(-36f, 60f, 128f), Triple(20f, 78f, 150f)).forEachIndexed { index, (x, down, width) ->
                    drawOval(water(down), Offset(x - width / 2, down - 2.4f - index * 0.6f), Size(width, 4.8f + index * 1.2f))
                }
            }
        }
        TideScene.LIGHTHOUSE -> {
            val scale = (room / (178 * u)).coerceAtMost(1.5f)
            if (scale < 0.35f) return
            val white = lerp(Color(0xFFFDFAF4), Color(0xFF9AA4C4), light.dark)
            val red = lerp(Color(0xFFC2503C), Color(0xFF7C3A48), light.dark)
            val dark = lerp(Color(0xFF14333C), Color(0xFF0A1129), light.dark)
            at(size.width * 0.69f, 0f, scale) {
                drawPath(ROCK, lerp(Color(0xFF2F565A), Color(0xFF14243A), light.dark))
                drawPath(TOWER, white)
                drawPath(STRIPES, red)
                bar(dark, -18f, -134f, 36f, 7f, corner = 2f)
                bar(dark, -11f, -154f, 22f, 21f, corner = 2f)
                bar(Color(0xFFFFF3CF), -6f, -150f, 12f, 15f, corner = 1f)
                drawPath(ROOF, dark)
                bar(dark, -4f, -35f, 8f, 15f, corner = 4f)
                listOf(0f to 58f, 12f to 40f, 25f to 48f, 40f to 22f).forEachIndexed { index, (down, width) ->
                    bar(if (index < 3) white else red, -width / 2 + if (index % 2 == 0) -3f else 5f, 17f + down, width, 4f, 0.8f - index * 0.12f)
                }
            }
        }
        TideScene.BOAT -> {
            val scale = (room / (158 * u)).coerceAtMost(1.6f)
            if (scale < 0.35f) return
            val rope = Color(0xFFCFD8EE).let { if (light.dark < 0.2f) lerp(it, light.land, 0.5f) else it }
            val hull = Color(0xFF060B1C)
            val lamp = Color(0xFFFFE2A1)
            at(size.width / 2, 0f, scale) {
                listOf(20f to 62f, 33f to 40f, 48f to 52f, 66f to 24f).forEachIndexed { index, (down, width) -> bar(lamp, -20 - width / 2 + if (index % 2 == 0) -4f else 9f, down, width, 3.5f, 0.75f - index * 0.13f) }
                bar(lamp, 4f, 24f, 26f, 3f, 0.4f)
                bar(lamp, 4f, 40f, 16f, 3f, 0.4f)
            }
            at(size.width / 2, 0f, scale, turn) {
                drawLine(rope, Offset(-4f, -12f), Offset(-4f, -132f), 3f, StrokeCap.Round)
                drawPath(STAYS, rope, 0.5f, Stroke(1f))
                drawPath(SAIL, rope)
                drawCircle(lamp, 5f, Offset(-4f, -137f))
                drawPath(HULL, hull)
                bar(hull, -34f, -34f, 54f, 16f, corner = 6f)
                bar(lamp, -24f, -30f, 9f, 8f, corner = 2f)
                bar(lamp, -6f, -30f, 9f, 8f, corner = 2f)
                drawLine(rope, Offset(-77f, -20f), Offset(81f, -20f), 2f, StrokeCap.Round, alpha = 0.8f)
            }
        }
    }
}

/** The water below the horizon, which is at the upper edge. */
fun DrawScope.drawTideSea(light: TideLight) {
    val u = 1.dp.toPx()
    drawRect(Brush.verticalGradient(0f to light.far, 1f to light.near, endY = 130 * u))
    drawRect(light.foam, size = Size(size.width, 1.5f * u), alpha = if (light.dark > 0f) 0.35f else 0.8f)
    // Swell, longer and calmer the nearer it is.
    val strength = if (light.dark > 0f) 1f else 1.6f
    SWELL.forEachIndexed { row, (down, length, alpha) ->
        val random = Random(row * 31 + 5)
        var x = (-30 + random.nextFloat() * length) * u
        while (x < size.width) {
            val wide = length * (0.8f + random.nextFloat() * 0.8f)
            val thick = 1f + row * 0.55f
            val y = (down + (random.nextFloat() - 0.5f) * down * 0.14f) * u
            if (y < size.height) at(x, y) {
                drawPath(Path().apply { quadraticTo(wide / 2, -thick * 1.8f, wide, 0f); quadraticTo(wide / 2, -thick * 0.2f, 0f, 0f); close() }, light.foam, alpha * strength)
            }
            x += length * (1.9f + random.nextFloat() * 1.8f) * u
        }
    }
}

/** The light of what is left on the water: longer when there is more. */
fun DrawScope.drawTideGlitter(light: TideLight, height: Float) = at(size.width / 2, 0f) {
    val wide = 84f + 52f * height.coerceIn(0f, 1f)
    val aside = listOf(0f, -7f, 6f, -3f, 8f)
    repeat(5) { index ->
        val width = wide * (1 - index / 6.5f)
        bar(light.sun, -width / 2 + aside[index], 6f + index * 9.5f, width, 3.2f + index * 0.4f, 1f - index * 0.08f)
    }
}

/** Low tide for the small sheet of a Pomodoro: a strip of water, and the sand. */
fun DrawScope.drawLowTide(light: TideLight) {
    val u = 1.dp.toPx()
    val w = size.width
    drawRect(light.far)
    listOf(0.10f to 15f, 0.38f to 7f, 0.55f to 13f, 0.76f to 6f, 0.89f to 16f).forEach { (x, down) -> drawLine(light.foam, Offset(w * x, down * u), Offset(w * x + 28 * u, down * u), 2 * u, StrokeCap.Round, alpha = 0.7f) }
    fun edge(close: Boolean) = Path().apply {
        moveTo(0f, 22 * u)
        cubicTo(w * 0.175f, 14 * u, w * 0.325f, 34 * u, w * 0.535f, 26 * u)
        cubicTo(w * 0.7f, 20 * u, w * 0.85f, 18 * u, w, 28 * u)
        if (close) {
            lineTo(w, size.height + 1)
            lineTo(0f, size.height + 1)
            close()
        }
    }
    drawPath(edge(true), light.sand)
    drawPath(edge(false), light.foam, 0.9f, Stroke(3 * u, cap = StrokeCap.Round))
}

fun DrawScope.drawHeadland(light: TideLight, scale: Float) = at(0f, size.height, scale) { drawPath(HEADLAND, light.land) }

private const val SUN = 66f
private val MOON = listOf(Triple(-0.42f, -0.45f, 0.14f), Triple(0.38f, -0.56f, 0.09f), Triple(0.46f, -0.08f, 0.13f))
private val SWELL = listOf(Triple(21f, 22f, 0.36f), Triple(42f, 34f, 0.3f), Triple(74f, 48f, 0.24f), Triple(124f, 66f, 0.18f), Triple(196f, 88f, 0.13f), Triple(284f, 110f, 0.1f))
