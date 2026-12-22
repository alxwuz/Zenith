package com.etrisad.zenith.ui.components.overlay

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import android.content.res.Configuration
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip

import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.etrisad.zenith.data.CalendarEventProvider
import com.etrisad.zenith.data.CurrentCalendarEvent
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.model.IncentiveTier
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.ZenithButtonType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*
import com.etrisad.zenith.util.DateTimeUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShieldOverlay(
    packageName: String,
    appName: String,
    shield: ShieldEntity?,
    totalUsageToday: Long,
    totalGlobalUsageToday: Long,
    delayDurationSeconds: Int = 0,
    previewMode: Boolean = false,
    maxHeightFraction: Float? = null,
    sheetContentAlpha: Float = 1f,
    onAllowUse: (Int, Boolean) -> Unit,
    onCloseApp: () -> Unit,
    onGoalDismiss: () -> Unit = {}
) {
    val context = LocalContext.current
    val app = context.applicationContext as com.etrisad.zenith.ZenithApplication
    val shieldRepository = app.shieldRepository
    val scope = rememberCoroutineScope()

    val userPrefsRepo = remember(context.applicationContext) { UserPreferencesRepository(context.applicationContext) }
    val userPrefs by produceState(initialValue = UserPreferences()) {
        userPrefsRepo.userPreferencesFlow.collect { value = it }
    }

    if (shield?.type == FocusType.GOAL) {
        GoalOverlay(
            packageName = packageName,
            appName = appName,
            shield = shield,
            totalUsageToday = totalUsageToday,
            totalGlobalUsageToday = totalGlobalUsageToday,
            userPrefs = userPrefs,
            onGoalDismiss = onGoalDismiss
        )
        return
    }

    var showContent by remember { mutableStateOf(false) }

    val backgroundAlpha by animateFloatAsState(
        targetValue = if (showContent) 0.6f else 0f,
        animationSpec = tween(durationMillis = 250, delayMillis = 120),
        label = "backgroundAlpha"
    )

    LaunchedEffect(Unit) {
        showContent = true
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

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

    val currentOnAllowUse by rememberUpdatedState(onAllowUse)
    val currentOnCloseApp by rememberUpdatedState(onCloseApp)

    InterceptBottomSheet(
        visible = showContent,
        backgroundAlpha = backgroundAlpha,
        isLandscape = isLandscape,
        showBedtimePill = true,
        maxHeightFraction = maxHeightFraction,
        sheetContentAlpha = sheetContentAlpha,
        userPreferences = userPrefs,
        dragHandleCurrentUses = dragUses,
        dragHandleMaxUses = dragMaxUses,
        dragHandleEmergencyCount = dragEmergency,
        dragHandleIsIncentiveLocked = isIncentiveActive && !incentiveTier.isUnlocked,
        dragHandleIncentiveTier = if (isIncentiveActive) incentiveTier else null,
        dragHandleBonusUsesLeft = bonusUsesLeft,
        onCloseApp = {
            scope.launch {
                showContent = false
                delay(300)
                currentOnCloseApp()
            }
        }
    ) { _ ->
        ShieldOverlaySheetContent(
            packageName = packageName,
            appName = appName,
            shield = shield,
            totalUsageToday = totalUsageToday,
            totalGlobalUsageToday = totalGlobalUsageToday,
            delayDurationSeconds = delayDurationSeconds,
            previewMode = previewMode,
            userPrefs = userPrefs,
            isLandscape = isLandscape,
            sheetVisible = showContent,
            incentiveProgress = incentiveProgress,
            incentiveTier = if (isIncentiveActive) incentiveTier else null,
            isIncentiveActive = isIncentiveActive,
            bonusUsesLeft = bonusUsesLeft,
            bonusConsumedThisSession = bonusConsumedThisSession,
            onConsumeBonusUse = onConsumeBonusUse,
            onAllowUse = { minutes, emergency ->
                // A second tap during the close animation would spend a second use.
                if (showContent) {
                    showContent = false
                    scope.launch {
                        delay(300)
                        currentOnAllowUse(minutes, emergency)
                    }
                }
            },
            onCloseApp = {
                scope.launch {
                    showContent = false
                    delay(300)
                    currentOnCloseApp()
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShieldOverlaySheetContent(
    packageName: String,
    appName: String,
    shield: ShieldEntity?,
    totalUsageToday: Long,
    totalGlobalUsageToday: Long,
    delayDurationSeconds: Int = 0,
    previewMode: Boolean = false,
    userPrefs: UserPreferences,
    isLandscape: Boolean,
    sheetVisible: Boolean,
    incentiveProgress: Float = 0f,
    incentiveTier: IncentiveTier? = null,
    isIncentiveActive: Boolean = false,
    bonusUsesLeft: Int = 0,
    bonusConsumedThisSession: Boolean = false,
    onConsumeBonusUse: () -> Unit = {},
    onAllowUse: (Int, Boolean) -> Unit,
    onCloseApp: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as com.etrisad.zenith.ZenithApplication
    val shieldRepository = app.shieldRepository

    data class ShieldOverlayCombinedState(
        val shield: ShieldEntity?,
        val totalUsageToday: Long,
        val totalGlobalUsageToday: Long,
        val isRealShield: Boolean
    )

    val combinedStateState = produceState(
        initialValue = ShieldOverlayCombinedState(shield, totalUsageToday, totalGlobalUsageToday, false),
        packageName,
        shield
    ) {
        val usm = context.getSystemService(android.content.Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
        com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
        val dayStartHour = com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartHour
        val dayStartMinute = com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartMinute
        var lastOfDay = 0L
        var cachedOfDay = 0L
        val pollStart = System.currentTimeMillis()
        while (true) {
            if (System.currentTimeMillis() - pollStart > 10 * 60 * 1000L) break
            val now = System.currentTimeMillis()
            if (now - lastOfDay > 60000) {
                cachedOfDay = DateTimeUtils.getDayStartTime(now, dayStartHour, dayStartMinute)
                lastOfDay = now
            }
            val timeSinceMidnight = (now - cachedOfDay).coerceAtLeast(0L)

            val detailedUsage = withContext(Dispatchers.IO) {
                com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(usm, dayStartHour = dayStartHour, dayStartMinute = dayStartMinute)
            }

            val s = shieldRepository.getShieldByPackageNameFlow(packageName).first()

            val dailyUsage = if (WebsiteRepository.isWebsitePackageName(packageName)) {
                val domain = WebsiteRepository.extractDomainFromPackageName(packageName)
                val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val websiteUsage = withContext(Dispatchers.IO) {
                    shieldRepository.getWebsiteUsage(todayDate, domain)
                }
                (websiteUsage?.usageTimeMillis ?: 0L).coerceAtMost(timeSinceMidnight)
            } else {
                detailedUsage.appUsageMap[packageName] ?: 0L
            }

            val liveAppUsage = if (s != null && s.limitPeriod == LimitPeriod.WEEKLY) {
                withContext(Dispatchers.IO) {
                    shieldRepository.getWeeklyUsageLive(packageName, dailyUsage.coerceAtMost(timeSinceMidnight))
                }
            } else {
                dailyUsage
            }

            val shieldEntity = s ?: shield
            val limitMillis = shieldEntity?.timeLimitMinutes?.times(60000L) ?: 0L
            val isAchieved = if (shieldEntity != null) com.etrisad.zenith.service.SharedMonitoringState.notifiedGoals.contains(packageName) else false
            val usage = if (isAchieved && liveAppUsage < limitMillis) limitMillis else liveAppUsage

            value = ShieldOverlayCombinedState(
                shield = shieldEntity,
                // A week's use can be longer than today has lasted.
                totalUsageToday = if (shieldEntity?.limitPeriod == LimitPeriod.WEEKLY) usage else usage.coerceAtMost(timeSinceMidnight),
                totalGlobalUsageToday = detailedUsage.totalGlobalUsage.coerceAtMost(timeSinceMidnight),
                isRealShield = s != null
            )
            delay(30000)
        }
    }

    val combinedState = combinedStateState.value
    val currentShield = combinedState.shield
    val currentTotalUsageToday = combinedState.totalUsageToday
    val currentTotalGlobalUsageToday = combinedState.totalGlobalUsageToday

    var isEmergencyUnlocked by remember { mutableStateOf(false) }

    val isIncentiveBlocked = isIncentiveActive && incentiveTier != null && (incentiveTier == IncentiveTier.LOCKED || (incentiveTier.bonusUses < Int.MAX_VALUE && bonusUsesLeft <= 0))

    val isDelayEnabled = currentShield != null && currentShield.isDelayAppEnabled && currentShield.type == FocusType.SHIELD

    val initialProgress = remember(packageName, delayDurationSeconds) {
        if (isDelayEnabled && currentShield != null && currentShield.lastDelayStartTimestamp > 0 && delayDurationSeconds > 0) {
            val elapsed = System.currentTimeMillis() - currentShield.lastDelayStartTimestamp
            (elapsed.toFloat() / (delayDurationSeconds * 1000f)).coerceIn(0f, 1f)
        } else {
            0f
        }
    }

    val delayProgressAnimatable = remember(packageName) { Animatable(initialProgress) }
    var isDelaying by remember(packageName) {
        mutableStateOf(isDelayEnabled && currentShield != null && currentShield.lastDelayStartTimestamp != 0L && initialProgress < 1f)
    }

    val isPeriodExpired = remember(currentShield) {
        currentShield != null && (System.currentTimeMillis() - currentShield.lastPeriodResetTimestamp > currentShield.refreshPeriodMinutes * 60 * 1000L)
    }
    val currentUses = remember(currentShield, isPeriodExpired, shield) {
        val liveUses = if (isPeriodExpired) 0 else (currentShield?.currentPeriodUses ?: 0)
        val snapUses = shield?.let {
            effectivePeriodUses(it.currentPeriodUses, it.lastPeriodResetTimestamp, it.refreshPeriodMinutes)
        } ?: 0
        if (currentShield != null && shield != null &&
            currentShield.lastPeriodResetTimestamp == shield.lastPeriodResetTimestamp
        ) {
            maxOf(liveUses, snapUses)
        } else {
            liveUses
        }
    }
    val maxUses = currentShield?.maxUsesPerPeriod ?: shield?.maxUsesPerPeriod ?: 5
    val isUsesExceeded = remember(currentUses, maxUses, isIncentiveBlocked) { isIncentiveBlocked || currentUses >= maxUses }
    val isTimeLimitReached = remember(currentTotalUsageToday, currentShield) {
        currentShield != null && currentShield.timeLimitMinutes > 0 && currentTotalUsageToday >= (currentShield.timeLimitMinutes * 60 * 1000L)
    }

    val remainingMinutes = remember(currentTotalUsageToday, currentShield) {
        currentShield?.let {
            if (it.timeLimitMinutes <= 0) return@let null
            val limitMillis = it.timeLimitMinutes * 60 * 1000L
            ((limitMillis - currentTotalUsageToday) / (60 * 1000L)).toInt().coerceAtLeast(0)
        }
    }

    val isBlocked by remember(isUsesExceeded, isTimeLimitReached, remainingMinutes, isEmergencyUnlocked, currentShield?.type, isIncentiveBlocked) {
        derivedStateOf {
            val effectivelyTimeReached = isTimeLimitReached || (remainingMinutes != null && remainingMinutes <= 0)
            val baseBlocked = (isUsesExceeded || effectivelyTimeReached) && !isEmergencyUnlocked
            baseBlocked && (currentShield?.type == FocusType.SHIELD || (isIncentiveBlocked && currentShield == null))
        }
    }

    val motivationalMessages = remember {
        listOf(
            AppStringsHolder.current.t(StringKey.Text.timeForAQuickStretch),
            AppStringsHolder.current.t(StringKey.Text.haveYouHadEnoughWaterToday),
            AppStringsHolder.current.t(StringKey.Text.take3DeepBreaths),
            AppStringsHolder.current.t(StringKey.Text.readyToCrushYourGoals),
            AppStringsHolder.current.t(StringKey.Text.productivityIsAMarathonNotA),
            AppStringsHolder.current.t(StringKey.Text.checkYourToDoListFor),
            AppStringsHolder.current.t(StringKey.Text.aSmallStepTodayIsA),
            AppStringsHolder.current.t(StringKey.Text.stayFocusedStayMindful),
            AppStringsHolder.current.t(StringKey.Text.rememberYourHomeworkOrTasks),
            AppStringsHolder.current.t(StringKey.Text.doOneSmallProductiveThingNow),
            AppStringsHolder.current.t(StringKey.Text.do15PushUps)
        )
    }
    val randomMessage = remember(isDelaying) {
        if (isDelaying) motivationalMessages.random() else ""
    }

    var currentEvent by remember { mutableStateOf<CurrentCalendarEvent?>(null) }

    LaunchedEffect(userPrefs.showCurrentEvent, isBlocked, isDelaying) {
        if (userPrefs.showCurrentEvent && (isBlocked || isDelaying)) {
            while (true) {
                withContext(Dispatchers.IO) {
                    currentEvent = CalendarEventProvider.fetchCurrentEvent(context)
                }
                delay(60000)
            }
        } else {
            currentEvent = null
        }
    }

    LaunchedEffect(isDelaying) {
        if (isDelaying && delayDurationSeconds > 0) {
            val totalDuration = delayDurationSeconds * 1000L
            val startTime = System.currentTimeMillis() - (delayProgressAnimatable.value * totalDuration).toLong()

            while (true) {
                val elapsed = System.currentTimeMillis() - startTime
                val p = (elapsed.toFloat() / totalDuration).coerceIn(0f, 1f)
                delayProgressAnimatable.snapTo(p)
                if (p >= 1f) break
                delay(16)
            }
            isDelaying = false
        } else {
            isDelaying = false
        }
    }

    val autoKickProgress = remember(packageName) { Animatable(0f) }
    var isEmergencyHolding by remember(packageName) { mutableStateOf(false) }

    data class ShieldOverlayState(
        val isBlocked: Boolean,
        val isEmergencyHolding: Boolean,
        val isDelaying: Boolean,
        val isEmergencyUnlocked: Boolean
    )

    val currentOnCloseApp by rememberUpdatedState(onCloseApp)
    val currentOnAllowUse by rememberUpdatedState(onAllowUse)

    LaunchedEffect(sheetVisible) {
        if (!sheetVisible) {
            autoKickProgress.stop()
            delayProgressAnimatable.stop()
        }
    }

    LaunchedEffect(packageName, previewMode) {
        if (previewMode) return@LaunchedEffect
        snapshotFlow {
            ShieldOverlayState(isBlocked, isEmergencyHolding, isDelaying, isEmergencyUnlocked)
        }
            .collectLatest { state ->
                if (state.isBlocked) {
                    if (!state.isEmergencyHolding) {
                        autoKickProgress.snapTo(0f)
                        val startTime = System.currentTimeMillis()
                        while (true) {
                            val elapsed = System.currentTimeMillis() - startTime
                            val p = (elapsed.toFloat() / 4000f).coerceIn(0f, 1f)
                            autoKickProgress.snapTo(p)
                            if (p >= 1f) break
                            delay(16)
                        }
                        currentOnCloseApp()
                    } else {
                        autoKickProgress.stop()
                        autoKickProgress.snapTo(0f)
                    }
                } else if (!state.isDelaying && !state.isEmergencyUnlocked && (currentShield?.type == FocusType.SHIELD || currentShield == null)) {
                    autoKickProgress.snapTo(0f)
                    delay(8000)

                    val startTime = System.currentTimeMillis()
                    while (true) {
                        val elapsed = System.currentTimeMillis() - startTime
                        val p = (elapsed.toFloat() / 5000f).coerceIn(0f, 1f)
                        autoKickProgress.snapTo(p)
                        if (p >= 1f) break
                        delay(16)
                    }

                    currentOnCloseApp()
                } else {
                    autoKickProgress.stop()
                    autoKickProgress.snapTo(0f)
                }
            }
    }

    val refreshTimeLeftMillis = remember(currentShield) {
        if (currentShield != null) {
            val nextRefresh = currentShield.lastPeriodResetTimestamp + (currentShield.refreshPeriodMinutes * 60 * 1000L)
            (nextRefresh - System.currentTimeMillis()).coerceAtLeast(0L)
        } else 0L
    }

    if (isLandscape) {
        LandscapeInterceptLayout(
            modifier = Modifier.displayCutoutPadding(),
            appName = appName,
            packageName = packageName,
            shield = currentShield,
            totalUsageToday = currentTotalUsageToday,
            totalGlobalUsageToday = currentTotalGlobalUsageToday,
            userPrefs = userPrefs,
            remainingMinutes = remainingMinutes,
            isEmergencyUnlocked = isEmergencyUnlocked,
            isDelaying = isDelaying,
            randomMessage = randomMessage,
            currentEvent = currentEvent,
            delayProgressAnimatable = delayProgressAnimatable,
            delayDurationSeconds = delayDurationSeconds,
            isUsesExceeded = isUsesExceeded,
            isTimeLimitReached = isTimeLimitReached,
            refreshTimeLeftMillis = refreshTimeLeftMillis,
            currentUses = currentUses,
            maxUses = maxUses,
            incentiveTier = incentiveTier,
            bonusUsesLeft = bonusUsesLeft,
            incentiveProgress = incentiveProgress,
            isIncentiveBlocked = isIncentiveBlocked,
            bonusConsumedThisSession = bonusConsumedThisSession,
            onConsumeBonusUse = onConsumeBonusUse,
            autoKickProgress = { autoKickProgress.value },
            onEmergencyHoldingChange = { isEmergencyHolding = it },
            onEmergencyClick = { isEmergencyUnlocked = true },
            onAllowUse = { minutes ->
                currentOnAllowUse(minutes, isEmergencyUnlocked)
            },
            onCloseApp = currentOnCloseApp
        )
    } else {
        PortraitInterceptLayout(
            appName = appName,
            packageName = packageName,
            shield = currentShield,
            totalUsageToday = currentTotalUsageToday,
            totalGlobalUsageToday = currentTotalGlobalUsageToday,
            userPrefs = userPrefs,
            remainingMinutes = remainingMinutes,
            isEmergencyUnlocked = isEmergencyUnlocked,
            isDelaying = isDelaying,
            randomMessage = randomMessage,
            currentEvent = currentEvent,
            delayProgressAnimatable = delayProgressAnimatable,
            delayDurationSeconds = delayDurationSeconds,
            isUsesExceeded = isUsesExceeded,
            isTimeLimitReached = isTimeLimitReached,
            refreshTimeLeftMillis = refreshTimeLeftMillis,
            currentUses = currentUses,
            maxUses = maxUses,
            incentiveTier = incentiveTier,
            bonusUsesLeft = bonusUsesLeft,
            incentiveProgress = incentiveProgress,
            isIncentiveBlocked = isIncentiveBlocked,
            bonusConsumedThisSession = bonusConsumedThisSession,
            onConsumeBonusUse = onConsumeBonusUse,
            autoKickProgress = { autoKickProgress.value },
            onEmergencyHoldingChange = { isEmergencyHolding = it },
            onEmergencyClick = { isEmergencyUnlocked = true },
            onAllowUse = { minutes ->
                currentOnAllowUse(minutes, isEmergencyUnlocked)
            },
            onCloseApp = currentOnCloseApp
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PortraitInterceptLayout(
    appName: String,
    packageName: String,
    shield: ShieldEntity?,
    totalUsageToday: Long,
    totalGlobalUsageToday: Long,
    userPrefs: UserPreferences,
    remainingMinutes: Int?,
    isEmergencyUnlocked: Boolean,
    isDelaying: Boolean,
    randomMessage: String,
    currentEvent: CurrentCalendarEvent?,
    delayProgressAnimatable: Animatable<Float, AnimationVector1D>,
    delayDurationSeconds: Int,
    isUsesExceeded: Boolean,
    isTimeLimitReached: Boolean,
    refreshTimeLeftMillis: Long,
    currentUses: Int,
    maxUses: Int,
    incentiveTier: IncentiveTier? = null,
    bonusUsesLeft: Int = 0,
    incentiveProgress: Float = 0f,
    isIncentiveBlocked: Boolean = false,
    bonusConsumedThisSession: Boolean = false,
    onConsumeBonusUse: () -> Unit = {},
    autoKickProgress: () -> Float,
    onEmergencyClick: () -> Unit,
    onEmergencyHoldingChange: (Boolean) -> Unit = {},
    onAllowUse: (Int) -> Unit,
    onCloseApp: () -> Unit
) {
    val currentRemainingMinutes = remember(shield, totalUsageToday, remainingMinutes) {
        shield?.let {
            if (it.timeLimitMinutes <= 0) return@let null
            val totalLimitMillis = it.timeLimitMinutes * 60 * 1000L
            val remainingMillis = (totalLimitMillis - totalUsageToday).coerceAtLeast(0L)
            (remainingMillis / 60000).toInt()
        } ?: remainingMinutes
    }

    val effectivelyTimeReached = isTimeLimitReached || (currentRemainingMinutes != null && currentRemainingMinutes <= 0)
    val isBlocked = (isUsesExceeded || effectivelyTimeReached) && !isEmergencyUnlocked
    val isWebsite = WebsiteRepository.isWebsitePackageName(packageName)

    Column(
        modifier = Modifier
            .padding(bottom = 24.dp, start = 24.dp, end = 24.dp)
            .then(
                if (userPrefs.overlayFullScreen) Modifier.fillMaxSize()
                else Modifier.fillMaxWidth().wrapContentHeight()
            )
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        Column(
            modifier = if (userPrefs.overlayFullScreen) Modifier.weight(1f) else Modifier.wrapContentHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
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
                        .size(60.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop,
                    error = {
                        Icon(
                            Icons.Outlined.Block,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.mindfulPause),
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

                Text(
                    text = if (shield != null) AppStringsHolder.current.t(StringKey.Text.zenithShieldIsActiveForThis) else AppStringsHolder.current.t(StringKey.Text.mindfulGatewayIsGuardingYourFocus),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ShieldProgressSection(
                shield = shield,
                totalUsageToday = totalUsageToday,
                totalGlobalUsageToday = totalGlobalUsageToday,
                userPrefs = userPrefs
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isBlocked) {
                LimitReachedSection(
                    isUsesExceeded = isUsesExceeded,
                    isTimeLimitReached = effectivelyTimeReached,
                    refreshTimeLeftMillis = refreshTimeLeftMillis,
                    shield = shield,
                    incentiveTier = incentiveTier,
                    bonusUsesLeft = bonusUsesLeft,
                    incentiveProgress = incentiveProgress,
                    isIncentiveBlocked = isIncentiveBlocked,
                    bonusConsumedThisSession = bonusConsumedThisSession,
                    currentEvent = currentEvent,
                    onConsumeBonusUse = onConsumeBonusUse,
                    onEmergencyClick = onEmergencyClick,
                    onEmergencyHoldingChange = onEmergencyHoldingChange
                )
            } else {
                if (incentiveTier != null && !incentiveTier.isUnlocked && incentiveTier.bonusUses < Int.MAX_VALUE && bonusUsesLeft > 0 && !bonusConsumedThisSession) {
                    IncentiveBonusUseSection(
                        incentiveTier = incentiveTier,
                        bonusUsesLeft = bonusUsesLeft,
                        incentiveProgress = incentiveProgress,
                        onConsumeBonusUse = onConsumeBonusUse
                    )
                } else {
                    val minutesToDisplay = if (isEmergencyUnlocked) null else currentRemainingMinutes

                    AnimatedContent(
                        targetState = isDelaying,
                        transitionSpec = {
                            (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                             scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)))
                                .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)))
                        },
                        label = "delayContent"
                    ) { delaying ->
                        if (delaying) {
                            DelayInProgressSection(randomMessage, delayProgressAnimatable, delayDurationSeconds, currentEvent)
                        } else {
                            DurationSelectionSection(minutesToDisplay, isEmergencyUnlocked, onAllowUse, useExpressiveColors = userPrefs.expressiveColors)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            CloseAppTextButton(onCloseApp, autoKickProgress, size = ZenithButtonSize.ExtraLarge, isWebsite = isWebsite)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LandscapeInterceptLayout(
    modifier: Modifier = Modifier,
    appName: String,
    packageName: String,
    shield: ShieldEntity?,
    totalUsageToday: Long,
    totalGlobalUsageToday: Long,
    userPrefs: UserPreferences,
    remainingMinutes: Int?,
    isEmergencyUnlocked: Boolean,
    isDelaying: Boolean,
    randomMessage: String,
    currentEvent: CurrentCalendarEvent?,
    delayProgressAnimatable: Animatable<Float, AnimationVector1D>,
    delayDurationSeconds: Int,
    isUsesExceeded: Boolean,
    isTimeLimitReached: Boolean,
    refreshTimeLeftMillis: Long,
    currentUses: Int,
    maxUses: Int,
    incentiveTier: IncentiveTier? = null,
    bonusUsesLeft: Int = 0,
    incentiveProgress: Float = 0f,
    isIncentiveBlocked: Boolean = false,
    bonusConsumedThisSession: Boolean = false,
    onConsumeBonusUse: () -> Unit = {},
    autoKickProgress: () -> Float,
    onEmergencyClick: () -> Unit,
    onEmergencyHoldingChange: (Boolean) -> Unit = {},
    onAllowUse: (Int) -> Unit,
    onCloseApp: () -> Unit
) {
    Column(
        modifier = modifier.then(
            if (userPrefs.overlayFullScreen) Modifier.fillMaxSize()
            else Modifier.fillMaxWidth().wrapContentHeight()
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = if (userPrefs.overlayFullScreen) Arrangement.Center else Arrangement.Top
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                if (shield != null && shield.type == FocusType.SHIELD) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isIncentiveBlocked) {
                            val tier = incentiveTier ?: IncentiveTier.LOCKED
                            val displayText = when {
                                tier == IncentiveTier.LOCKED -> AppStringsHolder.current.t(StringKey.Text.locked)
                                tier.bonusUses < Int.MAX_VALUE -> AppStringsHolder.current.t(StringKey.Text.amountLeft, bonusUsesLeft)
                                else -> AppStringsHolder.current.t(StringKey.Text.unlocked)
                            }
                            val icon = when {
                                tier == IncentiveTier.LOCKED -> Icons.Outlined.Lock
                                tier == IncentiveTier.LIMITED -> Icons.Outlined.Lock
                                tier == IncentiveTier.MODERATE -> Icons.Outlined.Timer
                                else -> Icons.Outlined.Bolt
                            }
                            ZenithButton(
                                onClick = { },
                                text = displayText,
                                icon = icon,
                                type = ZenithButtonType.Tonal,
                                size = ZenithButtonSize.Small,
                                isDisableWeight = true,
                                isDisableExpand = true,
                                modifier = Modifier.widthIn(max = 110.dp),
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        } else {
                            ZenithButton(
                                onClick = { },
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.remainingUses, (maxUses - currentUses).coerceAtLeast(0), maxUses),
                                icon = Icons.Outlined.Timer,
                                type = ZenithButtonType.Tonal,
                                size = ZenithButtonSize.Small,
                                isDisableWeight = true,
                                isDisableExpand = true,
                                backgroundProgressProvider = { ((maxUses - currentUses).toFloat() / maxUses.toFloat()).coerceIn(0f, 1f) },
                                modifier = Modifier.widthIn(max = 110.dp),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.primary
                            )
                        }
                        ZenithButton(
                            onClick = { },
                            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.emergencyUseCount, shield.emergencyUseCount),
                            icon = Icons.Outlined.Bolt,
                            type = ZenithButtonType.Tonal,
                            size = ZenithButtonSize.Small,
                            isDisableWeight = true,
                            isDisableExpand = true,
                            backgroundProgressProvider = { (shield.emergencyUseCount.toFloat() / 3f).coerceIn(0f, 1f) },
                            modifier = Modifier.widthIn(max = 110.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data("app-icon://$packageName")
                            .crossfade(500)
                            .build(),
                        contentDescription = null,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = appName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.mindfulPause),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = if (shield != null) AppStringsHolder.current.t(StringKey.Text.zenithShieldIsActiveForThis) else AppStringsHolder.current.t(StringKey.Text.mindfulGatewayIsGuardingYourFocus),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))
                ShieldProgressMini(shield, totalUsageToday, totalGlobalUsageToday, userPrefs)
            }

            Column(
                modifier = Modifier
                    .weight(1.2f)
                    .fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ShieldLandscapeContent(
                    shield = shield,
                    remainingMinutes = remainingMinutes,
                    totalUsageToday = totalUsageToday,
                    isEmergencyUnlocked = isEmergencyUnlocked,
                    isDelaying = isDelaying,
                    randomMessage = randomMessage,
                    currentEvent = currentEvent,
                    delayProgressAnimatable = delayProgressAnimatable,
                    delayDurationSeconds = delayDurationSeconds,
                    isUsesExceeded = isUsesExceeded,
                    isTimeLimitReached = isTimeLimitReached,
                    refreshTimeLeftMillis = refreshTimeLeftMillis,
                    incentiveTier = incentiveTier,
                    bonusUsesLeft = bonusUsesLeft,
                    incentiveProgress = incentiveProgress,
                    isIncentiveBlocked = isIncentiveBlocked,
                    bonusConsumedThisSession = bonusConsumedThisSession,
                    onConsumeBonusUse = onConsumeBonusUse,
                    autoKickProgress = autoKickProgress,
                    onEmergencyClick = onEmergencyClick,
                    onEmergencyHoldingChange = onEmergencyHoldingChange,
                    onAllowUse = onAllowUse,
                    onCloseApp = onCloseApp,
                    packageName = packageName,
                    useExpressiveColors = userPrefs.expressiveColors
                )
            }
        }
    }
}


@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShieldProgressSection(
    shield: ShieldEntity?,
    totalUsageToday: Long,
    totalGlobalUsageToday: Long,
    userPrefs: UserPreferences
) {
    val periodLabel = if (shield?.limitPeriod == LimitPeriod.WEEKLY) AppStringsHolder.current.t(StringKey.Text.thisWeek2) else "today"
    val totalLimitMillis = shield?.let { it.timeLimitMinutes * 60 * 1000L } ?: 0L
    val remainingMillis = if (totalLimitMillis > 0) (totalLimitMillis - totalUsageToday).coerceAtLeast(0L) else 0L
    val progress = if (totalLimitMillis > 0) remainingMillis.toFloat() / totalLimitMillis else 0f

    if (userPrefs.overlayFullScreen) {
        ShieldFullScreenProgress(
            totalUsageToday = totalUsageToday,
            totalLimitMillis = totalLimitMillis,
            remainingMillis = remainingMillis,
            progress = progress,
            limitPeriod = shield?.limitPeriod ?: LimitPeriod.DAILY
        )
    } else {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formatMillis(totalUsageToday),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
                TotalUsagePill(totalGlobalUsageToday, userPrefs)
                if (totalLimitMillis > 0) {
                    Text(
                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.timeLeftPeriod, formatMillis(remainingMillis), periodLabel),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
            
            if (totalLimitMillis > 0) {
                val animatedProgressState = animateFloatAsState(
                    targetValue = progress.coerceIn(0f, 1f),
                    animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
                    label = "progress"
                )
                LinearWavyProgressIndicator(
                    progress = { animatedProgressState.value },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .height(10.dp),
                    color = if (progress < 0.2f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                    wavelength = 40.dp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShieldFullScreenProgress(
    totalUsageToday: Long,
    totalLimitMillis: Long,
    remainingMillis: Long,
    progress: Float,
    limitPeriod: LimitPeriod = LimitPeriod.DAILY
) {
    val animatedProgress = animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "fullScreenProgress"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(
                progress = { animatedProgress.value },
                modifier = Modifier.size(220.dp),
                color = if (progress < 0.2f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                amplitude = { 1f },
                wavelength = 58.dp,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (limitPeriod == LimitPeriod.WEEKLY) AppStringsHolder.current.t(StringKey.Text.usedThisWeek) else AppStringsHolder.current.t(StringKey.Overlay.usedToday),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = formatMillis(totalUsageToday),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = if (progress < 0.2f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
        }

        if (totalLimitMillis > 0) {
            Text(
                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.limitLeft, formatMillis(remainingMillis)),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ShieldProgressMini(shield: ShieldEntity?, totalUsageToday: Long, totalGlobalUsageToday: Long, userPrefs: UserPreferences) {
    val totalLimitMillis = shield?.let { it.timeLimitMinutes * 60 * 1000L } ?: 0L
    val remainingMillis = if (totalLimitMillis > 0) (totalLimitMillis - totalUsageToday).coerceAtLeast(0L) else 0L
    val progress = if (totalLimitMillis > 0) remainingMillis.toFloat() / totalLimitMillis else 0f

    if (userPrefs.overlayFullScreen) {
        ShieldFullScreenProgressMini(
            totalUsageToday = totalUsageToday,
            totalLimitMillis = totalLimitMillis,
            remainingMillis = remainingMillis,
            progress = progress,
            limitPeriod = shield?.limitPeriod ?: LimitPeriod.DAILY
        )
    } else {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formatMillis(totalUsageToday),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
                TotalUsagePill(totalGlobalUsageToday, userPrefs)
                if (totalLimitMillis > 0) {
                    Text(
                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.timeLeft, formatMillis(remainingMillis)),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    )
                }
            }
            if (totalLimitMillis > 0) {
                LinearWavyProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .height(10.dp),
                    color = if (progress < 0.2f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                    wavelength = 40.dp
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ShieldFullScreenProgressMini(
    totalUsageToday: Long,
    totalLimitMillis: Long,
    remainingMillis: Long,
    progress: Float,
    limitPeriod: LimitPeriod = LimitPeriod.DAILY
) {
    val animatedProgress = animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "fullScreenProgressMini"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(
                progress = { animatedProgress.value },
                modifier = Modifier.size(140.dp),
                color = if (progress < 0.2f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                amplitude = { 1f },
                wavelength = 36.dp,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (limitPeriod == LimitPeriod.WEEKLY) AppStringsHolder.current.t(StringKey.Text.usedThisWeek) else AppStringsHolder.current.t(StringKey.Overlay.usedToday),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = formatMillis(totalUsageToday),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (progress < 0.2f) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
            }
        }

        if (totalLimitMillis > 0) {
            Text(
                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.limitLeft, formatMillis(remainingMillis)),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}


@Composable
fun ShieldLandscapeContent(
    shield: ShieldEntity?,
    remainingMinutes: Int?,
    totalUsageToday: Long = 0,
    isEmergencyUnlocked: Boolean,
    isDelaying: Boolean,
    randomMessage: String,
    currentEvent: CurrentCalendarEvent?,
    delayProgressAnimatable: Animatable<Float, AnimationVector1D>,
    delayDurationSeconds: Int,
    isUsesExceeded: Boolean,
    isTimeLimitReached: Boolean,
    refreshTimeLeftMillis: Long,
    incentiveTier: IncentiveTier? = null,
    bonusUsesLeft: Int = 0,
    incentiveProgress: Float = 0f,
    isIncentiveBlocked: Boolean = false,
    bonusConsumedThisSession: Boolean = false,
    onConsumeBonusUse: () -> Unit = {},
    autoKickProgress: () -> Float,
    onEmergencyClick: () -> Unit,
    onEmergencyHoldingChange: (Boolean) -> Unit = {},
    onAllowUse: (Int) -> Unit,
    onCloseApp: () -> Unit,
    packageName: String = "",
    useExpressiveColors: Boolean = false
) {
    val isWebsite = WebsiteRepository.isWebsitePackageName(packageName)
    val displayRemainingMinutes = if (shield != null && shield.timeLimitMinutes > 0) {
        val totalLimitMillis = shield.timeLimitMinutes * 60 * 1000L
        ((totalLimitMillis - totalUsageToday).coerceAtLeast(0L) / 60000).toInt()
    } else remainingMinutes

    if ((isUsesExceeded || isTimeLimitReached) && !isEmergencyUnlocked) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (currentEvent != null) {
                CurrentEventPill(currentEvent = currentEvent)
                Spacer(modifier = Modifier.height(24.dp))
            }
            LimitReachedContent(
                isUsesExceeded = isUsesExceeded,
                isTimeLimitReached = isTimeLimitReached,
                refreshTimeLeftMillis = refreshTimeLeftMillis,
                incentiveTier = incentiveTier,
                bonusUsesLeft = bonusUsesLeft,
                incentiveProgress = incentiveProgress,
                isIncentiveBlocked = isIncentiveBlocked,
                bonusConsumedThisSession = bonusConsumedThisSession,
                onConsumeBonusUse = onConsumeBonusUse,
                limitPeriod = shield?.limitPeriod ?: LimitPeriod.DAILY
            )
            if (shield != null && shield.emergencyUseCount > 0) {
                Spacer(modifier = Modifier.height(16.dp))
                EmergencyButton(onEmergencyUse = onEmergencyClick, onHoldingChange = onEmergencyHoldingChange)
            }
            Spacer(modifier = Modifier.height(24.dp))
            CloseAppTextButton(onCloseApp, autoKickProgress, size = ZenithButtonSize.Large, isWebsite = isWebsite)
        }
    } else {
        if (incentiveTier != null && !incentiveTier.isUnlocked && incentiveTier.bonusUses < Int.MAX_VALUE && bonusUsesLeft > 0 && !bonusConsumedThisSession) {
            IncentiveBonusUseSection(
                incentiveTier = incentiveTier,
                bonusUsesLeft = bonusUsesLeft,
                incentiveProgress = incentiveProgress,
                onConsumeBonusUse = onConsumeBonusUse
            )
        } else if (isDelaying) {
            Column(
                modifier = Modifier.fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.weight(1f))
                DelayInProgressSection(randomMessage, delayProgressAnimatable, delayDurationSeconds, currentEvent)
                Spacer(modifier = Modifier.weight(1f))
                CloseAppTextButton(onCloseApp, autoKickProgress, size = ZenithButtonSize.Large, isWebsite = isWebsite)
            }
        } else {
            Column(
                modifier = Modifier.fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = if (isEmergencyUnlocked) AppStringsHolder.current.t(StringKey.Overlay.emergencyUseSelectDuration) else AppStringsHolder.current.t(StringKey.Pomodoro.howLongDoYou),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                DurationButtonsGrid(if (isEmergencyUnlocked) null else displayRemainingMinutes, onAllowUse, useExpressiveColors = useExpressiveColors)
                Spacer(modifier = Modifier.weight(1f))
                CloseAppTextButton(onCloseApp, autoKickProgress, size = ZenithButtonSize.Large, isWebsite = isWebsite)
            }
        }
    }
}

@Composable
fun LimitReachedSection(
    isUsesExceeded: Boolean,
    isTimeLimitReached: Boolean,
    refreshTimeLeftMillis: Long,
    shield: ShieldEntity?,
    incentiveTier: IncentiveTier? = null,
    bonusUsesLeft: Int = 0,
    incentiveProgress: Float = 0f,
    isIncentiveBlocked: Boolean = false,
    bonusConsumedThisSession: Boolean = false,
    currentEvent: CurrentCalendarEvent? = null,
    onConsumeBonusUse: () -> Unit = {},
    onEmergencyClick: () -> Unit,
    onEmergencyHoldingChange: (Boolean) -> Unit = {}
) {
    if (currentEvent != null) {
        Spacer(modifier = Modifier.height(16.dp))
        CurrentEventPill(currentEvent = currentEvent)
    }
    Spacer(modifier = Modifier.height(24.dp))
    LimitReachedContent(
        isUsesExceeded = isUsesExceeded,
        isTimeLimitReached = isTimeLimitReached,
        refreshTimeLeftMillis = refreshTimeLeftMillis,
        incentiveTier = incentiveTier,
        bonusUsesLeft = bonusUsesLeft,
        incentiveProgress = incentiveProgress,
        isIncentiveBlocked = isIncentiveBlocked,
        bonusConsumedThisSession = bonusConsumedThisSession,
        onConsumeBonusUse = onConsumeBonusUse,
        limitPeriod = shield?.limitPeriod ?: LimitPeriod.DAILY
    )
    if (shield != null && shield.emergencyUseCount > 0) {
        Spacer(modifier = Modifier.height(16.dp))
        EmergencyButton(onEmergencyUse = onEmergencyClick, onHoldingChange = onEmergencyHoldingChange)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LimitReachedContent(
    isUsesExceeded: Boolean,
    isTimeLimitReached: Boolean,
    refreshTimeLeftMillis: Long,
    incentiveTier: IncentiveTier? = null,
    bonusUsesLeft: Int = 0,
    incentiveProgress: Float = 0f,
    isIncentiveBlocked: Boolean = false,
    bonusConsumedThisSession: Boolean = false,
    onConsumeBonusUse: () -> Unit = {},
    limitPeriod: LimitPeriod = LimitPeriod.DAILY
) {
    if (isIncentiveBlocked && incentiveTier != null) {
        val percentage = (incentiveProgress * 100).toInt()
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                incentiveTier == IncentiveTier.LOCKED -> {
                    Text(
                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.incentiveLockActive),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.incentiveLockBody, percentage),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.stayFocused),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
                incentiveTier.bonusUses < Int.MAX_VALUE && bonusUsesLeft <= 0 -> {
                    Text(
                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.noBonusUses),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.youUsedAllYour, percentage),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearWavyProgressIndicator(
                        progress = { incentiveProgress },
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(10.dp),
                        color = MaterialTheme.colorScheme.tertiary,
                        trackColor = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    } else if (isUsesExceeded && !isTimeLimitReached) {
        var countdownText by remember { mutableStateOf(formatCountdown(refreshTimeLeftMillis)) }
        LaunchedEffect(refreshTimeLeftMillis) {
            var current = refreshTimeLeftMillis
            while (current > 0) {
                delay(1000)
                current -= 1000
                countdownText = formatCountdown(current)
            }
        }

        Text(
            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.usesLimitReachedNrefresh, countdownText),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    } else {
        Text(
            text = if (limitPeriod == LimitPeriod.WEEKLY) AppStringsHolder.current.t(StringKey.Text.weeklyLimitReachedComeBackNext) else AppStringsHolder.current.t(StringKey.Text.dailyLimitReachedComeBackTomorrow),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun IncentiveBonusUseSection(
    incentiveTier: IncentiveTier,
    bonusUsesLeft: Int,
    incentiveProgress: Float,
    onConsumeBonusUse: () -> Unit
) {
    val percentage = (incentiveProgress * 100).toInt()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.goalsProgressPercentage, percentage),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        LinearWavyProgressIndicator(
            progress = { incentiveProgress },
            modifier = Modifier
                .fillMaxWidth(0.7f)
                .height(10.dp),
            color = MaterialTheme.colorScheme.tertiary,
            trackColor = MaterialTheme.colorScheme.outlineVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.bonusUsesRemaining, bonusUsesLeft, if (bonusUsesLeft != 1) "s" else ""),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        ZenithButton(
            onClick = onConsumeBonusUse,
            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.useWithBonus),
            icon = Icons.Outlined.Bolt,
            type = ZenithButtonType.Filled,
            size = ZenithButtonSize.Medium,
            modifier = Modifier.fillMaxWidth(0.6f),
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DelayInProgressSection(
    randomMessage: String,
    delayProgressAnimatable: Animatable<Float, AnimationVector1D>,
    delayDurationSeconds: Int,
    currentEvent: CurrentCalendarEvent? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (currentEvent != null) {
            CurrentEventPill(currentEvent = currentEvent)
            Spacer(modifier = Modifier.height(24.dp))
        } else {
            Text(
                text = randomMessage,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        Box(contentAlignment = Alignment.Center) {
            CircularWavyProgressIndicator(
                progress = { delayProgressAnimatable.value },
                modifier = Modifier.size(100.dp),
                color = MaterialTheme.colorScheme.tertiary,
                amplitude = { 1f },
                wavelength = 30.dp,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
            )
            val secondsLeft by remember(delayDurationSeconds) {
                derivedStateOf { kotlin.math.ceil((1f - delayProgressAnimatable.value) * delayDurationSeconds).toInt() }
            }
            Text(
                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Overlay.secondsLeft, secondsLeft),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

@Composable
fun DurationSelectionSection(
    remainingMinutes: Int?,
    isEmergencyUnlocked: Boolean,
    onAllowUse: (Int) -> Unit,
    useExpressiveColors: Boolean = false
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isEmergencyUnlocked) AppStringsHolder.current.t(StringKey.Overlay.emergencyUseSelectDuration) else AppStringsHolder.current.t(StringKey.Pomodoro.howLongDoYou),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(16.dp))

        DurationButtonsGrid(if (isEmergencyUnlocked) null else remainingMinutes, onAllowUse, useExpressiveColors = useExpressiveColors)
    }
}

