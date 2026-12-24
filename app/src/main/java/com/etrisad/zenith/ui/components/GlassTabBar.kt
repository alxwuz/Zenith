package com.etrisad.zenith.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private val TabWidth = 98.dp
private val TabHeight = 54.dp
private val Edge = 6.dp

/** A floating bar of frosted glass. A bubble slides to the chosen page, and follows a finger that slides over the bar. */
@Composable
fun GlassTabBar(tabs: List<Screen>, selected: Int, behind: GraphicsLayer, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val isNight = colors.background.luminance() < 0.5f
    val edge = BorderStroke(1.dp, if (isNight) Color(0x26FFFFFF) else Color(0x14000000))
    val stillness = LocalReduceMotion.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val tab = with(LocalDensity.current) { TabWidth.toPx() }
    val bubble = remember { Animatable(selected.toFloat()) }
    var isSliding by remember { mutableStateOf(false) }
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)

    LaunchedEffect(selected, isSliding) {
        if (!isSliding) if (stillness) bubble.snapTo(selected.toFloat()) else bubble.animateTo(selected.toFloat(), spring(dampingRatio = 0.68f, stiffness = 420f))
    }

    Box(
        modifier
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
            .shadow(14.dp, CircleShape, ambientColor = Color(0x59000000), spotColor = Color(0x59000000))
            .clip(CircleShape)
            .frosted(behind, if (isNight) Color(0xFF101A24) else Color(0xFFFFFFFF))
            .border(edge, CircleShape)
            .pointerInput(tabs.size) {
                detectHorizontalDragGestures(
                    onDragStart = { isSliding = true },
                    onDragEnd = { isSliding = false },
                    onDragCancel = { isSliding = false }
                ) { change, _ ->
                    change.consume()
                    val at = ((change.position.x - Edge.toPx()) / tab - 0.5f).coerceIn(-0.12f, tabs.size - 0.88f)
                    scope.launch { bubble.animateTo(at, spring(dampingRatio = 0.9f, stiffness = 1_600f)) }
                    val over = at.roundToInt().coerceIn(tabs.indices)
                    if (over != current) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        select(over)
                    }
                }
            }
            .padding(Edge)
    ) {
        Box(
            Modifier
                .offset { IntOffset((bubble.value * tab).roundToInt(), 0) }
                .graphicsLayer {
                    // Fast glass stretches a little.
                    val stretch = (abs(bubble.velocity) / 60f).coerceAtMost(0.16f)
                    scaleX = 1f + stretch
                    scaleY = 1f - stretch * 0.6f
                }
                .size(TabWidth, TabHeight)
                .drawBehind { drawRoundRect(colors.primary, cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2)) }
        )
        Row(Modifier.selectableGroup()) {
            tabs.forEachIndexed { index, screen ->
                val isOn = index == selected
                Column(
                    Modifier
                        .width(TabWidth)
                        .height(TabHeight)
                        .selectable(isOn, remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    val tint by animateColorAsState(if (isOn) colors.onPrimary else colors.onSurface, label = "tab")
                    ZenithIcon(screen.icon, contentDescription = null, filled = isOn, tint = tint)
                    Text(screen.title, style = MaterialTheme.typography.labelMedium, fontWeight = if (isOn) FontWeight.Bold else FontWeight.Medium, color = tint, maxLines = 1)
                }
            }
        }
    }
}
