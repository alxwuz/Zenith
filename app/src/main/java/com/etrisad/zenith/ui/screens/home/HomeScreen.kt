package com.etrisad.zenith.ui.screens.home

import com.etrisad.zenith.ui.components.rememberFullSheetState
import com.etrisad.zenith.ui.components.windowHeight
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.components.scrollIndicator
import com.etrisad.zenith.ui.components.verticalScrollWithIndicator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.etrisad.zenith.ui.components.AppClickTarget
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.appContainerSharedKey
import com.etrisad.zenith.ui.components.appIconSharedKey
import com.etrisad.zenith.ui.components.appSharedBounds
import com.etrisad.zenith.ui.components.appTitleSharedKey
import com.etrisad.zenith.ui.components.focus.AppTypeTab
import com.etrisad.zenith.ui.components.focus.AccessibilityWarningCard
import com.etrisad.zenith.ui.components.focus.rememberAccessibilityServiceEnabled
import com.etrisad.zenith.ui.components.focus.activeShieldSection
import com.etrisad.zenith.ui.components.focus.activeTypeTabRow
import com.etrisad.zenith.ui.components.ZenithButtonWeighted
import com.etrisad.zenith.ui.components.ZenithButtonType
import com.etrisad.zenith.ui.components.ZenithGroupedButton
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.components.ShieldSortHeader
import com.etrisad.zenith.ui.components.UsageHistoryCard
import com.etrisad.zenith.ui.components.ZenithContainedLoadingIndicator
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.viewmodel.AppUsageInfo
import com.etrisad.zenith.ui.viewmodel.DailyUsage
import com.etrisad.zenith.ui.viewmodel.HomeUiState
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import com.etrisad.zenith.ui.viewmodel.ShieldSortType
import kotlinx.coroutines.launch

import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.TrendingDown
import androidx.compose.material.icons.automirrored.outlined.TrendingFlat
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.pow

