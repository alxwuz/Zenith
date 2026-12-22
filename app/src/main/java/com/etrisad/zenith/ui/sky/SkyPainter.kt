package com.etrisad.zenith.ui.sky

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * What the landscape shows. [hour] runs 0..24 and decides everything about the light; [moonPhase] is 0 (new) to 1
 * (new again) with 0.5 full; [horizon] is how far down the picture the waterline sits; [dimmed] is for dark mode: the
 * whole land and sky a stop darker, but not the sun.
 */
data class SkyScene(val hour: Float, val moonPhase: Float = 0.62f, val horizon: Float = 0.7f, val dimmed: Boolean = false)

/**
 * Paints a mountain lake under a clear sky, pixel by pixel, the way the light really behaves: the sky is brightest at
 * the horizon, far mountains fade into its colour, and the lake is a darker, rippled mirror of all of it.
 * Plain maths without any Android class, so it can run (and be looked at) anywhere.
 */
class SkyPainter(private val width: Int, private val height: Int, private val scene: SkyScene) {
    private val aspect = width.toFloat() / height
    private val hy = scene.horizon

    // ---- where the lights are; x and y are in picture heights, y counts up from the waterline
    private val day = (scene.hour - 6f) / 12f
    /** Degrees above the horizon, below zero at night. */
    val elevation = (sin(day * PI).toFloat()) * 60f
    /** Both rise and set in the gap between the mountains, on the side away from the text. */
    private val sunX = aspect * (0.725f + 0.085f * day)
    private val sunY = sin(day * PI).toFloat() * hy * 0.74f
    private val nightShare = ((scene.hour - 18f + 24f) % 24f) / 12f
    private val moonUp = nightShare <= 1f
    private val moonX = aspect * (0.72f + 0.12f * nightShare)
    /** High from the start: a full moon never comes up out of the sunset. */
    private val moonY = (0.44f + 0.26f * sin(nightShare * PI).toFloat()) * hy
    private val dark = smooth(-2f, -12f, elevation)
    private val moonGlow = if (moonUp) smooth(-9f, -17f, elevation) else 0f
    private val lightX = if (elevation > -6f) sunX else moonX
    /** How much moonlight falls on the land. */
    private val moonlight = if (moonUp) moonGlow * (0.5f - 0.5f * kotlin.math.cos(scene.moonPhase * 2f * PI).toFloat()) else 0f
    private val low = exp(-(elevation - 3f).pow(2) / 110f) // 1 while the sun is near the horizon

    private val zenith = palette(0)
    private val middle = palette(1)
    private val edge = palette(2)
    private val sunTint = mix3(rgb(0xFF7A2E), rgb(0xFFF3DC), smooth(1f, 24f, elevation))

    /** Where across the picture the light path lies, or null when nothing shines on the water. */
    val lightPathX: Float? get() {
        val x = if (elevation > -1.5f) sunX else if (moonGlow > 0.4f) moonX else return null
        val y = if (elevation > -1.5f) sunY else moonY
        return (x / aspect).takeIf { y > landTop((x * height).toInt().coerceIn(0, width - 1)) }
    }
    val starlight: Float get() = dark

