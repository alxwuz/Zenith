package com.etrisad.zenith.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.theme.moonColor
import com.etrisad.zenith.ui.theme.sunColor
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

/** Which body travels along a [SkyArc]. */
enum class SkyBody { SUN, MOON, NONE }

/**
 * Zenith's one motif: the sun's way over the horizon. It rises on the left at 0, stands at its zenith halfway and
 * sets on the right at 1; the way behind it is faint, the way still to go is lit. [content] stands on the horizon.
 *
 * [bars] (0..1 each) grow outwards from the arc, spread evenly over it; tapping one reports its index, tapping
 * elsewhere reports null.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SkyArc(
    progress: Float,
    modifier: Modifier = Modifier,
    body: SkyBody = SkyBody.SUN,
    color: Color = MaterialTheme.colorScheme.primary,
    bodyColor: Color = if (body == SkyBody.MOON) moonColor else sunColor,
    faint: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
    maxRadius: Dp = 156.dp,
    bodySize: Dp = 32.dp,
    bars: List<Float> = emptyList(),
    selectedBar: Int? = null,
    onBarTap: ((Int?) -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val barRoom = if (bars.isEmpty()) bodySize / 2 else BarLength + BarGap
    BoxWithConstraints(modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        val radius = minOf(maxRadius, (maxWidth - barRoom * 2) / 2)
        // Without bars the exact spot says nothing, so the body keeps clear of the horizon and of what is below it.
        val at = progress.coerceIn(0f, 1f).let { if (bars.isEmpty() && body != SkyBody.NONE) 0.07f + it * 0.86f else it }
        val angle = PI * (1 + at)
        val x = cos(angle).toFloat()
        val y = sin(angle).toFloat()
        Box(Modifier.size((radius + barRoom) * 2, radius + barRoom)) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .then(
                        if (onBarTap == null || bars.isEmpty()) Modifier else Modifier.pointerInput(bars.size, radius) {
                            detectTapGestures { tap ->
                                val dx = tap.x - size.width / 2f
                                val dy = size.height - tap.y
                                val far = hypot(dx, dy) > radius.toPx() * 0.72f
                                val share = 1f - (atan2(dy, dx) / PI.toFloat())
                                onBarTap(if (far) (share * bars.size).toInt().coerceIn(0, bars.lastIndex) else null)
                            }
                        }
                    )
            ) {
                val r = radius.toPx()
                val middle = Offset(size.width / 2f, size.height)
                fun point(share: Float, distance: Float): Offset {
                    val a = PI * (1 + share)
                    return middle + Offset(cos(a).toFloat(), sin(a).toFloat()) * distance
                }
                fun arc(from: Float, to: Float, tint: Color, width: Dp) {
                    if (to > from) drawArc(
                        tint, 180f + from * 180f, (to - from) * 180f, useCenter = false,
                        topLeft = middle - Offset(r, r), size = Size(r * 2, r * 2), style = Stroke(width.toPx(), cap = StrokeCap.Round),
                    )
                }
                // Both ends stop short of the body itself.
                val gap = if (body == SkyBody.NONE) 0f else (bodySize.toPx() * 0.85f) / (r * PI.toFloat())
                if (body == SkyBody.NONE) {
                    arc(0f, 1f, faint, 2.dp)
                } else {
                    if (at - gap > 0.03f) arc(0f, at - gap, faint, 2.dp) // a tiny stub under the sun looks like dirt
                    if (at + gap < 0.97f) arc(at + gap, 1f, if (bars.isEmpty()) color.copy(alpha = 0.85f) else faint, if (bars.isEmpty()) 4.dp else 2.dp)
                    val glow = bodySize.toPx() * 1.6f
                    val centre = point(at, r)
                    drawCircle(Brush.radialGradient(listOf(bodyColor.copy(alpha = 0.3f), Color.Transparent), centre, glow), glow, centre)
                }
                val barWidth = (r * PI.toFloat() / bars.size.coerceAtLeast(1) * 0.42f).coerceAtMost(8.dp.toPx())
                bars.forEachIndexed { i, share ->
                    if (share <= 0f) return@forEachIndexed
                    val where = (i + 0.5f) / bars.size
                    val start = r + BarGap.toPx()
                    drawLine(
                        color.copy(alpha = if (selectedBar == null || selectedBar == i) 1f else 0.35f),
                        point(where, start + barWidth / 2),
                        point(where, start + barWidth / 2 + (BarLength.toPx() - barWidth) * share.coerceIn(0f, 1f)),
                        barWidth, StrokeCap.Round,
                    )
                }
                val line = faint.copy(alpha = (faint.alpha * 1.8f).coerceAtMost(1f))
                drawLine(
                    Brush.horizontalGradient(0f to Color.Transparent, 0.12f to line, 0.88f to line, 1f to Color.Transparent),
                    Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx(),
                )
            }
            val bodyModifier = Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset((x * radius.toPx()).roundToInt(), (y * radius.toPx() + bodySize.toPx() / 2).roundToInt()) }
                .size(bodySize)
            when (body) {
                SkyBody.SUN -> Box(bodyModifier.background(bodyColor, MaterialShapes.Sunny.toShape()))
                SkyBody.MOON -> Icon(Icons.Filled.Bedtime, contentDescription = null, tint = bodyColor, modifier = bodyModifier)
                SkyBody.NONE -> Unit
            }
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
                content = content,
            )
        }
    }
}

private val BarLength = 30.dp
private val BarGap = 8.dp
