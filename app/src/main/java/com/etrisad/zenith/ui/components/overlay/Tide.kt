package com.etrisad.zenith.ui.components.overlay

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** What the boat with the app does tells why the app is closed. */
enum class TideScene {
    /** The app may still be opened: the sun is as high as there is time left. */
    OPEN,

    /** The time is used up: the sun has set, everything is greyer. */
    SUNK,

    /** Closed until a certain time: the boat sails to the lighthouse and is as far as the time is. */
    SAILING,

    /** Bedtime: the boat lies at anchor with its lantern on. */
    ANCHORED
}

/** Where the boat floats, in dp. [scale] makes everything smaller when there is little [room] above the water, the boat a little less in the small sheet. */
class TidePlace(val scene: TideScene, passed: Float, val width: Float, room: Float, isSheet: Boolean = false) {
    private val needed = when (scene) {
        TideScene.OPEN -> 150f
        TideScene.SUNK -> 160f
        else -> 262f
    }
    val scale: Float = minOf(room / needed, width / 340f).coerceIn(0.4f, 1.15f)
    val hasSail: Boolean = scene == TideScene.SAILING || scene == TideScene.ANCHORED
    val boatScale: Float = scale * when {
        scene == TideScene.OPEN -> 1f
        isSheet -> 1.7f
        else -> 1.2f
    }
    val lighthouseX: Float = width * 0.85f

    /** From the left edge to the rock of the lighthouse, but never into it. */
    private val restX: Float = when (scene) {
        TideScene.OPEN -> width * 0.25f
        TideScene.SUNK -> width * 0.29f
        else -> {
            val first = width * 0.05f + 58 * boatScale
            first + (lighthouseX - 56 * scale - 62 * boatScale - first).coerceAtLeast(0f) * passed.coerceIn(0f, 1f)
        }
    }
    /** While minutes load the boat sails over the whole screen. [sail] is how far they are, 0 to 1. */
    fun boatX(sail: Float): Float = restX + (width - 62 * boatScale - 10 - restX).coerceAtLeast(0f) * sail * sail * (3 - 2 * sail)

    val icon: Float = (if (hasSail) 72f else 84f) * boatScale

    /** The lower edge of the app over the horizon. */
    val iconLift: Float = (if (hasSail) 12f else 8f) * boatScale
}

/** The boat goes up and down a little while the waves go by. */
fun bob(drift: Float): Float = 3f * sin(drift * 4 * PI).toFloat()

/** The light of one time of the day. The height of the sun never says how late it is, only these colours do. */
data class TideLight(
    val top: Color, val middle: Color, val horizon: Color,
    val far: Color, val near: Color,
    val sun: Color, val land: Color, val foam: Color,
    /** 0 by day, 1 at night. */
    val dark: Float
) {
    val onSky: Color = readable(listOf(top, middle))
    val onSea: Color = readable(listOf(near, lerp(far, near, 0.5f), glass(near).compositeOver(near)))
    val button: Color = if (onSea == INK) Color(0xFF2E4A62) else lerp(Color(0xFFE6E4E6), Color(0xFFA9C4D9), ((dark - 0.35f) / 0.65f).coerceIn(0f, 1f))
    val onButton: Color = readable(listOf(button))

    /** See-through, so the bar takes the colour of the water. */
    val glass: Color get() = glass(near)
    /** The minutes to choose from: empty while they wait, brighter as they fill, brightest when they can be tapped. */
    val waiting: Color get() = if (onSea == INK) Color.White.copy(alpha = 0.3f) else Color.White.copy(alpha = 0.07f)
    val ready: Color = if (onSea == INK) Color.White.copy(alpha = 0.86f) else (44 downTo 10).map { Color(0xFFA9C4D9).copy(alpha = it / 100f) }.let { tones ->
        // The brightest one that is easy to read: at dawn the water itself is already lighter.
        tones.firstOrNull { tone -> tone.compositeOver(near).let { contrast(readable(listOf(it)), it) } >= 4.6f } ?: tones.last()
    }
    val filling: Color get() = if (onSea == INK) Color.White.copy(alpha = 0.58f) else ready.copy(alpha = ready.alpha * 0.55f)
    val onReady: Color = readable(listOf(ready.compositeOver(near)))
    val hull: Color get() = if (isMoon) Color(0xFFA9C4D9) else Color(0xFF2E4A62)
    val stripe: Color get() = if (isMoon) Color(0xFF23384A) else Color.White
    /** Only for a limit that is reached. */
    val alert: Color = listOf(0xFF8A2419, 0xFFF7A79E, 0xFF651810, 0xFFFFC9C2, 0xFF4A0F09, 0xFFFFDDD8).map(::Color).let { reds ->
        // The softest one that is easy to read on this water.
        fun reads(red: Color) = listOf(near, lerp(far, near, 0.5f)).minOf { contrast(red, it) }
        reds.firstOrNull { reads(it) >= 4.5f } ?: reds.maxBy(::reads)
    }
    val isLampOn: Boolean get() = dark > 0.25f
    val isMoon: Boolean get() = dark > 0.6f
}