    // ---- the land, worked out once per column
    /** A summit: where it stands (share of the width), how high, and how steep it falls to the left and right. */
    private class Peak(val x: Float, val top: Float, val left: Float, val right: Float)
    private val peaks = listOf(
        Peak(-0.09f, 0.165f, 0.8f, 0.62f), Peak(0.065f, 0.128f, 0.66f, 0.9f), Peak(0.185f, 0.176f, 0.95f, 0.8f), Peak(0.258f, 0.238f, 1.05f, 0.94f),
        Peak(0.325f, 0.186f, 0.8f, 0.72f), Peak(0.425f, 0.136f, 0.7f, 0.60f), Peak(0.545f, 0.092f, 0.55f, 0.48f), Peak(0.865f, 0.080f, 0.42f, 0.7f),
        Peak(0.955f, 0.150f, 0.86f, 0.7f), Peak(1.03f, 0.176f, 0.9f, 0.85f),
    )
    private val alps = FloatArray(width) { px ->
        val x = px.toFloat() / height
        // Slopes are straight in the large and broken in the small.
        val warp = x + 0.010f * (noise1(x * 26f, 13) - 0.5f) + 0.026f * (noise1(x * 9f, 14) - 0.5f)
        var best = 0f
        peaks.forEach { k ->
            val dx = warp - k.x * aspect
            val h = k.top - (if (dx < 0) -dx * k.left else dx * k.right) * (1f - 0.9f * abs(dx).coerceAtMost(0.4f))
            if (h > best) best = h
        }
        val crag = 1f - abs(noise1(x * 38f, 15) * 2f - 1f)
        best + 0.010f * (crag - 0.5f) + 0.005f * (noise1(x * 95f, 16) - 0.5f) + 0.0022f * (noise1(x * 240f, 17) - 0.5f)
    }
    private class Hill(val base: Float, val amp: Float, val freq: Float, val seed: Int, val haze: Float, val tips: Float)
    private val hills = listOf(Hill(0.040f, 0.075f, 1.7f, 37, 0.60f, 0.0022f), Hill(0.016f, 0.056f, 2.4f, 74, 0.36f, 0.0042f))
    private val hillShapes = hills.map { h -> FloatArray(width) { hillShape(h, it.toFloat() / height) } }
    private val hillTops = hills.mapIndexed { i, h -> FloatArray(width) { hillShapes[i][it] + treeLine(h, it.toFloat() / height) } }
    private class Tree(val x: Float, val foot: Float, val tall: Float, val wide: Float, val seed: Int, val far: Float)
    private val shore = FloatArray(width) { shoreTop(it.toFloat() / height) }
    private val trees = plantTrees()
    private class Rock(val x: Float, val y: Float, val wide: Float, val tall: Float, val seed: Int)
    private val rocks = List(20) { i ->
        val s = hash(i, 101).let { if (it < 0.62f) it * 0.62f else 0.80f + (it - 0.62f) * 0.55f }
        val size = 0.0035f + 0.0085f * hash(i, 102).pow(2)
        Rock(s * aspect, -0.0012f + 0.004f * hash(i, 103), size * (1.1f + 0.7f * hash(i, 104)), size * (0.55f + 0.25f * hash(i, 105)), i)
    }
    private val treesNear: Array<List<Tree>> = Array((aspect / BUCKET).toInt() + 2) { b ->
        trees.filter { it.x + it.wide > (b - 1) * BUCKET && it.x - it.wide < (b + 1) * BUCKET }
    }

    private fun hillShape(h: Hill, x: Float): Float {
        val open = 0.22f + 0.78f * smooth(0.06f, 0.46f, abs(x / aspect - 0.755f)) // a valley keeps the light and the water open
        val shape = 0.62f * noise1(x * h.freq + h.seed, h.seed) + 0.26f * noise1(x * h.freq * 2.7f, h.seed + 1) + 0.12f * noise1(x * h.freq * 7f, h.seed + 2)
        return h.base + h.amp * shape * open
    }

    /** The far edge of a wood: crowns of every height, some standing out, some places bare. */
    private fun treeLine(h: Hill, x: Float): Float {
        val clump = smooth(0.28f, 0.72f, noise1(x * 17f, h.seed + 3))
        val crown = noise1(x * 0.55f / h.tips, h.seed + 4); val tall = noise1(x * 1.3f / h.tips, h.seed + 5)
        return h.tips * clump * (0.35f + 0.75f * crown + 0.9f * tall * tall * crown)
    }

    private fun shoreTop(x: Float): Float {
        val side = max(smooth(0.46f, 0.02f, x / aspect), 0.8f * smooth(0.86f, 1.04f, x / aspect))
        return 0.0035f + 0.030f * side * (0.7f + 0.6f * noise1(x * 5f, 91)) + 0.0035f * noise1(x * 22f, 92)
    }

    private fun plantTrees(): List<Tree> = buildList {
        var x = -0.03f; var i = 0
        while (x < aspect + 0.05f) {
            val s = x / aspect
            val crowd = max(smooth(0.50f, 0.10f, s), 0.85f * smooth(0.83f, 0.98f, s))
            val h1 = hash(i, 5); val h2 = hash(i, 6); val h3 = hash(i, 7)
            if (h1 < 0.12f + crowd) {
                val tall = (0.022f + 0.058f * h2 * h2 + 0.012f * h3) * (0.45f + 0.75f * crowd)
                add(Tree(x, shoreTop(x.coerceAtLeast(0f)) * (0.15f + 0.85f * hash(i, 12)) - 0.002f, tall, tall * (0.17f + 0.09f * h3), i, 0.35f * hash(i, 8)))
            }
            x += (0.0036f + 0.0085f * hash(i, 9)) * (1.5f - crowd); i++
        }
    }

