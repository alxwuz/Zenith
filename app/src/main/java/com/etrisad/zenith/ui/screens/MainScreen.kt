package com.etrisad.zenith.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.etrisad.zenith.data.preferences.ThemeConfig
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.etrisad.zenith.crash.CrashSafetyOverlay
import com.etrisad.zenith.ui.components.PermissionBottomSheet
import com.etrisad.zenith.ui.components.onboarding.OnboardingStatsBottomSheet
import com.etrisad.zenith.ui.components.onboarding.OnboardingUpdateBottomSheet
import com.etrisad.zenith.ui.components.ZenithHeader
import com.etrisad.zenith.ui.components.AppSharedTransition
import com.etrisad.zenith.ui.components.ConfirmBottomSheet
import com.etrisad.zenith.ui.components.LocalSharedTransitionAnimationScope
import com.etrisad.zenith.ui.components.LocalSharedTransitionScope
import com.etrisad.zenith.ui.components.LocalSharedTransitionsEnabled
import com.etrisad.zenith.ui.components.appSharedElement
import com.etrisad.zenith.ui.components.featureSwitchSharedKey
import com.etrisad.zenith.ui.components.renderInSharedChromeOverlay
import com.etrisad.zenith.ui.theme.LocalAnimationDurationScale
import com.etrisad.zenith.ui.theme.LocalReduceMotion
import com.etrisad.zenith.ui.theme.ZenithMotion
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.navigation.navItems
import com.etrisad.zenith.ui.screens.focus.FocusScreen
import com.etrisad.zenith.ui.screens.home.HomeScreen
import com.etrisad.zenith.ui.screens.home.HomeCustomizeState
import com.etrisad.zenith.ui.screens.home.UsageStatsScreen
import com.etrisad.zenith.ui.screens.bedtime.BedtimeScreen
import com.etrisad.zenith.ui.screens.graceperiod.GracePeriodScreen
import com.etrisad.zenith.ui.screens.pomodoro.PomodoroScreen
import com.etrisad.zenith.ui.screens.settings.LockdownSettings
import com.etrisad.zenith.ui.screens.settings.TamperProtectionSettings
import com.etrisad.zenith.ui.screens.settings.pausepoint.PausePointScreen
import com.etrisad.zenith.ui.screens.settings.pausepoint.PausePointTypeSettingsScreen
import com.etrisad.zenith.ui.components.pausepoint.PausePointTaskType
import com.etrisad.zenith.ui.screens.settings.SettingsScreen
import com.etrisad.zenith.ui.viewmodel.FocusViewModel
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import com.etrisad.zenith.ui.viewmodel.BedtimeViewModel
import com.etrisad.zenith.ui.viewmodel.BedtimeViewModelFactory
import com.etrisad.zenith.ui.viewmodel.GracePeriodViewModel
import com.etrisad.zenith.ui.viewmodel.GracePeriodViewModelFactory
import com.etrisad.zenith.ui.viewmodel.PomodoroViewModel
import com.etrisad.zenith.ui.viewmodel.PomodoroViewModelFactory
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.manager.GitHubUpdateManager
import com.etrisad.zenith.data.remote.model.GitHubRelease
import com.etrisad.zenith.ui.components.UpdateBottomSheet
import com.etrisad.zenith.ui.components.FeatureInfoSheet
import com.etrisad.zenith.ui.components.FeatureInfoRegistry
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import com.etrisad.zenith.ui.icons.ZenithIcon
import com.etrisad.zenith.ui.icons.ZenithIcons

private fun isDeepRoute(route: String?): Boolean {
    if (route == null) return false
    return route.startsWith("usage_stats") ||
        route.startsWith("bedtime") ||
        route.startsWith("grace_period") ||
        route.startsWith("reels_shield") ||
        route.startsWith("app_categories") ||
        route.startsWith("lockdown") ||
        route.startsWith("tamper_protection") ||
        route.startsWith("pomodoro") ||
        route.startsWith("pause_point") ||
        route.startsWith("gs_flex_customizer") ||
        route.startsWith("overlay_appearance") ||
        route.startsWith("settings_category") ||
        route.startsWith("app_detail") ||
        route.startsWith("category_detail")
}

