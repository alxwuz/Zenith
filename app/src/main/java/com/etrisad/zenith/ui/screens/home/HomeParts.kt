package com.etrisad.zenith.ui.screens.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import com.etrisad.zenith.ui.components.cardGround
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.AppIcon
import com.etrisad.zenith.ui.components.focus.limitStatus
import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.sun
import com.etrisad.zenith.ui.viewmodel.DailyUsage
import com.etrisad.zenith.util.readableTime
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Calendar

/** Grows from 0 to 1 with a soft spring, one after the other. */
@Composable
private fun rememberGrowth(index: Int): Animatable<Float, *> {
    val still = LocalReduceMotion.current
    val growth = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (still) return@LaunchedEffect
        kotlinx.coroutines.delay(120L + index * 45L)
        growth.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 170f))
    }
    return growth
}

@Composable
internal fun QuickActions(preferences: UserPreferences, now: Long, onPomodoro: () -> Unit, onBedtime: () -> Unit, onStats: () -> Unit, over: GraphicsLayer) {
    val isRunning = preferences.pomodoroEnabled && preferences.pomodoroSessionEndTimestamp > now
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickAction(ZenithIcons.Timer, "Pomodoro", if (!isRunning) "Start" else if (preferences.pomodoroBreakEndTimestamp > now) "Break" else "Running", isRunning, over, onPomodoro)
        QuickAction(ZenithIcons.Bedtime, "Bedtime", if (preferences.bedtimeEnabled) preferences.bedtimeStartTime else "Off", false, over, onBedtime)
        QuickAction(ZenithIcons.Analytics, "Stats", "All days", false, over, onStats)
    }
}

@Composable
private fun RowScope.QuickAction(icon: MaterialSymbol, title: String, status: String, isOn: Boolean, over: GraphicsLayer, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = if (isOn) colors.onPrimary else colors.onSurface
    Column(
        Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).then(if (isOn) Modifier.background(colors.primary) else Modifier.cardGround(over))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp)
    ) {
        ZenithIcon(icon, contentDescription = null, tint = ink)
        Spacer(Modifier.height(10.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = ink, maxLines = 1)
        Text(status, style = MaterialTheme.typography.bodySmall, color = if (isOn) ink.copy(alpha = 0.75f) else colors.onSurfaceVariant, maxLines = 1)
    }
}

/** Every limit as a ring around the icon: the ring is the time that is left, and it empties like a clock. */
@Composable
internal fun LimitRings(limits: List<ShieldEntity>, now: Long, onClick: (ShieldEntity) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val day = remember(now) { Calendar.getInstance().get(Calendar.DAY_OF_WEEK) }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, bottom = 16.dp)) {
        limits.forEachIndexed { index, shield ->
            val status = limitStatus(shield, now, day)
            val growth = rememberGrowth(index)
            Column(
                Modifier.width(88.dp).clip(RoundedCornerShape(16.dp)).clickable { onClick(shield) }.padding(vertical = 6.dp)
                    .clearAndSetSemantics { contentDescription = "${shield.appName}, ${status.value} ${status.note}" },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val line = 5.dp.toPx()
                        val area = Size(size.width - line, size.height - line)
                        val start = Offset(line / 2, line / 2)
                        drawArc(if (status.isLow && status.used >= 1f) colors.error else colors.surfaceVariant, 0f, 360f, false, start, area, style = Stroke(line))
                        val left = (1f - status.used).coerceIn(0f, 1f) * growth.value
                        if (left > 0.005f) {
                            val tone = if (status.isQuiet) colors.outline else if (status.isLow) colors.error else colors.primary
                            drawArc(tone, -90f, -360f * left.coerceAtMost(1f), false, start, area, style = Stroke(line, cap = StrokeCap.Round))
                        }
                    }
                    AppIcon(shield.packageName, Modifier.size(44.dp), alpha = if (status.isQuiet || status.used >= 1f) 0.45f else 1f)
                }
                Spacer(Modifier.height(8.dp))
                Text(status.value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (status.isLow) colors.error else colors.onSurface, maxLines = 1)
                Text(shield.appName, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

/** The last seven days. Today is the sun; the dotted line is the daily target. A tap opens that day. */
@Composable
internal fun WeekBars(history: List<DailyUsage>, targetMillis: Long, onDay: (Long) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val byDay = remember(history) { history.associateBy { Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate() } }
    val days = (6L downTo 0L).map { today.minusDays(it) }
    val most = maxOf(days.maxOf { byDay[it]?.totalTime ?: 0L }, targetMillis, 3_600_000L)
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp).height(178.dp).drawWithContent {
            drawContent()
            if (targetMillis <= 0L) return@drawWithContent
            // The bars stand between the time above them and the day below them.
            val y = LABEL.toPx() + (size.height - 2 * LABEL.toPx()) * (1f - targetMillis.toFloat() / most)
            drawLine(colors.outline, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx())))
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        days.forEachIndexed { index, date ->
            val used = byDay[date]?.totalTime ?: 0L
            val growth = rememberGrowth(index)
            Column(
                Modifier.weight(1f).fillMaxHeight()
                    .clickable(remember { MutableInteractionSource() }, indication = null, enabled = byDay[date] != null) { byDay[date]?.let { onDay(it.date) } }
                    .clearAndSetSemantics { contentDescription = "${date.dayOfWeek.getDisplayName(TextStyle.FULL, locale)}, ${readableTime(used)}" },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.height(LABEL), contentAlignment = Alignment.TopCenter) {
                    if (used >= 60_000L) Text(shortTime(used), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
                Canvas(Modifier.weight(1f).fillMaxWidth()) {
                    val height = (size.height * used / most * growth.value).coerceIn(3.dp.toPx(), size.height)
                    val round = androidx.compose.ui.geometry.CornerRadius(minOf(8.dp.toPx(), height / 2))
                    val color = if (used < 60_000L) colors.surfaceVariant else if (date == today) colors.sun else colors.primary
                    drawRoundRect(color, Offset(0f, size.height - height), Size(size.width, height), round)
                }
                Box(Modifier.height(LABEL), contentAlignment = Alignment.BottomCenter) {
                    Text(
                        date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false,
                        fontWeight = if (date == today) FontWeight.Bold else FontWeight.Normal, color = if (date == today) colors.onSurface else colors.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private val LABEL = 22.dp

/** "2:05" for two hours and five minutes, "48m" below an hour: there is little room above a bar. */
internal fun shortTime(millis: Long): String {
    val minutes = millis / 60_000L
    return if (minutes < 60) "${minutes}m" else "%d:%02d".format(java.util.Locale.US, minutes / 60, minutes % 60)
}
