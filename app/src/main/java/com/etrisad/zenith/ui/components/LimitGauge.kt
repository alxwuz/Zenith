package com.etrisad.zenith.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.components.focus.LimitStatus

/** A limit as a tall glass of water: the water is the time that is left, and the app floats on it. [growth] fills it on opening. */
@Composable
fun LimitGauge(status: LimitStatus, packageName: String, width: Dp, height: Dp, growth: () -> Float, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val isUsedUp = status.isLow && status.used >= 1f
    val left = (1f - status.used).coerceIn(0f, 1f)
    val icon = width - 18.dp
    Box(modifier.size(width, height)) {
        Canvas(Modifier.fillMaxSize()) {
            val round = CornerRadius(size.width / 2)
            val glass = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, round)) }
            drawPath(glass, colors.onSurface, alpha = 0.13f)
            val top = size.height * (1f - (if (status.isQuiet) 0.55f else left) * growth())
            clipPath(glass) {
                if (status.isQuiet) {
                    // Paused: only a hatched hint of the water.
                    val step = 9.dp.toPx()
                    var x = -size.height
                    while (x < size.width) {
                        val start = Offset(x, size.height)
                        val end = Offset(x + (size.height - top), top)
                        drawLine(colors.onSurfaceVariant, start, end, 2.5.dp.toPx(), alpha = 0.45f)
                        x += step
                    }
                } else if (left > 0f) {
                    drawRect(if (status.isLow) colors.error else colors.primary, Offset(0f, top), Size(size.width, size.height - top))
                }
            }
            if (isUsedUp) {
                val line = 3.dp.toPx()
                drawRoundRect(colors.error, Offset(line / 2, line / 2), Size(size.width - line, size.height - line), CornerRadius((size.width - line) / 2), style = Stroke(line))
            }
        }
        AppIcon(
            packageName,
            Modifier.align(Alignment.TopCenter).offset {
                val room = (height - icon - 18.dp).toPx()
                androidx.compose.ui.unit.IntOffset(0, (9.dp.toPx() + room * (if (status.isQuiet) 0.5f else 1f - left * growth())).toInt())
            }.size(icon),
            alpha = if (status.isQuiet || isUsedUp) 0.5f else 1f
        )
    }
}