    // ---- light

    private fun palette(part: Int): FloatArray {
        val e = elevation
        val k = KEYS.indexOfLast { it.first <= e }.coerceIn(0, KEYS.size - 2)
        val t = ((e - KEYS[k].first) / (KEYS[k + 1].first - KEYS[k].first)).coerceIn(0f, 1f)
        return mix3(rgb(KEYS[k].second[part]), rgb(KEYS[k + 1].second[part]), t)
    }

    private fun skyBase(x: Float, up: Float, out: FloatArray) {
        val t = (up / hy).coerceIn(0f, 1.2f)
        val toMid = 1f - exp(-t * 5.2f)
        val toTop = smooth(0.12f, 1.05f, t)
        // Away from a low sun the horizon is dusky pink over a blue band: the Belt of Venus.
        val away = smooth(0.25f, 1.05f, abs(x - sunX) / aspect) * low
        for (c in 0..2) {
            val hor = lerp(edge[c], VENUS[c] * (0.55f + 0.45f * smooth(-6f, 4f, elevation)), away * 0.55f)
            out[c] = lerp(lerp(hor, middle[c], toMid), zenith[c], toTop)
        }
    }

    private fun sky(x: Float, up: Float, out: FloatArray, bodies: Boolean = true) {
        skyBase(x, up, out)
        val dx = x - sunX; val dy = up - sunY
        val d = sqrt(dx * dx + dy * dy)
        if (elevation > -9f) {
            val on = smooth(-9f, 0f, elevation)
            val wide = 0.42f * exp(-d / 0.24f) * (0.35f + 0.85f * low)
            val flat = 0.30f * low * exp(-abs(up) / 0.07f) * exp(-abs(dx) / 0.38f)
            val near = if (bodies) 0.60f * exp(-d / 0.045f) * smooth(-3f, 1f, elevation) else 0f
            for (c in 0..2) out[c] = screen(out[c], sunTint[c] * (wide + flat + near) * on)
        }
        if (dark > 0f) {
            if (bodies) stars(x, up, out)
            if (moonGlow > 0f) moon(x, up, out, bodies)
        }
        clouds(x, up, d, out)
        if (bodies && elevation > -2f) {
            val r = 0.0215f
            val squash = 1f - 0.12f * low
            val burn = low * smooth(-2f, 1f, elevation) * (0.85f * exp(-d / 0.032f) + 0.34f * exp(-d / 0.12f))
            for (c in 0..2) out[c] = screen(out[c], sunTint[c] * burn)
            val disc = smooth(r + 1.6f / height, r - 1.6f / height, sqrt(dx * dx + (dy / squash) * (dy / squash)))
            for (c in 0..2) out[c] = lerp(out[c], min(1f, sunTint[c] * 0.30f + 0.76f), disc)
        }
    }

    private fun stars(x: Float, up: Float, out: FloatArray) {
        // The milky way is only a faint band of uneven light.
        val across = (x * 0.62f + up * 0.78f - 0.62f)
        val band = exp(-across * across / 0.016f) * (0.35f + 0.65f * fbm(x * 7f, up * 7f, 4, 401))
        for (c in 0..2) out[c] += MILKY[c] * band * 0.20f * dark * smooth(0.05f, 0.35f, up)
        for (layer in 0..1) {
            val cell = if (layer == 0) 0.016f else 0.047f
            val ix = floor(x / cell).toInt(); val iy = floor(up / cell).toInt()
            val h = hash2(ix, iy, 300 + layer)
            if (h > (if (layer == 0) 0.55f else 0.42f)) continue
            val sx = (ix + 0.15f + 0.7f * hash2(ix, iy, 310 + layer)) * cell
            val sy = (iy + 0.15f + 0.7f * hash2(ix, iy, 320 + layer)) * cell
            val size = (if (layer == 0) 0.55f else 0.95f) / 900f * (0.7f + 0.9f * hash2(ix, iy, 330 + layer))
            val r2 = ((x - sx) * (x - sx) + (up - sy) * (up - sy)) / (size * size)
            if (r2 > 12f) continue
            val shine = exp(-r2 * 0.8f) * (if (layer == 0) 0.50f else 0.95f) * hash2(ix, iy, 340 + layer).pow(1.5f)
            val warm = hash2(ix, iy, 350 + layer)
            val v = shine * dark * smooth(0.0f, 0.30f, up)
            out[0] += v * (0.80f + 0.2f * warm); out[1] += v * 0.90f; out[2] += v * (1.05f - 0.2f * warm)
        }
    }

