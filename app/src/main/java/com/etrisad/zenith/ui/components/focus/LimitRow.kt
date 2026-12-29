package com.etrisad.zenith.ui.components.focus

import com.etrisad.zenith.ui.theme.LocalReduceMotion
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.service.ParsedSchedule
import com.etrisad.zenith.ui.components.AppIcon
import com.etrisad.zenith.ui.components.overlay.effectivePeriodUses
import com.etrisad.zenith.util.readableMinutes
import com.etrisad.zenith.util.readableTime
import java.util.Calendar

/** What a limit shows: a big value, a small note, and how much is used (0 to 1). */
data class LimitStatus(val value: String, val note: String, val used: Float, val isReached: Boolean = false, val isQuiet: Boolean = false, val pace: WeekPace? = null)

/** The saved rest is as old as the last look at the app. [used] counts for this limit: today, or the whole week. */
fun ShieldEntity.withUsed(used: Long): ShieldEntity = copy(remainingTimeMillis = (timeLimitMinutes * 60_000L - used).coerceAtLeast(0L))

/** "Break for 52 min", but "24 min left of 30 min". */
fun LimitStatus.spoken(): String = value + (if (value.first().isDigit() && !note.endsWith("left")) " left" else "") + " " + note + (pace?.let { ", ${it.line}" } ?: "")

/** How often the app may still be opened, and how many emergencies are left. */
fun usesLeftLine(shield: ShieldEntity, now: Long): String {
    val opens = (shield.maxUsesPerPeriod - effectivePeriodUses(shield.currentPeriodUses, shield.lastPeriodResetTimestamp, shield.refreshPeriodMinutes, now)).coerceAtLeast(0)
    val emergencies = shield.emergencyUseCount
    return "$opens of ${shield.maxUsesPerPeriod} ${if (shield.maxUsesPerPeriod == 1) "open" else "opens"} left" + if (shield.maxEmergencyUses > 0) ", $emergencies ${if (emergencies == 1) "emergency" else "emergencies"}" else ""
}

/** What counts for the limit: [usedToday], and for a weekly one the days since Monday too. */
@Composable
fun rememberUsedOfLimit(shield: ShieldEntity?, usedToday: Long): Long {
    val repository = (LocalContext.current.applicationContext as ZenithApplication).shieldRepository
    val used by produceState(usedToday, shield?.packageName, shield?.limitPeriod, usedToday) { value = if (shield == null) usedToday else repository.usageForLimit(shield, usedToday) }
    return used
}

fun limitStatus(shield: ShieldEntity, now: Long, dayOfWeek: Int): LimitStatus {
    val limit = shield.timeLimitMinutes * 60_000L
    val left = shield.remainingTimeMillis.coerceIn(0L, limit.coerceAtLeast(0L))
    val used = if (limit > 0) 1f - left.toFloat() / limit else 0f
    val isPaused = shield.isPaused && (shield.pauseEndTimestamp == 0L || now < shield.pauseEndTimestamp)
    if (isPaused) {
        val note = if (shield.pauseEndTimestamp == 0L) "until you resume" else "for ${readableTime(shield.pauseEndTimestamp - now, roundUp = true)}"
        return LimitStatus("Paused", note, used, isQuiet = true)
    }
    if (dayOfWeek !in shield.activeDays) return LimitStatus("Off", "not today", used, isQuiet = true)
    val weekly = shield.limitPeriod == LimitPeriod.WEEKLY
    if (limit > 0 && left <= 0L) return LimitStatus("Limit reached", if (weekly) "this week" else "today", 1f, isReached = true)
    val pace = weekPace(shield, limit - left, now)
    val uses = effectivePeriodUses(shield.currentPeriodUses, shield.lastPeriodResetTimestamp, shield.refreshPeriodMinutes, now)
    if (shield.maxUsesPerPeriod in 1..uses) {
        val wait = shield.lastPeriodResetTimestamp + shield.refreshPeriodMinutes * 60_000L - now
        return LimitStatus("Break", "for ${readableTime(wait.coerceAtLeast(0L), roundUp = true)}", if (limit > 0) used else 1f, pace = pace)
    }
    if (limit <= 0) return LimitStatus("${shield.maxUsesPerPeriod - uses}", "of ${shield.maxUsesPerPeriod} ${if (shield.maxUsesPerPeriod == 1) "open" else "opens"} left", uses.toFloat() / shield.maxUsesPerPeriod.coerceAtLeast(1))
    return LimitStatus(
        readableTime(left, roundUp = true), "of ${readableMinutes(shield.timeLimitMinutes)}${if (weekly) " a week" else ""}", used, pace = pace
    )
}

