package com.etrisad.zenith.ui.components.focus

import android.app.usage.UsageStatsManager
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.model.LimitGroup
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.ui.components.ModalBottomSheet
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.viewmodel.AppInfo
import com.etrisad.zenith.ui.viewmodel.FocusUiState
import com.etrisad.zenith.util.InstalledAppsCache
import com.etrisad.zenith.util.ScreenUsageHelper
import com.etrisad.zenith.util.readableMinutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Today's time of every app, read again every half minute. Nothing is read without a [groups] to show. */
@Composable
fun rememberUsedToday(groups: List<LimitGroup>): Map<String, Long> {
    val context = LocalContext.current.applicationContext
    val used by produceState(SharedMonitoringState.usedToday, groups.isEmpty()) {
        while (groups.isNotEmpty()) {
            value = withContext(Dispatchers.IO) {
                ScreenUsageHelper.fetchDetailedUsageToday(
                    context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager,
                    dayStartHour = SharedMonitoringState.cachedDayStartHour, dayStartMinute = SharedMonitoringState.cachedDayStartMinute
                ).appUsageMap
            }
            delay(30_000)
        }
    }
    return used
}

/** Looks like the row of one app: icons, name, and how much time is left. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LimitGroupRow(group: LimitGroup, usedToday: Map<String, Long>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val left = group.minutesLeft(usedToday)
    val status = if (left == 0) "Limit reached" else readableMinutes(left)
    val rest = if (left == 0) "" else " left of ${readableMinutes(group.minutes)}"
    Row(
        modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "${group.name}, ${group.packages.size} apps, $status$rest" }.padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        MultiAppIconGroup(group.packages.toList(), group.packages.size, 38.dp)
        Column(Modifier.weight(1f)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(group.name, Modifier.padding(end = 12.dp), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = if (left == 0) colors.error else colors.onSurface)) { append(status) }
                        append(rest)
                    },
                    style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            TimeLeftBar(left / group.minutes.toFloat())
        }
    }
}

/** First the apps, then their name and time. A new group has no apps yet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LimitGroupSheet(group: LimitGroup, takenNames: List<String>, onDismiss: () -> Unit, onSave: (LimitGroup) -> Unit) {
    var packages by remember { mutableStateOf(group.packages) }
    var isPicking by remember { mutableStateOf(group.packages.isEmpty()) }
    var name by remember { mutableStateOf(group.name.ifEmpty { freeName(takenNames) }) }
    var hours by remember { mutableStateOf((group.minutes / 60).toString()) }
    var minutes by remember { mutableStateOf((group.minutes % 60).toString()) }

    if (isPicking) {
        AppsPicker(packages, onDismiss = { if (packages.isEmpty()) onDismiss() else isPicking = false }) {
            packages = it
            isPicking = false
        }
        return
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val total = (hours.toIntOrNull() ?: 0) * 60 + (minutes.toIntOrNull() ?: 0)
    val problem = when {
        packages.size < LimitGroup.FEWEST_APPS -> "Pick at least ${LimitGroup.FEWEST_APPS} apps"
        total <= 0 -> "Set more than 0 minutes"
        else -> null
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 16.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            MultiAppIconGroup(packages.toList(), packages.size, if (isShortScreen) 48.dp else 72.dp, Modifier.clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Change the apps") { isPicking = true })
            Spacer(Modifier.height(12.dp))
            BasicTextField(
                name, { name = it.take(30) }, Modifier.fillMaxWidth(), singleLine = true, cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center)
            )
            androidx.compose.material3.TextButton({ isPicking = true }) { Text("${packages.size} ${if (packages.size == 1) "app" else "apps"}, change") }
            Spacer(Modifier.height(8.dp))
            TimeFields(hours, minutes, { hours = it }, { minutes = it }, presets = listOf(30, 60, 120, 180))
            Spacer(Modifier.height(16.dp))
            Text(
                "All these apps share this time every day. When it is used up, they all close until the next day.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(16.dp))
            if (problem != null) WhyLine(problem)
            ZenithButton(
                onClick = {
                    scope.launch {
                        sheetState.hide()
                        onSave(group.copy(name = name.trim().ifEmpty { freeName(takenNames) }, packages = packages, minutes = total))
                    }
                },
                modifier = Modifier.fillMaxWidth(), size = if (isShortScreen) ZenithButtonSize.Medium else ZenithButtonSize.ExtraLarge,
                text = "Save shared limit", enabled = problem == null
            )
        }
    }
}

@Composable
private fun AppsPicker(start: Set<String>, onDismiss: () -> Unit, onPicked: (Set<String>) -> Unit) {
    val context = LocalContext.current
    var installed by remember { mutableStateOf<List<AppInfo>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(start) }
    LaunchedEffect(Unit) {
        installed = withContext(Dispatchers.IO) { InstalledAppsCache.getLaunchableApps(context).filter { it.packageName in start || !SharedMonitoringState.staysOpen(it.packageName) }.map { AppInfo(it.packageName, it.label) } }
    }
    MultiAppPickerBottomSheet(
        uiState = remember(installed, query, picked) { FocusUiState(installedApps = installed, searchQuery = query, selectedAppsForSchedule = picked) },
        onDismiss = onDismiss,
        onAppToggled = { picked = if (it in picked) picked - it else picked + it },
        onConfirm = { onPicked(picked) },
        onSearchQueryChange = { query = it },
        title = "Which apps share a time?"
    )
}

/** "Shared limit", or "Shared limit 2" and so on when that is taken. */
private fun freeName(taken: Collection<String>): String =
    generateSequence(1) { it + 1 }.map { if (it == 1) "Shared limit" else "Shared limit $it" }.first { name -> taken.none { it.equals(name, ignoreCase = true) } }
