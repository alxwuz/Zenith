package com.etrisad.zenith.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** [verticalScroll] plus the scroll indicator. */
fun Modifier.verticalScrollWithIndicator(state: ScrollState): Modifier =
    scrollIndicator(state).verticalScroll(state)

/** A thin thumb on the right edge of a [verticalScroll] container. Put it before verticalScroll. */
fun Modifier.scrollIndicator(state: ScrollState): Modifier = scrollIndicator(
    isScrolling = { state.isScrollInProgress },
    canScroll = { state.maxValue in 1 until Int.MAX_VALUE },
    thumb = { viewport ->
        val content = viewport + state.maxValue
        if (state.maxValue <= 0 || state.maxValue == Int.MAX_VALUE) null
        else state.value / content to (state.value + viewport) / content
    },
)

/** The same thumb for a LazyColumn; item sizes it hasn't laid out are estimated from the visible ones. */
fun Modifier.scrollIndicator(state: LazyListState): Modifier = scrollIndicator(
    // Not over the picture at the top of a page.
    isScrolling = { state.isScrollInProgress },
    canScroll = { state.canScrollForward || state.canScrollBackward },
    thumb = { _ -> if (state.layoutInfo.visibleItemsInfo.firstOrNull()?.key == "sky") null else lazyThumb(state) },
)

/** (start, end) of the thumb as fractions of the content, or null when nothing scrolls. */
internal fun lazyThumb(state: LazyListState): Pair<Float, Float>? {
    if (!state.canScrollForward && !state.canScrollBackward) return null
    val info = state.layoutInfo
    val visible = info.visibleItemsInfo
    if (visible.isEmpty() || info.totalItemsCount == 0) return null
    val avg = visible.sumOf { it.size }.toFloat() / visible.size
    val viewport = (info.viewportEndOffset - info.viewportStartOffset).toFloat()
    val content = (avg * info.totalItemsCount).coerceAtLeast(viewport)
    val scrolled = state.firstVisibleItemIndex * avg + state.firstVisibleItemScrollOffset
    val length = (viewport / content).coerceIn(0f, 1f)
    // The estimate can be off at the very end; pin the thumb to the bottom there.
    val start = if (!state.canScrollForward) 1f - length else (scrolled / content).coerceIn(0f, 1f - length)
    return start to start + length
}

private fun Modifier.scrollIndicator(
    isScrolling: () -> Boolean,
    canScroll: () -> Boolean,
    thumb: (viewportPx: Float) -> Pair<Float, Float>?,
): Modifier = composed {
    val color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)
    val scrolling = isScrolling()
    val scrollable = canScroll()
    // Flash once when the content first turns out to scroll, so people know there's more.
    var flash by remember { mutableStateOf(false) }
    LaunchedEffect(scrollable) {
        if (scrollable) {
            delay(250)
            flash = true
            delay(1_200)
            flash = false
        }
    }
    // Space between this container and its parent's right edge, i.e. padding applied before the
    // scroll. The thumb goes out there, at the edge, instead of on top of the content.
    var rightRoom by remember { mutableFloatStateOf(0f) }
    val shown = scrolling || flash
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = if (shown) tween(150) else tween(durationMillis = 400, delayMillis = 700),
        label = "scrollIndicator",
    )
    onPlaced { coords ->
        val parent = coords.parentLayoutCoordinates ?: return@onPlaced
        val left = parent.localPositionOf(coords, Offset.Zero).x
        rightRoom = parent.size.width - (left + coords.size.width)
    }.drawWithContent {
        drawContent()
        if (alpha <= 0f) return@drawWithContent
        val (start, end) = thumb(size.height) ?: return@drawWithContent
        val width = 4.dp.toPx()
        val inset = 3.dp.toPx()
        val track = size.height - inset * 2
        val minHeight = 32.dp.toPx().coerceAtMost(track)
        val height = ((end - start) * track).coerceAtLeast(minHeight)
        val top = inset + (start * (track - height) / (1f - (end - start)).coerceAtLeast(0.0001f)).coerceIn(0f, track - height)
        // Up to 40dp counts as margin; more is probably a sibling, so stay inside then.
        val room = rightRoom.takeIf { it >= width + inset * 2 && it <= 40.dp.toPx() } ?: 0f
        drawRoundRect(
            color = color.copy(alpha = color.alpha * alpha),
            topLeft = Offset(size.width + room - width - inset, top),
            size = Size(width, height),
            cornerRadius = CornerRadius(width / 2f),
        )
    }
}
