package com.etrisad.zenith.ui.components.overlay

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import com.etrisad.zenith.ui.sky.hourOf
import com.etrisad.zenith.ui.sky.Sky
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferences
import kotlinx.coroutines.launch

@Composable
fun InterceptBottomSheet(
    visible: Boolean,
    backgroundAlpha: Float,
    isLandscape: Boolean,
    modifier: Modifier = Modifier,
    maxWidthLandscape: Dp = 640.dp,
    showBedtimePill: Boolean = false,
    userPreferences: UserPreferences? = null,
    maxHeightFraction: Float? = null,
    dragHandleCurrentUses: Int? = null,
    dragHandleMaxUses: Int? = null,
    dragHandleEmergencyCount: Int? = null,
    sheetContentAlpha: Float = 1f,
    contentKey: Any? = Unit,
    skyHour: Float? = null,
    swipeToDismissEnabled: Boolean = true,
    onCloseApp: () -> Unit = {},
    content: @Composable ColumnScope.(key: Any?) -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val dragOffset = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        if (visible) dragOffset.snapTo(0f)
    }
    val closeThresholdPx = with(density) { 120.dp.toPx() }
    val currentOnCloseApp by rememberUpdatedState(onCloseApp)

    run {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Transparent),
            contentAlignment = Alignment.BottomCenter
        ) {
            // Nothing of the blocked app stays visible: a quiet landscape stands in its place.
            var sheetHeight by remember { mutableIntStateOf(0) }
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = (backgroundAlpha / 0.6f).coerceIn(0f, 1f) }
                    .background(MaterialTheme.colorScheme.background)
                    .pointerInput(Unit) { detectTapGestures { } } // keeps taps from the app underneath
            ) {
                val above = with(density) { (constraints.maxHeight - sheetHeight).toDp() }
                if (sheetHeight > 0) Sky(
                    skyHour ?: hourOf(System.currentTimeMillis()),
                    Modifier.fillMaxWidth().height((above + 32.dp).coerceIn(160.dp, maxHeight)),
                )
            }

            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically(
                    initialOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f)
                ) + fadeIn(),
                exit = slideOutVertically(
                    targetOffsetY = { it },
                    animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f)
                ) + fadeOut(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .then(
                            when {
                                maxHeightFraction != null -> Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(maxHeightFraction)
                                isLandscape -> Modifier
                                    .widthIn(max = maxWidthLandscape)
                                    .wrapContentHeight()
                                else -> Modifier
                                    .fillMaxWidth()
                                    .wrapContentHeight()
                            }
                        )
                        .align(Alignment.BottomCenter),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showBedtimePill && userPreferences != null) {
                        BedtimeAlertPill(
                            userPreferences = userPreferences,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { sheetHeight = it.height }
                            .graphicsLayer {
                                translationY = if (dragOffset.value > 0f) dragOffset.value else 0f
                                alpha = sheetContentAlpha
                            }
                            .then(
                                if (maxHeightFraction != null)
                                    Modifier.weight(1f)
                                else Modifier.wrapContentHeight()
                            )
                            .imePadding(),
                        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 12.dp)
                    ) {
                            Column(
                                modifier = if (maxHeightFraction != null)
                                    Modifier.fillMaxSize()
                                else Modifier.fillMaxWidth()
                            ) {
                                if (swipeToDismissEnabled) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .pointerInput(onCloseApp) {
                                                detectVerticalDragGestures(
                                                    onDragStart = {
                                                        scope.launch {
                                                            dragOffset.snapTo(dragOffset.value)
                                                        }
                                                    },
                                                    onVerticalDrag = { change, dragAmount ->
                                                        change.consume()
                                                        if (dragAmount > 0f) {
                                                            scope.launch {
                                                                dragOffset.snapTo(
                                                                    (dragOffset.value + dragAmount * 0.5f).coerceAtLeast(0f)
                                                                )
                                                            }
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        if (dragOffset.value > closeThresholdPx) {
                                                            scope.launch {
                                                                dragOffset.animateTo(
                                                                    targetValue = closeThresholdPx * 5f,
                                                                    animationSpec = spring(
                                                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                                                        stiffness = Spring.StiffnessMedium
                                                                    )
                                                                )
                                                                onCloseApp()
                                                            }
                                                        } else {
                                                            scope.launch {
                                                                dragOffset.animateTo(
                                                                    targetValue = 0f,
                                                                    animationSpec = spring(
                                                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                        stiffness = Spring.StiffnessMedium
                                                                    )
                                                                )
                                                            }
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        scope.launch {
                                                            dragOffset.animateTo(
                                                                targetValue = 0f,
                                                                animationSpec = spring(
                                                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                                                    stiffness = Spring.StiffnessMedium
                                                                )
                                                            )
                                                        }
                                                    }
                                                )
                                            }
                                    ) {
                                        OverlayDragHandleWithIndicators(
                                            currentUses = if (isLandscape) null else dragHandleCurrentUses,
                                            maxUses = if (isLandscape) null else dragHandleMaxUses,
                                            emergencyCount = if (isLandscape) null else dragHandleEmergencyCount,
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.height(12.dp))
                                }
                                Box(
                                    modifier = Modifier.then(
                                        if (maxHeightFraction != null)
                                            Modifier.weight(1f)
                                        else Modifier.wrapContentHeight()
                                    )
                                ) {
                                AnimatedContent(
                                    targetState = contentKey,
                                    transitionSpec = {
                                        (slideInHorizontally { it } + fadeIn(
                                            animationSpec = spring(stiffness = Spring.StiffnessLow)
                                        )).togetherWith(
                                            slideOutHorizontally { -it } + fadeOut(
                                                animationSpec = spring(stiffness = Spring.StiffnessLow)
                                            )
                                        ).using(SizeTransform(clip = false))
                                    },
                                    label = "interceptContent"
                                ) { key ->
                                    Column(
                                        modifier = if (maxHeightFraction != null)
                                            Modifier.fillMaxSize()
                                        else Modifier.fillMaxWidth()
                                    ) {
                                        content(key)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
