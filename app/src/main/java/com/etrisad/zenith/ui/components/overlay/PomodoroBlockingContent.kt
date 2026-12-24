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
import com.etrisad.zenith.ui.theme.sun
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
    onCloseApp: () -> Unit
) {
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
    val end = remember { SharedMonitoringState.pomodoroSessionEndTimestamp }
    val left = readableTime((end - System.currentTimeMillis()).coerceAtLeast(0L), roundUp = true)
    val colors = MaterialTheme.colorScheme
    BreakSheet(isVisible, onOutside = ::close) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            // The app on the sun, like on its own page.
            Box(Modifier.size(84.dp).background(colors.sun, CircleShape), contentAlignment = Alignment.Center) { AppIcon(packageName, Modifier.size(50.dp)) }
            Column(Modifier.weight(1f)) {
                Text("It's focus time", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.onSurface)
                Text(
                    if (SharedMonitoringState.isPomodoroBreakActive) "$appName stays closed until the Pomodoro is over." else "$left to go. $appName stays closed.",
                    style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant
                )
            }
        }
        Box(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 22.dp, bottom = 16.dp).heightIn(min = 56.dp).clip(CircleShape)
                .background(colors.primary).clickable(role = Role.Button, onClick = ::close),
            contentAlignment = Alignment.Center
        ) { Text("Close", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.onPrimary) }
    }
}

/** The small sheet over an app. */
@Composable
private fun BreakSheet(visible: Boolean, onOutside: () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    val dim by animateFloatAsState(if (visible) 0.6f else 0f, tween(250), label = "dim")
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = dim }.background(Color.Black).pointerInput(Unit) { detectTapGestures { onOutside() } })
        AnimatedVisibility(visible, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
            Surface(
                modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 24.dp), content = content)
            }
        }
    }
}
