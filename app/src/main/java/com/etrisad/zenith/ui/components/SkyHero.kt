package com.etrisad.zenith.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.theme.sun

/** The most important thing of a page, standing under the way of the sun. */
@Composable
fun SkyHero(
    at: Float,
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    isMoon: Boolean = false,
    isFaded: Boolean = false,
    hours: List<Long> = emptyList(),
    from: String = "",
    to: String = "",
    note: String? = null
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.widthIn(max = 440.dp), contentAlignment = Alignment.BottomCenter) {
            val width = maxWidth
            Box(Modifier.size(width, width / 1.62f), contentAlignment = Alignment.BottomCenter) {
                SkyArc(at, hours, isMoon, isFaded, SkyArcColors(colors.sun, colors.primary, colors.primary, colors.outlineVariant, Color.Transparent))
                Column(Modifier.padding(bottom = width * 0.07f).semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = colors.onSurfaceVariant)
                    // Sized with the arc: a larger system font would push it out.
                    val size = with(LocalDensity.current) { (width * (if (value.length > 8) 0.115f else if (value.length > 6) 0.135f else 0.17f)).toSp() }
                    Text(
                        value, maxLines = 1, softWrap = false, color = colors.onSurface,
                        style = TextStyle(fontSize = size, lineHeight = size * 1.15f, letterSpacing = size * -0.03f, fontFeatureSettings = "tnum")
                    )
                }
            }
            if (from.isNotEmpty()) {
                Row(Modifier.size(width * 0.86f, 20.dp).padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf(from, to).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
                }
            }
        }
        if (note != null) {
            Text(note, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
        }
    }
}

/** One mark per session; the long one is now. */
@Composable
fun SessionMarks(session: Int, sessions: Int, isMoon: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.semantics { contentDescription = "Session $session of $sessions" }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(sessions.coerceIn(1, 12)) { index ->
            val isNow = index == session - 1
            val color = when {
                isNow -> if (isMoon) colors.primary else colors.sun
                index < session - 1 -> colors.onSurfaceVariant
                else -> colors.outlineVariant
            }
            Box(Modifier.size(if (isNow) 26.dp else 8.dp, 8.dp).clip(CircleShape).background(color))
        }
    }
}