import androidx.compose.ui.text.style.TextAlign
import com.etrisad.zenith.data.preferences.HomeQuickActionsDefaults
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.service.isOnLongBreak
import com.etrisad.zenith.service.pomodoroNow
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.sky.SkyBackdrop
import com.etrisad.zenith.ui.sky.hourOf
import androidx.compose.ui.platform.LocalConfiguration
import com.etrisad.zenith.ui.viewmodel.HourlyUsageInfo
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    userPreferencesRepository: UserPreferencesRepository,
    innerPadding: PaddingValues,
    onSeeFullList: () -> Unit,
    onAppClick: (AppClickTarget) -> Unit,
    onBedtimeClick: () -> Unit,
    onDeleteShield: (ShieldEntity) -> Unit,
    onDismissUninstalled: (String) -> Unit,
    onPomodoroClick: () -> Unit = {},
    customizeState: HomeCustomizeState = remember { HomeCustomizeState() },
    onNavigateRoute: (String) -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val preferences by viewModel.homeScreenPreferences.collectAsState()

    val coroutineScope = rememberCoroutineScope()

    val onSetTarget = remember {
        { minutes: Int ->
            coroutineScope.launch {
                userPreferencesRepository.setScreenTimeTarget(minutes)
            }
            Unit
        }
    }
    val onDaySelected = remember(viewModel) {
        { date: Long? -> viewModel.selectDate(date) }
    }
    val onSaveQuickActions = remember(userPreferencesRepository, coroutineScope) {
        { actions: List<String> ->
            coroutineScope.launch {
                userPreferencesRepository.setHomeQuickActions(actions)
            }
            Unit
        }
    }

    HomeScreenContent(
        uiState = uiState,
        preferences = preferences,
        customizeState = customizeState,
        onSetQuickActions = onSaveQuickActions,
        onNavigateRoute = onNavigateRoute,
        innerPadding = innerPadding,
        onSetTarget = onSetTarget,
        formatDuration = viewModel::formatDuration,
        onShieldSortTypeChange = viewModel::onShieldSortTypeChange,
        onGoalSortTypeChange = viewModel::onGoalSortTypeChange,
        onSeeFullList = onSeeFullList,
        onAppClick = onAppClick,
        onBedtimeClick = onBedtimeClick,
        onPomodoroClick = onPomodoroClick,
        onStatsClick = onSeeFullList,
        onDaySelected = onDaySelected,
        onRefresh = { viewModel.onRefresh() },
        olderWeekLoader = viewModel::getGlobalWeekHistory,
        onDeleteShield = onDeleteShield,
        onDismissUninstalled = onDismissUninstalled
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreenContent(
    uiState: HomeUiState,
    preferences: com.etrisad.zenith.data.preferences.UserPreferences,
    customizeState: HomeCustomizeState,
    onSetQuickActions: (List<String>) -> Unit,
    onNavigateRoute: (String) -> Unit,
    innerPadding: PaddingValues,
    onSetTarget: (Int) -> Unit,
    formatDuration: (Long) -> String,
    onShieldSortTypeChange: (ShieldSortType) -> Unit,
    onGoalSortTypeChange: (ShieldSortType) -> Unit,
    onSeeFullList: () -> Unit,
    onAppClick: (AppClickTarget) -> Unit,
    onBedtimeClick: () -> Unit,
    onPomodoroClick: () -> Unit = {},
    onStatsClick: () -> Unit,
    onDaySelected: (Long?) -> Unit,
    onRefresh: () -> Unit,
    olderWeekLoader: (suspend (chunkOffset: Int) -> List<DailyUsage>)? = null,
    onDeleteShield: (ShieldEntity) -> Unit = {},
    onDismissUninstalled: (String) -> Unit = {}
) {
    val pullToRefreshState = rememberPullToRefreshState()
    val bedtimeStatus = rememberBedtimeStatus(preferences)
    val pomodoroStatus = rememberPomodoroStatus(preferences)
    var activeTab by remember { mutableStateOf(AppTypeTab.APPS) }
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(60000)
            value = System.currentTimeMillis()
        }
    }
    val isAccessibilityEnabled = rememberAccessibilityServiceEnabled()

    val listState = rememberLazyListState()
    val editorScrollOffsetPx = with(LocalDensity.current) {
        -(innerPadding.calculateTopPadding() + 16.dp).roundToPx()
    }
    val quickActionDrag = remember { QuickActionDragState() }
    var quickActionDraft by remember { mutableStateOf(preferences.homeQuickActions) }
    var quickEditPending by remember { mutableStateOf(false) }
    val homeScope = rememberCoroutineScope()

    LaunchedEffect(preferences.homeQuickActions) {
        if (!customizeState.quickEditOpen) quickActionDraft = preferences.homeQuickActions
    }

    fun finishQuickActionDrag() {
        val source = quickActionDrag.source
        val insertion = quickActionDrag.hoverIndex
        if (source != null && insertion >= 0) {
            val next = applyQuickActionDrop(quickActionDraft, source, insertion)
            if (next != quickActionDraft) quickActionDraft = next
        }
        quickActionDrag.clear()
    }

    fun closeQuickActionEditor(save: Boolean) {
        if (save) {
            onSetQuickActions(quickActionDraft)
        } else {
            quickActionDraft = preferences.homeQuickActions
        }
        quickActionDrag.clear()
        customizeState.quickEditOpen = false
    }

    fun startQuickActionEditor() {
        if (quickEditPending || customizeState.quickEditOpen) return
        customizeState.menuOpen = false
        quickEditPending = true
        homeScope.launch {
            try {
                listState.animateScrollToItem(
                    QUICK_ACTIONS_ITEM_INDEX,
                    scrollOffset = editorScrollOffsetPx
                )
                quickActionDraft = preferences.homeQuickActions
                customizeState.quickEditOpen = true
            } finally {
                quickEditPending = false
            }
        }
    }

    BackHandler(enabled = customizeState.quickEditOpen) {
        closeQuickActionEditor(save = false)
    }

    Box(modifier = Modifier.fillMaxSize()) {
    PullToRefreshBox(
        isRefreshing = uiState.isLoading,
        onRefresh = onRefresh,
        state = pullToRefreshState,
        indicator = {
            val isRefreshing = uiState.isLoading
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
        val targetMillis = preferences.screenTimeTargetMinutes * 60 * 1000L
        val skyHeight = with(LocalConfiguration.current) { minOf(screenWidthDp * 1.12f, screenHeightDp * 0.56f).dp }.coerceAtLeast(innerPadding.calculateTopPadding() + 210.dp)
        SkyBackdrop(
            hour = hourOf(nowMillis),
            height = skyHeight,
            scrolled = { if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset else Int.MAX_VALUE / 4 },
        )
        LazyColumn(
            state = listState,
            userScrollEnabled = !customizeState.quickEditOpen,
            modifier = Modifier.scrollIndicator(listState).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 150.dp)
        ) {
            item(key = "usage_dashboard") {
                DaySummary(
                    totalScreenTime = uiState.totalScreenTime,
                    isToday = uiState.hourlyUsage.any { it.isLive } || uiState.hourlyUsage.isEmpty(),
                    percentageChange = uiState.percentageChange,
                    hasYesterday = uiState.yesterdayScreenTime > 0,
                    streak = uiState.globalCurrentStreak,
                    targetMinutes = preferences.screenTimeTargetMinutes,
                    formatDuration = formatDuration,
                    modifier = Modifier.height(skyHeight - 8.dp).padding(top = innerPadding.calculateTopPadding() + 4.dp),
                )
            }

            item(key = "data_warning") {
                val selectedUsage = remember(uiState.dailyUsageHistory, uiState.selectedDateMillis) {
                    uiState.dailyUsageHistory.find { it.date == uiState.selectedDateMillis }
                }
                val isFreshInstall = remember(uiState.dailyUsageHistory) {
                    uiState.dailyUsageHistory.none { !it.isLive && it.hasDatabaseRecord }
                }

                val showSystemWarning = selectedUsage != null && 
                                 !selectedUsage.hasDatabaseRecord && 
                                 selectedUsage.hasSystemData && 
                                 !selectedUsage.isLive

                val showFreshInstallWarning = selectedUsage != null && 
                                             selectedUsage.isLive && 
                                             isFreshInstall

                AnimatedVisibility(
                    visible = showSystemWarning || showFreshInstallWarning,
                    enter = expandVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) + fadeIn(),
                    exit = shrinkVertically(animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessLow)) + fadeOut()
                ) {
                    val containerColor = if (showFreshInstallWarning) {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f)
                    }
                    
                    val contentColor = if (showFreshInstallWarning) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    }

                    val icon = if (showFreshInstallWarning) Icons.Outlined.Analytics else Icons.Outlined.Info
                    
                    val message = if (showFreshInstallWarning) {
                        buildAnnotatedString {
                            append(AppStringsHolder.current.t(StringKey.Text.todaysDataMayBe))
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append(AppStringsHolder.current.t(StringKey.Text.inaccurate))
                            }
                            append(AppStringsHolder.current.t(StringKey.Text.becauseZenithIsStillCollectingYour))
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append(AppStringsHolder.current.t(StringKey.Text.threeDays))
                            }
                            append(AppStringsHolder.current.t(StringKey.Text.forMoreAccurateTrackingAndInsights))
                        }
                    } else {
                        buildAnnotatedString {
                            append(AppStringsHolder.current.t(StringKey.Text.theDataForTheSelectedDay))
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append(AppStringsHolder.current.t(StringKey.Text.notBeEntirelyAccurate))
                            }
                            append(AppStringsHolder.current.t(StringKey.Text.soTakeItWithA))
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append(AppStringsHolder.current.t(StringKey.Text.grainOfSalt))
                            }
                            append(".")
                        }
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = containerColor
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = message,
                                style = MaterialTheme.typography.labelMedium,
                                color = contentColor,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            item(key = "quick_actions") {
                Box(modifier = Modifier) {
                AnimatedContent(
                    targetState = customizeState.quickEditOpen,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(220)) +
                                scaleIn(initialScale = 0.94f, animationSpec = tween(220)))
                            .togetherWith(
                                fadeOut(animationSpec = tween(140)) +
                                        scaleOut(targetScale = 0.98f, animationSpec = tween(140))
                            )
                            .using(SizeTransform(clip = false))
                    },
                    label = "QuickActionsMode",
                    modifier = Modifier.fillMaxWidth()
                ) { editing ->
                    if (editing) {
                        QuickActionsEditRow(
                            actions = quickActionDraft,
                            bedtimeStatus = bedtimeStatus,
                            pomodoroStatus = pomodoroStatus,
                            onRemove = { actionId ->
                                if (quickActionDraft.size > HomeQuickActionsDefaults.MIN) {
                                    quickActionDraft = quickActionDraft.filterNot { it == actionId }
                                }
                            },
                            dragState = quickActionDrag,
                            onDragEnd = { finishQuickActionDrag() }
                        )
                    } else {
                        QuickActionsSection(
                            actions = quickActionDraft,
                            bedtimeStatus = bedtimeStatus,
                            pomodoroStatus = pomodoroStatus,
                            onActionClick = { type ->
                                when (type) {
                                    QuickActionType.POMODORO -> onPomodoroClick()
                                    QuickActionType.STATS -> onStatsClick()
                                    QuickActionType.BEDTIME -> onBedtimeClick()
                                    else -> type.route?.let(onNavigateRoute)
                                }
                            }
                        )
                    }
                }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            item(key = "day_hours") {
                DayHours(uiState.hourlyUsage, uiState.yesterdayScreenTime, formatDuration)
                Spacer(modifier = Modifier.height(24.dp))
            }

            activeTypeTabRow(tabValue = activeTab, onTabChange = { activeTab = it })

            activeShieldSection(
                key = "goals",
                title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.activeGoals),
                shields = uiState.activeGoals,
                sortType = uiState.goalSortType,
                onSortTypeChange = onGoalSortTypeChange,
                tabValue = activeTab,
                isHomeScreen = true,
                onClick = onAppClick,
                sharedOrigin = AppSharedTransition.ORIGIN_HOME,
                nowMillis = nowMillis,
                uninstalledPackages = uiState.uninstalledShieldPackageNames,
                onDeleteShield = onDeleteShield,
                onDismissUninstalled = onDismissUninstalled,
                showHeader = true
            )

            item { Spacer(modifier = Modifier.height(16.dp)) }

            item(key = "shields_header") {
                ShieldSortHeader(
                    title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.activeShields),
                    currentSortType = uiState.shieldSortType,
                    onSortTypeChange = onShieldSortTypeChange
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (activeTab == AppTypeTab.WEBSITES && !isAccessibilityEnabled) {
                item(key = "accessibility_warning") {
                    AccessibilityWarningCard()
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            activeShieldSection(
                key = "shields",
                title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.shields),
                shields = uiState.activeShields,
                sortType = uiState.shieldSortType,
                onSortTypeChange = onShieldSortTypeChange,
                tabValue = activeTab,
                isHomeScreen = true,
                onClick = onAppClick,
                sharedOrigin = AppSharedTransition.ORIGIN_HOME,
                nowMillis = nowMillis,
                uninstalledPackages = uiState.uninstalledShieldPackageNames,
                onDeleteShield = onDeleteShield,
                onDismissUninstalled = onDismissUninstalled,
                showHeader = false
            )

            item(key = "usage_history") {
                Spacer(modifier = Modifier.height(32.dp))
                UsageHistoryCard(
                    history = uiState.dailyUsageHistory,
                    targetMillis = targetMillis,
                    selectedDateMillis = uiState.selectedDateMillis,
                    formatDuration = formatDuration,
                    onDaySelected = { usage ->
                        onDaySelected(usage?.date)
                    },
                    olderWeekLoader = olderWeekLoader,
                    loaderKey = "global",
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
            }

            item(key = "top_apps") {
                Box(modifier = Modifier) {
                    TopAppsSection(
                        topApps = uiState.topApps,
                        formatDuration = formatDuration,
                        expressiveColors = preferences.expressiveColors,
                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                        onSeeFullList = onSeeFullList,
                        onAppClick = { app ->
                            onAppClick(
                                AppClickTarget(
                                    packageName = app.packageName,
                                    appName = app.appName,
                                    sharedOrigin = AppSharedTransition.ORIGIN_TOP_APPS
                                )
                            )
                        }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

        AnimatedVisibility(
            visible = customizeState.quickEditOpen,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(2f),
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ) + fadeOut()
        ) {
            QuickActionsEditSheet(
                actions = quickActionDraft,
                bedtimeStatus = bedtimeStatus,
                pomodoroStatus = pomodoroStatus,
                dragState = quickActionDrag,
                expressiveColors = preferences.expressiveColors,
                onDragEnd = { finishQuickActionDrag() },
                onSave = { closeQuickActionEditor(save = true) },
                onCancel = { closeQuickActionEditor(save = false) }
            )
        }

        if (quickActionDrag.source != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(3f)
            ) {
                QuickActionDragLayer(
                    dragState = quickActionDrag,
                    actions = quickActionDraft
                )
            }
        }
    }

    if (customizeState.menuOpen) {
        HomeCustomizeMenuSheet(
            expressiveColors = preferences.expressiveColors,
            onDismiss = { customizeState.menuOpen = false },
            onEditTarget = {
                customizeState.menuOpen = false
                customizeState.targetOpen = true
            },
            onEditQuickActions = { startQuickActionEditor() }
        )
    }

    if (customizeState.targetOpen) {
        ScreenTimeTargetBottomSheet(
            initialMinutes = preferences.screenTimeTargetMinutes,
            onDismiss = { customizeState.targetOpen = false },
            onSave = {
                onSetTarget(it)
                customizeState.targetOpen = false
            }
        )
    }
}

private const val QUICK_ACTIONS_ITEM_INDEX = 2


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenTimeTargetBottomSheet(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    val screenHeight = windowHeight()

    val scope = rememberCoroutineScope()
    val sheetState = rememberFullSheetState()
    var hourText by remember { mutableStateOf((initialMinutes / 60).toString()) }
    var minuteText by remember { mutableStateOf((initialMinutes % 60).toString()) }

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "containerColor"
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = screenHeight * 0.9f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScrollWithIndicator(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 100.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.dailyScreenTimeTarget),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.setGoalMindful),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 8.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                        color = containerColor
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.hours),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            BasicTextField(
                                value = hourText,
                                onValueChange = { newValue ->
                                    if (newValue.all { it.isDigit() } && newValue.length <= 2) {
                                        hourText = newValue
                                    }
                                },
                                textStyle = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 24.sp,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 8.dp),
                        color = containerColor
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 16.dp, horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.minutes),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            BasicTextField(
                                value = minuteText,
                                onValueChange = { newValue ->
                                    if (newValue.all { it.isDigit() } && newValue.length <= 2) {
                                        if (newValue.isEmpty() || (newValue.toIntOrNull() ?: 0) < 60) {
                                            minuteText = newValue
                                        }
                                    }
                                },
                                textStyle = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 24.sp,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                ZenithGroupedButton(size = ZenithButtonSize.Small) {
                    val presets = listOf(120, 240, 360, 480)
                    presets.forEachIndexed { index, preset ->
                        val currentMinutes = (hourText.toIntOrNull() ?: 0) * 60 + (minuteText.toIntOrNull() ?: 0)
                        val isSelected = currentMinutes == preset
                        val label = "${preset / 60}h"
                        val pShape = when (index) {
                            0 -> RoundedCornerShape(bottomStart = 28.dp, topStart = 8.dp, topEnd = 8.dp, bottomEnd = 8.dp)
                            presets.lastIndex -> RoundedCornerShape(bottomEnd = 28.dp, topEnd = 8.dp, topStart = 8.dp, bottomStart = 8.dp)
                            else -> RoundedCornerShape(8.dp)
                        }
                        ZenithButtonWeighted(
                            onClick = {
                                hourText = (preset / 60).toString()
                                minuteText = (preset % 60).toString()
                            },
                            text = label,
                            type = if (isSelected) ZenithButtonType.Filled else ZenithButtonType.Tonal,
                            size = ZenithButtonSize.Small,
                            selected = isSelected,
                            shape = pShape,
                            isFirst = index == 0,
                            isLast = index == presets.lastIndex,
                            contentScaleEnabled = false
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .navigationBarsPadding()
            ) {
                ZenithGroupedButton {
                    if (initialMinutes > 0) {
                        ZenithButtonWeighted(
                            onClick = {
                                scope.launch {
                                    sheetState.hide()
                                    onSave(0)
                                }
                            },
                            text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.remove),
                            type = ZenithButtonType.Tonal,
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                            weight = 1f,
                            isFirst = true,
                            isLast = false
                        )
                    }
                    ZenithButtonWeighted(
                        onClick = {
                            scope.launch {
                                sheetState.hide()
                                onSave(((hourText.toIntOrNull() ?: 0) * 60 + (minuteText.toIntOrNull() ?: 0)).coerceAtMost(1440))
                            }
                        },
                        text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.saveTarget),
                        weight = 1.5f,
                        isFirst = initialMinutes <= 0,
                        isLast = true
                    )
                }
            }
        }
    }
}