    private fun moon(x: Float, up: Float, out: FloatArray, bodies: Boolean) {
        val r = 0.030f
        val dx = (x - moonX) / r; val dy = (up - moonY) / r
        val d2 = dx * dx + dy * dy
        val lit = 0.5f - 0.5f * kotlin.math.cos(scene.moonPhase * 2f * PI).toFloat()
        val d = sqrt(d2) * r
        val halo = (0.16f * exp(-d / 0.055f) + 0.11f * exp(-d / 0.26f)) * lit * moonGlow
        for (c in 0..2) out[c] = screen(out[c], MOONLIGHT[c] * halo)
        if (!bodies || d2 > 1.12f) return
        val edgeOn = smooth(1f + 2.2f / (r * height), 1f - 2.2f / (r * height), sqrt(d2))
        // The shadow line is half an ellipse; its width follows the phase.
        val rim = sqrt(max(0f, 1f - dy * dy))
        val line = rim * kotlin.math.cos(scene.moonPhase * 2f * PI).toFloat()
        val sunlit = if (scene.moonPhase < 0.5f) smooth(line - 0.09f, line + 0.09f, dx) else smooth(-line + 0.09f, -line - 0.09f, dx)
        val seas = smooth(0.50f, 0.68f, fbm(dx * 1.25f + 3.7f, dy * 1.25f + 1.9f, 4, 77))
        val limb = 0.72f + 0.28f * sqrt(max(0f, 1f - min(1f, d2)))
        val glow = (0.98f - 0.24f * seas - 0.05f * fbm(dx * 7f, dy * 7f, 3, 78)) * limb
        for (c in 0..2) {
            val face = MOONFACE[c] * lerp(0.13f, glow, sunlit)
            out[c] = lerp(out[c], max(face, out[c] * 0.9f), edgeOn * moonGlow)
        }
    }

    private fun clouds(x: Float, up: Float, sunDistance: Float, out: FloatArray) {
        if (up < 0.004f) return
        // Seen from below, clouds crowd together and flatten towards the horizon.
        val far = 1f / (up + 0.16f)
        val u = (x - aspect * 0.42f) * far * 1.15f + 21.3f
        val v = far * 2.1f + x * 0.35f
        val bendX = fbm(u * 0.8f, v * 0.8f, 3, 501) - 0.5f
        val bendY = fbm(u * 0.8f + 9f, v * 0.8f + 4f, 3, 503) - 0.5f
        // Broad veils decide where there is cloud at all, fine combed threads give it its texture.
        val high = 1f - 0.75f * smooth(0.36f, 0.62f, up) // the upper sky stays clear for the text
        val veil = fbm(u * 0.62f + bendX, v * 0.95f + bendY, 3, 510)
        val thread = fbm(u * 1.5f + bendX * 3.2f + v * 0.5f, v * 6.5f + bendY * 4.6f, 5, 520)
        val n = veil * 0.62f + thread * 0.38f
        val thick = smooth(0.50f, 0.70f, n) * smooth(0.006f, 0.06f, up) * high
        if (thick <= 0f) return
        val lit = exp(-sunDistance / 0.55f)
        val dayLight = smooth(-8f, 8f, elevation)
        for (c in 0..2) {
            val white = lerp(CLOUD_NIGHT[c], lerp(edge[c], 1f, 0.62f), dayLight)
            val glow = lerp(white, sunTint[c] * 1.02f, low * (0.35f + 0.6f * lit))
            val body = lerp(glow, middle[c] * 0.86f, smooth(0.60f, 0.78f, n) * 0.35f)
            out[c] = lerp(out[c], body, thick * lerp(0.30f, 0.72f, dayLight))
        }
    }