/** Greyer and heavier: a used-up limit is no holiday. */
fun TideLight.sober(): TideLight {
    fun grey(color: Color) = lerp(lerp(color, lerp(Color.Black, Color.White, kotlin.math.cbrt(color.luminance())), 0.45f), Color.Black, 0.07f)
    return copy(top = grey(top), middle = grey(middle), horizon = grey(horizon), far = grey(far), near = grey(near), sun = lerp(sun, grey(horizon), 0.45f), foam = grey(foam))
}

private val INK = Color(0xFF13222E)
private val PAPER = Color(0xFFFFFFFF)

private fun glass(ground: Color) = if (ground.luminance() > 0.25f) Color.White.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.12f)

internal fun contrast(a: Color, b: Color): Float {
    val (low, high) = listOf(a.luminance(), b.luminance()).sorted()
    return (high + 0.05f) / (low + 0.05f)
}

/** Dark or white, whatever is easier to read on all of [grounds]. */
private fun readable(grounds: List<Color>): Color = listOf(INK, PAPER).maxBy { ink -> grounds.minOf { contrast(ink, it) } }

private fun light(top: Long, middle: Long, horizon: Long, far: Long, near: Long, sun: Long, land: Long, foam: Long, dark: Float) =
    TideLight(Color(top), Color(middle), Color(horizon), Color(far), Color(near), Color(sun), Color(land), Color(foam), dark)

private val NIGHT = light(0xFF141E2A, 0xFF1B2A39, 0xFF2C4154, 0xFF263E52, 0xFF17252F, 0xFFD6C189, 0xFF0F1822, 0xFF7F9BB0, 1f)
private val DAWN = light(0xFF384667, 0xFF585A78, 0xFFC6B4B8, 0xFF76768C, 0xFF344E61, 0xFFDDBA8F, 0xFF354460, 0xFFE9E6EB, 0.35f)
private val MORNING = light(0xFFC9D8E6, 0xFFDDE3ED, 0xFFE0DCE0, 0xFFC9CBD4, 0xFFA2BBC6, 0xFFDEBE8C, 0xFF7E95A4, 0xFFFFFFFF, 0f)
private val MIDDAY = light(0xFFC3D3DF, 0xFFD6E1E9, 0xFFE9EFF3, 0xFF9FB6C6, 0xFFB9CAD6, 0xFFE2BD66, 0xFF6F8A9C, 0xFFF1F5F8, 0f)
private val AFTERNOON = light(0xFFB4C7D8, 0xFFD8E2EB, 0xFFE5E7E7, 0xFF8EA8B5, 0xFFA6BCC7, 0xFFD9B57F, 0xFF617886, 0xFFF3F9FF, 0f)
private val GOLDEN = light(0xFFB6C1D7, 0xFFD8D4D8, 0xFFD9CEC5, 0xFFACA6AE, 0xFF93AEBB, 0xFFDAB17F, 0xFF5A6E81, 0xFFF0F3F5, 0f)
private val EVENING = light(0xFF263150, 0xFF494A68, 0xFFB59999, 0xFF646378, 0xFF233C51, 0xFFDEA981, 0xFF202944, 0xFFDDD1CC, 0.3f)
private val TWILIGHT = light(0xFF18253D, 0xFF2E3852, 0xFF616278, 0xFF3D4A61, 0xFF213649, 0xFFDEC59A, 0xFF111E34, 0xFFC9CED7, 0.7f)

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
        lerp(a.sun, b.sun, t), lerp(a.land, b.land, t), lerp(a.foam, b.foam, t), a.dark + (b.dark - a.dark) * t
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
private val CLOUD by lazy { path("M0 24a12 12 0 0 1 14 -12a20 20 0 0 1 37 -4a15 15 0 0 1 23 9a9 9 0 0 1 4 16H6A10 10 0 0 1 0 24z") }
private val GULL by lazy { path("M-9 0q5 -6 9 0q4 -6 9 0") }
private val ROCK by lazy { path("M-40 14Q-34 -16 -6 -14Q28 -24 40 14Z") }
private val TOWER by lazy { path("M-18 -12L-12 -136H12L18 -12Z") }
private val STRIPES by lazy { path("M-16.3 -48H16.3L15 -76H-15ZM-13.8 -100H13.8L12.6 -124H-12.6Z") }
private val ROOF by lazy { path("M-15 -159Q0 -184 15 -159Z") }
private val BEAM by lazy { path("M-4 -150L-330 -196V-96Z") }
private val FLAG by lazy { path("M2 -106L26 -99L2 -92Z") }
private val HULL by lazy { path("M-58 -12H62L44 16Q41 20 36 20H-38Q-43 20 -46 16Z") }
private val ANCHOR by lazy { path("M0 8V28M-7 13H7M-14 20Q-12 29 0 29Q12 29 14 20") }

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

