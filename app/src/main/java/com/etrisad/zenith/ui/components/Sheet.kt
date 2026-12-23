package com.etrisad.zenith.ui.components

import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The title of a part of a page, with one quiet action on the right. */
@Composable
fun PartTitle(text: String, action: String? = null, start: Dp = 24.dp, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = start, end = start / 2).defaultMinSize(minHeight = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium.copy(fontSize = MaterialTheme.typography.titleLarge.fontSize * 0.86f), fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).semantics { heading() })
        if (action != null) TextButton(onAction) { Text(action, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** One white card that holds rows. With [over] it is frosted glass over that picture. */
@Composable
fun Group(modifier: Modifier = Modifier, over: Backdrop? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 16.dp).clip(RoundedCornerShape(24.dp)).cardGround(over),
        content = content
    )
}

/** The thin line between two rows, starting where their text starts. */
@Composable
fun RowLine(start: Dp) = HorizontalDivider(Modifier.padding(start = start), thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

/** Frosted glass, over the hills or over [over]. */
fun Modifier.cardGround(over: Backdrop?): Modifier = composed {
    val card = MaterialTheme.colorScheme.surfaceContainerLow
    if (over == null || !canBlur) frostCard(RectangleShape).background(card) else clipToBounds().overBackdrop(over).background(card)
}
