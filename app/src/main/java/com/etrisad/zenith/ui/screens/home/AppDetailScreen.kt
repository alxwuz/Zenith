package com.etrisad.zenith.ui.screens.home

import com.etrisad.zenith.ui.components.frostCard
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.draw.clip
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.etrisad.zenith.ui.components.pageGround
import com.etrisad.zenith.ui.components.SkyHero
import com.etrisad.zenith.util.readableTime
import com.etrisad.zenith.ui.components.focus.limitStatus
import com.etrisad.zenith.ui.components.focus.withUsedToday
import com.etrisad.zenith.util.dayProgress
import androidx.compose.ui.semantics.semantics
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.data.model.CategoryCatalog
import com.etrisad.zenith.ui.components.AppCategoryCard
import com.etrisad.zenith.ui.components.AppCategoryPickerSheet
import com.etrisad.zenith.ui.components.CreateCategoryDialog
import com.etrisad.zenith.ui.components.WaitSeconds
import com.etrisad.zenith.ui.components.WaitSheet
import com.etrisad.zenith.ui.components.UsageHistoryCard
import com.etrisad.zenith.ui.components.StaggeredItem
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.appContainerSharedKey
import com.etrisad.zenith.ui.components.appIconSharedKey
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.appTitleSharedKey
import com.etrisad.zenith.ui.components.LocalSharedTransitionAnimationScope
import com.etrisad.zenith.ui.components.LongTermSection
import com.etrisad.zenith.ui.components.ZenithContainedLoadingIndicator
import com.etrisad.zenith.ui.components.focus.ShieldSettingsBottomSheet
import com.etrisad.zenith.ui.viewmodel.AppInfo
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppDetailScreen(
    packageName: String,
    initialAppName: String = "",
    sharedOrigin: String? = null,
    viewModel: HomeViewModel,
    userPreferencesRepository: com.etrisad.zenith.data.preferences.UserPreferencesRepository,
    innerPadding: PaddingValues,
    onOpenCategoryDetails: (AppCategory) -> Unit = {},
    onReOpen: (() -> Unit)? = null
) {
    val uiState by viewModel.appDetailUiState.collectAsState()
    val preferences by userPreferencesRepository.userPreferencesFlow.collectAsState(
        initial = com.etrisad.zenith.data.preferences.UserPreferences()
    )
    val categoryCatalog = remember(preferences) { CategoryCatalog(preferences) }
    val isInLockdown = preferences.isInLockdown()
    val detailContext = LocalContext.current
    val detailHaptic = LocalHapticFeedback.current
    fun blockedByLockdown() {
        detailHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
        Toast.makeText(detailContext, "Locked during lockdown hours", Toast.LENGTH_SHORT).show()
    }
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(60000)
            value = System.currentTimeMillis()
        }
    }

    LaunchedEffect(packageName) {
        viewModel.loadAppDetail(packageName)
    }

    val shield = uiState.shieldEntity.takeIf { uiState.packageName == packageName }
    val isFocusActive = remember(shield) { shield != null }
    val isEffectivelyPaused = remember(shield, nowMillis) {
        shield?.let {
            it.isPaused && (it.pauseEndTimestamp == 0L || nowMillis < it.pauseEndTimestamp)
        } ?: false
    }
    val targetMillis = remember(shield) { shield?.timeLimitMinutes?.let { it * 60 * 1000L } ?: 0L }

    val formatDuration = remember(viewModel) { { millis: Long -> viewModel.formatDuration(millis) } }

    var selectedHour by remember { mutableStateOf<Int?>(null) }
    var showCategorySheet by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pullToRefreshState = rememberPullToRefreshState()

    val onRefresh = remember(packageName, viewModel) {
        {
            scope.launch {
                isRefreshing = true
                viewModel.loadAppDetail(packageName, forceRefresh = true)
                delay(500)
                isRefreshing = false
            }
        }
    }

    val isPackageMatch = uiState.packageName == packageName
    val showLoadingIndicator = (uiState.isLoading || !isPackageMatch) && !isRefreshing

    var showCreateCategoryDialog by remember { mutableStateOf(false) }
    if (showCategorySheet) {
        AppCategoryPickerSheet(
            appName = uiState.appName.ifEmpty { packageName },
            packageName = packageName,
            selected = categoryCatalog.resolve(packageName, uiState.appName),
            categories = categoryCatalog.categories,
            onDismiss = { showCategorySheet = false },
            onCreateNew = {
                showCategorySheet = false
                showCreateCategoryDialog = true
            },
            onSelect = { category ->
                scope.launch { userPreferencesRepository.setAppCategory(packageName, category) }
                showCategorySheet = false
            }
        )
    }
    if (showCreateCategoryDialog) {
        CreateCategoryDialog(
            onDismiss = { showCreateCategoryDialog = false },
            onCreate = { name, iconKey, colorArgb ->
                showCreateCategoryDialog = false
                scope.launch {
                    val category = userPreferencesRepository.addCustomCategory(name, "Your custom category", iconKey, colorArgb)
                    userPreferencesRepository.setAppCategory(packageName, category)
                }
            }
        )
    }

    val appContainerKey = remember(packageName, sharedOrigin) {
        appContainerSharedKey(packageName, sharedOrigin)
    }

    val animScope = LocalSharedTransitionAnimationScope.current
    val isExiting = animScope?.transition?.targetState == EnterExitState.PostExit

    val listState = rememberLazyListState()
    var hasStaggered by remember(packageName) { mutableStateOf(false) }
    var staggerStage by remember(packageName) { mutableIntStateOf(0) }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            staggerStage = 15
        }
    }

    LaunchedEffect(packageName, showLoadingIndicator) {
        if (!showLoadingIndicator && !hasStaggered) {
            hasStaggered = true
            staggerStage = 1
            for (i in 2..15) {
                delay(80)
                if (staggerStage < i) {
                    staggerStage = i
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(if (isExiting) -1f else 1f)
            .appSharedBounds(
                key = appContainerKey,
                zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                animatePlaceholderSize = false,
                enter = AppSharedTransition.containerEnter,
                exit = AppSharedTransition.containerExit
            )
            .pageGround()
            .then(
                if (isExiting && onReOpen != null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onReOpen
                    )
                } else {
                    Modifier
                }
            )
    ) {
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { onRefresh() },
            state = pullToRefreshState,
            indicator = {
                val scale by animateFloatAsState(
                    targetValue = if (isRefreshing) 1f else pullToRefreshState.distanceFraction.coerceIn(0f, 1f),
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    ),
                    label = "LoadingIndicatorScale"
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = innerPadding.calculateTopPadding() + 16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    ZenithContainedLoadingIndicator(
                        modifier = Modifier.graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = scale.coerceIn(0f, 1f)
                        }
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                userScrollEnabled = !isExiting,
                contentPadding = PaddingValues(
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 80.dp
                )
            ) {
                item {
                    AppHeader(
                        appName = if (uiState.packageName == packageName && uiState.appName.isNotEmpty()) {
                            uiState.appName
                        } else {
                            initialAppName.ifEmpty { packageName }
                        },
                        packageName = packageName,
                        focusType = uiState.type,
                        isActive = isFocusActive,
                        isPaused = isEffectivelyPaused,
                        pauseEndTimestamp = shield?.pauseEndTimestamp ?: 0L,
                        nowMillis = nowMillis,
                        shield = shield,
                        sharedOrigin = sharedOrigin
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }

                if (showLoadingIndicator) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            ZenithContainedLoadingIndicator()
                        }
                    }
                } else {

                    item {
                        StaggeredItem(index = 0, staggerStage = staggerStage) {
                            val dayStart = preferences.dayStartHour
                            SkyHero(
                                at = dayProgress(nowMillis, dayStart),
                                label = "Today",
                                value = readableTime(uiState.todayUsage),
                                hours = List(24) { uiState.hourlyUsage.getOrElse((dayStart + it) % 24) { 0L } },
                                note = compareWithYesterday(uiState.todayUsage, uiState.yesterdayUsage)
                            )
                        }
                    }

                    item {
                        StaggeredItem(index = 1, staggerStage = staggerStage) {
                            LimitPart(shield?.withUsedToday(uiState.todayUsage), nowMillis, onAdd = { if (!isInLockdown) viewModel.openSettingsSheet() else blockedByLockdown() })
                        }
                    }

                    item {
                        StaggeredItem(index = 2, staggerStage = staggerStage) {
                            Facts(
                                "Yesterday" to readableTime(uiState.yesterdayUsage),
                                "Average a day" to readableTime(uiState.averageUsage),
                                "Opened today" to (if (uiState.totalSessions == 1) "Once" else "${uiState.totalSessions} times"),
                                "Busiest hour" to (if (uiState.peakHour < 0 || uiState.averageUsage + uiState.todayUsage < 60_000L) "None yet" else "${uiState.peakHour}:00 to ${(uiState.peakHour + 1) % 24}:00")
                            )
                        }
                    }

                    item {
                        StaggeredItem(index = 4, staggerStage = staggerStage) {
                            UsageHistoryCard(
                                history = uiState.usageHistory,
                                targetMillis = targetMillis,
                                focusType = uiState.type,
                                formatDuration = formatDuration,
                                onDaySelected = { },
                                olderWeekLoader = { chunkOffset -> viewModel.getPerAppWeekHistory(packageName, chunkOffset) },
                                loaderKey = packageName,
                                title = "History",
                                shape = RoundedCornerShape(8.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }

                    item {
                        if (uiState.hourlyUsage.any { it > 0 }) {
                            StaggeredItem(index = 6, staggerStage = staggerStage) {
                                HourlyUsageChart(
                                    hourlyUsage = uiState.hourlyUsage,
                                    selectedHour = selectedHour,
                                    onHourClick = { selectedHour = if (selectedHour == it) null else it },
                                    focusType = uiState.type,
                                    formatDuration = formatDuration,
                                    bedtimeEnabled = preferences.bedtimeEnabled,
                                    bedtimeStartTime = preferences.bedtimeStartTime,
                                    bedtimeEndTime = preferences.bedtimeEndTime,
                                    bedtimeDays = preferences.bedtimeDays
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }

                    item {
                        StaggeredItem(index = 5, staggerStage = staggerStage) {
                            PerAppLongTermSection(packageName = packageName, viewModel = viewModel)
                        }
                    }

                    item {
                        StaggeredItem(index = 2, staggerStage = staggerStage) {
                            val category = categoryCatalog.resolve(packageName, uiState.appName)
                            AppCategoryCard(
                                category = category,
                                isSuggested = categoryCatalog.isSuggested(packageName, uiState.appName),
                                sharedOrigin = AppSharedTransition.ORIGIN_APP_DETAIL_CATEGORY,
                                onClick = { showCategorySheet = true },
                                onDetailsClick = { onOpenCategoryDetails(category) },
                                shape = RoundedCornerShape(8.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }

                    if (uiState.batteryStatsResetEnabled) {
                        item {
                            StaggeredItem(index = 8, staggerStage = staggerStage) {
                                BatteryUsageCard(
                                    sinceLastCharge = formatDuration(uiState.sinceLastChargeUsage),
                                    lastResetTimestamp = uiState.lastResetTimestamp,
                                    onReset = { viewModel.resetAppUsage(packageName) },
                                    shape = RoundedCornerShape(8.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                            }
                        }
                    }


                    item {
                        StaggeredItem(index = 10, staggerStage = staggerStage) {
                            AnimatedVisibility(
                                visible = isFocusActive,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                if (shield != null) {
                                    var showPauseSheet by remember { mutableStateOf(false) }
                                    var showDeleteSheet by remember { mutableStateOf(false) }

                                    Column {
                                        AnimatedContent(
                                            targetState = isEffectivelyPaused,
                                            transitionSpec = {
                                                (fadeIn(animationSpec = tween(300)) + scaleIn(initialScale = 0.95f))
                                                    .togetherWith(fadeOut(animationSpec = tween(200)) + scaleOut(targetScale = 0.95f))
                                            },
                                            label = "PauseResumeTransition"
                                        ) { isPaused ->
                                            if (isPaused) {
                                                ResumeCard(
                                                    pauseEndTimestamp = shield.pauseEndTimestamp,
                                                    onResume = { if (!isInLockdown) viewModel.resumeShield() else blockedByLockdown() },
                                                    formatDuration = formatDuration,
                                                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                                                    nowMillis = nowMillis
                                                )
                                            } else {
                                                PauseShieldCard(
                                                    onPauseClick = { if (!isInLockdown) showPauseSheet = true else blockedByLockdown() },
                                                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(4.dp))

                                        DeleteShieldCard(
                                            onDelete = {
                                                if (!isInLockdown) showDeleteSheet = true else blockedByLockdown()
                                            },
                                            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                                        )
                                    }

                                    if (showDeleteSheet) {
                                        WaitSheet(
                                            seconds = WaitSeconds.DELETE,
                                            line = "${readableTime(uiState.todayUsage)} on ${uiState.appName} today",
                                            keep = "Keep my limit",
                                            anyway = "Delete anyway",
                                            packageName = uiState.packageName,
                                            onDismiss = { showDeleteSheet = false },
                                            onConfirm = {
                                                viewModel.deleteShieldFromDetail()
                                                showDeleteSheet = false
                                            }
                                        )
                                    }

                                    if (showPauseSheet) {
                                        WaitSheet(
                                            seconds = WaitSeconds.PAUSE,
                                            line = "${readableTime(uiState.todayUsage)} on ${uiState.appName} today",
                                            keep = "Keep my limit",
                                            anyway = "Pause anyway",
                                            packageName = uiState.packageName,
                                            choosePause = true,
                                            onDismiss = { showPauseSheet = false },
                                            onConfirm = { duration ->
                                                viewModel.pauseShield(duration)
                                                showPauseSheet = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }


    if (uiState.isSettingsSheetOpen) {
        val appInfo = AppInfo(uiState.packageName, uiState.appName)
        val existingShield = uiState.shieldEntity

        ShieldSettingsBottomSheet(
            appInfo = appInfo,
            usageToday = uiState.todayUsage,
            existingShield = existingShield,
            onDismiss = { viewModel.closeSettingsSheet() },
            onSave = { limit, emergency, reminders, strict, endOverlay, autoQuit, maxUses, refresh, period, days ->
                viewModel.saveFocus(
                    packageName = uiState.packageName,
                    appName = uiState.appName,
                    timeLimitMinutes = limit,
                    maxEmergencyUses = emergency,
                    isRemindersEnabled = reminders,
                    isStrictModeEnabled = strict,
                    isAutoQuitEnabled = autoQuit,
                    isEndOverlayEnabled = endOverlay,
                    maxUsesPerPeriod = maxUses,
                    refreshPeriodMinutes = refresh,
                    limitPeriod = period,
                    activeDays = days
                )
            }
        )
    }
}

@Composable
fun AppHeader(
    appName: String,
    packageName: String,
    focusType: FocusType?,
    isActive: Boolean,
    isPaused: Boolean = false,
    pauseEndTimestamp: Long = 0L,
    nowMillis: Long = System.currentTimeMillis(),
    shield: ShieldEntity? = null,
    sharedOrigin: String? = null
) {
    val nextResetTimestamp = shield?.let { it.lastPeriodResetTimestamp + (it.refreshPeriodMinutes * 60 * 1000L) } ?: 0L
    val remainingResetMillis = (nextResetTimestamp - nowMillis).coerceAtLeast(0L)
    val usesExhausted = shield?.let {
        it.currentPeriodUses >= it.maxUsesPerPeriod && it.maxUsesPerPeriod > 0
    } ?: false

    val isLocked = isPaused || (usesExhausted && remainingResetMillis > 0)

    val saturation by animateFloatAsState(
        targetValue = if (isLocked) 0f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow),
        label = "IconSaturation"
    )

    val iconAlpha by animateFloatAsState(
        targetValue = if (isLocked) 0.6f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        label = "IconAlpha"
    )

    val colorFilter = remember(saturation) {
        val matrix = ColorMatrix().apply { setToSaturation(saturation) }
        ColorFilter.colorMatrix(matrix)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val detailIconShape = CircleShape
        val iconSharedKey = remember(packageName, sharedOrigin) {
            appIconSharedKey(packageName, sharedOrigin)
        }
        val titleSharedKey = remember(packageName, sharedOrigin) {
            appTitleSharedKey(packageName, sharedOrigin)
        }
        Box(
            modifier = Modifier
                .size(76.dp)
                .appSharedBounds(
                    key = iconSharedKey,
                    scaleToBounds = true,
                    zIndexInOverlay = AppSharedTransition.Z_ICON
                ),
            contentAlignment = Alignment.Center
        ) {
            SubcomposeAsyncImage(
                model = "app-icon://$packageName",
                contentDescription = null,
                modifier = Modifier
                    .size(64.dp)
                    .clip(detailIconShape),
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                alpha = iconAlpha,
                error = {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(detailIconShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        ZenithIcon(
                            symbol = ZenithIcons.Android,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = iconAlpha)
                        )
                    }
                }
            )

            if (isLocked) {
                val (badgeProgress, badgeIcon, badgeColor) = when {
                    isPaused -> {
                        val remainingPauseMillis = if (pauseEndTimestamp == 0L) -1L
                        else (pauseEndTimestamp - nowMillis).coerceAtLeast(0L)

                        val initialPauseDuration = remember(pauseEndTimestamp) {
                            val diff = pauseEndTimestamp - System.currentTimeMillis()
                            when {
                                diff <= 3600000L -> 3600000L
                                diff <= 21600000L -> 21600000L
                                else -> 86400000L
                            }
                        }

                        val progress = if (pauseEndTimestamp == 0L) 1f
                        else (remainingPauseMillis.toFloat() / initialPauseDuration).coerceIn(0f, 1f)
                        Triple(progress, ZenithIcons.Pause, MaterialTheme.colorScheme.secondary)
                    }
                    else -> {
                        val resetPeriodMillis = (shield?.refreshPeriodMinutes ?: 0) * 60 * 1000L
                        val progress = if (resetPeriodMillis > 0) {
                            (remainingResetMillis.toFloat() / resetPeriodMillis).coerceIn(0f, 1f)
                        } else 1f
                        Triple(progress, ZenithIcons.History, MaterialTheme.colorScheme.error)
                    }
                }

                Box(
                    modifier = Modifier
                        .size(76.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(32.dp)
                            .offset(x = 4.dp, y = (-4).dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                        shadowElevation = 4.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(
                                progress = { badgeProgress },
                                modifier = Modifier.size(26.dp),
                                color = badgeColor,
                                strokeWidth = 2.dp,
                                trackColor = badgeColor.copy(alpha = 0.2f),
                                strokeCap = StrokeCap.Round
                            )
                            ZenithIcon(
                                symbol = badgeIcon,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = badgeColor
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = appName,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.appSharedBounds(
                key = titleSharedKey,
                scaleToBounds = true,
                zIndexInOverlay = AppSharedTransition.Z_TITLE
            )
        )

        if (usesExhausted && remainingResetMillis > 0) {
            Text(
                text = "Uses Exhausted • Reset in ${remainingResetMillis / 60000}m",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

    }
}

@Composable
fun PauseShieldCard(
    onPauseClick: () -> Unit,
    shape: Shape
) {
    Card(
        modifier = Modifier.fillMaxWidth().frostCard(shape),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZenithIcon(
                    ZenithIcons.PauseCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        "Pause Limit",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        "Temporarily disable limits",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onPauseClick) {
                ZenithIcon(
                    ZenithIcons.ChevronRight,
                    contentDescription = "Pause",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun ResumeCard(
    pauseEndTimestamp: Long,
    onResume: () -> Unit,
    formatDuration: (Long) -> String,
    shape: Shape,
    nowMillis: Long = System.currentTimeMillis()
) {
    val remainingMillis = remember(pauseEndTimestamp, nowMillis) {
        if (pauseEndTimestamp == 0L) -1L
        else (pauseEndTimestamp - nowMillis).coerceAtLeast(0L)
    }

    val resumeTimeStr = remember(pauseEndTimestamp) {
        if (pauseEndTimestamp == 0L) "Manually"
        else {
            val instant = java.time.Instant.ofEpochMilli(pauseEndTimestamp)
            val formatter = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
                .withZone(java.time.ZoneId.systemDefault())
            formatter.format(instant)
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    ZenithIcon(
                        ZenithIcons.PlayCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            "Limit Paused",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            if (remainingMillis == -1L) "Paused indefinitely"
                            else "Resumes in ${formatDuration(remainingMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                
                Button(
                    onClick = onResume,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Resume Now", style = MaterialTheme.typography.labelLarge)
                }
            }
            
            if (pauseEndTimestamp != 0L) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 12.dp),
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ZenithIcon(
                        ZenithIcons.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Estimated time: $resumeTimeStr",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}

@Composable
fun HourlyUsageChart(
    hourlyUsage: List<Long>,
    selectedHour: Int?,
    onHourClick: (Int) -> Unit,
    focusType: FocusType?,
    formatDuration: (Long) -> String,
    bedtimeEnabled: Boolean,
    bedtimeStartTime: String,
    bedtimeEndTime: String,
    bedtimeDays: Set<Int>
) {
    val maxUsage = remember(hourlyUsage) { hourlyUsage.maxOrNull()?.coerceAtLeast(1L) ?: 1L }
    val accentColor = MaterialTheme.colorScheme.primary

    val isBedtimeHour = remember(bedtimeEnabled, bedtimeStartTime, bedtimeEndTime, bedtimeDays) {
        val cal = Calendar.getInstance()
        val todayDay = cal.get(Calendar.DAY_OF_WEEK)
        
        cal.add(Calendar.DAY_OF_YEAR, -1)
        val yesterdayDay = cal.get(Calendar.DAY_OF_WEEK)
        
        val startH = bedtimeStartTime.split(":").firstOrNull()?.toIntOrNull() ?: 22
        val endH = bedtimeEndTime.split(":").firstOrNull()?.toIntOrNull() ?: 7
        
        val todayActive = bedtimeEnabled && todayDay in bedtimeDays
        val yesterdayActive = bedtimeEnabled && yesterdayDay in bedtimeDays
        
        { hour: Int ->
            if (startH <= endH) {
                todayActive && hour in startH until endH
            } else {
                (todayActive && hour >= startH) || (yesterdayActive && hour < endH)
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().frostCard(RoundedCornerShape(8.dp)),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ZenithIcon(
                        symbol = ZenithIcons.Schedule,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Hourly Usage",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                AnimatedContent(
                    targetState = selectedHour,
                    transitionSpec = {
                        (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) + 
                         slideInVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) { it / 2 })
                            .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) + 
                                         slideOutVertically(animationSpec = spring(stiffness = Spring.StiffnessLow)) { -it / 2 })
                    },
                    label = "SelectedHourText"
                ) { hour ->
                    if (hour != null) {
                        val usage = hourlyUsage.getOrNull(hour) ?: 0L
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = String.format("%02d:00 - %02d:00", hour, (hour + 1) % 24),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = formatDuration(usage),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentColor
                            )
                        }
                    } else {
                        Text(
                            text = "Tap a bar for details",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                val currentHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                
                hourlyUsage.forEachIndexed { hour, usage ->
                    val isSelected = selectedHour == hour
                    val isCurrentHour = hour == currentHour
                    
                    val barHeight = (usage.toFloat() / maxUsage).coerceIn(0.05f, 1f)
                    val animatedHeight by animateFloatAsState(
                        targetValue = barHeight,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "HourlyBarHeight_$hour"
                    )
                    
                    val isBedtime = isBedtimeHour(hour)
                    val baseColor = if (isBedtime) MaterialTheme.colorScheme.tertiary else accentColor

                    val barColor = when {
                        isSelected -> baseColor
                        isCurrentHour -> baseColor.copy(alpha = 0.7f)
                        else -> baseColor.copy(alpha = 0.3f)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 1.5.dp)
                            .fillMaxHeight(animatedHeight)
                            .clip(CircleShape)
                            .background(barColor)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onHourClick(hour) }
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("00:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("12:00", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("23:59", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun BatteryUsageCard(
    sinceLastCharge: String,
    lastResetTimestamp: Long,
    onReset: () -> Unit,
    shape: Shape = RoundedCornerShape(8.dp)
) {
    val lastResetText = remember(lastResetTimestamp) {
        if (lastResetTimestamp <= 0L) "Never"
        else {
            val sdf = java.text.SimpleDateFormat("MMM d, HH:mm", java.util.Locale.getDefault())
            sdf.format(java.util.Date(lastResetTimestamp))
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth().frostCard(shape),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.BatteryChargingFull,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        "Since Last Charge/Reset",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        sinceLastCharge,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Last: $lastResetText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                }
            }
            
            IconButton(
                onClick = onReset,
                colors = IconButtonDefaults.iconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f),
                    contentColor = MaterialTheme.colorScheme.primary
                )
            ) {
                ZenithIcon(
                    symbol = ZenithIcons.Refresh,
                    contentDescription = "Reset",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun DeleteShieldCard(
    onDelete: () -> Unit,
    shape: Shape
) {
    Card(
        modifier = Modifier.fillMaxWidth().frostCard(shape),
        shape = shape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ZenithIcon(
                    ZenithIcons.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        "Remove from Zenith",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        "Stop tracking limits for this app",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            IconButton(onClick = onDelete) {
                ZenithIcon(
                    ZenithIcons.ChevronRight,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PerAppLongTermSection(
    packageName: String,
    viewModel: com.etrisad.zenith.ui.viewmodel.HomeViewModel
) {
    val selectedRange by viewModel.perAppStatsRange.collectAsState()
    val offset by viewModel.perAppPeriodOffset.collectAsState()
    val perAppHistoryFlow = remember(packageName, selectedRange, offset) {
        viewModel.getPerAppDailyHistory(packageName, selectedRange, offset)
    }
    val dailyHistory by perAppHistoryFlow.collectAsState(initial = emptyList())
    val perAppTotalFlow = remember(packageName, selectedRange, offset) {
        viewModel.getPerAppTotalForPeriod(packageName, selectedRange, offset)
    }
    val totalForPeriod by perAppTotalFlow.collectAsState(initial = 0L)
    val prevPerAppFlow = remember(packageName, selectedRange, offset) {
        viewModel.getPerAppTotalForPeriod(packageName, selectedRange, offset + 1)
    }
    val prevPerApp by prevPerAppFlow.collectAsState(initial = 0L)
    val periodLabel = remember(selectedRange, offset) { viewModel.getPeriodRangeLabel(selectedRange, offset) }
    val periodDays = remember(selectedRange, offset) { viewModel.getPeriodDayMillis(selectedRange, offset) }
    val earliestTick by viewModel.earliestDataDate.collectAsState()
    val dataNote = remember(earliestTick, periodDays) { viewModel.dataStartNoteFor(periodDays) }

    Column {
        Card(
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth().frostCard(RoundedCornerShape(8.dp))
        ) {
            LongTermSection(
                title = "Heatmap for this app",
                accentColor = MaterialTheme.colorScheme.tertiary,
                highlightColor = MaterialTheme.colorScheme.primary,
                selectedRange = selectedRange,
                onRangeSelected = viewModel::selectPerAppRange,
                rangeLabel = periodLabel,
                canGoNewer = offset > 0,
                onPreviousPeriod = { viewModel.prevPerAppPeriod() },
                onNextPeriod = { viewModel.nextPerAppPeriod() },
                totalMillis = totalForPeriod,
                prevTotal = prevPerApp,
                dailyHistory = dailyHistory,
                heatmapEmptyText = "No daily data for this app in this period",
                formatDuration = viewModel::formatLongDuration,
                periodDays = periodDays,
                dataNote = dataNote
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
    }
}

/** The limit of this app with its bar, or an invitation to add one. */
@Composable
private fun LimitPart(shield: ShieldEntity?, now: Long, onAdd: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 8.dp, bottom = 4.dp).fillMaxWidth().background(colors.surfaceContainerLow, RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)).padding(20.dp)) {
        if (shield == null) {
            Text("No limit", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
            Text("Choose how long this app may stay open each day.", color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 16.dp))
            Button(onAdd, colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = MaterialTheme.colorScheme.onPrimary)) { Text("Add a limit") }
            return@Column
        }
        val status = limitStatus(shield, now, Calendar.getInstance().get(Calendar.DAY_OF_WEEK))
        val tone = if (status.isQuiet) colors.outline else if (status.isLow) colors.error else colors.primary
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                status.value + (if (shield.timeLimitMinutes > 0 && !status.isQuiet && status.used < 1f && status.value.first().isDigit()) " left" else ""),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium,
                color = if (status.isLow) colors.error else colors.onSurface, modifier = Modifier.weight(1f)
            )
            Text(status.note, color = colors.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(colors.surfaceVariant)) {
            Box(Modifier.fillMaxWidth(status.used.coerceIn(0f, 1f)).fillMaxHeight().clip(CircleShape).background(tone))
        }
    }
}

/** Small facts, two in a row. */
@Composable
private fun Facts(vararg facts: Pair<String, String>) {
    Column(Modifier.padding(bottom = 4.dp).background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(8.dp)).padding(horizontal = 20.dp, vertical = 10.dp)) {
        facts.toList().chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                row.forEach { (name, value) ->
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                        Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/** Null without a yesterday to compare with. */
private fun compareWithYesterday(today: Long, yesterday: Long): String? = when {
    yesterday < 60_000L -> null
    today > yesterday -> "${readableTime(today - yesterday)} more than all of yesterday"
    else -> "${readableTime(yesterday)} yesterday"
}