/** The day in one glance, written into the sky. */
@Composable
private fun DaySummary(
    totalScreenTime: Long,
    isToday: Boolean,
    percentageChange: Float,
    hasYesterday: Boolean,
    streak: Int,
    targetMinutes: Int,
    formatDuration: (Long) -> String,
    modifier: Modifier = Modifier,
) {
    val strings = AppStringsHolder.current
    val white = Color.White
    val lift = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.28f), blurRadius = 18f)
    Column(modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        Text(strings.t(if (isToday) StringKey.Home.today else StringKey.Home.dailyScreenTime), style = MaterialTheme.typography.titleMedium.copy(shadow = lift), color = white.copy(alpha = 0.92f))
        AnimatedContent(
            targetState = formatDuration(totalScreenTime),
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(100)) using SizeTransform(clip = false) },
            label = "dayTotal",
        ) { total ->
            Text(
                total,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp, lineHeight = 70.sp, letterSpacing = (-2).sp, fontWeight = FontWeight.Light, fontFeatureSettings = "tnum", shadow = lift),
                color = white, maxLines = 1,
            )
        }
        val targetMillis = targetMinutes * 60_000L
        val lines = buildList {
            if (targetMinutes > 0) add(
                if (totalScreenTime > targetMillis) strings.t(StringKey.Home.overTarget, formatDuration(totalScreenTime - targetMillis))
                else strings.t(StringKey.Home.leftOfTarget, formatDuration(targetMillis - totalScreenTime), formatDuration(targetMillis))
            )
            if (isToday && hasYesterday) {
                val percent = abs(percentageChange).toInt().let { if (it > 100) "100%+" else "$it%" }
                add(strings.t(if (abs(percentageChange) < 1f) StringKey.Home.sameByNow else if (percentageChange > 0) StringKey.Home.moreByNow else StringKey.Home.lessByNow, percent))
            }
            if (targetMinutes > 0 && streak > 0) add(strings.t(StringKey.Home.dayStreak, streak))
        }
        lines.forEach { Text(it, style = MaterialTheme.typography.bodyLarge.copy(shadow = lift), color = white.copy(alpha = 0.92f)) }
    }
}

