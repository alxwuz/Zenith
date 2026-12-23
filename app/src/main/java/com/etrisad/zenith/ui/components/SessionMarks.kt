package com.etrisad.zenith.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** One mark per session; the long one is now. */
@Composable
fun SessionMarks(session: Int, sessions: Int, isMoon: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.semantics { contentDescription = "Session $session of $sessions" }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(sessions.coerceIn(1, 12)) { index ->
            val isNow = index == session - 1
            val color = when {
                isNow -> colors.primary
                index < session - 1 -> colors.onSurfaceVariant
                else -> colors.outlineVariant
            }
            Box(Modifier.size(if (isNow) 26.dp else 8.dp, 8.dp).clip(CircleShape).background(color))
        }
    }
}
