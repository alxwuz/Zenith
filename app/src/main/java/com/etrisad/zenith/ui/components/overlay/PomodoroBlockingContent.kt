package com.etrisad.zenith.ui.components.overlay

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.clickable
import com.etrisad.zenith.ui.components.AppIcon
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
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
    BreakSheet(isVisible, onOutside = ::close, color = light.sand, topSpace = 0.dp) {
        // Low tide: the water is far out, so the app is seen over it.
        Row(
            Modifier.fillMaxWidth().heightIn(min = 112.dp)
                .drawBehind {
                    drawRect(Brush.verticalGradient(0f to light.top, 0.85f to light.middle, 1f to light.horizon))
                    drawHeadland(light, 0.9f)
                }
                .padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 24.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            AppIcon(packageName, Modifier.size(60.dp))
            Column(Modifier.weight(1f)) {
                Text("Focus: $left to go", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = light.onSky)
                // An allowed app that had its early break a moment ago.
                val nextBreak = SharedMonitoringState.pomodoroNextBreakAllowedTimestamp - now
                Text(
                    when {
                        SharedMonitoringState.isPomodoroBreakActive -> "Only your allowed apps are open in this break."
                        nextBreak > 0L && packageName in SharedMonitoringState.pomodoroAllowedPackages -> "You can take another break in ${readableTime(nextBreak, roundUp = true)}."
                        else -> "$appName stays closed."
                    },
                    style = MaterialTheme.typography.bodyLarge, color = light.onSky
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(48.dp).drawBehind { drawLowTide(light) })
        Box(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = 20.dp).heightIn(min = 62.dp).clip(CircleShape)
                .background(light.button).clickable(role = Role.Button, onClick = ::close),
            contentAlignment = Alignment.Center
        ) { Text("Close", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = light.onButton) }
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