@OptIn(
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalMaterial3Api::class,
    androidx.compose.animation.ExperimentalSharedTransitionApi::class,
    kotlinx.coroutines.FlowPreview::class
)
@Composable
fun MainScreen(
    homeViewModel: HomeViewModel,
    focusViewModel: FocusViewModel,
    shieldRepository: ShieldRepository,
    userPreferencesRepository: UserPreferencesRepository,
    windowSizeClass: WindowSizeClass,
    initialPackageName: String? = null,
    onInitialPackageHandled: () -> Unit = {},
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val bedtimeViewModel: BedtimeViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = BedtimeViewModelFactory(context, userPreferencesRepository, shieldRepository)
    )
    val gracePeriodViewModel: GracePeriodViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = GracePeriodViewModelFactory(userPreferencesRepository)
    )
    val PomodoroViewModel: PomodoroViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = PomodoroViewModelFactory(context, userPreferencesRepository, shieldRepository)
    )
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val currentDestination = navBackStackEntry?.destination

    var activeTabRoute by rememberSaveable { mutableStateOf(Screen.Home.route) }
    LaunchedEffect(currentDestination) {
        navItems.find { item ->
            currentDestination?.hierarchy?.any { it.route == item.route } == true
        }?.let {
            activeTabRoute = it.route
        }
    }

    LaunchedEffect(initialPackageName) {
        if (initialPackageName != null) {
            val currentDetailRoute = Screen.AppDetail.createRoute(initialPackageName)
            if (currentRoute != currentDetailRoute) {
                navController.navigate(currentDetailRoute) {
                    val homeRoute = Screen.Home.route
                    if (currentRoute != null &&
                        currentRoute != homeRoute && 
                        !currentRoute.startsWith("app_detail")) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            onInitialPackageHandled()
        }
    }

    val isDeepScreen = isDeepRoute(currentRoute)

    val enterAlwaysScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val pinnedScrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val scrollBehavior = if (isDeepScreen || currentRoute == Screen.Focus.route) pinnedScrollBehavior else enterAlwaysScrollBehavior

    LaunchedEffect(currentRoute) {
        if (!isDeepScreen) {
            enterAlwaysScrollBehavior.state.heightOffset = 0f
            enterAlwaysScrollBehavior.state.contentOffset = 0f
        }
    }

    val preferencesResult by userPreferencesRepository.userPreferencesFlow.collectAsState(
        initial = null
    )

    if (preferencesResult == null) return

    val preferences = preferencesResult!!
    val reduceMotion = LocalReduceMotion.current
    val sharedTransitionsEnabled = preferences.sharedTransitionsEnabled && !reduceMotion
    val animationDurationScale = preferences.animationDurationScale
    AppSharedTransition.setAnimationDurationScale(animationDurationScale)

    val visibleNavEntries by navController.visibleEntries.collectAsState()
    val activeRouteTransition = AppSharedTransition.resolveActiveRouteTransition(
        enabled = sharedTransitionsEnabled,
        visibleEntries = visibleNavEntries,
        currentEntry = navBackStackEntry,
        previousEntry = navController.previousBackStackEntry
    )
    AppSharedTransition.setActiveRouteTransition(activeRouteTransition)

    val focusUiState by focusViewModel.uiState.collectAsState()

    val useNavigationRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact

    val scope = rememberCoroutineScope()
    var showPauseSheet by remember { mutableStateOf(false) }
    var showDisableLockdownSheet by remember { mutableStateOf(false) }
    val performanceBackInterceptor = remember { mutableStateOf<() -> Boolean>({ false }) }
    val pausePointBackInterceptor = remember { mutableStateOf<() -> Boolean>({ false }) }

    var showBatchDeleteSheet by remember { mutableStateOf(false) }
    var showBatchPauseSheet by remember { mutableStateOf(false) }
    val headerSwitchKey: String? = when {
        currentRoute?.startsWith("bedtime") == true && preferences.bedtimeEnabled -> "bedtime"
        currentRoute?.startsWith("grace_period") == true && preferences.gracePeriodEnabled -> "grace"
        currentRoute?.startsWith("lockdown") == true && preferences.lockdownEnabled -> "lockdown"
        currentRoute?.startsWith("reels_shield") == true && preferences.reelsShieldEnabled -> "reels"
        (currentRoute?.startsWith("pause_point?") == true || currentRoute == "pause_point") && preferences.pausePointEnabled -> "pause"
        else -> null
    }

    val homeCustomizeState = remember { HomeCustomizeState() }
    LaunchedEffect(currentRoute) {
        if (currentRoute != Screen.Home.route) {
            homeCustomizeState.menuOpen = false
            homeCustomizeState.targetOpen = false
            homeCustomizeState.quickEditOpen = false
        }
    }

    var showFeatureInfoSheet by remember { mutableStateOf(false) }
    var showPermissionSheet by remember { mutableStateOf(false) }
    var showOnboardingStatsSheet by remember { mutableStateOf(false) }
    var showOnboardingUpdateSheet by remember { mutableStateOf(false) }
    var permissionsMissing by remember { mutableStateOf(false) }

    val updateManager = remember { GitHubUpdateManager(context) }
    var latestRelease by remember { mutableStateOf<GitHubRelease?>(null) }
    var showUpdateSheet by remember { mutableStateOf(false) }
    var whatsNewRelease by remember { mutableStateOf<GitHubRelease?>(null) }
    var showWhatsNewSheet by remember { mutableStateOf(false) }
    var whatsNewChecked by remember { mutableStateOf(false) }

    LaunchedEffect(
        whatsNewChecked,
        preferences.onboardingStatsCompleted,
        preferences.onboardingUpdateCompleted,
        preferences.lastSeenVersionCode,
        showPermissionSheet,
        showOnboardingStatsSheet,
        showOnboardingUpdateSheet,
        showUpdateSheet,
        showFeatureInfoSheet,
        showWhatsNewSheet
    ) {
        if (whatsNewChecked || showWhatsNewSheet) return@LaunchedEffect
        val currentVersionCode = com.etrisad.zenith.BuildConfig.VERSION_CODE
        val lastSeen = preferences.lastSeenVersionCode
        if (lastSeen == currentVersionCode) {
            whatsNewChecked = true
            return@LaunchedEffect
        }
        if (showPermissionSheet || showOnboardingStatsSheet || showOnboardingUpdateSheet ||
            showUpdateSheet || showFeatureInfoSheet
        ) return@LaunchedEffect
        val onboardingDone = preferences.onboardingStatsCompleted &&
            (!com.etrisad.zenith.BuildConfig.SHOW_UPDATES || preferences.onboardingUpdateCompleted)
        if (!onboardingDone) return@LaunchedEffect
        if (lastSeen >= currentVersionCode || lastSeen == 0 || !com.etrisad.zenith.BuildConfig.SHOW_UPDATES) {
            // Fresh install, downgrade, or offline store flavor: remember current version without network fetch.
            whatsNewChecked = true
            userPreferencesRepository.setLastSeenVersionCode(currentVersionCode)
            return@LaunchedEffect
        }
        val release = updateManager.fetchReleaseForVersion(com.etrisad.zenith.BuildConfig.VERSION_NAME)
        whatsNewChecked = true
        if (release != null) {
            whatsNewRelease = release
            showWhatsNewSheet = true
        }
    }

    LaunchedEffect(preferences.checkUpdateOnStart) {
        if (com.etrisad.zenith.BuildConfig.SHOW_UPDATES && preferences.checkUpdateOnStart) {
            val result = updateManager.checkForUpdates()
            if (result is GitHubUpdateManager.UpdateResult.NewUpdate) {
                latestRelease = result.release
                showUpdateSheet = true
            }
        }
    }

    fun updatePermissionsBadge() {
        val hasUsage = com.etrisad.zenith.util.hasUsageStatsPermission(context)
        val hasOvl = android.provider.Settings.canDrawOverlays(context)
        val hasNotif = com.etrisad.zenith.util.hasNotificationPermission(context)
        val hasNotifPolicy = (context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).isNotificationPolicyAccessGranted
        val hasAccess = com.etrisad.zenith.util.isAccessibilityServiceEnabled(context)
        val allMain = hasUsage && hasOvl && hasNotif && hasNotifPolicy
        val allRequired = if (preferences.accessibilityRequired) allMain && hasAccess else allMain
        permissionsMissing = !allRequired
    }

    val currentCheckPermissions by rememberUpdatedState {
        val hasUsageStats = com.etrisad.zenith.util.hasUsageStatsPermission(context)
        val hasOverlay = android.provider.Settings.canDrawOverlays(context)
        val hasNotifications = com.etrisad.zenith.util.hasNotificationPermission(context)
        val hasNotificationPolicy = (context.getSystemService(android.content.Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).isNotificationPolicyAccessGranted
        val hasAccessibility = com.etrisad.zenith.util.isAccessibilityServiceEnabled(context)

        permissionsMissing = !(hasUsageStats && hasOverlay && hasNotifications && hasNotificationPolicy)

        val mainGranted = hasUsageStats && hasOverlay && hasNotifications && hasNotificationPolicy

        if (!mainGranted) {
            showPermissionSheet = true
        } else {
            scope.launch {
                val latestPrefs = userPreferencesRepository.userPreferencesFlow.first()
                val accessibilityRequiredAndMissing = latestPrefs.accessibilityRequired && !hasAccessibility

                if (accessibilityRequiredAndMissing) {
                    showPermissionSheet = true
                } else {
                    val allOnboardingGranted = hasAccessibility || !latestPrefs.accessibilityRequired

                    if (allOnboardingGranted) {
                        if (!latestPrefs.onboardingStatsCompleted) {
                            showOnboardingStatsSheet = true
                        } else {
                            showOnboardingStatsSheet = false
                            if (!latestPrefs.onboardingUpdateCompleted && com.etrisad.zenith.BuildConfig.SHOW_UPDATES) {
                                showOnboardingUpdateSheet = true
                            }
                        }
                    }
                }
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    
    LaunchedEffect(
        lifecycleOwner,
        preferences.accessibilityRequired,
        preferences.onboardingStatsCompleted,
        preferences.onboardingUpdateCompleted,
        preferences.whitelistInitialized
    ) {
        currentCheckPermissions()

        if (!preferences.whitelistInitialized) {
            val hasUsageStats = com.etrisad.zenith.util.hasUsageStatsPermission(context)
            val hasOverlay = android.provider.Settings.canDrawOverlays(context)
            if (hasUsageStats && hasOverlay) {
                userPreferencesRepository.initializeDefaultWhitelist()
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updatePermissionsBadge()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (showPermissionSheet) {
        PermissionBottomSheet(
            preferencesRepository = userPreferencesRepository,
            onDismissRequest = {
                showPermissionSheet = false
                scope.launch { userPreferencesRepository.initializeDefaultWhitelist() }
                updatePermissionsBadge()
            },
            onAllPermissionsGranted = {
                showPermissionSheet = false
                scope.launch { userPreferencesRepository.initializeDefaultWhitelist() }
                currentCheckPermissions()
            }
        )
    }

    if (showOnboardingStatsSheet) {
        OnboardingStatsBottomSheet(
            repository = userPreferencesRepository,
            onDismiss = {
                showOnboardingStatsSheet = false
                if (!preferences.onboardingUpdateCompleted && com.etrisad.zenith.BuildConfig.SHOW_UPDATES) {
                    showOnboardingUpdateSheet = true
                }
            }
        )
    }

    if (showOnboardingUpdateSheet) {
        OnboardingUpdateBottomSheet(
            repository = userPreferencesRepository,
            onDismiss = {
                showOnboardingUpdateSheet = false
            }
        )
    }

    if (showFeatureInfoSheet) {
        LaunchedEffect(currentRoute, navBackStackEntry?.arguments?.getString("category")) {
            val route = currentRoute ?: return@LaunchedEffect
            val cat = navBackStackEntry?.arguments?.getString("category") ?: ""
            val key = if (cat.isNotBlank()) "$route:$cat" else route
            userPreferencesRepository.addInfoVisitedRoute(key)
        }
        FeatureInfoSheet(
            info = FeatureInfoRegistry.infoFor(
                currentRoute,
                navBackStackEntry?.arguments?.getString("category")
            ),
            onDismissRequest = { showFeatureInfoSheet = false }
        )
    }
    CompositionLocalProvider(
        LocalSharedTransitionsEnabled provides sharedTransitionsEnabled,
        LocalAnimationDurationScale provides animationDurationScale
    ) {
    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalSharedTransitionScope provides this) {
    Box(modifier = Modifier.fillMaxSize()) {
    Row(
        modifier = Modifier.fillMaxSize()
    ) {
        val showNavRail = !isDeepScreen

        if (useNavigationRail) {
            AnimatedVisibility(
                visible = showNavRail,
                modifier = Modifier.renderInSharedChromeOverlay(AppSharedTransition.Z_CHROME),
                enter = slideInHorizontally(initialOffsetX = { -it }) + expandHorizontally(expandFrom = Alignment.Start),
                exit = slideOutHorizontally(targetOffsetX = { -it }) + shrinkHorizontally(shrinkTowards = Alignment.Start)
            ) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight(),
                    header = {
                    }
                ) {
                    val currentDestination = navBackStackEntry?.destination
                    navItems.forEach { screen ->
                        val selected = activeTabRoute == screen.route
                        NavigationRailItem(
                            icon = {
                                ZenithIcon(
                                    symbol = screen.icon,
                                    contentDescription = null,
                                    filled = selected
                                )
                            },
                            label = { Text(screen.title) },
                            selected = selected,
                            onClick = {
                                if (currentDestination?.route != screen.route) {
                                    navController.navigate(screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        Scaffold(
            modifier = Modifier
                .weight(1f)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                val topBarOverlayMod = if (activeRouteTransition.usesContainerOverlay) {
                    Modifier.renderInSharedChromeOverlay(AppSharedTransition.Z_CHROME)
                } else {
                    Modifier
                }
                Box(modifier = topBarOverlayMod) {
                ZenithHeader(
                    currentRoute = currentRoute,
                    scrollBehavior = scrollBehavior,
                    isNavRailVisible = useNavigationRail && !isDeepScreen,
                    categoryName = navBackStackEntry?.arguments?.getString("category"),
                    pausePointTypeName = navBackStackEntry?.arguments?.getString("type")
                        ?.let { runCatching { PausePointTaskType.valueOf(it).displayName }.getOrNull() },
                    categoryDetailName = navBackStackEntry?.arguments?.getString("category")
                        ?.let { com.etrisad.zenith.data.model.CategoryCatalog(preferences).get(it).label },
                    onBack = {
                        val intercepted = when {
                            currentRoute?.startsWith("settings_category") == true ->
                                performanceBackInterceptor.value()
                            currentRoute?.startsWith("pause_point?") == true || currentRoute == "pause_point" ->
                                pausePointBackInterceptor.value()
                            else -> false
                        }
                        if (!intercepted) navController.popBackStack()
                    },
                    showInfoButton = preferences.headerInfoButtonEnabled && (
                        (FeatureInfoRegistry.infoFor(
                            currentRoute,
                            navBackStackEntry?.arguments?.getString("category")
                        ) != null && !focusUiState.isSelectionMode) ||
                        currentRoute?.startsWith("category_detail") == true
                    ),
                    onInfoClick = {
                        if (currentRoute?.startsWith("category_detail") == true) {
                            homeViewModel.openCategoryInfoDialog()
                        } else {
                            showFeatureInfoSheet = true
                        }
                    },
                    infoNextToAction = !isDeepScreen || currentRoute?.startsWith("app_detail") == true,
                    navigationIcon = {
                        AnimatedContent(
                            targetState = when {
                                currentRoute == Screen.Home.route -> "home"
                                currentRoute == Screen.Focus.route -> "focus"
                                else -> "none"
                            },
                            transitionSpec = {
                                (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                        scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) +
                                        slideInHorizontally(initialOffsetX = { -it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                                    .togetherWith(
                                        fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                        scaleOut(targetScale = 0.92f) +
                                        slideOutHorizontally(targetOffsetX = { -it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                                    )
                            },
                            label = "LeftActionsContent"
                        ) { state ->
                            if (state == "home") {
                                IconButton(
                                    onClick = {
                                        if (!homeCustomizeState.quickEditOpen) {
                                            homeCustomizeState.menuOpen = true
                                        }
                                    },
                                    modifier = Modifier
                                        .padding(start = 12.dp)
                                        .size(48.dp)
                                        .clip(CircleShape)
                                ) {
                                    ZenithIcon(
                                        symbol = ZenithIcons.Tune,
                                        contentDescription = "Customize Home",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            } else if (state == "focus") {
                                val isSelected = focusUiState.isSelectionMode
                                val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                                val isPressed by interactionSource.collectIsPressedAsState()
                                val scale by animateFloatAsState(
                                    targetValue = if (isPressed) 0.92f else 1f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy),
                                    label = "SelectScale"
                                )

                                IconButton(
                                    onClick = { focusViewModel.toggleSelectionMode() },
                                    modifier = Modifier
                                        .padding(start = 12.dp)
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .scale(scale),
                                    interactionSource = interactionSource
                                ) {
                                    ZenithIcon(
                                        symbol = if (isSelected) ZenithIcons.Close else ZenithIcons.Checklist,
                                        contentDescription = "Select",
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    },
                    actions = {
                        Box(contentAlignment = Alignment.CenterEnd) {
                            val isSelectionMode = currentRoute == Screen.Focus.route && focusUiState.isSelectionMode
                            val hasSelection = focusUiState.selectedShields.isNotEmpty() || focusUiState.selectedSchedules.isNotEmpty()

                            AnimatedContent(
                                targetState = when {
                                    isSelectionMode -> "selection"
                                    currentRoute?.startsWith("app_detail") == true ||
                                    currentRoute?.startsWith("category_detail") == true -> "edit"
                                    else -> "none"
                                },
                                transitionSpec = {
                                    
                                        (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                                scaleIn(initialScale = 0.92f, animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)) +
                                                slideInHorizontally(initialOffsetX = { it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow)))
                                            .togetherWith(
                                                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                                scaleOut(targetScale = 0.92f) +
                                                slideOutHorizontally(targetOffsetX = { it / 2 }, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                                            )
                                },
                                label = "RightActionsContent"
                            ) { state ->
                                when (state) {
                                    "selection" -> {
                                        Row(
                                            modifier = Modifier.padding(end = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(
                                                onClick = { showBatchPauseSheet = true },
                                                enabled = focusUiState.selectedShields.isNotEmpty(),
                                                modifier = Modifier.size(48.dp).clip(CircleShape)
                                            ) {
                                                ZenithIcon(
                                                    symbol = ZenithIcons.PauseCircle,
                                                    contentDescription = "Pause Selected",
                                                    tint = if (focusUiState.selectedShields.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                                )
                                            }
                                            IconButton(
                                                onClick = { showBatchDeleteSheet = true },
                                                enabled = hasSelection,
                                                modifier = Modifier.size(48.dp).clip(CircleShape)
                                            ) {
                                                ZenithIcon(
                                                    symbol = ZenithIcons.Delete,
                                                    contentDescription = "Delete Selected",
                                                    tint = if (hasSelection) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline
                                                )
                                            }
                                        }
                                    }
                                    "edit" -> {
                                        val isCategory = currentRoute?.startsWith("category_detail") == true
                                        val detailLocked = !isCategory && preferences.isInLockdown()
                                        IconButton(
                                            onClick = {
                                                if (isCategory) {
                                                    homeViewModel.openCategoryEditSheet()
                                                } else {
                                                    if (!detailLocked) homeViewModel.openSettingsSheet()
                                                    else Toast.makeText(context, "Locked during lockdown hours", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            modifier = Modifier.padding(end = 12.dp).size(48.dp).clip(CircleShape)
                                        ) {
                                            ZenithIcon(
                                                symbol = ZenithIcons.Edit,
                                                contentDescription = if (isCategory) "Edit Category" else "Edit App Settings",
                                                tint = if (detailLocked) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            var lastHeaderSwitchKey by remember { mutableStateOf<String?>(null) }
                            LaunchedEffect(headerSwitchKey) {
                                if (headerSwitchKey != null) lastHeaderSwitchKey = headerSwitchKey
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = headerSwitchKey != null,
                                enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                                exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                                label = "HeaderSwitchSlot"
                            ) {
                                val switchAnimScope = this
                                Box(
                                    modifier = Modifier
                                        .padding(end = 16.dp)
                                        .width(52.dp)
                                        .height(32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AnimatedContent(
                                        targetState = headerSwitchKey ?: lastHeaderSwitchKey,
                                        transitionSpec = {
                                            fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                                                .togetherWith(
                                                    fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                                                )
                                        },
                                        label = "HeaderSwitchContent"
                                    ) { key ->
                                        val sharedSwitchMod = if (key != null) {
                                            Modifier.appSharedElement(
                                                key = featureSwitchSharedKey(key),
                                                zIndexInOverlay = AppSharedTransition.Z_HERO_CHROME,
                                                alwaysActive = true,
                                                animatedVisibilityScopeOverride = switchAnimScope
                                            )
                                        } else {
                                            Modifier
                                        }
                                        when (key) {
                                            "bedtime" -> HeaderSwitch(
                                                checked = preferences.bedtimeEnabled,
                                                modifier = sharedSwitchMod,
                                                onCheckedChange = {
                                                    if (preferences.bedtimeEnabled) {
                                                        showPauseSheet = true
                                                    } else {
                                                        bedtimeViewModel.setBedtimeEnabled(true)
                                                    }
                                                }
                                            )
                                            "grace" -> HeaderSwitch(
                                                checked = preferences.gracePeriodEnabled,
                                                modifier = sharedSwitchMod,
                                                onCheckedChange = {
                                                    gracePeriodViewModel.setGracePeriodEnabled(!preferences.gracePeriodEnabled)
                                                }
                                            )
                                            "lockdown" -> HeaderSwitch(
                                                checked = preferences.lockdownEnabled,
                                                modifier = sharedSwitchMod,
                                                onCheckedChange = {
                                                    if (preferences.lockdownEnabled) {
                                                        if (preferences.isInLockdown()) {
                                                            showDisableLockdownSheet = true
                                                        } else {
                                                            scope.launch {
                                                                userPreferencesRepository.setLockdownEnabled(false)
                                                            }
                                                        }
                                                    } else {
                                                        scope.launch {
                                                            userPreferencesRepository.setLockdownEnabled(true)
                                                        }
                                                    }
                                                }
                                            )
                                            "reels" -> HeaderSwitch(
                                                checked = preferences.reelsShieldEnabled,
                                                modifier = sharedSwitchMod,
                                                onCheckedChange = {
                                                    scope.launch {
                                                        val newEnabled = !preferences.reelsShieldEnabled
                                                        userPreferencesRepository.setReelsShieldEnabled(newEnabled)
                                                        if (newEnabled) {
                                                            com.etrisad.zenith.service.AppUsageMonitorService.startMonitorService(
                                                                context,
                                                                fromForeground = true
                                                            )
                                                        }
                                                    }
                                                }
                                            )
                                            "pause" -> HeaderSwitch(
                                                checked = preferences.pausePointEnabled,
                                                modifier = sharedSwitchMod,
                                                onCheckedChange = {
                                                    scope.launch {
                                                        userPreferencesRepository.setPausePointEnabled(!preferences.pausePointEnabled)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                        }
                    }
                )
                }
            }
        ) { innerPadding ->
            if (showBatchDeleteSheet) {
                ConfirmBottomSheet(
                    onDismiss = { showBatchDeleteSheet = false },
                    onConfirm = {
                        focusViewModel.deleteSelected()
                        showBatchDeleteSheet = false
                    },
                    leverCount = 3,
                    showTimeSelection = false
                )
            }
            if (showBatchPauseSheet) {
                ConfirmBottomSheet(
                    onDismiss = { showBatchPauseSheet = false },
                    onConfirm = { hours ->
                        val minutes = if (hours == null) -1 else hours * 60
                        focusViewModel.pauseSelected(minutes)
                        showBatchPauseSheet = false
                    },
                    leverCount = 5,
                    showTimeSelection = true
                )
            }
            if (showPauseSheet) {
                ConfirmBottomSheet(
                    onDismiss = { showPauseSheet = false },
                    onConfirm = { _ ->
                        bedtimeViewModel.setBedtimeEnabled(false)
                        showPauseSheet = false
                    },
                    leverCount = 10,
                    puzzleTimeoutSeconds = 10,
                    showTimeSelection = false
                )
            }
            if (showDisableLockdownSheet) {
                ConfirmBottomSheet(
                    onDismiss = { showDisableLockdownSheet = false },
                    onConfirm = { _ ->
                        scope.launch {
                            userPreferencesRepository.setLockdownEnabled(false)
                        }
                        showDisableLockdownSheet = false
                    },
                    leverCount = 10,
                    puzzleTimeoutSeconds = 10,
                    showTimeSelection = false
                )
            }
    if (showWhatsNewSheet && whatsNewRelease != null) {
        val isDark = when (preferences.themeConfig) {
            ThemeConfig.FOLLOW_SYSTEM -> isSystemInDarkTheme()
            ThemeConfig.LIGHT -> false
            ThemeConfig.DARK -> true
        }
        UpdateBottomSheet(
            release = whatsNewRelease!!,
            useExpressiveColors = preferences.expressiveColors,
            isDark = isDark,
            isWhatsNew = true,
            onDismiss = {
                showWhatsNewSheet = false
                scope.launch {
                    userPreferencesRepository.setLastSeenVersionCode(
                        com.etrisad.zenith.BuildConfig.VERSION_CODE
                    )
                }
            },
            onUpdate = {}
        )
    }
    if (showUpdateSheet && latestRelease != null) {
        val isDark = when (preferences.themeConfig) {
            ThemeConfig.FOLLOW_SYSTEM -> isSystemInDarkTheme()
            ThemeConfig.LIGHT -> false
            ThemeConfig.DARK -> true
        }
        UpdateBottomSheet(
            release = latestRelease!!,
            useExpressiveColors = preferences.expressiveColors,
            isDark = isDark,
            onDismiss = { showUpdateSheet = false },
            onUpdate = {
                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(latestRelease!!.htmlUrl))
                context.startActivity(intent)
                showUpdateSheet = false
            }
        )
    }
            Box(modifier = Modifier.fillMaxSize()) {
                NavHost(
                    navController = navController,
                    startDestination = Screen.Home.route,
                    modifier = Modifier.fillMaxSize(),
                    enterTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val isTargetDeep = isDeepRoute(targetRoute)

                        val animationSpec = ZenithMotion.slowSpatial<IntOffset>(
                            durationScale = animationDurationScale
                        )

                        if (AppSharedTransition.shouldUseSharedNavTransition(sharedTransitionsEnabled, targetState)) {
                            AppSharedTransition.routeEnterFade
                        } else if (isTargetDeep) {
                            slideInHorizontally(
                                initialOffsetX = { it },
                                animationSpec = animationSpec
                            ) + fadeIn()
                        } else {
                            val initialIndex = navItems.indexOfFirst { it.route == initialRoute }
                            val targetIndex = navItems.indexOfFirst { it.route == targetRoute }

                            if (targetIndex > initialIndex && initialIndex != -1) {
                                slideInHorizontally(
                                    initialOffsetX = { it },
                                    animationSpec = animationSpec
                                ) + fadeIn()
                            } else {
                                slideInHorizontally(
                                    initialOffsetX = { -it },
                                    animationSpec = animationSpec
                                ) + fadeIn()
                            }
                        }
                    },
                    exitTransition = {
                        val initialRoute = initialState.destination.route
                        val targetRoute = targetState.destination.route
                        val isTargetDeep = isDeepRoute(targetRoute)
                        val isInitialDeep = isDeepRoute(initialRoute)

                        val animationSpec = ZenithMotion.slowSpatial<IntOffset>(
                            durationScale = animationDurationScale
                        )

                        if (AppSharedTransition.shouldUseSharedNavTransition(sharedTransitionsEnabled, targetState)) {
                            AppSharedTransition.routeExitFade
                        } else if (isTargetDeep) {
                            slideOutHorizontally(
                                targetOffsetX = { -it / 3 },
                                animationSpec = animationSpec
                            ) + fadeOut()
                        } else if (isInitialDeep) {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = animationSpec
                            ) + fadeOut()
                        } else {
                            val initialIndex = navItems.indexOfFirst { it.route == initialRoute }
                            val targetIndex = navItems.indexOfFirst { it.route == targetRoute }

                            if (targetIndex > initialIndex) {
                                slideOutHorizontally(
                                    targetOffsetX = { -it / 3 },
                                    animationSpec = animationSpec
                                ) + fadeOut()
                            } else {
                                slideOutHorizontally(
                                    targetOffsetX = { it / 3 },
                                    animationSpec = animationSpec
                                ) + fadeOut()
                            }
                        }
                    },
                    popEnterTransition = {
                        if (AppSharedTransition.shouldUseSharedNavTransition(sharedTransitionsEnabled, initialState)) {
                            AppSharedTransition.routeEnterFade
                        } else {
                            slideInHorizontally(
                                initialOffsetX = { -it / 3 },
                                animationSpec = ZenithMotion.slowSpatial(
                                    durationScale = animationDurationScale
                                )
                            ) + fadeIn(animationSpec = ZenithMotion.defaultEffects(animationDurationScale))
                        }
                    },
                    popExitTransition = {
                        if (AppSharedTransition.shouldUseSharedNavTransition(sharedTransitionsEnabled, initialState)) {
                            AppSharedTransition.routeExitFade
                        } else {
                            slideOutHorizontally(
                                targetOffsetX = { it },
                                animationSpec = ZenithMotion.slowSpatial(
                                    durationScale = animationDurationScale
                                )
                            ) + fadeOut(animationSpec = ZenithMotion.defaultEffects(animationDurationScale))
                        }
                    }
                ) {
                    val originNavArgs = listOf(
                        androidx.navigation.navArgument("origin") {
                            type = androidx.navigation.NavType.StringType
                            nullable = true
                            defaultValue = null
                        }
                    )
                    composable(Screen.Home.route) {
                        val homeScope = rememberCoroutineScope()
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                        HomeScreen(
                            homeViewModel,
                            userPreferencesRepository,
                            innerPadding,
                            onSeeFullList = {
                                navController.navigate(
                                    Screen.UsageStats.createRoute(AppSharedTransition.ORIGIN_HOME_TOP_APPS_LIST)
                                )
                            },
                            onAppClick = { target ->
                                navController.navigate(
                                    Screen.AppDetail.createRoute(
                                        packageName = target.packageName,
                                        sharedOrigin = target.sharedOrigin,
                                        appName = target.appName,
                                        streak = target.streak
                                    )
                                )
                            },
                            onBedtimeClick = {
                                navController.navigate(
                                    Screen.Bedtime.createRoute(AppSharedTransition.ORIGIN_HOME_QUICK_ACTION)
                                )
                            },
                            onPomodoroClick = {
                                navController.navigate(
                                    Screen.Pomodoro.createRoute(AppSharedTransition.ORIGIN_HOME_QUICK_ACTION)
                                )
                            },
                            onStatsClick = {
                                navController.navigate(
                                    Screen.UsageStats.createRoute(AppSharedTransition.ORIGIN_HOME_QUICK_ACTION)
                                )
                            },
                            customizeState = homeCustomizeState,
                            onNavigateRoute = { route -> navController.navigate(route) },
                            onDeleteShield = { shield -> homeViewModel.deleteShield(shield) },
                            onDismissUninstalled = { pkg ->
                                homeScope.launch {
                                    userPreferencesRepository.setDismissedUninstalledApp(
                                        pkg,
                                        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                                    )
                                }
                            }
                        )
                        }
                    }
                    composable(Screen.Focus.route) {
                        val focusScope = rememberCoroutineScope()
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                        FocusScreen(
                            focusViewModel,
                            innerPadding,
                            scrollBehavior = scrollBehavior,
                            onAppClick = { target ->
                                navController.navigate(
                                    Screen.AppDetail.createRoute(
                                        packageName = target.packageName,
                                        sharedOrigin = target.sharedOrigin,
                                        appName = target.appName,
                                        streak = target.streak
                                    )
                                )
                            },
                            onDeleteShield = { shield -> focusViewModel.deleteShield(shield) },
                            onDismissUninstalled = { pkg ->
                                focusScope.launch {
                                    userPreferencesRepository.setDismissedUninstalledApp(
                                        pkg,
                                        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                                    )
                                }
                            }
                        )
                        }
                    }
                    composable(Screen.Settings.route) {
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            SettingsScreen(
                                preferencesRepository = userPreferencesRepository,
                                onOpenPermissions = { showPermissionSheet = true },
                                innerPadding = innerPadding,
                                navController = navController,
                                permissionsMissing = permissionsMissing,
                            )
                        }
                    }
                    composable(
                        route = Screen.AppCategories.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.AppCategoriesScreen(
                                preferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.Bedtime.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            BedtimeScreen(bedtimeViewModel, innerPadding, sharedOrigin = sharedOrigin)
                        }
                    }
                    composable(
                        route = Screen.GracePeriod.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            GracePeriodScreen(gracePeriodViewModel, innerPadding, sharedOrigin = sharedOrigin)
                        }
                    }
                    composable(
                        route = Screen.ReelsShield.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.ReelsShieldScreen(
                                preferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.Lockdown.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            LockdownSettings(
                                preferences = preferences,
                                innerPadding = innerPadding,
                                preferencesRepository = userPreferencesRepository,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.TamperProtection.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            TamperProtectionSettings(
                                preferences = preferences,
                                innerPadding = innerPadding,
                                preferencesRepository = userPreferencesRepository,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.Pomodoro.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            PomodoroScreen(
                                viewModel = PomodoroViewModel,
                                innerPadding = innerPadding,
                                preferencesRepository = userPreferencesRepository,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.PausePoint.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            PausePointScreen(
                                preferences = preferences,
                                innerPadding = innerPadding,
                                preferencesRepository = userPreferencesRepository,
                                onTaskTypeClick = { taskType ->
                                    navController.navigate(Screen.PausePointTypeSettings.createRoute(taskType.name))
                                },
                                onBack = { navController.popBackStack() },
                                backInterceptor = pausePointBackInterceptor,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.PausePointTypeSettings.route,
                        arguments = listOf(androidx.navigation.navArgument("type") {
                            type = androidx.navigation.NavType.StringType
                        })
                    ) { backStackEntry ->
                        val typeName = backStackEntry.arguments?.getString("type") ?: ""
                        val taskType = runCatching {
                            PausePointTaskType.valueOf(typeName)
                        }.getOrNull()
                        if (taskType != null) {
                            CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                                PausePointTypeSettingsScreen(
                                    taskType = taskType,
                                    preferences = preferences,
                                    innerPadding = innerPadding,
                                    preferencesRepository = userPreferencesRepository
                                )
                            }
                        } else {
                            LaunchedEffect(Unit) { navController.popBackStack() }
                        }
                    }
                    composable(
                        route = Screen.UsageStats.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                        UsageStatsScreen(
                            viewModel = homeViewModel,
                            focusViewModel = focusViewModel,
                            userPreferencesRepository = userPreferencesRepository,
                            innerPadding = innerPadding,
                            sharedOrigin = sharedOrigin,
                            onAppClick = { target ->
                                navController.navigate(
                                    Screen.AppDetail.createRoute(
                                        packageName = target.packageName,
                                        sharedOrigin = target.sharedOrigin,
                                        appName = target.appName,
                                        streak = target.streak
                                    )
                                )
                            },
                            onCategoryClick = { category, origin ->
                                navController.navigate(
                                    Screen.CategoryDetail.createRoute(
                                        category = category.id,
                                        sharedOrigin = origin
                                    )
                                )
                            }
                        )
                        }
                    }
                    composable(
                        route = Screen.GSFlexCustomizer.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.GSFlexCustomizerScreen(
                                repository = userPreferencesRepository,
                                onBack = { navController.popBackStack() },
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.OverlayAppearance.route,
                        arguments = originNavArgs
                    ) { backStackEntry ->
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.OverlayAppearanceScreen(
                                repository = userPreferencesRepository,
                                onBack = { navController.popBackStack() },
                                innerPadding = innerPadding,
                                sharedOrigin = sharedOrigin
                            )
                        }
                    }
                    composable(
                        route = Screen.AppDetail.route,
                        arguments = listOf(
                            androidx.navigation.navArgument("packageName") {
                                type = androidx.navigation.NavType.StringType
                            },
                            androidx.navigation.navArgument("origin") {
                                type = androidx.navigation.NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            androidx.navigation.navArgument("appName") {
                                type = androidx.navigation.NavType.StringType
                                nullable = true
                                defaultValue = null
                            },
                            androidx.navigation.navArgument("streak") {
                                type = androidx.navigation.NavType.IntType
                                defaultValue = 0
                            }
                        )
                    ) { backStackEntry ->
                        val packageName = backStackEntry.arguments?.getString("packageName") ?: ""
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        val initialAppName = backStackEntry.arguments?.getString("appName") ?: ""
                        val initialStreak = backStackEntry.arguments?.getInt("streak") ?: 0
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                        com.etrisad.zenith.ui.screens.home.AppDetailScreen(
                            packageName = packageName,
                            initialAppName = initialAppName,
                            initialStreak = initialStreak,
                            sharedOrigin = sharedOrigin,
                            viewModel = homeViewModel,
                            userPreferencesRepository = userPreferencesRepository,
                            innerPadding = innerPadding,
                            onOpenCategoryDetails = { category ->
                                navController.navigate(
                                    Screen.CategoryDetail.createRoute(
                                        category = category.id,
                                        sharedOrigin = AppSharedTransition.ORIGIN_APP_DETAIL_CATEGORY
                                    )
                                )
                            },
                            onReOpen = {
                                navController.navigate(
                                    Screen.AppDetail.createRoute(
                                        packageName = packageName,
                                        sharedOrigin = sharedOrigin,
                                        appName = initialAppName,
                                        streak = initialStreak
                                    )
                                )
                            }
                        )
                        }
                    }
                    composable(
                        route = Screen.CategoryDetail.route,
                        arguments = listOf(
                            androidx.navigation.navArgument("category") {
                                type = androidx.navigation.NavType.StringType
                            },
                            androidx.navigation.navArgument("origin") {
                                type = androidx.navigation.NavType.StringType
                                nullable = true
                                defaultValue = null
                            }
                        )
                    ) { backStackEntry ->
                        val categoryId = backStackEntry.arguments?.getString("category") ?: ""
                        val sharedOrigin = backStackEntry.arguments?.getString("origin")
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.home.CategoryDetailScreen(
                                categoryId = categoryId,
                                sharedOrigin = sharedOrigin,
                                viewModel = homeViewModel,
                                userPreferencesRepository = userPreferencesRepository,
                                innerPadding = innerPadding,
                                onAppClick = { target ->
                                    navController.navigate(
                                        Screen.AppDetail.createRoute(
                                            packageName = target.packageName,
                                            sharedOrigin = target.sharedOrigin,
                                            appName = target.appName,
                                            streak = target.streak
                                        )
                                    )
                                }
                            )
                        }
                    }
                    composable(
                        route = Screen.SettingsCategory.route,
                        arguments = listOf(androidx.navigation.navArgument("category") {
                            type = androidx.navigation.NavType.StringType
                        })
                    ) { backStackEntry ->
                        val category = backStackEntry.arguments?.getString("category") ?: ""
                        CompositionLocalProvider(LocalSharedTransitionAnimationScope provides this) {
                            com.etrisad.zenith.ui.screens.settings.SettingsCategoryScreen(
                                category = category,
                                preferencesRepository = userPreferencesRepository,
                                navController = navController,
                                innerPadding = innerPadding,
                                performanceBackInterceptor = performanceBackInterceptor
                            )
                        }
                    }
                }

                if (!useNavigationRail) {
                    val showBottomBar =
                        !isDeepScreen &&
                            !(currentRoute == Screen.Home.route && homeCustomizeState.quickEditOpen)

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showBottomBar,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .renderInSharedChromeOverlay(AppSharedTransition.Z_CHROME),
                        enter = slideInVertically(initialOffsetY = { it }) + expandVertically(expandFrom = Alignment.Top),
                        exit = slideOutVertically(targetOffsetY = { it }) + shrinkVertically(shrinkTowards = Alignment.Top)
                    ) {
                        AnimatedContent(
                            targetState = preferences.floatingTabBarEnabled,
                            transitionSpec = {
                                (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                                        scaleIn(initialScale = 0.92f, animationSpec = spring(stiffness = Spring.StiffnessLow)))
                                    .togetherWith(fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow)) +
                                            scaleOut(targetScale = 0.92f, animationSpec = spring(stiffness = Spring.StiffnessLow)))
                            },
                            label = "TabBarTransition"
                        ) { isFloating ->
                            if (isFloating) {
                                val currentDestination = navBackStackEntry?.destination
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 36.dp),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    HorizontalFloatingToolbar(
                                        expanded = true,
                                        modifier = Modifier
                                            .animateContentSize()
                                            .height(68.dp),
                                        shape = RoundedCornerShape(100),
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                                            toolbarContainerColor = MaterialTheme.colorScheme.primaryContainer
                                        )
                                    ) {
                                        navItems.forEach { screen ->
                                            val selected = activeTabRoute == screen.route
                                            ShortNavigationBarItem(
                                                selected = selected,
                                                onClick = {
                                                    if (currentDestination?.route != screen.route) {
                                                        navController.navigate(screen.route) {
                                                            popUpTo(navController.graph.findStartDestination().id) {
                                                                saveState = true
                                                            }
                                                            launchSingleTop = true
                                                            restoreState = true
                                                        }
                                                    }
                                                },
                                                icon = {
                                                    val extraHeight by animateDpAsState(
                                                        targetValue = if (selected) 16.dp else 0.dp,
                                                        animationSpec = spring(
                                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                                            stiffness = Spring.StiffnessLow
                                                        ),
                                                        label = "indicatorHeight"
                                                    )
                                                    Box(
                                                        modifier = Modifier.height(26.dp + extraHeight),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        ZenithIcon(
                                                            symbol = screen.icon,
                                                            contentDescription = screen.title,
                                                            modifier = Modifier.size(26.dp),
                                                            filled = selected
                                                        )
                                                    }
                                                },
                                                label = {
                                                    androidx.compose.animation.AnimatedVisibility(
                                                        visible = selected,
                                                        enter = fadeIn() + slideInHorizontally(
                                                            initialOffsetX = { -15 },
                                                            animationSpec = spring(
                                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                                stiffness = Spring.StiffnessLow
                                                            )
                                                        ) + expandHorizontally(expandFrom = Alignment.Start),
                                                        exit = fadeOut() + slideOutHorizontally(
                                                            targetOffsetX = { -15 }) + shrinkHorizontally(
                                                            shrinkTowards = Alignment.Start
                                                        )
                                                    ) {
                                                        Text(
                                                            text = screen.title,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(start = 2.dp, end = 4.dp)
                                                        )
                                                    }
                                                },
                                                iconPosition = NavigationItemIconPosition.Start,
                                                colors = ShortNavigationBarItemDefaults.colors(
                                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                                    selectedTextColor = MaterialTheme.colorScheme.onPrimary,
                                                    selectedIndicatorColor = MaterialTheme.colorScheme.primary,
                                                    unselectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    unselectedTextColor = Color.Transparent
                                                ),
                                                modifier = Modifier
                                                    .padding(horizontal = 4.dp)
                                                    .fillMaxHeight()
                                            )
                                        }
                                    }
                                }
                            } else {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface
                                ) {
                                    navItems.forEach { screen ->
                                        val selected = activeTabRoute == screen.route
                                        NavigationBarItem(
                                            icon = {
                                                ZenithIcon(
                                                    symbol = screen.icon,
                                                    contentDescription = null,
                                                    filled = selected
                                                )
                                            },
                                            label = { Text(screen.title) },
                                            selected = selected,
                                            onClick = {
                                                if (currentDestination?.route != screen.route) {
                                                    navController.navigate(screen.route) {
                                                        popUpTo(navController.graph.findStartDestination().id) {
                                                            saveState = true
                                                        }
                                                        launchSingleTop = true
                                                        restoreState = true
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                CrashSafetyOverlay()
            }
        }
    }
    }
        }
    }
    }
}

@Composable
private fun HeaderSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        thumbContent = {
            val thumbSize by animateDpAsState(
                targetValue = if (checked) 28.dp else 24.dp,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "thumb_size"
            )
            val iconColor by animateColorAsState(
                targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "switch_icon_color"
            )
            Box(
                modifier = Modifier.size(thumbSize),
                contentAlignment = Alignment.Center
            ) {
                AnimatedContent(
                    targetState = checked,
                    transitionSpec = {
                        (fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                scaleIn(initialScale = 0.5f, animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMediumLow)))
                            .togetherWith(
                                fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)) +
                                        scaleOut(targetScale = 0.5f, animationSpec = spring(stiffness = Spring.StiffnessMediumLow))
                            )
                    },
                    label = "switch_icon_anim"
                ) { isChecked ->
                    ZenithIcon(
                        symbol = if (isChecked) ZenithIcons.Check else ZenithIcons.Close,
                        contentDescription = null,
                        modifier = Modifier.size(if (isChecked) 18.dp else 16.dp),
                        tint = iconColor
                    )
                }
            }
        }
    )
}
