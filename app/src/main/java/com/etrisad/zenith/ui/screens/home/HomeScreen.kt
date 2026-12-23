package com.etrisad.zenith.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.components.AppClickTarget
import com.etrisad.zenith.ui.components.AppIcon
import com.etrisad.zenith.ui.components.PartTitle
import com.etrisad.zenith.ui.components.SunArc
import com.etrisad.zenith.ui.components.focus.LimitRow
import com.etrisad.zenith.ui.theme.OnSun
import com.etrisad.zenith.ui.theme.sun
import com.etrisad.zenith.ui.viewmodel.AppUsageInfo
import com.etrisad.zenith.ui.viewmodel.HomeUiState
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import com.etrisad.zenith.ui.viewmodel.runningOutFirst
import com.etrisad.zenith.util.dayProgress
import com.etrisad.zenith.util.readableMinutes
import com.etrisad.zenith.util.readableTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val LIMITS_SHOWN = 3
private const val APPS_SHOWN = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    preferencesRepository: UserPreferencesRepository,
    innerPadding: PaddingValues,
    onAppClick: (AppClickTarget) -> Unit,
    onOpenFocus: () -> Unit,
    onOpenStats: () -> Unit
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
        BoxWithConstraints {
            val page = maxHeight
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
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = page * 0.6f)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                        .padding(top = 16.dp, bottom = innerPadding.calculateBottomPadding() + 112.dp)
                ) {
                    if (state.activeShields.isEmpty()) {
                        NoLimits(onOpenFocus)
                    } else {
                        PartTitle("Running out first", "All limits", onAction = onOpenFocus)
                        val shown = remember(state.activeShields) { runningOutFirst(state.activeShields).take(LIMITS_SHOWN) }
                        shown.forEach { shield -> LimitRow(shield, now, onClick = { onAppClick(AppClickTarget(shield.packageName, shield.appName, null)) }) }
                    }
                    Spacer(Modifier.height(12.dp))
                    PartTitle("Most used today", "Usage stats", onAction = onOpenStats)
                    val apps = remember(state.topApps) { state.topApps.filter { it.totalTimeVisible >= 60_000L }.take(APPS_SHOWN) }
                    if (apps.isEmpty()) {
                        Text("Nothing yet today.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
                    }
                    apps.forEach { app -> UsedAppRow(app) { onAppClick(AppClickTarget(app.packageName, app.appName, null)) } }
                }
            }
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
    Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text("No limits yet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
        Text(
            "Pick an app that takes too much of your day, and choose how long it may stay open.",
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp, bottom = 16.dp)
        )
        Button(onAdd, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.sun, contentColor = OnSun)) { Text("Add a limit") }
    }
}

@Composable
private fun UsedAppRow(app: AppUsageInfo, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(app.packageName, Modifier.size(44.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(app.appName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (app.sessionCount > 0) {
                Text("Opened ${if (app.sessionCount == 1) "once" else "${app.sessionCount} times"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(readableTime(app.totalTimeVisible), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
    }
}
