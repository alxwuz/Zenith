package com.etrisad.zenith.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.sun
import com.etrisad.zenith.util.readableTime
import kotlin.math.cos
import kotlin.math.sin

private const val HOUR_MS = 3_600_000f

/**
 * The day as the path of the sun: it stands at [now] (0 to 1) of the day, and every ray is one hour.
 * [hours] starts with the hour the day starts in; a longer ray means more phone time.
 */
@Composable
fun SunArc(hours: List<Long>, now: Float, total: Long, dayStartHour: Int, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val reduceMotion = LocalReduceMotion.current
    val rise = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, tween(if (reduceMotion) 0 else 900, easing = FastOutSlowInEasing)) }

    Box(
        modifier.widthIn(max = 440.dp).fillMaxWidth().aspectRatio(1.62f)
            .clearAndSetSemantics { contentDescription = "Screen time today: ${readableTime(total)}" },
        contentAlignment = Alignment.BottomCenter
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val radius = size.width * 0.32f
            val center = Offset(size.width / 2, size.height * 0.87f)
            val ray = size.width * 0.022f
            val longest = size.width * 0.145f
            fun at(day: Float, distance: Float): Offset {
                val angle = Math.PI * (1 - day)
                return Offset(center.x + (cos(angle) * distance).toFloat(), center.y - (sin(angle) * distance).toFloat())
            }
            val topLeft = Offset(center.x - radius, center.y - radius)
            val box = Size(radius * 2, radius * 2)
            val line = Stroke(size.width * 0.008f, cap = StrokeCap.Round)
            val sunAt = now.coerceIn(0f, 1f) * rise.value
            drawArc(colors.surfaceVariant, 180f, 180f, false, topLeft, box, style = line)
            drawArc(colors.sun, 180f, 180f * sunAt, false, topLeft, box, style = line)

            val foot = radius + size.width * 0.045f
            hours.forEachIndexed { index, used ->
                val middle = (index + 0.5f) / hours.size
                if (used >= 60_000L && middle <= sunAt + 0.5f / hours.size) {
                    val length = longest * (used / HOUR_MS).coerceIn(0.08f, 1f) * rise.value
                    drawLine(colors.primary, at(middle, foot), at(middle, foot + length), ray, StrokeCap.Round)
                } else {
                    drawCircle(if (middle < now) colors.primary else colors.outline, ray * 0.28f, at(middle, foot), alpha = if (middle < now) 0.7f else 0.45f)
                }
            }
            drawCircle(colors.surface, size.width * 0.043f, at(sunAt, radius))
            drawCircle(colors.sun, size.width * 0.031f, at(sunAt, radius))
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(bigTime(total), color = colors.onSurface, maxLines = 1, softWrap = false, modifier = Modifier.offset(y = 6.dp))
            Row(Modifier.fillMaxWidth(0.76f)) {
                val label = "%d:00".format(java.util.Locale.US, dayStartHour)
                Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, modifier = Modifier.weight(1f))
                Text(if (dayStartHour == 0) "24:00" else label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

/** Large numbers with small units, like a clock face. */
private fun bigTime(millis: Long) = buildAnnotatedString {
    val number = SpanStyle(fontSize = 60.sp, fontWeight = FontWeight.Normal, letterSpacing = (-2.5).sp)
    val unit = SpanStyle(fontSize = 30.sp, fontWeight = FontWeight.Normal)
    val minutes = millis / 60_000L
    if (minutes >= 60) {
        withStyle(number) { append("${minutes / 60}") }
        withStyle(unit) { append("\u2009h\u2002") }
    }
    withStyle(number) { append("${minutes % 60}") }
    withStyle(unit) { append("\u2009min") }
}
