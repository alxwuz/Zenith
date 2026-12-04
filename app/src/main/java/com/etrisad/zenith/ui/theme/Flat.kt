package com.etrisad.zenith.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

// Flat, quiet surfaces: tiles sit on the page colour with a hairline outline instead of a tonal fill.

/** Thin outline used in place of a filled container. */
val hairlineBorder @Composable get() = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

/** Tile background: the page colour, so only the outline marks the tile. */
val flatTileColor @Composable get() = MaterialTheme.colorScheme.surface

/** Monochrome leading icon; keeps the 40dp slot so rows stay aligned. */
@Composable
fun RowIcon(icon: ImageVector, modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(40.dp), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
    }
}
