package com.etrisad.zenith.ui.screens.home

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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.components.AppClickTarget
import com.etrisad.zenith.ui.components.Group
import com.etrisad.zenith.ui.components.PartTitle
import com.etrisad.zenith.ui.components.SunArc
import com.etrisad.zenith.ui.theme.OnSun
import com.etrisad.zenith.ui.theme.sun
import com.etrisad.zenith.ui.viewmodel.HomeUiState
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import com.etrisad.zenith.ui.viewmodel.runningOutFirst
import com.etrisad.zenith.util.dayProgress
import com.etrisad.zenith.util.readableMinutes
import com.etrisad.zenith.util.readableTime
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
    onOpenStats: () -> Unit,
    onOpenPomodoro: () -> Unit,
    onOpenBedtime: () -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val preferences by viewModel.homeScreenPreferences.collectAsState()
    val scope = rememberCoroutineScope()
    var isTargetOpen by remember { mutableStateOf(false) }
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(30_000)
            value = System.currentTimeMillis()
        }
    }
    // Usage Stats can look at another day; Home is always today.
    LaunchedEffect(Unit) { viewModel.selectDate(null) }

    PullToRefreshBox(isRefreshing = state.isLoading && state.totalScreenTime > 0L, onRefresh = viewModel::onRefresh, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 28.dp))
            SunArc(
                hours = remember(state.hourlyUsage, state.dayStartHour) {
                    val byHour = state.hourlyUsage.associate { it.hour to it.usageTimeMillis }
                    List(24) { byHour[(state.dayStartHour + it) % 24] ?: 0L }
                },
                now = dayProgress(now, state.dayStartHour),
                total = state.totalScreenTime,
                dayStartHour = state.dayStartHour,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            DayNote(state, preferences) { isTargetOpen = true }
            QuickActions(preferences, now, onOpenPomodoro, onOpenBedtime, onOpenStats)

            Spacer(Modifier.height(14.dp))
            Group {
                if (state.activeShields.isEmpty()) NoLimits(onOpenFocus) else {
                    PartTitle("Limits", "All", start = 16.dp, onAction = onOpenFocus)
                    LimitRings(remember(state.activeShields) { runningOutFirst(state.activeShields) }, now) { shield ->
                        onAppClick(AppClickTarget(shield.packageName, shield.appName, null))
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Group {
                PartTitle("Last 7 days", "Stats", start = 16.dp, onAction = onOpenStats)
                WeekBars(state.dailyUsageHistory, preferences.screenTimeTargetMinutes * 60_000L) { day ->
                    viewModel.selectDate(day)
                    onOpenStats()
                }
            }
            Spacer(Modifier.height(innerPadding.calculateBottomPadding() + 112.dp))
        }
    }

    if (isTargetOpen) {
        ScreenTimeTargetBottomSheet(
            initialMinutes = preferences.screenTimeTargetMinutes,
            initialBlockOnTargetReached = preferences.blockAppsOnTargetReached,
            onDismiss = { isTargetOpen = false },
            onSave = { minutes ->
                scope.launch { preferencesRepository.setScreenTimeTarget(minutes) }
                isTargetOpen = false
            },
            onBlockOnTargetReachedChange = { enabled -> scope.launch { preferencesRepository.setBlockAppsOnTargetReached(enabled) } }
        )
    }
}

/** Compared with yesterday, and the daily target. A tap sets the target. */
@Composable
private fun DayNote(state: HomeUiState, preferences: UserPreferences, onSetTarget: () -> Unit) {
    Column(Modifier.padding(top = 10.dp, bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        yesterdayNote(state.totalScreenTime, state.yesterdayByNow)?.let {
            Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        val target = preferences.screenTimeTargetMinutes
        val left = target * 60_000L - state.totalScreenTime
        TextButton(onSetTarget) {
            Text(
                when {
                    target <= 0 -> "Set a daily target"
                    left > 0 -> "${readableTime(left, roundUp = true)} left of your ${readableMinutes(target)} target"
                    else -> "${readableTime(-left)} over your ${readableMinutes(target)} target"
                },
                color = if (target > 0 && left <= 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        }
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
        Button(onAdd, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.sun, contentColor = OnSun)) { Text("Add a limit") }
    }
}
