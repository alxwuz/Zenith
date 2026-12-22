package com.etrisad.zenith.ui.components

import java.util.Calendar
import com.etrisad.zenith.util.TimeWindow
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalTime

/** The wavy countdown ring of Lockdown, Grace Period and Bedtime. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ScheduleRing(
    window: TimeWindow,
    currentTime: LocalTime,
    dayOfWeek: Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK),
    activeIcon: ImageVector,
    endsInLabel: String,
    idleIcon: ImageVector = Icons.Outlined.Schedule,
    startsInLabel: String = AppStringsHolder.current.t(StringKey.Text.startsIn),
    activeColor: Color = MaterialTheme.colorScheme.tertiary
) {
    val now = currentTime.hour * 60 + currentTime.minute
    val isActive = window.isActive(dayOfWeek, now)
    val dayMinutes = 24 * 60
    // Both can cross midnight, so they are counted around the clock.
    val total = (window.endMinutes - window.startMinutes + dayMinutes) % dayMinutes
    val untilEnd = (window.endMinutes - now + dayMinutes) % dayMinutes
    val untilStart = window.minutesUntilStart(dayOfWeek, now)
    val label = if (isActive) endsInLabel else startsInLabel
    val remainingText = (if (isActive) untilEnd else untilStart)?.let {
        listOfNotNull(
            "${it / dayMinutes}d".takeIf { _ -> it >= dayMinutes },
            "${it % dayMinutes / 60}h".takeIf { _ -> it >= 60 },
            "${it % 60}m".takeIf { _ -> it < dayMinutes }
        ).joinToString(" ")
    } ?: "–"
    val progressValue = when {
        isActive -> 1f - untilEnd.toFloat() / total
        untilStart == null -> 0f
        else -> (1f - untilStart.toFloat() / dayMinutes).coerceAtLeast(0f)
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progressValue,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "progress"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "wavy")
    val waveAmplitude by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "amplitude"
    )
    val iconScale by infiniteTransition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "iconScale"
    )

    val density = LocalDensity.current
    val strokeWidthPx = remember(density) { with(density) { 4.dp.toPx() } }
    val accentColor = if (isActive) activeColor else MaterialTheme.colorScheme.secondary

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(240.dp)
            .padding(16.dp)
    ) {
        CircularWavyProgressIndicator(
            progress = { animatedProgress },
            modifier = Modifier.fillMaxSize(),
            color = accentColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
            stroke = Stroke(width = strokeWidthPx),
            trackStroke = Stroke(width = strokeWidthPx),
            amplitude = { waveAmplitude },
            wavelength = 48.dp
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (isActive) activeIcon else idleIcon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier
                    .size(32.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = remainingText,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Black
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
