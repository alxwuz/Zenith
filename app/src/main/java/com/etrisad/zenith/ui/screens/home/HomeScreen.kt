package com.etrisad.zenith.ui.screens.home

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.etrisad.zenith.ui.viewmodel.targetStreakLine
import com.etrisad.zenith.ui.components.focus.TimeLeftBar
import com.etrisad.zenith.service.WeakerRules
import com.etrisad.zenith.ui.components.rememberWeakerGate
import androidx.compose.ui.text.style.TextAlign
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.components.AppClickTarget
import com.etrisad.zenith.ui.components.Group
import com.etrisad.zenith.ui.components.backdrop
import com.etrisad.zenith.ui.components.rememberBackdrop
import com.etrisad.zenith.ui.components.pageGround
import com.etrisad.zenith.ui.components.DaySun
import com.etrisad.zenith.ui.components.RAYS_HEIGHT
import com.etrisad.zenith.ui.components.Sea
import com.etrisad.zenith.ui.components.bigTime
import com.etrisad.zenith.ui.components.sunHeight
import com.etrisad.zenith.ui.components.sunWidth
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import com.etrisad.zenith.util.readableTime
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import com.etrisad.zenith.ui.components.PartTitle
import com.etrisad.zenith.ui.viewmodel.HomeUiState
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import com.etrisad.zenith.ui.viewmodel.runningOutFirst
import com.etrisad.zenith.util.dayProgress
import com.etrisad.zenith.util.readableMinutes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    preferencesRepository: UserPreferencesRepository,
    innerPadding: PaddingValues,
    onAppClick: (AppClickTarget) -> Unit,
    onOpenFocus: () -> Unit,
    onAddLimit: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onOpenBedtime: () -> Unit,
    onOpenPermissions: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val preferences by viewModel.homeScreenPreferences.collectAsState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val trouble = rememberShieldTrouble(preferences.accessibilityWasOn)
    var isTargetOpen by remember { mutableStateOf(false) }
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    // Usage Stats can look at another day; Home is always today.
    LaunchedEffect(Unit) { viewModel.selectDate(null) }

    val schedules by viewModel.schedules.collectAsState(emptyList())
    // From the status bar down: the number, the target, the rays, the water.
    val noteHeight = 62.dp + 70.dp * (LocalDensity.current.fontScale - 1f).coerceAtLeast(0f)
    val horizon = 8.dp + NumberHeight + noteHeight + sunWidth() * RAYS_HEIGHT
    Sea(horizon) {
    PullToRefreshBox(isRefreshing = state.isLoading && state.totalScreenTime > 0L, onRefresh = viewModel::onRefresh, modifier = Modifier.fillMaxSize()) {
        val sky = rememberBackdrop()
        val scroll = rememberScrollState()
        val step = with(LocalDensity.current) { 56.dp.toPx() }
        val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val target = preferences.screenTimeTargetMinutes * 60_000L
        // The sun stays where it is; the cards slide over it.
        Box(Modifier.fillMaxSize().backdrop(sky).pageGround(), contentAlignment = Alignment.TopCenter) {
            val hours = remember(state.hourlyUsage, state.dayStartHour) {
                val byHour = state.hourlyUsage.associate { it.hour to it.usageTimeMillis }
                List(24) { byHour[(state.dayStartHour + it) % 24] ?: 0L }
            }
            DaySun(
                hours, dayProgress(now, state.dayStartHour), sunHeight(state.totalScreenTime, target),
                horizon = with(LocalDensity.current) { (horizon + top).toPx() },
                // It steps back a little while the cards come over it.
                strength = { 1f - 0.5f * (scroll.value / (step * 5)).coerceIn(0f, 1f) }
            )
            Text(
                bigTime(state.totalScreenTime), maxLines = 1, softWrap = false,
                modifier = Modifier.padding(top = top + 8.dp).height(NumberHeight).clearAndSetSemantics { contentDescription = "Screen time today: ${readableTime(state.totalScreenTime)}" }
            )
        }
        Column(Modifier.fillMaxSize().verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(top + 8.dp + NumberHeight))
            Box(Modifier.height(noteHeight).graphicsLayer { alpha = 1f - (scroll.value / (step * 0.35f)).coerceIn(0f, 1f) }, contentAlignment = Alignment.TopCenter) {
                DayNote(state, preferences) { isTargetOpen = true }
            }
            Spacer(Modifier.height(sunWidth() * RAYS_HEIGHT + 20.dp))
            trouble?.let {
                Group(over = sky) {
                    BrokenShield(
                        it,
                        onFix = { if (it == ShieldTrouble.CANNOT_BLOCK) onOpenPermissions() else openAccessibilitySettings(context) },
                        onLeave = { scope.launch { preferencesRepository.setAccessibilityWasOn(false) } }
                    )
                }
                Spacer(Modifier.height(14.dp))
            }
            Group(over = sky) {
                NextRow(schedules, preferences, now, onOpenFocus, onOpenBedtime, onOpenPomodoro)
                if (state.activeShields.isEmpty()) NoLimits(onAddLimit) else {
                    HomeLimits(remember(state.activeShields) { runningOutFirst(state.activeShields) }, now, onAll = onOpenFocus) { shield ->
                        onAppClick(AppClickTarget(shield.packageName, shield.appName, null))
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Group(over = sky) {
                PartTitle("Last 7 days", "Stats", start = 16.dp, onAction = onOpenStats)
                remember(state.dailyUsageHistory, target, preferences.targetSince) { targetStreakLine(state.dailyUsageHistory, target, preferences.targetSince) }?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
                }
                WeekBars(state.dailyUsageHistory, target) { day ->
                    viewModel.selectDate(day)
                    onOpenStats()
                }
            }
            Spacer(Modifier.height(innerPadding.calculateBottomPadding() + 112.dp))
        }
    }
    }

    val gate = rememberWeakerGate()
    if (isTargetOpen) {
        ScreenTimeTargetBottomSheet(
            initialMinutes = preferences.screenTimeTargetMinutes,
            initialBlockOnTargetReached = preferences.blockAppsOnTargetReached,
            onDismiss = { isTargetOpen = false },
            onSave = { minutes, blocks ->
                isTargetOpen = false
                gate.change(WeakerRules.weakensTarget(preferences, minutes, blocks), "Make your daily target weaker?") {
                    scope.launch { preferencesRepository.setScreenTimeTarget(minutes, blocks) }
                }
            }
        )
    }
}