private val STARS = Random(11).run { List(24) { Star(nextFloat(), nextFloat(), 0.8f + nextFloat() * 0.9f, 0.4f + nextFloat() * 0.5f) } }

/**
 * The sky, with the horizon at the lower edge. [hasSun] leaves room for the sun beside the boat.
 * Nothing of the hour is drawn above [free], where the words stand.
 */
fun DrawScope.drawTideSky(light: TideLight, minute: Int, place: TidePlace, free: Float) {
    val hasSun = place.scene == TideScene.OPEN
    val u = 1.dp.toPx()
    val horizon = size.height
    drawRect(Brush.verticalGradient(0f to light.top, 0.6f to light.middle, 1f to light.horizon, endY = horizon))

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
        val y = 14 * u + star.y * (horizon - 40 * u)
        val isBesideTheWords = star.x < 0.09f || star.x > 0.91f
        // Only in the open sky: around the app and the lighthouse they looked like dirt.
        val up = (horizon - y) / u
        val isBehindTheApp = up < (place.icon + place.iconLift + 50) && kotlin.math.abs(star.x * place.width - place.boatX(0f)) < place.icon / 2 + 24
        val isAtTheLighthouse = place.hasSail && up < 260 * place.scale && kotlin.math.abs(star.x * place.width - place.lighthouseX) < 50 * place.scale
        if ((y > free || isBesideTheWords) && !isBehindTheApp && !isAtTheLighthouse) drawCircle(Color(0xFFE8EFFF), star.size * u, Offset(star.x * size.width, y), alpha = star.alpha * stars)
    }
    // Nothing nice to look at when a limit is used up.
    if (place.scene == TideScene.SUNK) return
    presence(minute, 345, 640).takeIf { it > 0f }?.let {
        streak(206f, 50f, 210f, 12f, Color.White, 0.75f * it)
        streak(-40f, 40f, 170f, 11f, Color.White, 0.7f * it)
        gull(168f, 150f, 1f, it)
        gull(198f, 166f, 0.75f, it)
        gull(206f, 140f, 0.6f, it)
    }
    presence(minute, 600, 1075).takeIf { it > 0f }?.let {
        // Between the boat, the sun and the lighthouse.
        val (left, right) = if (hasSun) (16f to 176f) to (166f to 142f) else (26f to 226f) to (196f to 262f)
        if (fits(left.second)) at(x(left.first), horizon - left.second * u, 1.1f) { drawPath(CLOUD, light.foam, 0.92f * it) }
        if (fits(right.second)) at(x(right.first), horizon - right.second * u, 0.72f) { drawPath(CLOUD, light.foam, 0.85f * it) }
    }
    presence(minute, 1040, 1270).takeIf { it > 0f }?.let {
        val rose = lerp(light.horizon, Color(0xFFA88E9C), 0.55f)
        val gold = lerp(light.horizon, Color(0xFFF1DFC8), 0.5f)
        streak(-50f, 82f, 270f, 16f, rose, 0.6f * it)
        streak(60f, 62f, 240f, 10f, gold, 0.6f * it)
        streak(206f, 112f, 250f, 14f, rose, 0.7f * it)
        gull(204f, 186f, 1f, it)
        gull(234f, 202f, 0.72f, it)
        gull(240f, 172f, 0.6f, it)
    }
}