    /** Colour of everything above the waterline. */
    private fun above(x: Float, up: Float, px: Int, soft: Float, out: FloatArray, bodies: Boolean = true) {
        val near = shore[px] + 0.10f
        val alpTop = alps[px]
        if (up > alpTop - soft) sky(x, up, out, bodies)
        val warm = smooth(-5f, 1.5f, elevation) * low
        val light = lerp(0.050f, 1f, smooth(-11f, 16f, elevation))
        if (up < alpTop + soft && up > hillShapes[0][px] - soft) alp(x, up, alpTop, soft, light, warm, out)
        for (i in hills.indices) {
            val h = hills[i]
            val top = (if (bodies) hillTops else hillShapes)[i][px]
            val mistSoft = soft * (if (i == 0) 2.2f else 1.5f)
            val cover = smooth(-mistSoft, mistSoft, top - up)
            if (cover <= 0f || (i == 0 && up < hillShapes[1][px] - soft)) continue
            val under = top - up
            // Woods: every crown catches a little light on top and is dark between.
            val crowns = noise2(x * 300f, up * 210f, h.seed + 8) * 0.6f + noise2(x * 130f, up * 90f, h.seed + 9) * 0.4f
            val roll = fbm(x * h.freq * 5f, up * h.freq * 9f, 3, h.seed + 6)
            for (c in 0..2) {
                val wood = lerp(PINE[c], BANK[c], (0.15f + 0.5f * roll + 0.35f * crowns).coerceIn(0f, 1f)) * light
                val lit = wood + sunTint[c] * warm * 0.13f * crowns * smooth(0.05f, 0f, under)
                val mist = min(0.96f, h.haze * lerp(1f, 0.8f, dark) + (1f - h.haze) * 0.62f * exp(-up / 0.016f))
                out[c] = lerp(out[c], lerp(lit, lerp(edge[c], middle[c], 0.5f), mist), cover)
            }
        }
        if (up < near) forest(x, up, px, soft, light, warm, out)
    }

    /** How sunny the flank of summit [i] is here: a crooked spine divides a lit side from a shaded one, and ribs run down from it. */
    private fun flank(i: Int, x: Float, up: Float): Float {
        val k = peaks[i]
        val below = (k.top - up).coerceAtLeast(0f)
        val straight = x - k.x * aspect
        val drift = (hash(i, 61) - 0.5f) * 0.55f
        val ridge = below * drift + (noise1(below * 19f, i + 50) - 0.5f) * (0.010f + below * 0.62f) + (noise1(below * 61f, i + 70) - 0.5f) * (0.006f + below * 0.16f)
        val off = straight - ridge
        val lean = off / (abs(off) + 0.012f) // left -1, right 1, no jump in between
        val along = off - lean * below * 0.42f
        val ribs = 1f - abs(fbm(along * 30f + 7f * i, below * 6f, 3, 210 + i) * 2f - 1f) * 1.7f
        val spurs = 1f - abs(noise1(along * 21f + noise1(below * 40f, i + 90) * 0.8f, i + 80) * 2f - 1f)
        val edge = 0.007f + below * 0.055f
        val sunny = smooth(-edge, edge, off * (if (lightX > k.x * aspect) 1f else -1f))
        return sunny * 0.58f + (ribs - 0.55f) * 0.38f + (spurs - 0.5f) * 0.24f
    }

    private fun slope(i: Int, x: Float): Float {
        val dx = x - peaks[i].x * aspect
        return peaks[i].top - (if (dx < 0) -dx * peaks[i].left else dx * peaks[i].right)
    }

    /** The alps. Where two summits meet, one flank slides under the other along a crooked gully. */
    private fun alp(x: Float, up: Float, top: Float, soft: Float, light: Float, warm: Float, out: FloatArray) {
        val cover = smooth(-soft, soft, top - up)
        val gx = x + 0.050f * (noise1(up * 46f, 207) - 0.5f) + 0.016f * (noise1(up * 150f, 208) - 0.5f)
        var a = 0; var b = 0; var ha = -9f; var hb = -9f
        for (i in peaks.indices) {
            val h = slope(i, gx)
            if (h > ha) { b = a; hb = ha; a = i; ha = h } else if (h > hb) { b = i; hb = h }
        }
        val mine = 0.5f + 0.5f * smooth(0f, 0.020f, ha - hb)
        val side = if (mine > 0.999f) flank(a, x, up) else lerp(flank(b, x, up), flank(a, x, up), mine)
        val fine = fbm((x + up * 0.4f) * 120f, up * 40f, 3, 230)
        val face = (side - 0.10f * (1f - mine) + (fine - 0.5f) * 0.55f + 0.14f).coerceIn(0f, 1f)
        // Snow lies along the slope, so its edge is broken along the slope too.
        val dir = (x - peaks[a].x * aspect).let { it / (abs(it) + 0.02f) }
        val gully = fbm((x + dir * up * 0.95f) * 34f, (up - dir * x * 0.5f) * 30f, 4, 231)
        val line = 0.090f - (gully - 0.5f) * 0.150f + (fine - 0.5f) * 0.040f
        val snow = smooth(line - 0.004f, line + 0.008f, up) * (0.86f + 0.14f * fine)
        val air = 0.40f + 0.24f * exp(-up / 0.045f)
        for (c in 0..2) {
            val rock = lerp(ROCK_SHADE[c], ROCK_LIT[c], face)
            val white = lerp(SNOW_SHADE[c], 0.99f, smooth(0.15f, 0.75f, face))
            var col = lerp(rock, white, snow) * (light + MOONLIGHT[c] * 0.17f * moonlight * (0.25f + 0.75f * face))
            col = lerp(col, col * 0.55f + ALPENGLOW[c] * lerp(0.42f, 0.62f, snow), warm * face * smooth(0.03f, 0.12f, up))
            out[c] = lerp(out[c], lerp(col, lerp(edge[c], middle[c], 0.55f), air), cover)
        }
    }

