package com.etrisad.zenith.ui.components.overlay

import com.etrisad.zenith.ui.components.focus.TimeLeftBar
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import com.etrisad.zenith.util.readableTime
import com.etrisad.zenith.service.SharedMonitoringState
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.WaitSeconds
import com.etrisad.zenith.ui.components.Waiting
import com.etrisad.zenith.ui.icons.ZenithIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class PomodoroAfterType {
    SHIELD,
    BREAK_STARTED,
    BLOCKED
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PomodoroBreakContent(
    userPreferences: UserPreferences?,
    afterContentType: PomodoroAfterType = PomodoroAfterType.BREAK_STARTED,
    skipWait: Boolean = false,
    packageName: String = "",
    appName: String = "",
    shield: ShieldEntity? = null,
    totalUsageToday: Long = 0,
    totalGlobalUsageToday: Long = 0,
    onAllowUse: (Int, Boolean) -> Unit = { _, _ -> },
    onComplete: () -> Unit,
    onCloseApp: () -> Unit,
    onFree: () -> Unit = {}
) {
    // The focus ended or was paused while this stood here: the app is free, or another rule closes it.
    LaunchedEffect(Unit) {
        while (SharedMonitoringState.isPomodoroInCharge) delay(500)
        onFree()
    }
    if (afterContentType == PomodoroAfterType.BLOCKED) {
        PomodoroBlockedContent(packageName, appName, onCloseApp)
        return
    }
    var isWaitOver by remember { mutableStateOf(skipWait) }
    if (isWaitOver && afterContentType == PomodoroAfterType.SHIELD && shield != null) {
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
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { isVisible = true }
    fun leave(then: () -> Unit) {
        isVisible = false
        scope.launch {
            delay(300)
            then()
        }
    }
    BreakSheet(isVisible) {
        if (isWaitOver) {
            BreakStartedContent { leave(onComplete) }
        } else {
            Waiting(
                seconds = WaitSeconds.BREAK,
                line = "Take your break now?",
                keep = "Keep focusing",
                anyway = if (afterContentType == PomodoroAfterType.SHIELD) "Open anyway" else "Take a break",
                packageName = packageName,
                icon = ZenithIcons.Timer,
                onKeep = { leave(onCloseApp) },
                onAnyway = { isWaitOver = true }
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

/** Focus time, and this app is closed: a small sheet over the app, not a whole screen. */
@Composable
fun PomodoroBlockedContent(packageName: String, appName: String, onCloseApp: () -> Unit) {
    var isVisible by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { isVisible = true }
    fun close() {
        if (!isVisible) return
        isVisible = false
        scope.launch {
            delay(220)
            onCloseApp()
        }
    }
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(1_000)
            value = System.currentTimeMillis()
        }
    }
    val end = remember { SharedMonitoringState.pomodoroSessionEndTimestamp }
    val left = readableTime((end - now).coerceAtLeast(0L), roundUp = true)
    val minute = rememberTideMinute()
    val light = remember(minute) { tideLight(minute) }
    // The boat sails from the start of this focus to its end.
    val length = (SharedMonitoringState.currentPreferences?.pomodoroSessionDurationMinutes ?: 25).coerceAtLeast(1) * 60_000L
    val reason = BlockReason(if (SharedMonitoringState.isPomodoroBreakActive) "You're on a break" else "Focus: $left to go", "", TideScene.SAILING, passed = 1f - ((end - now).toFloat() / length).coerceIn(0f, 1f))
    val drift = rememberDrift()
    var place by remember { mutableStateOf<TidePlace?>(null) }
    BreakSheet(isVisible, onOutside = ::close, color = light.near, topSpace = 0.dp) {
        TideAir(packageName, reason, light, minute, { 0f }, drift, { 0f }, free = 0f, Modifier.fillMaxWidth().height(116.dp), isSheet = true) { place = it }
        Column(
            Modifier.fillMaxWidth().drawBehind { place?.let { drawTideSea(light, it, 0f, drift()) } }.padding(start = 24.dp, end = 24.dp, top = 42.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(reason.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = light.onSea, textAlign = TextAlign.Center)
            if (!SharedMonitoringState.isPomodoroBreakActive) TimeLeftBar(1f - reason.passed, Modifier.padding(top = 12.dp, bottom = 10.dp), height = 12.dp, color = light.onSea, track = light.onSea.copy(alpha = 0.18f))
            // An allowed app that had its early break a moment ago.
            val nextBreak = SharedMonitoringState.pomodoroNextBreakAllowedTimestamp - now
            Text(
                when {
                    SharedMonitoringState.isPomodoroBreakActive -> "Only your allowed apps are open now"
                    nextBreak > 0L && packageName in SharedMonitoringState.pomodoroAllowedPackages -> "You can take another break in ${readableTime(nextBreak, roundUp = true)}"
                    else -> "$appName stays closed"
                },
                style = MaterialTheme.typography.bodyLarge, color = light.onSea, textAlign = TextAlign.Center
            )
            Box(
                Modifier.fillMaxWidth().padding(top = 16.dp).heightIn(min = 60.dp).clip(CircleShape).background(light.button).clickable(role = Role.Button, onClick = ::close),
                contentAlignment = Alignment.Center
            ) { Text("Close", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = light.onButton) }
        }
    }
}

/** The small sheet over an app. */
@Composable
private fun BreakSheet(visible: Boolean, onOutside: () -> Unit = {}, color: Color = MaterialTheme.colorScheme.surface, topSpace: Dp = 24.dp, content: @Composable ColumnScope.() -> Unit) {
    val dim by animateFloatAsState(if (visible) 0.6f else 0f, tween(250), label = "dim")
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = dim }.background(Color.Black).pointerInput(Unit) { detectTapGestures { onOutside() } })
        AnimatedVisibility(visible, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            Surface(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                color = color,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = topSpace), content = content)
            }
        }
    }
}
