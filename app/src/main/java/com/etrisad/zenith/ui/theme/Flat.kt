package com.etrisad.zenith.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

// Material 3 Expressive grouped lists: tiles are a tonal step above the page, with no outline.

/** No outline: the tonal fill marks the tile. Kept as a token so every tile changes in one place. */
val hairlineBorder: BorderStroke? @Composable get() = null

/** Tile background: one tonal step above the page. */
val flatTileColor @Composable get() = MaterialTheme.colorScheme.surfaceContainer

/** Monochrome leading icon; keeps the 40dp slot so rows stay aligned. */
@Composable
fun RowIcon(icon: ImageVector, modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(40.dp), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
    }
}

/** The one heading above a group of tiles, on every page. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    androidx.compose.material3.Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 4.dp, bottom = 8.dp),
    )
}

/** The one progress bar for lists: thin and straight, so a page of them stays calm. */
@Composable
fun ThinBar(
    progress: () -> Float,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    trackColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    androidx.compose.material3.LinearProgressIndicator(
        progress = progress, modifier = modifier, color = color, trackColor = trackColor,
        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {},
    )
}