    private fun forest(x: Float, up: Float, px: Int, soft: Float, light: Float, warm: Float, out: FloatArray) {
        for (t in treesNear[(x / BUCKET).toInt().coerceIn(0, treesNear.lastIndex)]) {
            val q = (up - t.foot) / t.tall
            if (q < 0f || q > 1.02f) continue
            val dx = x - t.x + 0.0009f * sin(q * 5f + t.seed)
            if (abs(dx) > t.wide * 1.3f) continue
            val left = if (dx < 0) 0 else 1
            // Boughs come in uneven tiers; every tier hangs a little and has its own reach on each side.
            val tiers = 7f + 5f * hash(t.seed, 21)
            val tierPos = (1f - q) * tiers + 0.35f * left + 0.5f * noise1(q * 13f + t.seed, 22)
            val tier = floor(tierPos).toInt(); val along = tierPos - tier
            val reach = 0.66f + 0.5f * hash2(tier, t.seed, 23 + left)
            val body = max(0f, 1f - q).pow(0.86f) * (0.42f + 0.58f * along.pow(0.75f)) * reach
            val ragged = 0.10f * (noise1((abs(dx) * 900f + q * 160f), t.seed + left) - 0.5f)
            val half = t.wide * max(0.028f, body + ragged * body)
            val cover = smooth(half + soft, half - soft, abs(dx)) * smooth(1.02f, 0.985f, q)
            if (cover <= 0f) continue
            val rimLight = warm * smooth(half * 0.35f, half, abs(dx)) * (if ((sunX > t.x) == (dx > 0)) 1f else 0f)
            val tone = 0.75f + 0.5f * hash2(tier, t.seed, 31)
            for (c in 0..2) {
                val col = lerp(PINE[c] * tone, edge[c] * 0.72f, t.far * 0.42f) * lerp(0.42f, 1f, light) + sunTint[c] * rimLight * 0.16f
                out[c] = lerp(out[c], col * lerp(0.30f, 1f, light), cover)
            }
        }
        // Grass blades fray the upper edge of the bank.
        val blades = 0.0030f * noise1(x * 520f, 95) * noise1(x * 90f, 96)
        val bank = smooth(-soft, soft, shore[px] + blades - up)
        if (bank > 0f) {
            val depth = ((shore[px] - up) / (shore[px] + 0.004f)).coerceIn(0f, 1f)
            val patch = fbm(x * 30f, up * 70f, 3, 93)
            val stalk = noise1(x * 430f + up * 60f, 94)
            val tone = (0.62f * smooth(0.35f, 0.75f, patch) * (1f - 0.7f * depth) + 0.16f * stalk * (1f - depth)).coerceIn(0f, 1f)
            for (c in 0..2) {
                val grass = lerp(PINE[c] * 0.62f, BANK[c], tone) * light + sunTint[c] * warm * 0.10f * (1f - depth) * patch
                out[c] = lerp(out[c], lerp(grass, edge[c] * 0.6f, 0.07f), bank)
            }
        }
        for (k in rocks) {
            val dx = (x - k.x) / k.wide; val dy = (up - k.y) / k.tall
            if (abs(dx) > 1.2f || dy < -0.6f || dy > 1.2f) continue
            val bump = 0.74f + 0.48f * noise1(dx * 3.1f + k.seed * 3f, 106)
            val inside = smooth(1f + soft / k.tall, 1f - soft / k.tall, (dx * dx + dy * dy) / (bump * bump))
            if (inside <= 0f) continue
            val top = (0.30f + 0.62f * dy.coerceIn(0f, 1f) + 0.22f * (if (lightX > k.x) dx else -dx) + 0.20f * (noise2(dx * 3f, dy * 3f, k.seed + 110) - 0.5f)).coerceIn(0f, 1f)
            for (c in 0..2) out[c] = lerp(out[c], lerp(PINE[c] * 0.9f, lerp(ROCK_LIT[c], BANK[c], 0.35f) * 0.88f, top) * light + sunTint[c] * warm * 0.12f * top, inside)
        }
    }