/** What stands behind the boat: a second wave, and the sun or the lighthouse. The horizon is the lower edge. */
fun DrawScope.drawTideBack(light: TideLight, place: TidePlace, height: Float, drift: Float) {
    val u = 1.dp.toPx()
    val horizon = size.height
    if (place.scene == TideScene.OPEN) drawSun(light, SUN * place.scale, 2 * SUN * place.scale * height.coerceIn(0f, 1f), hasRing = true)
    if (place.scene == TideScene.SUNK) {
        // The last of it is just going under.
        drawRect(Brush.verticalGradient(0f to light.sun.copy(alpha = 0f), 1f to light.sun.copy(alpha = if (light.isMoon) 0.14f else 0.32f), startY = horizon - 130 * u, endY = horizon), Offset(0f, horizon - 130 * u), Size(size.width, 130 * u))
        drawSun(light, 108f, 15f, hasRing = false)
    }
    drawPath(wave(size.width, horizon - 5 * u, 8 * u, 130 * u, (40 - 130 * drift) * u, horizon + 24 * u), backWave(light))
    if (place.hasSail) drawLighthouse(light, place)
}

private fun backWave(light: TideLight) = lerp(light.horizon, light.far, 0.62f)

private const val SUN = 66f
private const val SUN_X = 0.71f
private val MOON = listOf(Triple(-0.42f, -0.45f, 0.14f), Triple(0.38f, -0.56f, 0.09f), Triple(0.46f, -0.08f, 0.13f))

/** The sun, or the moon at night. [seen] dp of it are over the horizon. The thin line is a full one: the time of a whole day. */
private fun DrawScope.drawSun(light: TideLight, r: Float, seen: Float, hasRing: Boolean) = at(size.width * SUN_X, size.height) {
    clipRect(-r * 3, -r * 4, r * 3, 8f) {
        if (hasRing) drawCircle(light.onSky, r, Offset(0f, -r), alpha = 0.3f, style = Stroke(1.6f))
        val center = Offset(0f, r - seen)
        drawCircle(light.sun, r, center)
        if (light.isMoon) MOON.forEach { (x, y, size) -> drawCircle(Color(0xFFBFB283), r * size, center + Offset(x * r, y * r)) }
    }
}

private fun DrawScope.drawLighthouse(light: TideLight, place: TidePlace) = at(place.lighthouseX * 1.dp.toPx(), size.height, place.scale * 1.36f) {
    val dark = lerp(Color(0xFF2E4A62), Color(0xFF0F1822), light.dark)
    val stripe = lerp(Color(0xFF7D93A6), Color(0xFF52697C), light.dark)
    if (light.isLampOn) drawPath(BEAM, Brush.horizontalGradient(0f to Color.White.copy(alpha = 0f), 1f to Color.White.copy(alpha = 0.3f), startX = -330f, endX = -4f))
    drawPath(ROCK, lerp(Color(0xFF566F80), Color(0xFF14222E), light.dark))
    drawPath(TOWER, lerp(Color.White, Color(0xFFC9D5DE), light.dark))
    drawPath(STRIPES, stripe)
    bar(dark, -17f, -142f, 34f, 7f, corner = 2f)
    bar(if (light.isLampOn) Color(0xFFFFF6DC) else dark, -10f, -160f, 20f, 18f, corner = 1f)
    drawPath(ROOF, dark)
}

/** A line of waves, closed at [bottom] when that is given. */
private fun wave(width: Float, y: Float, high: Float, length: Float, from: Float, bottom: Float?) = Path().apply {
    var x = from
    while (x > 0f) x -= length
    val start = x
    moveTo(x, y)
    while (x < width + length) {
        quadraticTo(x + length * 0.25f, y - high, x + length * 0.5f, y)
        quadraticTo(x + length * 0.75f, y + high, x + length, y)
        x += length
    }
    if (bottom != null) {
        lineTo(x, bottom)
        lineTo(start, bottom)
        close()
    }
}