private val NumberHeight = 76.dp

/** The daily target, or yesterday when there is none. A tap sets the target. */
@Composable
private fun DayNote(state: HomeUiState, preferences: UserPreferences, onSetTarget: () -> Unit) {
    val target = preferences.screenTimeTargetMinutes
    val left = target * 60_000L - state.totalScreenTime
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
    TextButton(onSetTarget) {
        Text(
            when {
                target <= 0 -> yesterdayNote(state.totalScreenTime, state.yesterdayByNow) ?: "Set a daily target"
                left > 0 -> "${readableTime(left, roundUp = true)} left of your ${readableMinutes(target)} target"
                else -> "${readableTime(-left)} over your ${readableMinutes(target)} target"
            },
            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center,
            color = if (target > 0 && left <= 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
        )
    }
    if (target > 0) TimeLeftBar((left / (target * 60_000f)).coerceIn(0f, 1f), Modifier.width(208.dp), height = 8.dp)
    }
}

/** Null when there is nothing to compare with yet. */
fun yesterdayNote(today: Long, yesterdayByNow: Long): String? {
    if (yesterdayByNow < 60_000L) return null
    val difference = today - yesterdayByNow
    if (abs(difference) < 60_000L) return "The same as yesterday by now"
    return "${readableTime(abs(difference))} ${if (difference < 0) "less" else "more"} than yesterday by now"
}

@Composable
private fun NoLimits(onAdd: () -> Unit) {
    Column(Modifier.padding(20.dp)) {
        Text("No limits yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
        Text(
            "Pick an app that takes too much of your day, and choose how long it may stay open.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp)
        )
        Button(onAdd, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary)) { Text("Add a limit") }
    }
}
