package com.etrisad.zenith.ui.screens.home

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.drawscope.clipRect
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.service.line
import com.etrisad.zenith.service.nextBlock
import com.etrisad.zenith.ui.components.LimitGauge
import com.etrisad.zenith.ui.components.focus.LimitStatus
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.focus.limitStatus
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons
import com.etrisad.zenith.ui.theme.LocalReduceMotion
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

/** What closes apps next, and the way to Bedtime and Pomodoro. */
@Composable
internal fun NextRow(schedules: List<ScheduleEntity>, preferences: UserPreferences, now: Long, onSchedules: () -> Unit, onBedtime: () -> Unit, onPomodoro: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val next = remember(schedules, preferences, now) {
        val clock = Calendar.getInstance().apply { timeInMillis = now }
        nextBlock(schedules, preferences, clock.get(Calendar.DAY_OF_WEEK), clock.get(Calendar.HOUR_OF_DAY) * 60 + clock.get(Calendar.MINUTE)) to clock.get(Calendar.DAY_OF_WEEK)
    }
    val isRunning = preferences.pomodoroEnabled && preferences.pomodoroSessionEndTimestamp > now
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 14.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val (block, today) = next
        Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { if (block?.isBedtime == true) onBedtime() else onSchedules() }.padding(horizontal = 10.dp, vertical = 4.dp)) {
            Text(if (block?.isNow == true) "Now" else "Next", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Text(
                block?.line(today) ?: "Nothing planned",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(colors.onSurface.copy(alpha = 0.1f)).clickable(role = Role.Button, onClick = onBedtime),
            contentAlignment = Alignment.Center
        ) { ZenithIcon(ZenithIcons.Bedtime, contentDescription = "Bedtime", tint = colors.onSurface) }
        Box(
            Modifier.heightIn(min = 48.dp).clip(CircleShape).background(colors.primary).clickable(role = Role.Button, onClick = onPomodoro).padding(horizontal = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            // With large letters the word would push "Next" away.
            if (LocalDensity.current.fontScale > 1.25f) ZenithIcon(ZenithIcons.Timer, contentDescription = "Pomodoro", tint = colors.onPrimary) else Text(
                if (!isRunning) "Pomodoro" else if (preferences.pomodoroBreakEndTimestamp > now) "On a break" else "Focusing",
                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = colors.onPrimary, maxLines = 1
            )
        }
    }
}


/** The limits as glasses of water, the most urgent first. More than four slide in from the side. */
@Composable
internal fun LimitGauges(limits: List<ShieldEntity>, now: Long, onClick: (ShieldEntity) -> Unit) {
    val day = remember(now) { Calendar.getInstance().get(Calendar.DAY_OF_WEEK) }
    // Wider with large letters, so a name is not broken or cut.
    val cell = 88.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, bottom = 16.dp)) {
        limits.forEachIndexed { index, shield -> GaugeCell(shield, limitStatus(shield, now, day), 54.dp, 98.dp, index, Modifier.width(cell).clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button) { onClick(shield) }) }
    }
}

/** A gauge with its words. With [isTall] it also says what the limit is. */
@Composable
internal fun GaugeCell(shield: ShieldEntity, status: LimitStatus, width: Dp, height: Dp, index: Int, modifier: Modifier, isTall: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val growth = rememberGrowth(index)
    Column(
        modifier.semantics(mergeDescendants = true) {}.padding(vertical = 6.dp).clearAndSetSemantics { contentDescription = "${shield.appName}, ${status.value}${if (status.isQuiet || status.isLow && status.used >= 1f) "" else " left"} ${status.note}" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LimitGauge(status, shield.packageName, width, height, growth = { growth.value })
        Spacer(Modifier.height(8.dp))
        Text(status.value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (status.isLow) colors.error else colors.onSurface, maxLines = 2, textAlign = TextAlign.Center)
        if (isTall) Text(status.note, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        Text(
            shield.appName, style = MaterialTheme.typography.bodySmall, fontWeight = if (isTall) FontWeight.Bold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (isTall) colors.onSurface else colors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

/** The last seven days. The dotted line is the daily target; what went over it today is red. A tap opens that day. */
@Composable
internal fun WeekBars(history: List<DailyUsage>, targetMillis: Long, onDay: (Long) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    val byDay = remember(history) { history.associateBy { Instant.ofEpochMilli(it.date).atZone(zone).toLocalDate() } }
    val days = (6L downTo 0L).map { today.minusDays(it) }
    val most = maxOf(days.maxOf { byDay[it]?.totalTime ?: 0L }, targetMillis, 3_600_000L)
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    // Seven columns are narrow: the letters here grow a little, not all the way.
    val scale = LocalDensity.current.fontScale
    val cap = minOf(1f, 1.2f / scale)
    val isLarge = scale > 1.25f
    val label = if (isLarge) 28.dp else LABEL
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp).height(178.dp).drawWithContent {
            drawContent()
            if (targetMillis <= 0L) return@drawWithContent
            // The bars stand between the time above them and the day below them.
            val y = label.toPx() + (size.height - 2 * label.toPx()) * (1f - targetMillis.toFloat() / most)
            drawLine(colors.outline, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 5.dp.toPx())))
        },
        horizontalArrangement = Arrangement.spacedBy(if (isLarge) 2.dp else 6.dp)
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
                Box(Modifier.height(label), contentAlignment = Alignment.TopCenter) {
                    if (used >= 60_000L) Text(shortTime(used), style = MaterialTheme.typography.labelSmall.let { it.copy(fontSize = it.fontSize * cap, letterSpacing = 0.sp) }, color = colors.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
                Canvas(Modifier.weight(1f).fillMaxWidth()) {
                    val height = (size.height * used / most * growth.value).coerceIn(3.dp.toPx(), size.height)
                    val round = androidx.compose.ui.geometry.CornerRadius(minOf(8.dp.toPx(), height / 2))
                    val color = if (used < 60_000L) colors.surfaceVariant else if (date == today) colors.primary else colors.primary.copy(alpha = 0.55f)
                    drawRoundRect(color, Offset(0f, size.height - height), Size(size.width, height), round)
                    if (date == today && targetMillis in 1 until used) {
                        val over = height * (used - targetMillis) / used
                        clipRect(bottom = size.height - height + over) { drawRoundRect(colors.error, Offset(0f, size.height - height), Size(size.width, height), round) }
                    }
                }
                Box(Modifier.height(label), contentAlignment = Alignment.BottomCenter) {
                    Text(
                        date.dayOfWeek.getDisplayName(if (isLarge) TextStyle.NARROW else TextStyle.SHORT, locale), style = MaterialTheme.typography.labelMedium.let { it.copy(fontSize = it.fontSize * cap) }, maxLines = 1, softWrap = false,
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
