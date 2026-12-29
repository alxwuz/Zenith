package com.etrisad.zenith.ui.components.focus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.components.Group
import com.etrisad.zenith.ui.components.PartTitle
import com.etrisad.zenith.util.readableTime

/** All limits together against where they should be by now: the daily ones, and the weekly ones. Nothing without a limit that counts. */
@Composable
fun PaceCard(shields: List<ShieldEntity>, now: Long, dayOfWeek: Int, modifier: Modifier = Modifier) {
    val rows = listOf("Today" to LimitPeriod.DAILY, "This week" to LimitPeriod.WEEKLY).mapNotNull { (name, period) -> totalPace(shields, period, now, dayOfWeek)?.let { name to it } }
    if (rows.isEmpty()) return
    Group(modifier) {
        PartTitle("Pace", start = 16.dp)
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            rows.forEach { (name, total) -> PaceRow(name, total) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PaceRow(name: String, total: TotalPace) {
    val colors = MaterialTheme.colorScheme
    val amount = "${readableTime(total.used)} used of ${readableTime(total.limit)}"
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$name, ${total.pace.line}, $amount" }) {
        // With large letters the pace goes under the name.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(name, Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = colors.onSurface)
            Text(total.pace.line, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = colors.onSurface)
        }
        TimeLeftBar(1f - total.used / total.limit.toFloat(), Modifier.padding(top = 9.dp, bottom = 9.dp), mark = total.pace.left)
        Text(amount, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    }
}