/** When the phone was used: a bar for each hour. Tapping one tells how long. */
@Composable
private fun DayHours(hours: List<HourlyUsageInfo>, yesterdayScreenTime: Long, formatDuration: (Long) -> String) {
    if (hours.isEmpty()) return
    val strings = AppStringsHolder.current
    var tapped by remember(hours.size) { mutableStateOf<Int?>(null) }
    val now = hours.indexOfFirst { it.isLive }
    val longest = hours.maxOf { it.usageTimeMillis }.coerceAtLeast(20 * 60_000L).toFloat() // full height: the busiest hour
    val timeFormat = android.text.format.DateFormat.getTimeFormat(LocalContext.current)
    fun oClock(h: Int): String = timeFormat.format(java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, h % 24); set(java.util.Calendar.MINUTE, 0) }.time)
    Card(shape = RoundedCornerShape(28.dp), colors = CardDefaults.cardColors(containerColor = com.etrisad.zenith.ui.theme.flatTileColor), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val hour = tapped?.let(hours::getOrNull)
                Text(
                    hour?.let { strings.t(StringKey.Home.hourRange, oClock(it.hour), oClock(it.hour + 1)) } ?: strings.t(StringKey.Home.hourlyUsage),
                    style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f),
                )
                Text(
                    hour?.let { formatDuration(it.usageTimeMillis) } ?: if (yesterdayScreenTime > 0) strings.t(StringKey.Home.yesterdayTotal, formatDuration(yesterdayScreenTime)) else "",
                    style = MaterialTheme.typography.bodyMedium, color = if (hour != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 16.dp).height(84.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                hours.forEachIndexed { i, hour ->
                    val share = hour.usageTimeMillis / longest
                    val ink = MaterialTheme.colorScheme.primary
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .clickable(interactionSource = null, indication = null, onClickLabel = oClock(hour.hour)) { tapped = i.takeIf { it != tapped } },
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().height((84 * share).dp.coerceAtLeast(4.dp)).clip(RoundedCornerShape(4.dp)).background(
                                when {
                                    hour.usageTimeMillis <= 0L -> MaterialTheme.colorScheme.surfaceContainerHighest
                                    tapped == i || (tapped == null && i == now) -> ink
                                    else -> ink.copy(alpha = 0.38f)
                                }
                            )
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(hours.first().hour, hours[hours.size / 4].hour, hours[hours.size / 2].hour, hours[hours.size * 3 / 4].hour).forEach {
                    Text(oClock(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun UsageTrendsRow(
    yesterdayScreenTime: Long,
    percentageChange: Float,
    formatDuration: (Long) -> String,
    moreIsBetter: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = com.etrisad.zenith.ui.theme.flatTileColor),
            border = com.etrisad.zenith.ui.theme.hairlineBorder
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.yesterday),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    if (yesterdayScreenTime > 0) formatDuration(yesterdayScreenTime) else "-",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }

        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(8.dp),
            colors = CardDefaults.cardColors(containerColor = com.etrisad.zenith.ui.theme.flatTileColor),
            border = com.etrisad.zenith.ui.theme.hairlineBorder
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Ui.trend),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (yesterdayScreenTime > 0) {
                        // Under 1% reads as "0%": show it as flat, not as a rise or drop.
                        val flat = abs(percentageChange) < 1f
                        val trendColor = when {
                            flat -> MaterialTheme.colorScheme.onSurfaceVariant
                            (percentageChange > 0) == moreIsBetter -> Color(0xFF4CAF50)
                            else -> MaterialTheme.colorScheme.error
                        }
                        Icon(
                            imageVector = when {
                                flat -> Icons.AutoMirrored.Outlined.TrendingFlat
                                percentageChange > 0 -> Icons.AutoMirrored.Outlined.TrendingUp
                                else -> Icons.AutoMirrored.Outlined.TrendingDown
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = trendColor
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        
                        val absPercentage = abs(percentageChange).toInt()
                        val percentageText = if (absPercentage > 100) "100" else absPercentage.toString()
                        val suffix = if (absPercentage > 100) "%+" else "%"
                        
                        AnimatedContent(
                            targetState = "$percentageText$suffix",
                            transitionSpec = {
                                (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut())
                            },
                            label = "TrendAnimation"
                        ) { targetText ->
                            Text(
                                text = targetText,
                                style = MaterialTheme.typography.titleMedium,
                                color = trendColor
                            )
                        }
                    } else {
                        Text(
                            "-",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TopAppsSection(
    topApps: List<AppUsageInfo>,
    formatDuration: (Long) -> String,
    expressiveColors: Boolean,
    shape: Shape = RoundedCornerShape(32.dp),
    onSeeFullList: () -> Unit,
    onAppClick: (AppUsageInfo) -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(true) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clickable { expanded = !expanded },
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = com.etrisad.zenith.ui.theme.flatTileColor),
            border = com.etrisad.zenith.ui.theme.hairlineBorder
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.topUsedApps),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )

                AnimatedVisibility(
                    visible = !expanded,
                    enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                            scaleIn(initialScale = 0.8f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)),
                    exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                           scaleOut(targetScale = 0.8f, animationSpec = spring(stiffness = Spring.StiffnessLow))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy((-12).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        topApps.take(3).reversed().forEach { app ->
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data("app-icon://${app.packageName}")
                                    .crossfade(500)
                                    .build(),
                                contentDescription = null,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(1.5.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                }

                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expanded) AppStringsHolder.current.t(StringKey.Text.collapse) else AppStringsHolder.current.t(StringKey.Developer.expand)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f)
                ) + fadeIn(),
                exit = shrinkVertically(
                    animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f)
                ) + fadeOut()
            ) {
                Column(
                    modifier = Modifier.padding(top = 16.dp)
                ) {
                    topApps.forEachIndexed { index, app ->
                        val itemShape = when {
                            index == 0 -> RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                            else -> RoundedCornerShape(8.dp)
                        }
                        val containerKey = remember(app.packageName) {
                            appContainerSharedKey(app.packageName, AppSharedTransition.ORIGIN_TOP_APPS)
                        }
                        val titleKey = remember(app.packageName) {
                            appTitleSharedKey(app.packageName, AppSharedTransition.ORIGIN_TOP_APPS)
                        }
                        val iconKey = remember(app.packageName) {
                            appIconSharedKey(app.packageName, AppSharedTransition.ORIGIN_TOP_APPS)
                        }

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .appSharedBounds(
                                    key = containerKey,
                                    zIndexInOverlay = AppSharedTransition.Z_CONTAINER,
                                    animatePlaceholderSize = false,
                                    enter = AppSharedTransition.containerEnter,
                                    exit = AppSharedTransition.containerExit
                                )
                                .clip(itemShape)
                                .clickable { onAppClick(app) },
                            shape = itemShape,
                            colors = CardDefaults.cardColors(
                                containerColor = if (expressiveColors) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        ) {
                            ListItem(
                                headlineContent = {
                                    Text(
                                        text = app.appName,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.appSharedBounds(
                                            key = titleKey,
                                            scaleToBounds = true,
                                            zIndexInOverlay = AppSharedTransition.Z_TITLE
                                        )
                                    )
                                },
                                trailingContent = {
                                    Text(
                                        text = formatDuration(app.totalTimeVisible),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                },
                                leadingContent = {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .appSharedBounds(
                                                key = iconKey,
                                                scaleToBounds = true,
                                                zIndexInOverlay = AppSharedTransition.Z_ICON
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        SubcomposeAsyncImage(
                                            model = ImageRequest.Builder(LocalContext.current)
                                                .data("app-icon://${app.packageName}")
                                                .crossfade(500)
                                                .build(),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape),
                                            contentScale = ContentScale.Crop,
                                            error = {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Android,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                            }
                                        )
                                    }
                                },
                                colors = ListItemDefaults.colors(
                                    containerColor = Color.Transparent
                                )
                            )
                        }
                        if (index < topApps.size - 1) {
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    val seeFullListShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(seeFullListShape)
                            .clickable { onSeeFullList() },
                        shape = seeFullListShape,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.Home.seeFullList),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

data class BedtimeStatus(
    val isActive: Boolean,
    val timeRemaining: String,
    val progress: Float
)

data class PomodoroStatus(
    val isActive: Boolean,
    val isBreak: Boolean,
    val progress: Float
)

@Composable
fun rememberPomodoroStatus(prefs: UserPreferences): PomodoroStatus {
    var tick by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val now = prefs.pomodoroNow(tick)
    val sessionEnd = prefs.pomodoroSessionEndTimestamp
    val breakEnd = prefs.pomodoroBreakEndTimestamp
    val active = prefs.pomodoroEnabled && sessionEnd > now
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            delay(1000)
            tick = System.currentTimeMillis()
        }
    }
    if (!active) return PomodoroStatus(false, false, 0f)
    val onBreak = breakEnd > now
    val total = if (prefs.isOnLongBreak(now)) prefs.pomodoroLongBreakDurationMinutes * 60_000L
        else if (onBreak) prefs.pomodoroBreakDurationMinutes * 60_000L
        else prefs.pomodoroSessionDurationMinutes * 60_000L
    val remaining = ((if (onBreak) breakEnd else sessionEnd) - now).coerceAtLeast(0L)
    val progress = if (total <= 0L) 0f
    else if (onBreak) (remaining.toFloat() / total).coerceIn(0f, 1f)
    else (1f - remaining.toFloat() / total).coerceIn(0f, 1f)
    return PomodoroStatus(true, onBreak, progress)
}

@Composable
fun rememberBedtimeStatus(prefs: UserPreferences): BedtimeStatus {
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(60_000)
            value = System.currentTimeMillis()
        }
    }
    return remember(prefs, now) {
        val bedtime = com.etrisad.zenith.util.TimeWindow.of(prefs.bedtimeStartTime, prefs.bedtimeEndTime, prefs.bedtimeDays, 22 * 60, 7 * 60)
        val windDown = if (prefs.bedtimeWindDownEnabled) 30 else 0
        // Looking half an hour ahead also finds a wind-down that starts the evening before.
        if (!prefs.bedtimeEnabled || !(bedtime.isActiveNow(now) || bedtime.isActiveNow(now + windDown * 60_000L))) {
            return@remember BedtimeStatus(false, "", 1f)
        }
        val dayMinutes = 24 * 60
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val left = Math.floorMod(bedtime.endMinutes - (cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)), dayMinutes)
        val total = Math.floorMod(bedtime.endMinutes - bedtime.startMinutes, dayMinutes) + windDown
        BedtimeStatus(true, if (left >= 60) "${left / 60}h ${left % 60}m" else "${left}m", (1f - left.toFloat() / total).coerceIn(0f, 1f))
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QuickActionsSection(
    actions: List<String>,
    bedtimeStatus: BedtimeStatus,
    pomodoroStatus: PomodoroStatus,
    onActionClick: (QuickActionType) -> Unit
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val densityScale = 1f / density.density.pow(0.2f)
    val types = remember(actions) { actions.mapNotNull(QuickActionType::fromId) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp * densityScale)
            .animateContentSize(
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        types.forEach { type ->
            key(type.id) {
                QuickActionCardContent(
                    type = type,
                    bedtimeStatus = bedtimeStatus,
                    pomodoroStatus = pomodoroStatus,
                    densityScale = densityScale,
                    onClick = { onActionClick(type) }
                )
            }
        }
    }
}