/** Time left as a bar that empties. The same everywhere: full is all of it, empty is nothing left. At [mark] it should be by now. */
@Composable
fun TimeLeftBar(left: Float, modifier: Modifier = Modifier, height: Dp = 10.dp, color: Color = MaterialTheme.colorScheme.primary, track: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.13f), mark: Float? = null, markColor: Color = MaterialTheme.colorScheme.onSurface) {
    val still = LocalReduceMotion.current
    val shown = remember { Animatable(if (still) left else 0f) }
    LaunchedEffect(left) { if (still) shown.snapTo(left) else shown.animateTo(left, spring(dampingRatio = 0.9f, stiffness = 120f)) }
    Canvas(modifier.fillMaxWidth().height(height)) {
        val round = CornerRadius(size.height / 2)
        val width = size.width * shown.value.coerceIn(0f, 1f)
        fun DrawScope.bar() {
            drawRoundRect(track, cornerRadius = round)
            // Never thinner than it is high: even a last minute is a clear dot.
            if (left > 0f) drawRoundRect(color, size = Size(width.coerceAtLeast(minOf(size.height, size.width)), size.height), cornerRadius = round)
        }
        if (mark == null) return@Canvas bar()
        // Higher than the bar and with a gap around it, so it shows on the full and on the empty part.
        val line = 3.dp.toPx()
        val gap = 2.dp.toPx()
        val over = 3.dp.toPx()
        val x = (size.width * mark).coerceIn(line / 2, size.width - line / 2)
        clipRect(x - line / 2 - gap, 0f, x + line / 2 + gap, size.height, ClipOp.Difference) { bar() }
        drawRoundRect(markColor, Offset(x - line / 2, -over), Size(line, size.height + over * 2), CornerRadius(line / 2))
    }
}

/** How far a weekly limit is from where it should be. */
@Composable
fun PaceLine(pace: WeekPace, modifier: Modifier = Modifier) = Text(
    pace.line, modifier, style = MaterialTheme.typography.bodySmall, fontWeight = if (pace.isOver) FontWeight.Bold else null,
    color = if (pace.isOver) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
)

/** An app with a limit: its icon, its name, and how much time is left, in words and as a bar. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LimitRow(shield: ShieldEntity, status: LimitStatus, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "${shield.appName}, ${status.spoken()}" }.padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AppIcon(shield.packageName, Modifier.size(38.dp), alpha = if (status.isQuiet) 0.5f else 1f)
        Column(Modifier.weight(1f)) {
            // With large letters the time goes under the name.
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(shield.appName, Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = if (status.isReached) colors.error else colors.onSurface)) { append(status.value) }
                        if (!status.isReached) append(status.copy(pace = null).spoken().removePrefix(status.value)) else if (status.note != "today") append(" ${status.note}")
                    },
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            TimeLeftBar(1f - status.used, color = if (status.isQuiet) colors.outline.copy(alpha = 0.5f) else colors.primary, mark = status.pace?.left)
            status.pace?.let { PaceLine(it, Modifier.padding(top = 7.dp)) }
        }
    }
}

/** When a schedule blocks next, in a few words. */
fun scheduleStatus(schedule: ScheduleEntity, dayOfWeek: Int, minuteOfDay: Int): Pair<String, Boolean> {
    val parsed = ParsedSchedule.from(schedule)
    val end = if (schedule.endTime == "00:00" || schedule.endTime == "24:00") "midnight" else schedule.endTime
    return when {
        !schedule.isActive -> "Off" to false
        parsed.isOn(dayOfWeek, minuteOfDay) -> "On until $end" to true
        dayOfWeek in schedule.activeDays && minuteOfDay < parsed.startMinutes -> "Starts at ${schedule.startTime}" to false
        else -> {
            val names = listOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")
            val next = (1..7).map { (dayOfWeek - 1 + it) % 7 }.firstOrNull { it + 1 in schedule.activeDays }
            when (next) {
                null -> "Off"
                dayOfWeek % 7 -> "Tomorrow at ${schedule.startTime}"
                else -> "${names[next]} at ${schedule.startTime}"
            } to false
        }
    }
}

