package com.etrisad.zenith.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.PopupPositionProvider
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import kotlinx.coroutines.launch

private val Margin = 8.dp
private val Corner = 16.dp
private val Tail = 8.dp

/** Puts the bubble under the button (above it when there is no room) and remembers where the tail goes. */
private class BubblePosition(private val marginPx: Int) : PopupPositionProvider {
    var tipX by mutableFloatStateOf(0f)
    var above by mutableStateOf(false)

    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.center.x - popupContentSize.width / 2)
            .coerceIn(marginPx, maxOf(marginPx, windowSize.width - popupContentSize.width - marginPx))
        tipX = (anchorBounds.center.x - x).toFloat()
        above = anchorBounds.bottom + popupContentSize.height > windowSize.height
        return IntOffset(x, if (above) anchorBounds.top - popupContentSize.height else anchorBounds.bottom)
    }
}

/** A rounded box with a tail; near a screen edge the tail leans toward the button. */
private class BubbleShape(private val position: BubblePosition) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        val tail = Tail.toPx()
        val corner = Corner.toPx()
        val base = position.tipX.coerceIn(corner + tail, maxOf(corner + tail, size.width - corner - tail))
        val edge = if (position.above) size.height - tail else tail
        Outline.Generic(Path().apply {
            addRoundRect(RoundRect(0f, tail, size.width, size.height - tail, CornerRadius(corner)))
            moveTo(base - tail, edge)
            lineTo(position.tipX, if (position.above) size.height else 0f)
            lineTo(base + tail, edge)
            close()
        })
    }
}

/** A small bubble that points at [anchor]; it stays until the user taps elsewhere or goes back. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoBubble(title: String, text: String, anchor: @Composable (show: () -> Unit) -> Unit) {
    val state = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    val marginPx = with(LocalDensity.current) { Margin.roundToPx() }
    val position = remember(marginPx) { BubblePosition(marginPx) }
    TooltipBox(
        positionProvider = position,
        state = state,
        focusable = true,
        enableUserInput = false,
        tooltip = {
            Surface(
                modifier = Modifier.widthIn(max = 280.dp),
                shape = remember(position) { BubbleShape(position) },
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                shadowElevation = 4.dp
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp + Tail),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Text(text, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    ) {
        anchor { scope.launch { state.show() } }
    }
}

@Composable
fun InfoButton(
    title: String,
    text: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    contentDescription: String = AppStringsHolder.current.t(StringKey.General.info)
) {
    InfoBubble(title, text) { show ->
        IconButton(onClick = show, modifier = modifier) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = contentDescription,
                tint = LocalHeaderInk.current.takeIf { it != Color.Unspecified } ?: MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
