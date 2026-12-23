package com.etrisad.zenith.ui.components.overlay

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.PhaseOnePuzzle
import com.etrisad.zenith.ui.components.PhaseThreeLoading
import com.etrisad.zenith.ui.components.PhaseTwoHold
import com.etrisad.zenith.ui.components.SuccessPopup
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class PomodoroAfterType {
    SHIELD,
    BREAK_STARTED,
    BLOCKED
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PomodoroPuzzleContent(
    userPreferences: UserPreferences?,
    afterContentType: PomodoroAfterType = PomodoroAfterType.BREAK_STARTED,
    skipPuzzle: Boolean = false,
    packageName: String = "",
    appName: String = "",
    shield: ShieldEntity? = null,
    totalUsageToday: Long = 0,
    totalGlobalUsageToday: Long = 0,
    onAllowUse: (Int, Boolean) -> Unit = { _, _ -> },
    onComplete: () -> Unit,
    onCloseApp: () -> Unit
) {
    if (afterContentType == PomodoroAfterType.BLOCKED) {
        PomodoroBlockedContent(packageName, appName, onCloseApp)
        return
    }
    var isPuzzleSolved by remember { mutableStateOf(skipPuzzle) }
    if (isPuzzleSolved && afterContentType == PomodoroAfterType.SHIELD && shield != null) {
        InterceptOverlayContent(
            packageName = packageName,
            appName = appName,
            // Emergency uses belong to the limit alone, so they are not offered (and not spent) here.
            shield = shield.copy(emergencyUseCount = 0),
            totalUsageToday = totalUsageToday,
            totalGlobalUsageToday = totalGlobalUsageToday,
            preferences = userPreferences,
            onAllowUse = onAllowUse,
            onCloseApp = onCloseApp
        )
        return
    }

    var isVisible by remember { mutableStateOf(false) }
    var puzzlePhase by remember { mutableIntStateOf(1) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { isVisible = true }
    fun leave(then: () -> Unit) {
        isVisible = false
        scope.launch {
            delay(300)
            then()
        }
    }
    PuzzleSheet(isVisible) {
        if (isPuzzleSolved) {
            BreakStartedContent { leave(onComplete) }
        } else {
            PuzzleContent(
                phase = puzzlePhase,
                onPhaseChange = { puzzlePhase = it },
                onComplete = { isPuzzleSolved = true },
                onCloseApp = { leave(onCloseApp) }
            )
        }
    }
}

@Composable
private fun PuzzleContent(
    phase: Int,
    onPhaseChange: (Int) -> Unit,
    onComplete: () -> Unit,
    onCloseApp: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 24.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AnimatedContent(
            targetState = phase,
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
            label = "PuzzlePhaseTransition"
        ) { p ->
            when (p) {
                1 -> PhaseOnePuzzle(
                    leverCount = 3,
                    timeoutSeconds = null,
                    onComplete = { onPhaseChange(2) },
                    onFailure = onCloseApp
                )
                2 -> PhaseTwoHold(
                    durationMillis = 10000L,
                    onComplete = { onPhaseChange(3) }
                )
                3 -> PhaseThreeLoading(
                    durationMillis = 5000L,
                    onComplete = { onPhaseChange(4) }
                )
                4 -> SuccessPopup(
                    displayMillis = 2000L,
                    onDismiss = onComplete
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (phase <= 2) {
            ZenithButton(
                onClick = onCloseApp,
                modifier = Modifier.fillMaxWidth(),
                text = "Nevermind",
                type = ZenithButtonType.Text,
                contentColor = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun BreakStartedContent(onComplete: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(1500)
        onComplete()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Break Started",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Your allowed apps are now accessible.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

/** The small sheet for the puzzle and the short "break started" note. */
@Composable
private fun PuzzleSheet(visible: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val dim by animateFloatAsState(if (visible) 0.6f else 0f, tween(250), label = "dim")
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = dim }.background(Color.Black).pointerInput(Unit) { detectTapGestures { } })
        AnimatedVisibility(visible, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            Surface(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
            ) {
                Column(Modifier.padding(top = 24.dp), content = content)
            }
        }
    }
}
