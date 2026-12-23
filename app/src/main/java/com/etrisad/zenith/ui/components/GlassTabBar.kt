package com.etrisad.zenith.ui.components

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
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

private val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
private val TabWidth = 98.dp
private val TabHeight = 54.dp
private val Edge = 6.dp

/** Keeps a picture of the page, so the bar can show it blurred. Costs nothing while [isUsed] is false. */
fun Modifier.behindGlass(layer: GraphicsLayer, isUsed: Boolean): Modifier = if (!canBlur || !isUsed) this else drawWithContent {
    layer.record { this@drawWithContent.drawContent() }
    drawLayer(layer)
}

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
    var place by remember { mutableStateOf(Offset.Zero) }
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val blurred = rememberGraphicsLayer()

    LaunchedEffect(selected, isSliding) {
        if (!isSliding) if (stillness) bubble.snapTo(selected.toFloat()) else bubble.animateTo(selected.toFloat(), spring(dampingRatio = 0.68f, stiffness = 420f))
    }

    Box(
        modifier
            .navigationBarsPadding()
            .padding(bottom = 16.dp)
            .shadow(14.dp, CircleShape, ambientColor = Color(0x59000000), spotColor = Color(0x59000000))
            .onPlaced { place = it.positionInRoot() }
            .clip(CircleShape)
            .drawBehind {
                if (canBlur) {
                    blurred.renderEffect = RenderEffect.createBlurEffect(22.dp.toPx(), 22.dp.toPx(), Shader.TileMode.CLAMP).asComposeRenderEffect()
                    blurred.record { translate(-place.x, -place.y) { drawLayer(behind) } }
                    drawLayer(blurred)
                }
                val veil = if (isNight) Color(0xFF262523) else Color(0xFFFAFAF9)
                drawRect(veil, alpha = if (canBlur) 0.62f else 0.95f)
            }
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
                .drawBehind { drawRoundRect(if (isNight) Color(0x2EFFFFFF) else Color(0x1F1A1A18), cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2)) }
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
                    val tint = if (isOn) colors.onSurface else colors.onSurfaceVariant
                    ZenithIcon(screen.icon, contentDescription = null, filled = isOn, tint = tint)
                    Text(screen.title, style = MaterialTheme.typography.labelMedium, fontWeight = if (isOn) FontWeight.Bold else FontWeight.Medium, color = tint, maxLines = 1)
                }
            }
        }
    }
}