    private fun landTop(px: Int) = max(alps[px], max(hillTops[0][px], hillTops[1][px]))

    private fun water(x: Float, down: Float, out: FloatArray) {
        val depth = (down / (1f - hy)).coerceIn(0f, 1f)
        // Waves look small and packed far away, long and wide up close.
        val far = 1f / (depth + 0.055f)
        val wave = fbm(x * far * 2.2f, far * 9f, 3, 601) - 0.5f
        val ripple = noise2(x * far * 6.5f + 3f, far * 24f, 611) - 0.5f
        val push = (wave * 0.10f + ripple * 0.028f) * depth.pow(0.75f)
        val mx = (x + ripple * 0.006f * depth).coerceIn(0f, aspect - 1e-3f)
        val up = max(0.0006f, down * 1.02f + push)
        val rim = smooth(0.0026f, 0.0004f, down) * smooth(0.42f, 0.66f, noise1(x * 46f, 107)) // where land meets water
        above(mx, up, (mx * height).toInt().coerceIn(0, width - 1), 1.4f / height + 0.004f * depth, out, bodies = false)
        val fresnel = lerp(0.96f, 0.66f, smooth(0f, 1f, depth))
        val lit = lerp(0.10f, 1f, smooth(-10f, 14f, elevation))
        for (c in 0..2) out[c] = lerp(lerp(DEEP[c] * lit, out[c] * 0.95f, fresnel), edge[c], rim * 0.55f)
        // Light path: every wave that tilts just right flashes, close to the line below the sun or moon.
        val bodyX: Float; val strength: Float; val tint: FloatArray
        if (elevation > -1.5f) { bodyX = sunX; strength = lerp(0.42f, 1.15f, low) * smooth(-1.5f, 1f, elevation); tint = sunTint }
        else if (moonUp) { bodyX = moonX; strength = 0.62f * moonGlow; tint = MOONLIGHT }
        else return
        val bodyY = if (elevation > -1.5f) sunY else moonY
        val land = landTop((bodyX * height).toInt().coerceIn(0, width - 1))
        val seen = smooth(-0.012f, 0.014f, bodyY - land)
        val spread = 0.013f + 0.062f * depth
        val off = abs(x - bodyX) / spread
        if (off > 3.2f) return
        val sparkle = noise2(x * far * 7f + 17f, far * 58f, 621) * 0.55f + noise2(x * far * 19f, far * 120f, 622) * 0.45f
        val limit = 0.40f + 0.17f * off * off * 0.55f + 0.10f * depth
        val flash = smooth(limit, limit + 0.12f, sparkle) * exp(-off * off * 0.42f)
        val sheen = 0.24f * exp(-off * off * 0.55f) * (1f - 0.5f * depth)
        for (c in 0..2) out[c] = screen(out[c], min(1f, tint[c] * 1.05f) * strength * seen * (flash * (1f - 0.35f * depth) + sheen))
    }

