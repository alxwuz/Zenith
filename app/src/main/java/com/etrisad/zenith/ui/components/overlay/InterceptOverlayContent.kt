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
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.model.IncentiveTier
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun InterceptOverlayContent(
    packageName: String,
    appName: String,
    shield: ShieldEntity?,
    totalUsageToday: Long,
    totalGlobalUsageToday: Long,
    delayDurationSeconds: Int = 0,
    onAllowUse: (Int, Boolean) -> Unit,
    onCloseApp: () -> Unit,
    onGoalDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val app = context.applicationContext as com.etrisad.zenith.ZenithApplication
    val shieldRepository = app.shieldRepository
    val scope = rememberCoroutineScope()

    val userPrefsRepo = remember { UserPreferencesRepository(context) }
    var prefsLoaded by remember { mutableStateOf(false) }
    val userPrefs by produceState(initialValue = UserPreferences()) {
        userPrefsRepo.userPreferencesFlow.collect {
            value = it
            prefsLoaded = true
        }
    }

    if (shield?.type == FocusType.GOAL) {
        ShieldOverlay(
            packageName = packageName,
            appName = appName,
            shield = shield,
            totalUsageToday = totalUsageToday,
            totalGlobalUsageToday = totalGlobalUsageToday,
            delayDurationSeconds = delayDurationSeconds,
            onAllowUse = onAllowUse,
            onCloseApp = onCloseApp,
            onGoalDismiss = onGoalDismiss
        )
        return
    }

    var showSheet by remember { mutableStateOf(false) }
    val backgroundAlpha by animateFloatAsState(
        targetValue = if (showSheet) 0.6f else 0f,
        animationSpec = tween(durationMillis = 250, delayMillis = 120),
        label = "backgroundAlpha"
    )

    LaunchedEffect(Unit) {
        showSheet = true
    }

    val currentOnAllowUse by rememberUpdatedState(onAllowUse)
    val currentOnCloseApp by rememberUpdatedState(onCloseApp)

    val closeOverlay: () -> Unit = {
        scope.launch {
            showSheet = false
            delay(300)
            currentOnCloseApp()
        }
    }

    val dragUses = if (shield?.type == FocusType.SHIELD) effectivePeriodUses(
        currentPeriodUses = shield.currentPeriodUses,
        lastPeriodResetTimestamp = shield.lastPeriodResetTimestamp,
        refreshPeriodMinutes = shield.refreshPeriodMinutes
    ) else null
    val dragMaxUses = if (shield?.type == FocusType.SHIELD) shield.maxUsesPerPeriod else null
    val dragEmergency = if (shield?.type == FocusType.SHIELD) shield.emergencyUseCount else null

    val incentiveProgress by produceState(initialValue = 0f) {
        shieldRepository.getIncentiveGoalProgress().collect { value = it }
    }
    val incentiveTier = remember(incentiveProgress) { IncentiveTier.fromProgress(incentiveProgress) }
    val isIncentiveActive = userPrefs.incentiveLockEnabled && !userPrefs.incentiveLockGoalsMetToday && shield?.type == FocusType.SHIELD
    var bonusUsesLeft by remember { mutableIntStateOf(Int.MAX_VALUE) }
    var bonusConsumedThisSession by remember { mutableStateOf(false) }

    LaunchedEffect(isIncentiveActive, incentiveTier, userPrefs.incentiveBonusUsesUsed) {
        if (isIncentiveActive && incentiveTier.bonusUses < Int.MAX_VALUE) {
            bonusUsesLeft = shieldRepository.getIncentiveBonusUsesLeft()
        } else {
            bonusUsesLeft = Int.MAX_VALUE
        }
    }

    val onConsumeBonusUse: () -> Unit = {
        scope.launch {
            if (shieldRepository.consumeIncentiveBonusUse()) {
                bonusUsesLeft--
                bonusConsumedThisSession = true
            }
        }
    }

    InterceptBottomSheet(
        visible = showSheet,
        backgroundAlpha = backgroundAlpha,
        isLandscape = isLandscape,
        showBedtimePill = true,
        userPreferences = userPrefs,
        dragHandleCurrentUses = dragUses,
        dragHandleMaxUses = dragMaxUses,
        dragHandleEmergencyCount = dragEmergency,
        dragHandleIsIncentiveLocked = isIncentiveActive && !incentiveTier.isUnlocked,
        dragHandleIncentiveTier = if (isIncentiveActive) incentiveTier else null,
        dragHandleBonusUsesLeft = bonusUsesLeft,
        contentKey = prefsLoaded,
        onCloseApp = closeOverlay
    ) { loaded ->
        if (loaded != true) {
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
                incentiveProgress = incentiveProgress,
                incentiveTier = if (isIncentiveActive) incentiveTier else null,
                isIncentiveActive = isIncentiveActive,
                bonusUsesLeft = bonusUsesLeft,
                bonusConsumedThisSession = bonusConsumedThisSession,
                onConsumeBonusUse = onConsumeBonusUse,
                onAllowUse = { minutes, emergency ->
                    // A second tap during the close animation would spend a second use.
                    if (showSheet) {
                        showSheet = false
                        scope.launch {
                            delay(300)
                            currentOnAllowUse(minutes, emergency)
                        }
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
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val app = context.applicationContext as com.etrisad.zenith.ZenithApplication
    val shieldRepository = app.shieldRepository
    val scope = rememberCoroutineScope()

    val userPrefsRepo = remember { UserPreferencesRepository(context) }
    var prefsLoaded by remember { mutableStateOf(false) }
    val userPrefs by produceState(initialValue = UserPreferences()) {
        userPrefsRepo.userPreferencesFlow.collect {
            value = it
            prefsLoaded = true
        }
    }

    var showSheet by remember { mutableStateOf(false) }
    val backgroundAlpha by animateFloatAsState(
        targetValue = if (showSheet) 0.6f else 0f,
        animationSpec = tween(durationMillis = 250, delayMillis = 120),
        label = "backgroundAlpha"
    )

    LaunchedEffect(Unit) {
        showSheet = true
    }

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
        userPreferences = userPrefs,
        dragHandleEmergencyCount = schedule.emergencyUseCount,
        contentKey = prefsLoaded,
        onCloseApp = closeOverlay
    ) { loaded ->
        if (loaded != true) {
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
                    // A second tap during the close animation would spend a second use.
                    if (showSheet) {
                        showSheet = false
                        scope.launch {
                            delay(300)
                            currentOnAllowUse(minutes, emergency)
                        }
                    }
                },
                onCloseApp = closeOverlay
            )
        }
    }
}
