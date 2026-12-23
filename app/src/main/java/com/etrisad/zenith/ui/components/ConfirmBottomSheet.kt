package com.etrisad.zenith.ui.components

import com.etrisad.zenith.ui.components.ModalBottomSheet
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.toPath
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

/** More switches than this need scrolling on a phone, and then the puzzle tests the scrolling. */
private const val MAX_LEVERS = 5

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConfirmBottomSheet(
    onDismiss: () -> Unit,
    onConfirm: (Int?) -> Unit,
    leverCount: Int = 3,
    puzzleTimeoutSeconds: Int? = null,
    holdDurationMillis: Long = 10000L,
    processingDurationMillis: Long = 5000L,
    successDisplayMillis: Long = 2000L,
    showTimeSelection: Boolean = true
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var currentPhase by remember { mutableIntStateOf(1) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AnimatedContent(
                targetState = currentPhase,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally { it } + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow))).togetherWith(
                            slideOutHorizontally { -it } + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow))
                        )
                    } else {
                        (slideInHorizontally { -it } + fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow))).togetherWith(
                            slideOutHorizontally { it } + fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow))
                        )
                    }.using(SizeTransform(clip = false))
                },
                label = "ConfirmPhaseTransition"
            ) { phase ->
                when (phase) {
                    1 -> PhaseOnePuzzle(
                        leverCount = leverCount.coerceAtMost(MAX_LEVERS),
                        timeoutSeconds = puzzleTimeoutSeconds,
                        onComplete = { currentPhase = 2 },
                        onFailure = {
                            scope.launch {
                                sheetState.hide()
                                onDismiss()
                            }
                        }
                    )
                    2 -> PhaseTwoHold(
                        durationMillis = holdDurationMillis,
                        onComplete = { currentPhase = 3 }
                    )
                    3 -> PhaseThreeLoading(
                        durationMillis = processingDurationMillis,
                        onComplete = { currentPhase = 4 }
                    )
                    4 -> SuccessPopup(
                        displayMillis = successDisplayMillis,
                        onDismiss = {
                            if (showTimeSelection) {
                                currentPhase = 5
                            } else {
                                scope.launch {
                                    sheetState.hide()
                                    onConfirm(null)
                                }
                            }
                        }
                    )
                    5 -> PhaseFourSelection(
                        onConfirm = { duration ->
                            scope.launch {
                                sheetState.hide()
                                onConfirm(duration)
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            ZenithButton(
                onClick = {
                    scope.launch {
                        sheetState.hide()
                        onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                text = "Nevermind",
                type = ZenithButtonType.Text,
                contentColor = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
fun PhaseOnePuzzle(
    leverCount: Int,
    timeoutSeconds: Int?,
    onComplete: () -> Unit,
    onFailure: () -> Unit
) {
    val targetSequence = remember(leverCount) { List(leverCount) { kotlin.random.Random.nextBoolean() } }
    val currentStates = remember(leverCount) {
        mutableStateListOf<Boolean>().apply {
            repeat(leverCount) { add(kotlin.random.Random.nextBoolean()) }
            if (size > 0 && indices.all { this[it] == targetSequence[it] }) {
                this[0] = !this[0]
            }
        }
    }

    var timeLeft by remember(timeoutSeconds) { mutableIntStateOf(timeoutSeconds ?: 0) }
    
    if (timeoutSeconds != null) {
        LaunchedEffect(timeoutSeconds) {
            while (timeLeft > 0) {
                delay(1000)
                timeLeft--
            }
            onFailure()
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Phase 1: Security Puzzle",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        if (timeoutSeconds != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                "Time remaining: ${timeLeft}s",
                style = MaterialTheme.typography.labelLarge,
                color = if (timeLeft < 5) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Black
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Match the sequence",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            targetSequence.forEach { isOn ->
                val colors = MaterialTheme.colorScheme
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isOn) colors.tertiary else Color.Transparent,
                    border = if (isOn) null else BorderStroke(1.5.dp, colors.outline),
                    modifier = Modifier.weight(1f).height(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            if (isOn) "ON" else "OFF", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1,
                            color = if (isOn) colors.onTertiary else colors.onSurfaceVariant
                        )
                    }
                }
            }
        }

        val screen = androidx.compose.ui.platform.LocalConfiguration.current
        val isSmall = screen.screenHeightDp / screen.fontScale < 640
        Spacer(modifier = Modifier.height(if (isSmall) 16.dp else 28.dp))

        // All switches on one screen: smaller on a small phone, two in a row when it lies on its side.
        val perRow = if (screen.screenWidthDp > screen.screenHeightDp) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(if (isSmall) 8.dp else 14.dp)) {
            (0 until leverCount).chunked(perRow).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEach { index ->
                        Lever(
                            isOn = currentStates[index],
                            onToggle = {
                                currentStates[index] = it
                                if (currentStates.indices.all { i -> currentStates[i] == targetSequence[i] }) onComplete()
                            },
                            modifier = Modifier.weight(1f).height(if (isSmall) 40.dp else 48.dp)
                        )
                    }
                    if (row.size < perRow) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun Lever(isOn: Boolean, onToggle: (Boolean) -> Unit, modifier: Modifier = Modifier.fillMaxWidth().height(48.dp)) {
    val scope = rememberCoroutineScope()
    val thumbPosition = remember {
        Animatable(if (isOn) 1f else 0f).apply {
            updateBounds(0f, 1f)
        }
    }

    val colors = MaterialTheme.colorScheme
    val groundColor by animateColorAsState(if (isOn) colors.tertiary else colors.surfaceVariant, spring(stiffness = Spring.StiffnessMediumLow), label = "lever")
    val knobColor by animateColorAsState(if (isOn) colors.onTertiary else colors.outline, spring(stiffness = Spring.StiffnessMediumLow), label = "knob")

    LaunchedEffect(isOn) {
        thumbPosition.animateTo(
            targetValue = if (isOn) 1f else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    var totalWidth by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(groundColor)
            .padding(horizontal = 4.dp)
            .onSizeChanged { totalWidth = it.width.toFloat() }
            .pointerInput(isOn) {
                detectTapGestures { onToggle(!isOn) }
            }
            .pointerInput(isOn) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, dragAmount ->
                        val travel = totalWidth * 0.7f
                        if (travel > 0) {
                            val newValue = (thumbPosition.value + dragAmount / travel).coerceIn(0f, 1f)
                            scope.launch { thumbPosition.snapTo(newValue) }
                        }
                    },
                    onDragEnd = {
                        val targetState = thumbPosition.value > 0.5f
                        onToggle(targetState)
                        
                        if (targetState == isOn) {
                            scope.launch {
                                thumbPosition.animateTo(
                                    if (isOn) 1f else 0f,
                                    spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)
                                )
                            }
                        }
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        // The word stands in the free half, so the state doesn't hang on the colour alone.
        Text(
            if (isOn) "ON" else "OFF", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1,
            color = if (isOn) colors.onTertiary else colors.onSurfaceVariant,
            modifier = Modifier.align(if (isOn) Alignment.CenterStart else Alignment.CenterEnd).padding(horizontal = 18.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(0.3f)
                .fillMaxHeight(0.8f)
                .graphicsLayer {
                    val travelDistance = size.width * 2.333f
                    translationX = thumbPosition.value * travelDistance
                }
                .clip(CircleShape)
                .background(knobColor)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PhaseTwoHold(durationMillis: Long, onComplete: () -> Unit) {
    var isHolding by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isHolding) {
        if (isHolding) {
            val startTime = System.currentTimeMillis()
            while (true) {
                val elapsed = System.currentTimeMillis() - startTime
                val p = (elapsed.toFloat() / durationMillis).coerceIn(0f, 1f)
                holdProgress = p
                if (p >= 1f) break
                delay(16)
            }
            onComplete()
        } else {
            holdProgress = 0f
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Phase 2: Verification", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text("Hold the circle for ${durationMillis / 1000} seconds", style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(48.dp))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(160.dp)
                .clip(CircleShape)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = {
                            isHolding = true
                            try {
                                awaitRelease()
                            } finally {
                                isHolding = false
                            }
                        }
                    )
                }
        ) {
            CircularWavyProgressIndicator(
                progress = { holdProgress },
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                wavelength = 32.dp
            )
            Surface(
                shape = CircleShape,
                color = if (isHolding) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(100.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ZenithIcon(
                        ZenithIcons.TouchApp,
                        contentDescription = null,
                        tint = if (isHolding) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PhaseThreeLoading(durationMillis: Long, onComplete: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(durationMillis)
        onComplete()
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Phase 3: Processing", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text("Finalizing permission...", style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(48.dp))

        CircularWavyProgressIndicator(
            modifier = Modifier.size(120.dp),
            color = MaterialTheme.colorScheme.primary,
            wavelength = 32.dp
        )
    }
}

@Composable
fun PhaseFourSelection(onConfirm: (Int?) -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Access Granted", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text("How long should we pause?", style = MaterialTheme.typography.bodyMedium)
        Spacer(modifier = Modifier.height(32.dp))

        val options = listOf(
            "1 Hour" to 1,
            "6 Hours" to 6,
            "24 Hours" to 24,
            "Until I resume" to null
        )

        options.forEachIndexed { index, (label, value) ->
            val shape = when (index) {
                0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                options.size - 1 -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                else -> RoundedCornerShape(4.dp)
            }

            Surface(
                onClick = { onConfirm(value) },
                shape = shape,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth().clip(shape)
            ) {
                Box(
                    modifier = Modifier.padding(20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
            if (index < options.size - 1) {
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}

@Composable
fun SuccessPopup(displayMillis: Long, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(displayMillis)
        onDismiss()
    }

    val sunnyShape = remember {
        GenericShape { size, _ ->
            val path = MaterialShapes.Sunny.toPath().asComposePath()
            val matrix = Matrix()
            matrix.scale(size.width, size.height)
            path.transform(matrix)
            addPath(path)
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.primary,
        shape = sunnyShape,
        modifier = Modifier.size(120.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            ZenithIcon(
                ZenithIcons.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(64.dp)
            )
        }
    }
}