/**
 * The water with its curved edge and foam. The horizon is the upper edge, the waves reach a little over it.
 * The boat is drawn first, so the water carries it; [drift] from 0 to 1 moves everything by one wave.
 */
fun DrawScope.drawTideSea(light: TideLight, place: TidePlace, height: Float, drift: Float, sail: Float = 0f) {
    val boatX = place.boatX(sail)
    val u = 1.dp.toPx()
    // The back wave goes on behind the troughs of the front one.
    drawRect(backWave(light), size = Size(size.width, 14 * u))
    drawHull(light, place, boatX, drift)
    val sea = Brush.verticalGradient(0f to light.far, 1f to light.near, endY = 130 * u)
    drawPath(wave(size.width, 2 * u, 9 * u, 110 * u, 110 * drift * u, size.height + 1), sea)
    // Calmer water further down, like on Home.
    val deep = lerp(light.near, if (light.dark > 0f) Color.Black else light.hull, 0.1f)
    drawPath(wave(size.width, size.height * 0.46f, 14 * u, 230 * u, (60 - 230 * drift) * u, size.height + 1), deep)
    drawPath(wave(size.width, size.height * 0.78f, 12 * u, 190 * u, (110 + 190 * drift) * u, size.height + 1), light.near)
    drawPath(wave(size.width, 2 * u, 9 * u, 110 * u, 110 * drift * u, null), light.foam, if (light.dark > 0f) 0.75f else 1f, Stroke(3 * u, cap = StrokeCap.Round))
    when (place.scene) {
        TideScene.OPEN -> drawGlitter(light, 64f + 60f * height.coerceIn(0f, 1f), 4)
        TideScene.SUNK -> drawGlitter(light, 104f, 2)
        // The boat itself shows how far it is. A line of dots under it only looked like more dots.
        else -> Unit
    }
    if (place.scene == TideScene.ANCHORED) at(boatX * u - 50 * place.boatScale * u, 8 * u, place.scale) {
        drawLine(light.onSea, Offset(0f, 2f), Offset(0f, 14f), 2f, StrokeCap.Round, alpha = 0.7f)
        withTransform({ translate(0f, 14f) }) {
            drawCircle(light.onSea, 4f, Offset(0f, 4f), alpha = 0.8f, style = Stroke(2.4f))
            drawPath(ANCHOR, light.onSea, 0.8f, Stroke(2.4f, cap = StrokeCap.Round))
        }
    }
}

/** What carries the app, and what stands on it: a flag or a lantern. The app itself is a real icon and lies between this and the sky. */
private fun DrawScope.drawHull(light: TideLight, place: TidePlace, boatX: Float, drift: Float) {
    val u = 1.dp.toPx()
    at(boatX * u, bob(drift) * u, place.boatScale) {
        if (!place.hasSail) {
            bar(light.hull, -56f, -10f, 112f, 24f, corner = 12f)
            bar(light.stripe, -42f, -4f, 84f, 4f)
            return@at
        }
        bar(light.hull, -2f, -106f, 4f, 23f, corner = 2f)
        if (place.scene == TideScene.ANCHORED) {
            drawCircle(Color(0xFFFFF6DC), 15f, Offset(0f, -112f), alpha = 0.2f)
            drawCircle(Color(0xFFFFF6DC), 7f, Offset(0f, -112f))
        } else drawPath(FLAG, light.hull)
        drawPath(HULL, light.hull)
        bar(light.stripe, -46f, -4f, 94f, 5f)
    }
}

/** The light of what is left on the water: longer when there is more. */
private fun DrawScope.drawGlitter(light: TideLight, wide: Float, count: Int) = at(size.width * SUN_X, 0f) {
    repeat(count) { index ->
        val width = wide * (1 - index * 0.24f)
        bar(light.sun, -width / 2 + if (index % 2 == 0) -3f else 5f, 15f + index * 11f, width, 5f, 1f - index * 0.12f)
    }
}
