package com.etrisad.zenith.ui.components.overlay

import android.content.res.Configuration
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CONTENT = "content"

/** Loads the settings; the sheet stays empty until they are there, so it never flashes default values. */
@Composable
private fun rememberOverlayPreferences(): UserPreferences? {
    val context = LocalContext.current
    val prefs by produceState<UserPreferences?>(initialValue = null) {
        UserPreferencesRepository(context).userPreferencesFlow.collect { value = it }
    }
    return prefs
}

@Composable
fun InterceptOverlayContent(
    packageName: String,
    appName: String,
    shield: ShieldEntity?,
    totalUsageToday: Long,
    totalGlobalUsageToday: Long,
    delayDurationSeconds: Int = 0,
    onAllowUse: (Int, Boolean) -> Unit,
    onCloseApp: () -> Unit
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val scope = rememberCoroutineScope()
    val userPrefs = rememberOverlayPreferences()

    var showSheet by remember { mutableStateOf(false) }
    val backgroundAlpha by animateFloatAsState(
        targetValue = if (showSheet) 0.6f else 0f,
        animationSpec = tween(durationMillis = 250, delayMillis = 120),
        label = "backgroundAlpha"
    )
    LaunchedEffect(Unit) { showSheet = true }

    val currentOnAllowUse by rememberUpdatedState(onAllowUse)
    val currentOnCloseApp by rememberUpdatedState(onCloseApp)
    val closeOverlay: () -> Unit = {
        scope.launch {
            showSheet = false
            delay(300)
            currentOnCloseApp()
        }
    }

    InterceptBottomSheet(
        visible = showSheet,
        backgroundAlpha = backgroundAlpha,
        isLandscape = isLandscape,
        showBedtimePill = true,
        userPreferences = userPrefs ?: UserPreferences(),
        dragHandleCurrentUses = shield?.let {
            effectivePeriodUses(
                currentPeriodUses = it.currentPeriodUses,
                lastPeriodResetTimestamp = it.lastPeriodResetTimestamp,
                refreshPeriodMinutes = it.refreshPeriodMinutes
            )
        },
        dragHandleMaxUses = shield?.maxUsesPerPeriod,
        dragHandleEmergencyCount = shield?.emergencyUseCount,
        contentKey = if (userPrefs == null) null else CONTENT,
        onCloseApp = closeOverlay
    ) { key ->
        if (key == null || userPrefs == null) {
            Box(modifier = Modifier.fillMaxWidth().height(240.dp))
        } else {
            ShieldOverlaySheetContent(
                packageName = packageName,
                appName = appName,
                shield = shield,
                totalUsageToday = totalUsageToday,
                totalGlobalUsageToday = totalGlobalUsageToday,
                delayDurationSeconds = delayDurationSeconds,
                userPrefs = userPrefs,
                isLandscape = isLandscape,
                sheetVisible = showSheet,
                onAllowUse = { minutes, emergency ->
                    showSheet = false
                    scope.launch {
                        delay(300)
                        currentOnAllowUse(minutes, emergency)
                    }
                },
                onCloseApp = closeOverlay
            )
        }
    }
}

@Composable
fun ScheduleOverlayContent(
    packageName: String,
    appName: String,
    schedule: ScheduleEntity,
    totalGlobalUsageToday: Long,
    onAllowUse: (Int, Boolean) -> Unit,
    onCloseApp: () -> Unit
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val scope = rememberCoroutineScope()
    val userPrefs = rememberOverlayPreferences()

    var showSheet by remember { mutableStateOf(false) }
    val backgroundAlpha by animateFloatAsState(
        targetValue = if (showSheet) 0.6f else 0f,
        animationSpec = tween(durationMillis = 250, delayMillis = 120),
        label = "backgroundAlpha"
    )
    LaunchedEffect(Unit) { showSheet = true }

    val currentOnAllowUse by rememberUpdatedState(onAllowUse)
    val currentOnCloseApp by rememberUpdatedState(onCloseApp)
    val closeOverlay: () -> Unit = {
        scope.launch {
            showSheet = false
            delay(300)
            currentOnCloseApp()
        }
    }

    InterceptBottomSheet(
        visible = showSheet,
        backgroundAlpha = backgroundAlpha,
        isLandscape = isLandscape,
        showBedtimePill = true,
        userPreferences = userPrefs ?: UserPreferences(),
        dragHandleEmergencyCount = schedule.emergencyUseCount,
        contentKey = if (userPrefs == null) null else CONTENT,
        onCloseApp = closeOverlay
    ) { key ->
        if (key == null || userPrefs == null) {
            Box(modifier = Modifier.fillMaxWidth().height(240.dp))
        } else {
            ScheduleOverlaySheetContent(
                packageName = packageName,
                appName = appName,
                schedule = schedule,
                totalGlobalUsageToday = totalGlobalUsageToday,
                userPrefs = userPrefs,
                isLandscape = isLandscape,
                onAllowUse = { minutes, emergency ->
                    showSheet = false
                    scope.launch {
                        delay(300)
                        currentOnAllowUse(minutes, emergency)
                    }
                },
                onCloseApp = closeOverlay
            )
        }
    }
}