/** A schedule as a bar of the whole day: dark is when it blocks, the thin line is now. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ScheduleRow(
    schedule: ScheduleEntity,
    now: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    isSelected: Boolean? = null
) {
    val colors = MaterialTheme.colorScheme
    val calendar = remember(now) { Calendar.getInstance() }
    val minute = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    val (status, isOn) = scheduleStatus(schedule, calendar.get(Calendar.DAY_OF_WEEK), minute)
    val parsed = remember(schedule) { ParsedSchedule.from(schedule) }
    val apps = if (schedule.packageNames.size == 1) "1 app" else "${schedule.packageNames.size} apps"
    Row(
        modifier
            .fillMaxWidth()
            .background(if (isSelected == true) colors.primaryContainer else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            // The checkbox sits beside the name, so the bar stays above its hours. A status with no room goes under the name.
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isSelected != null) {
                    Checkbox(checked = isSelected, onCheckedChange = { onClick() }, modifier = Modifier.padding(end = 4.dp))
                }
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        schedule.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(end = 12.dp)
                    )
                    Text(status, style = MaterialTheme.typography.bodyMedium, color = if (isOn) colors.primary else colors.onSurfaceVariant, fontWeight = if (isOn) FontWeight.Bold else null)
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.surfaceVariant)
                    .semantics { stateDescription = "${schedule.startTime} to ${schedule.endTime}" }
                    .drawBehind {
                        fun part(from: Int, to: Int) = drawRect(
                            if (schedule.isActive) colors.primary else colors.outline,
                            Offset(size.width * from / 1440f, 0f), Size(size.width * (to - from) / 1440f, size.height)
                        )
                        if (parsed.startMinutes <= parsed.endMinutes) part(parsed.startMinutes, parsed.endMinutes) else {
                            part(0, parsed.endMinutes)
                            part(parsed.startMinutes, 1440)
                        }
                        val line = 3.dp.toPx()
                        val now = size.width * minute / 1440f
                        // With a gap around it, so it shows on the light and on the dark part.
                        drawRect(colors.surfaceContainerLow.copy(alpha = 1f), Offset(now - line * 1.5f, 0f), Size(line * 3, size.height))
                        drawRect(colors.onSurface, Offset(now - line / 2, 0f), Size(line, size.height))
                    }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                (if (schedule.mode == ScheduleMode.ALLOW) "Only $apps ${if (schedule.packageNames.size == 1) "stays" else "stay"} open" else "Closes $apps") +
                    (if (schedule.maxEmergencyUses > 0) ", ${schedule.emergencyUseCount} emergency ${if (schedule.emergencyUseCount == 1) "use" else "uses"} left" else ""),
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant
            )
        }
    }
}

/** The hours below the schedule bars, each under its place on the bar. */
@Composable
fun DayAxis(modifier: Modifier = Modifier) {
    androidx.compose.ui.layout.Layout(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        content = {
            listOf("0:00", "6:00", "12:00", "18:00", "24:00").forEach {
                Text(it, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    ) { labels, constraints ->
        val placed = labels.map { it.measure(androidx.compose.ui.unit.Constraints()) }
        layout(constraints.maxWidth, placed.maxOf { it.height }) {
            placed.forEachIndexed { index, label ->
                val middle = constraints.maxWidth * index / (placed.size - 1)
                label.placeRelative((middle - label.width / 2).coerceIn(0, (constraints.maxWidth - label.width).coerceAtLeast(0)), 0)
            }
        }
    }
}
