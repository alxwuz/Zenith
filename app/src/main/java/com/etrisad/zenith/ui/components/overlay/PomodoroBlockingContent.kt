package com.etrisad.zenith.ui.components.overlay

import com.etrisad.zenith.ui.components.SuccessPopup
import com.etrisad.zenith.ui.components.PhaseThreeLoading
import com.etrisad.zenith.ui.components.PhaseTwoHold
import com.etrisad.zenith.ui.components.PhaseOnePuzzle
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import android.content.res.Configuration
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class PomodoroAfterType {
    SHIELD,
    GOAL,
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
    onGoalDismiss: () -> Unit = {},
    onComplete: () -> Unit,
    onCloseApp: () -> Unit
) {
    var showContent by remember { mutableStateOf(false) }
    var puzzlePhase by remember { mutableIntStateOf(1) }
    var showingAfterContent by remember { mutableStateOf(false) }

    val backgroundAlpha by animateFloatAsState(
        targetValue = if (showContent) 0.6f else 0f,
        animationSpec = tween(durationMillis = 250, delayMillis = 120),
        label = "backgroundAlpha"
    )

    LaunchedEffect(Unit) { showContent = true }
    LaunchedEffect(skipPuzzle) { if (skipPuzzle) showingAfterContent = true }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val currentOnAllowUse by rememberUpdatedState(onAllowUse)
    val currentOnGoalDismiss by rememberUpdatedState(onGoalDismiss)
    val currentOnComplete by rememberUpdatedState(onComplete)
    val currentOnCloseApp by rememberUpdatedState(onCloseApp)
    val scope = rememberCoroutineScope()

    val dragUses = if (shield?.type == FocusType.SHIELD) effectivePeriodUses(
        currentPeriodUses = shield.currentPeriodUses,
        lastPeriodResetTimestamp = shield.lastPeriodResetTimestamp,
        refreshPeriodMinutes = shield.refreshPeriodMinutes
    ) else null
    val dragMaxUses = if (shield?.type == FocusType.SHIELD) shield.maxUsesPerPeriod else null
    val dragEmergency = if (shield?.type == FocusType.SHIELD) shield.emergencyUseCount else null

    InterceptBottomSheet(
        visible = showContent,
        backgroundAlpha = backgroundAlpha,
        isLandscape = isLandscape,
        userPreferences = userPreferences,
        showBedtimePill = false,
        contentKey = if (showingAfterContent) "after" else "puzzle",
        dragHandleCurrentUses = dragUses,
        dragHandleMaxUses = dragMaxUses,
        dragHandleEmergencyCount = dragEmergency,
        onCloseApp = {
            showContent = false
            scope.launch {
                delay(300)
                currentOnCloseApp()
            }
        }
    ) { key ->
        if (key == "puzzle") {
            PuzzleContent(
                phase = puzzlePhase,
                onPhaseChange = { puzzlePhase = it },
                onComplete = { showingAfterContent = true },
                onCloseApp = {
                    showContent = false
                    scope.launch {
                        delay(300)
                        currentOnCloseApp()
                    }
                }
            )
        } else {
            when (afterContentType) {
                PomodoroAfterType.SHIELD -> {
                    ShieldAfterContent(
                        packageName = packageName,
                        appName = appName,
                        shield = shield,
                        totalUsageToday = totalUsageToday,
                        totalGlobalUsageToday = totalGlobalUsageToday,
                        userPreferences = userPreferences,
                        onAllowUse = { minutes ->
                            showContent = false
                            scope.launch {
                                delay(300)
                                currentOnAllowUse(minutes, false)
                            }
                        },
                        onCloseApp = {
                            showContent = false
                            scope.launch {
                                delay(300)
                                currentOnCloseApp()
                            }
                        }
                    )
                }
                PomodoroAfterType.GOAL -> {
                    GoalAfterContent(
                        packageName = packageName,
                        appName = appName,
                        shield = shield,
                        totalUsageToday = totalUsageToday,
                        totalGlobalUsageToday = totalGlobalUsageToday,
                        userPreferences = userPreferences,
                        onGoalDismiss = {
                            showContent = false
                            scope.launch {
                                delay(300)
                                currentOnGoalDismiss()
                            }
                        },
                        onCloseApp = {
                            showContent = false
                            scope.launch {
                                delay(300)
                                currentOnCloseApp()
                            }
                        }
                    )
                }
                PomodoroAfterType.BREAK_STARTED -> {
                BreakStartedContent {
                    showContent = false
                    scope.launch {
                        delay(300)
                        currentOnComplete()
                    }
                }
                }
                PomodoroAfterType.BLOCKED -> {
                    BlockedAfterContent(
                        appName = appName,
                        onCloseApp = {
                            showContent = false
                            scope.launch {
                                delay(300)
                                currentOnCloseApp()
                            }
                        }
                    )
                }
            }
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
            label = "puzzlephasetransition"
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
                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Pomodoro.nevermind),
                type = ZenithButtonType.Text,
                contentColor = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Composable
private fun ShieldAfterContent(
    packageName: String,
    appName: String,
    shield: ShieldEntity?,
    totalUsageToday: Long,
    totalGlobalUsageToday: Long,
    userPreferences: UserPreferences?,
    onAllowUse: (Int) -> Unit,
    onCloseApp: () -> Unit
) {
    val isWebsite = WebsiteRepository.isWebsitePackageName(packageName)
    val remainingMinutes = shield?.let {
        if (it.timeLimitMinutes <= 0) null
        else {
            val limitMillis = it.timeLimitMinutes * 60 * 1000L
            ((limitMillis - totalUsageToday) / (60 * 1000L)).toInt().coerceAtLeast(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data("app-icon://$packageName")
                    .crossfade(500)
                    .build(),
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
                error = {
                    Icon(
                        Icons.Outlined.Block,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Pomodoro.mindfulPause),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = appName,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (userPreferences != null) {
            ShieldProgressSection(
                shield = shield,
                totalUsageToday = totalUsageToday,
                totalGlobalUsageToday = totalGlobalUsageToday,
                userPrefs = userPreferences
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Solving the Pomodoro puzzle does not give back a limit that is already used up.
        if (hasSpentShieldBudget(shield, totalUsageToday, isIncentiveActive = false, incentiveTier = null, bonusUsesLeft = 0)) {
            val isTimeUp = remainingMinutes != null && remainingMinutes <= 0
            LimitReachedContent(
                isUsesExceeded = !isTimeUp,
                isTimeLimitReached = isTimeUp,
                refreshTimeLeftMillis = shield?.let {
                    (it.lastPeriodResetTimestamp + it.refreshPeriodMinutes * 60_000L - System.currentTimeMillis()).coerceAtLeast(0L)
                } ?: 0L,
                limitPeriod = shield?.limitPeriod ?: LimitPeriod.DAILY
            )
        } else {
            Text(
                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Pomodoro.howLongDoYou),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            DurationButtonsGrid(remainingMinutes = remainingMinutes, onAllowUse = onAllowUse)
        }

        Spacer(modifier = Modifier.height(24.dp))

        CloseAppTextButton(onCloseApp, size = ZenithButtonSize.ExtraLarge, isWebsite = isWebsite)
    }
}

@Composable
private fun GoalAfterContent(
    packageName: String,
    appName: String,
    shield: ShieldEntity?,
    totalUsageToday: Long,
    totalGlobalUsageToday: Long,
    userPreferences: UserPreferences?,
    onGoalDismiss: () -> Unit,
    onCloseApp: () -> Unit
) {
    val isWebsite = WebsiteRepository.isWebsitePackageName(packageName)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            SubcomposeAsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data("app-icon://$packageName")
                    .crossfade(500)
                    .build(),
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop,
                error = {
                    Icon(
                        Icons.Outlined.Block,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Pomodoro.goalPursuit),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = appName,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (userPreferences != null && shield != null) {
            GoalProgressSection(
                shield = shield,
                totalUsageToday = totalUsageToday,
                totalGlobalUsageToday = totalGlobalUsageToday,
                userPrefs = userPreferences
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        ZenithButton(
            onClick = onGoalDismiss,
            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Pomodoro.gotItLetS),
            icon = Icons.Outlined.Check,
            fillMaxWidth = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        CloseAppTextButton(onCloseApp, size = ZenithButtonSize.Large, isWebsite = isWebsite)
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
            com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.breakStarted),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.yourAllowedAppsAreNow),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

@Composable
private fun BlockedAfterContent(appName: String, onCloseApp: () -> Unit) {
    val autoKickProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        delay(2000)
        val startTime = System.currentTimeMillis()
        while (true) {
            val elapsed = System.currentTimeMillis() - startTime
            val p = (elapsed.toFloat() / 5000f).coerceIn(0f, 1f)
            autoKickProgress.snapTo(p)
            if (p >= 1f) break
            delay(16)
        }
        onCloseApp()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.errorContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Outlined.Block,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(32.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.stayFocused),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            AppStringsHolder.current.t(StringKey.Text.isBlockedDuringYourPomodoroSession, appName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        CloseAppTextButton(
            onCloseApp = onCloseApp,
            autoKickProgress = { autoKickProgress.value },
            size = ZenithButtonSize.ExtraLarge
        )
    }
}
