package com.etrisad.zenith.ui.components

import java.util.Calendar
import com.etrisad.zenith.util.TimeWindow
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.time.LocalTime

/** The countdown of Lockdown, Grace Period and Bedtime: how far the sun is on its way to the next change. */
@Composable
fun ScheduleRing(
    window: TimeWindow,
    currentTime: LocalTime,
    dayOfWeek: Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK),
    endsInLabel: String,
    startsInLabel: String = AppStringsHolder.current.t(StringKey.Text.startsIn),
    activeBody: SkyBody = SkyBody.SUN,
    activeColor: Color = MaterialTheme.colorScheme.primary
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

    SkyArc(
        progress = animatedProgress,
        modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
        body = if (isActive) activeBody else SkyBody.SUN,
        color = if (isActive) activeColor else MaterialTheme.colorScheme.primary,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(remainingText, style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"), modifier = Modifier.padding(bottom = 16.dp))
    }
}