    /** Fills the rows [from] until [to] of [pixels] with opaque ARGB colours. */
    fun paintRows(pixels: IntArray, from: Int, to: Int) {
        val c = FloatArray(3)
        val soft = 0.75f / height
        for (row in from until to) {
            val y = (row + 0.5f) / height
            for (px in 0 until width) {
                val x = (px + 0.5f) / height
                if (y <= hy) above(x, hy - y, px, soft, c) else water(x, y - hy, c)
                if (scene.dimmed) {
                    // The sun keeps its light; everything else steps back and turns a little bluer.
                    val near = if (elevation > -2f && y <= hy) exp(-hypot(x - sunX, hy - y - sunY) / 0.050f) else 0f
                    val keep = (near * 1.6f).coerceAtMost(1f)
                    c[0] *= lerp(0.66f, 1f, keep); c[1] *= lerp(0.71f, 1f, keep); c[2] *= lerp(0.80f, 1f, keep)
                }
                // Half a step of noise hides the bands a smooth sky shows on a phone.
                val grain = (hash2(px, row, 999) - 0.5f) / 255f * 1.6f
                val r = ((c[0] + grain).coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                val g = ((c[1] + grain).coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                val b = ((c[2] + grain).coerceIn(0f, 1f) * 255f + 0.5f).toInt()
                pixels[row * width + px] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }

    companion object {
        /** Overhead and horizon colour of an hour, for the moment before the picture is ready. */
        fun quickColors(hour: Float): Pair<Int, Int> = SkyPainter(2, 2, SkyScene(hour)).run { argb(zenith) to argb(middle) }
        private fun argb(c: FloatArray) = (0xFF shl 24) or ((c[0] * 255).toInt() shl 16) or ((c[1] * 255).toInt() shl 8) or (c[2] * 255).toInt()

        private const val BUCKET = 0.02f
        /** Sun height in degrees to the colours overhead, halfway and at the horizon. */
        private val KEYS = listOf(
            -60f to intArrayOf(0x050A18, 0x0A1530, 0x1B2B4B),
            -16f to intArrayOf(0x060C1E, 0x0E1C3E, 0x24375C),
            -8f to intArrayOf(0x0E1C42, 0x2B3D6E, 0x6F6A8E),
            -3f to intArrayOf(0x1F3870, 0x75709F, 0xF0855F),
            1f to intArrayOf(0x35598F, 0xB49AB4, 0xFF9C55),
            8f to intArrayOf(0x3E6CA8, 0xBDB4C2, 0xFFC27E),
            15f to intArrayOf(0x3A76BC, 0x9DBEDD, 0xFBE6C6),
            26f to intArrayOf(0x3279C6, 0x82B4E1, 0xD9E9F3),
            60f to intArrayOf(0x2469BA, 0x69A6DF, 0xC9E1F1),
        )
        private val VENUS = rgb(0xC9A0B4)
        private val MILKY = rgb(0xB9C6EE)
        private val MOONLIGHT = rgb(0xCFDDF6)
        private val MOONFACE = rgb(0xF6F2E6)
        private val CLOUD_NIGHT = rgb(0x1D2B49)
        private val ROCK_LIT = rgb(0x7C8291)
        private val ROCK_SHADE = rgb(0x3C4660)
        private val SNOW_SHADE = rgb(0x8FA5C9)
        private val ALPENGLOW = rgb(0xFF8A5C)
        private val PINE = rgb(0x1C3432)
        private val BANK = rgb(0x4E5F45)
        private val DEEP = rgb(0x16384F)
    }
}

private fun rgb(v: Int) = floatArrayOf((v shr 16 and 255) / 255f, (v shr 8 and 255) / 255f, (v and 255) / 255f)
private fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun mix3(a: FloatArray, b: FloatArray, t: Float) = FloatArray(3) { lerp(a[it], b[it], t) }
private fun screen(a: Float, b: Float) = 1f - (1f - a) * (1f - min(b, 1f))
private fun smooth(from: Float, to: Float, v: Float): Float {
    val t = ((v - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

private fun hash2(x: Int, y: Int, seed: Int): Float {
    var h = x * 374761393 + y * 668265263 + seed * 1274126177
    h = (h xor (h ushr 13)) * 1103515245
    return ((h xor (h ushr 16)) and 0xFFFFFF) / 16777216f
}

private fun hash(x: Int, seed: Int) = hash2(x, 0, seed)

private fun noise1(x: Float, seed: Int): Float {
    val i = floor(x).toInt(); val f = x - i
    return lerp(hash2(i, 0, seed), hash2(i + 1, 0, seed), f * f * (3f - 2f * f))
}

private fun noise2(x: Float, y: Float, seed: Int): Float {
    val ix = floor(x).toInt(); val iy = floor(y).toInt()
    val fx = x - ix; val fy = y - iy
    val u = fx * fx * (3f - 2f * fx); val v = fy * fy * (3f - 2f * fy)
    return lerp(
        lerp(hash2(ix, iy, seed), hash2(ix + 1, iy, seed), u),
        lerp(hash2(ix, iy + 1, seed), hash2(ix + 1, iy + 1, seed), u), v,
    )
}

private fun fbm(x: Float, y: Float, octaves: Int, seed: Int): Float {
    var sum = 0f; var a = 0.5f; var px = x; var py = y; var norm = 0f
    for (o in 0 until octaves) {
        sum += a * noise2(px, py, seed + o); norm += a
        val t = px * 1.62f + py * 1.18f; py = -px * 1.18f + py * 1.62f; px = t; a *= 0.5f
    }
    return sum / norm
}
