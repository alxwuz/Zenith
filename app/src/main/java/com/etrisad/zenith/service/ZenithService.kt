package com.etrisad.zenith.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.accessibilityservice.AccessibilityService
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.app.PendingIntent
import android.app.usage.UsageStats
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationCompat
import java.util.Calendar
import com.etrisad.zenith.R
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.database.OverlayLogBuffer
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class ZenithService : AccessibilityService() {

    private val serviceJob = SupervisorJob()
    private val serviceExceptionHandler = kotlinx.coroutines.CoroutineExceptionHandler { _, throwable ->
        com.etrisad.zenith.data.local.database.DbLogBuffer.e("ZenithService", "Uncaught coroutine error: ${throwable.message}")
    }
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob + serviceExceptionHandler)
    private val packageChangeFlow = MutableSharedFlow<String>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST
    )
    private lateinit var shieldRepository: ShieldRepository
    private lateinit var preferencesRepository: UserPreferencesRepository
    private lateinit var overlayManager: InterceptOverlayManager
    private lateinit var overlayActionHandler: OverlayActionHandler
    private val usageStatsManager by lazy { getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager }
    private val notificationManager by lazy { getSystemService(NotificationManager::class.java) }
    private val reusableCalendar = Calendar.getInstance()

    private var lastForegroundApp: String? = null
    @Volatile
    private var currentShieldCache: ShieldEntity? = null
    private var lastUsageFetchTime = 0L
    private var cachedTotalUsage = 0L
    private val allowedApps get() = shieldRepository.allowedApps
    @Volatile
    private var usageStatsCache: List<UsageStats>? = null


    private var monitoringJob: kotlinx.coroutines.Job? = null
    private var bypassRecheckJob: kotlinx.coroutines.Job? = null
    private var postCloseRecheckJob: kotlinx.coroutines.Job? = null
    private val foregroundTracker = ForegroundAppTracker(
        isLauncherPackage = { pkg -> isHomeLauncherPackage(pkg) },
        isIgnoredPackage = { pkg -> pkg == packageName }
    )
    private val activityWindows by lazy { ActivityWindows(packageManager) }

    /** The app whose own page just opened, and when. */
    @Volatile private var openedApp: String? = null
    @Volatile private var openedAt = 0L

    private val globalUsage = FreshEnough(30_000L, serviceScope) { loadGlobalUsage() }
    private val appUsage = FreshEnough(60_000L, serviceScope) { loadAppUsage() }
    @Volatile
    private var isOverlayCheckInProgress = false

    private var cachedTotalGlobalUsage: Long = 0L
    private val periodUsageCache = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val periodUsageFetchTime = java.util.concurrent.ConcurrentHashMap<String, Long>()

    companion object {
        var isServiceRunning = false
            set(value) { field = value; AppStateHolder.isAccessibilityServiceRunning.value = value }
        @Volatile
        var lastEventTime = 0L
        private var instance: ZenithService? = null

        val running: android.content.Context? get() = instance

        fun isSplitScreen(): Boolean = try {
            instance?.windows?.any { it.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_SPLIT_SCREEN_DIVIDER } == true
        } catch (_: Exception) {
            false
        }

        const val BEDTIME_CHANNEL_ID = "zenith_bedtime_channel"
        const val WIND_DOWN_NOTIFICATION_ID = 2006

        /** A swipe home is over by then, one way or the other. */
        private const val SWIPE_MS = 300L

        fun watchForHome(blockedPackage: String) {
            instance?.watchForHome(blockedPackage)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "com.etrisad.zenith.action.REFRESH_DATA") {
            refreshService()
        }
        return START_NOT_STICKY
    }

    private fun refreshService() {
        if (!AppStateHolder.isScreenOn.value) {
            return
        }
        serviceScope.launch {
            try {
                val prefs = preferencesRepository.userPreferencesFlow.first()
                SharedMonitoringState.currentPreferences = prefs
                applyAccessibilityServiceInfo(prefs.accessibilityLimitedMode)
                com.etrisad.zenith.util.ScreenUsageHelper.updateCacheDuration(SharedMonitoringState.performanceConfig.usageStatsCacheMs)
                SharedMonitoringState.whitelistedPackages = prefs.whitelistedPackages
                SharedMonitoringState.blacklistedPackages = prefs.blacklistedPackages
                SharedMonitoringState.blockingMode = prefs.blockingMode
                SharedMonitoringState.bedtimeWhitelistedPackages = prefs.bedtimeWhitelistedPackages

                shieldRepository.isShieldsLoaded.first { it }
                SharedMonitoringState.allShieldsCache = shieldRepository.allShields.first().associateBy { it.packageName }

                val schedules = shieldRepository.allSchedules.first()
                SharedMonitoringState.activeSchedules = schedules.filter { it.isActive }
                SharedMonitoringState.parsedSchedulesCache = SharedMonitoringState.activeSchedules.map(ParsedSchedule::from)

                SharedMonitoringState.updateRestrictedPackages()
                updateBedtimeStatus(prefs)
                updatePomodoroStatus(prefs)

                usageStatsCache = null
                lastUsageFetchTime = 0L
                SharedMonitoringState.dailyUsageCache.clear()

                lastForegroundApp?.let { pkg ->
                    packageChangeFlow.tryEmit(pkg)
                }

            } catch (e: Exception) {
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        // Older versions kept asking here to turn this service off again.
        listOf("zenith_banking_channel", "zenith_accessibility_active_channel").forEach { getSystemService(NotificationManager::class.java)?.deleteNotificationChannel(it) }
        instance = this
        lastEventTime = System.currentTimeMillis()

        applyAccessibilityServiceInfo(SharedMonitoringState.accessibilityLimitedMode)

        isServiceRunning = true

        val app = application as com.etrisad.zenith.ZenithApplication
        shieldRepository = app.shieldRepository
        preferencesRepository = app.userPreferencesRepository
        serviceScope.launch { preferencesRepository.setAccessibilityWasOn(true) }
        overlayManager = InterceptOverlayManager(this, preferencesRepository)
        overlayActionHandler = OverlayActionHandler(
            shieldRepository = shieldRepository,
            overlayManager = overlayManager,
            packageManager = packageManager,
            inputMethodManager = getSystemService(InputMethodManager::class.java),
            contextPkg = packageName,
            scope = serviceScope,
            goToHomeScreen = { goToHomeScreen() },
            getForegroundAppName = { lastForegroundApp },
            recheckShield = { pkg -> serviceScope.launch { checkIfAppIsShielded(pkg) } },
            getTotalUsageToday = { pkg -> getTotalUsageToday(pkg) },
            getTotalGlobalUsageToday = { getTotalGlobalUsageToday() },
            preferencesRepository = preferencesRepository,
            isInteractiveCheck = { AppStateHolder.refreshInteractiveState(this) },
            onAlmostOver = { appName -> HeadsUp.show(this, appName) },
            loadUsedToday = {
                com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(
                    usageStatsManager, dayStartHour = SharedMonitoringState.cachedDayStartHour, dayStartMinute = SharedMonitoringState.cachedDayStartMinute
                ).appUsageMap
            },
        )

        AppStateHolder.refreshInteractiveState(this)
        createBedtimeNotificationChannel()

        refreshLauncherCache()

        serviceScope.launch(Dispatchers.Main) {
            overlayManager.hideOverlay()
        }

        serviceScope.launch {
            shieldRepository.isShieldsLoaded.first { it }
            shieldRepository.allShields.collect { shields ->
                SharedMonitoringState.allShieldsCache = shields.associateBy { it.packageName }
                lastForegroundApp?.let { currentPkg ->
                    currentShieldCache = SharedMonitoringState.allShieldsCache[currentPkg]
                }
                SharedMonitoringState.updateRestrictedPackages()
            }
        }

        serviceScope.launch {
            shieldRepository.isShieldsLoaded.first { it }
            shieldRepository.allSchedules.collect { schedules ->
                SharedMonitoringState.activeSchedules = schedules.filter { it.isActive }
                SharedMonitoringState.parsedSchedulesCache = SharedMonitoringState.activeSchedules.map(ParsedSchedule::from)
                SharedMonitoringState.updateRestrictedPackages()
            }
        }

        serviceScope.launch {
            preferencesRepository.userPreferencesFlow.collect { preferences ->
                SharedMonitoringState.currentPreferences = preferences
                com.etrisad.zenith.util.ScreenUsageHelper.updateCacheDuration(SharedMonitoringState.performanceConfig.usageStatsCacheMs)
                SharedMonitoringState.whitelistedPackages = preferences.whitelistedPackages
                SharedMonitoringState.blacklistedPackages = preferences.blacklistedPackages
                SharedMonitoringState.blockingMode = preferences.blockingMode
                SharedMonitoringState.bedtimeWhitelistedPackages = preferences.bedtimeWhitelistedPackages
                val trackingPrefsChanged = SharedMonitoringState.excludedFromTrackingPackages != preferences.excludedFromTrackingPackages ||
                    SharedMonitoringState.privatePackages != preferences.privatePackages ||
                    SharedMonitoringState.cachedDayStartHour != preferences.dayStartHour ||
                    SharedMonitoringState.cachedDayStartMinute != preferences.dayStartMinute
                SharedMonitoringState.cachedDayStartHour = preferences.dayStartHour
                SharedMonitoringState.cachedDayStartMinute = preferences.dayStartMinute
                SharedMonitoringState.excludedFromTrackingPackages = preferences.excludedFromTrackingPackages
                SharedMonitoringState.privatePackages = preferences.privatePackages
                SharedMonitoringState.accessibilityLimitedMode = preferences.accessibilityLimitedMode
                SharedMonitoringState.notificationInterceptionEnabled = preferences.notificationInterceptionEnabled
                SharedMonitoringState.notificationExcludedPackages = preferences.notificationExcludedPackages
                SharedMonitoringState.storeInterceptedNotificationContent = preferences.storeInterceptedNotificationContent
                applyAccessibilityServiceInfo(preferences.accessibilityLimitedMode)
                SharedMonitoringState.updateRestrictedPackages()
                if (trackingPrefsChanged) {
                    com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                    globalUsage.forget()
                }


                updateBedtimeStatus(preferences)
                updatePomodoroStatus(preferences)
            }
        }

        // Add up the day while the screen turns on, so the first app doesn't have to wait for it.
        serviceScope.launch {
            AppStateHolder.isScreenOn.collect { isOn ->
                if (!isOn) return@collect
                try {
                    getTotalGlobalUsageToday()
                    val now = System.currentTimeMillis()
                    appUsage.ensure(today(now), now, hasNumbers = SharedMonitoringState.dailyUsageCache.isNotEmpty())
                } catch (_: Exception) {
                }
            }
        }

        // At every full minute: an app that is open when bedtime starts closes too.
        serviceScope.launch {
            // Remembered here, because the other service may be the first to notice the change.
            var seen: BedtimeClock.Status? = null
            while (true) {
                delay(60_000L - System.currentTimeMillis() % 60_000L + 50L)
                val status = SharedMonitoringState.currentPreferences?.let(BedtimeClock::now) ?: continue
                syncBedtime()
                if (seen != null && status != seen) withContext(Dispatchers.Main) { overlayManager.hideNightScreen() }
                if (status != seen && AppStateHolder.isScreenOn.value) checkAgain()
                seen = status
            }
        }

        serviceScope.launch {
            packageChangeFlow.collect { packageName ->
                try {
                    handlePackageChange(packageName)
                } catch (e: Exception) {
                }
            }
        }

        serviceScope.launch {
            delay(200)
            val pkg = queryCurrentForegroundApp()
            if (pkg != null && pkg != packageName && lastForegroundApp == null &&
                !SharedMonitoringState.isPrivatePackage(pkg)
            ) {
                if (SharedMonitoringState.isFinancialApp(pkg)) {
                    return@launch
                }
                lastForegroundApp = pkg
                AppStateHolder.foregroundApp.value = pkg
                packageChangeFlow.tryEmit(pkg)
            }
            if (lastForegroundApp == null && !SharedMonitoringState.accessibilityLimitedMode) {
                val windowPkg = withContext(Dispatchers.Main) {
                    rootInActiveWindow?.packageName?.toString()
                }
                if (windowPkg != null && windowPkg != packageName &&
                    !SharedMonitoringState.isPrivatePackage(windowPkg) &&
                    !shouldBypassBlocking(windowPkg)
                ) {
                    if (SharedMonitoringState.isFinancialApp(windowPkg)) {
                        return@launch
                    }
                    lastForegroundApp = windowPkg
                    AppStateHolder.foregroundApp.value = windowPkg
                    packageChangeFlow.tryEmit(windowPkg)
                }
            }
        }

        startEventDrivenMonitoring()
    }

    @Volatile
    private var appliedLimitedMode: Boolean? = null
    private fun applyAccessibilityServiceInfo(limited: Boolean) {
        if (appliedLimitedMode == limited) return
        appliedLimitedMode = limited
        val info = android.accessibilityservice.AccessibilityServiceInfo().apply {
            if (limited) {
                flags = 0
                eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            } else {
                flags = android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                        android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
                // Only app switches. Zenith never asks for screen content, typed text or scrolling.
                eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            }
            feedbackType = android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_GENERIC
            // Every app switch at once: waiting to bundle them only delays the block screen.
            notificationTimeout = 0
        }
        setServiceInfo(info)
    }

    private val floatingVideo by lazy {
        FloatingVideo(
            service = this,
            isClosed = { app ->
                val hasMinutes = System.currentTimeMillis() < (allowedApps[app] ?: 0L)
                // Bedtime, a Pomodoro and the daily target end the minutes too, but wind down gives them itself.
                if (hasMinutes && SharedMonitoringState.isWindDownActive && !SharedMonitoringState.isBedtimeActive) SharedMonitoringState.isClosedByPomodoro(app)
                else isBlockingCandidate(app)
            },
            openApp = { app -> packageManager.getLaunchIntentForPackage(app)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        )
    }

    /** Whether something plays is a cheap question, so the windows are only looked at when something can be heard, or right after "Close". */
    private suspend fun closeFloatingVideo(isJustClosed: Boolean = false) {
        if (SharedMonitoringState.accessibilityLimitedMode) return
        val audio = getSystemService(android.media.AudioManager::class.java) ?: return
        // The small window of a call stays.
        if (audio.mode == android.media.AudioManager.MODE_IN_CALL || audio.mode == android.media.AudioManager.MODE_IN_COMMUNICATION) return
        if (!isJustClosed && !audio.isMusicActive) return
        withContext(Dispatchers.Main) {
            val app = floatingVideo.closeBlocked() ?: return@withContext
            android.widget.Toast.makeText(this@ZenithService, "${overlayActionHandler.getAppName(app)} is closed right now", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun watchFloatingVideos() {
        serviceScope.launch {
            while (true) {
                delay(if (AppStateHolder.isScreenOn.value) 2_000L else 15_000L)
                if (AppStateHolder.isScreenOn.value) try { closeFloatingVideo() } catch (_: Exception) {}
            }
        }
    }

    private fun startEventDrivenMonitoring() {
        watchFloatingVideos()
        monitoringJob = serviceScope.launch {
            while (true) {
                if (!AppStateHolder.isScreenOn.value) {
                    foregroundTracker.reset()
                    delay(30_000L)
                    continue
                }
                val cfgDelay = try {
                    SharedMonitoringState.performanceConfig.a11yActiveDelay
                } catch (_: Exception) { 2_500L }
                delay(cfgDelay.coerceIn(2_500L, 15_000L))
                try {
                    val realPkg = resolveCurrentForegroundApp()
                    if (realPkg != null && SharedMonitoringState.isPrivatePackage(realPkg)) {
                        lastForegroundApp = realPkg
                        AppStateHolder.foregroundApp.value = realPkg
                        overlayManager.hideOverlay(recordCooldown = false)
                        continue
                    }
                    if (realPkg != null && realPkg != lastForegroundApp && !InterceptOverlayManager.isSystemUiPackage(realPkg) && !isKeyboardApp(realPkg)) {
                        OverlayLogBuffer.d("Monitor", "Stale detection: $lastForegroundApp -> $realPkg")
                        lastForegroundApp = realPkg
                        AppStateHolder.foregroundApp.value = realPkg
                        packageChangeFlow.tryEmit(realPkg)
                    }

                    val currentPkg = lastForegroundApp
                    if (currentPkg != null) {
                        if (!shouldBypassBlocking(currentPkg) && !InterceptOverlayManager.isShowing) {
                            OverlayLogBuffer.d("Monitor", "Session check for: $currentPkg (stale may cause duplicate)")
                            val shield = currentShieldCache?.takeIf { it.packageName == currentPkg }
                                ?: SharedMonitoringState.allShieldsCache[currentPkg]
                            currentShieldCache = shield
                            try {
                                checkAndHandleSessionExpiry(currentPkg, shield)
                                if (!InterceptOverlayManager.isShowing) {
                                    checkBlockingInstant(currentPkg, shield)
                                }
                            } catch (_: Exception) {}
                        }
                    }
                    SharedMonitoringState.performPeriodicCleanup()
                } catch (_: Exception) {}
            }
        }
    }

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private val lastA11yPackageTime = java.util.concurrent.ConcurrentHashMap<String, Long>()

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        lastEventTime = System.currentTimeMillis()
        if (!AppStateHolder.isScreenOn.value && !AppStateHolder.refreshInteractiveState(this)) return

        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName) return
        if (SharedMonitoringState.isPrivatePackage(packageName)) {
            lastForegroundApp = packageName
            AppStateHolder.foregroundApp.value = packageName
            overlayManager.hideOverlay(recordCooldown = false)
            return
        }


        val className = event.className?.toString() ?: ""
        if (className.contains("Toast") || className.contains("Notification") || className.contains("Tooltip")) {
            return
        }

        if (isKeyboardApp(packageName)) return

        if (SharedMonitoringState.isFinancialApp(packageName)) return

        handleWindowStateChanged(packageName, event)
    }

    private fun handleWindowStateChanged(packageName: String, event: AccessibilityEvent) {
        val now = System.currentTimeMillis()

        val lastPkgTime = lastA11yPackageTime[packageName] ?: 0L
        if (packageName == lastForegroundApp && now - lastPkgTime < 150) return
        if (lastA11yPackageTime.size > 500) lastA11yPackageTime.clear()
        lastA11yPackageTime[packageName] = now

        if (packageName !in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES && !isKeyboardApp(packageName)) {
            lastForegroundApp = packageName
        }
        AppStateHolder.foregroundApp.value = packageName

        val isLauncher = isHomeLauncherPackage(packageName)
        if (!isLauncher && !InterceptOverlayManager.isSystemUiPackage(packageName) && !isKeyboardApp(packageName)) {
            bypassRecheckJob?.cancel()
            // The same app again: then its look goes on, whether it is really back or only closing late.
            if (packageName != swipedAway) afterSwipeJob?.cancel()
            overlayManager.cancelPendingLauncherHide()
        }

        // Before anything else looks at windows: that takes time while the app is closing.
        if (isLauncher) hideForHome(packageName)

        val isRealPage = activityWindows.isActivity(packageName, event.className?.toString().orEmpty())
        if (isRealPage) {
            openedApp = packageName
            openedAt = now
        }
        if (!InterceptOverlayManager.isSystemUiPackage(packageName) && !isKeyboardApp(packageName)) JustClosed.onInFront(packageName, isRealPage)

        serviceScope.launch(Dispatchers.Main) {
            if (!isLauncher && lastForegroundApp == packageName) {
                overlayManager.checkAndHide(
                    newPackage = packageName,
                    isTargetStillVisible = { target -> isTargetCurrentlyVisibleOnMain(target) }
                )
            }
            packageChangeFlow.tryEmit(packageName)
        }
    }

    private suspend fun handlePackageChange(currentApp: String) {
        syncBedtime()
        OverlayLogBuffer.d("Zenith_HPC", "handlePackageChange: $currentApp (lfga=$lastForegroundApp, isShowing=${InterceptOverlayManager.isShowing})")
        val isNoise = InterceptOverlayManager.isSystemUiPackage(currentApp) ||
            isKeyboardApp(currentApp) || currentApp == packageName
        if (!isNoise) {
            ShieldLatencyTracker.onDetected(currentApp, "a11y")
        }
        if (SharedMonitoringState.isPrivatePackage(currentApp)) return
        // Its own page just opened and nothing came after it: no need to ask the app, which may still be starting.
        val isSurelyInFront = currentApp == openedApp && currentApp == lastForegroundApp &&
            System.currentTimeMillis() - openedAt < 1_000L && !shouldBypassBlocking(currentApp)
        val visiblePkgs = if (isSurelyInFront) emptyList() else getVisibleApplicationPackages()
        val actualPkg = if (isSurelyInFront || SharedMonitoringState.accessibilityLimitedMode) {
            null
        } else {
            withContext(Dispatchers.Main) {
                rootInActiveWindow?.packageName?.toString()
            }
        }
        val currentVisibleAsBlocked = currentApp in visiblePkgs && isBlockingCandidate(currentApp)
        if (!currentVisibleAsBlocked &&
            actualPkg != null && actualPkg != currentApp && actualPkg != packageName &&
            !InterceptOverlayManager.isSystemUiPackage(actualPkg) && !isKeyboardApp(actualPkg)
        ) {
            val resolvedPkg = MultiWindowPackageResolver.selectBlockingCandidate(
                focusedPackage = actualPkg,
                visiblePackages = visiblePkgs,
                isBlockingCandidate = ::isBlockingCandidate
            ) ?: actualPkg
            OverlayLogBuffer.d("Zenith_HPC", "EARLY RETURN: pkg mismatch (actual=$actualPkg, resolved=$resolvedPkg, current=$currentApp)")
            lastForegroundApp = resolvedPkg
            AppStateHolder.foregroundApp.value = resolvedPkg
            if (!InterceptOverlayManager.isShowing && !shouldBypassBlocking(resolvedPkg)) {
                packageChangeFlow.tryEmit(resolvedPkg)
            }
            return
        }
        // Another page of the closed app changes nothing. The home screen does: then the block screen has to go.
        if (currentApp == lastForegroundApp && InterceptOverlayManager.isShowing && !isHomeLauncherPackage(currentApp)) return

        if (shouldBypassBlocking(currentApp)) {
            if (InterceptOverlayManager.isShowing && (InterceptOverlayManager.isSystemUiPackage(currentApp) || isKeyboardApp(currentApp))) {
                return
            }

            val multiWindowBlocked = MultiWindowPackageResolver.selectBlockingCandidate(
                focusedPackage = null,
                visiblePackages = visiblePkgs,
                isBlockingCandidate = ::isBlockingCandidate
            )
            // On the way home the closed app is still seen for a moment. That is no split screen.
            val isOnlyClosing = isHomeLauncherPackage(currentApp) && InterceptOverlayManager.isShowing && multiWindowBlocked == InterceptOverlayManager.currentPackage
            if (multiWindowBlocked != null && multiWindowBlocked != currentApp && !isOnlyClosing && !JustClosed.isClosing(multiWindowBlocked) && !shouldBypassBlocking(multiWindowBlocked)) {
                OverlayLogBuffer.d("Zenith_HPC", "Multi-window blocked app still visible alongside $currentApp: $multiWindowBlocked")
                bypassRecheckJob?.cancel()
                overlayManager.cancelPendingLauncherHide()
                lastForegroundApp = multiWindowBlocked
                AppStateHolder.foregroundApp.value = multiWindowBlocked
                val multiShield = SharedMonitoringState.allShieldsCache[multiWindowBlocked]
                currentShieldCache = multiShield
                checkAndHandleSessionExpiry(multiWindowBlocked, multiShield)
                checkBlockingInstant(multiWindowBlocked, multiShield)
                return
            }

            val isLauncher = isHomeLauncherPackage(currentApp)

            currentShieldCache = null
            val bypassedPkg = currentApp
            if (isLauncher) {
                hideForHome(bypassedPkg)
            } else {
                serviceScope.launch(Dispatchers.Main) {
                    if (lastForegroundApp == bypassedPkg) {
                        overlayManager.hideOverlay(recordCooldown = false)
                    }
                }
            }
            scheduleBypassRecheck(bypassedPkg)
            return
        }

        bypassRecheckJob?.cancel()
        overlayManager.cancelPendingLauncherHide()
        OverlayLogBuffer.d("Zenith_HPC", "Non-bypass: $currentApp -> checking blocking")
        lastForegroundApp = currentApp

        val shield = SharedMonitoringState.allShieldsCache[currentApp]
        currentShieldCache = shield

        checkAndHandleSessionExpiry(currentApp, shield)
        checkBlockingInstant(currentApp, shield)
    }

    private suspend fun checkAndHandleSessionExpiry(currentPkg: String, shield: ShieldEntity?) {
        val currentTime = System.currentTimeMillis()
        if (InterceptOverlayManager.isShowing || isOverlayCheckInProgress || shouldBypassBlocking(currentPkg)) return
        val isExpired: Boolean
        synchronized(allowedApps) {
            val allowedUntil = allowedApps[currentPkg]
            isExpired = allowedUntil != null && allowedUntil != 0L && currentTime > allowedUntil
        }
        if (isExpired) {
            if (!InterceptOverlayManager.isShowing && !checkSchedules(currentPkg)) checkIfAppIsShielded(currentPkg)
        } else {
            val s = shield ?: SharedMonitoringState.allShieldsCache[currentPkg]
            if (s != null && !isPaused(s)) {
                val limitMs = s.timeLimitMinutes * 60 * 1000L
                if (limitMs > 0) {
                    val totalUsage = getTotalUsageToday(currentPkg)
                    if (totalUsage >= limitMs) {
                        val allowedUntil = allowedApps[currentPkg]
                        if (allowedUntil == null || allowedUntil == 0L || currentTime > allowedUntil) {
                            if (!InterceptOverlayManager.isShowing && !checkSchedules(currentPkg)) checkIfAppIsShielded(currentPkg)
                        }
                    }
                }
            } else if (s == null) {
                val prefs = SharedMonitoringState.currentPreferences
                if (SharedMonitoringState.isBlacklisted(currentPkg)) {
                    val allowedUntil = allowedApps[currentPkg]
                    if ((allowedUntil == null || allowedUntil == 0L || currentTime > allowedUntil) && !InterceptOverlayManager.isShowing) {
                        if (!checkSchedules(currentPkg)) {
                            checkIfAppIsShielded(currentPkg)
                        }
                    }
                }
            }
        }
    }

    private suspend fun checkBlockingInstant(currentApp: String, shield: ShieldEntity?) {
        if (shouldBypassBlocking(currentApp)) return

        val currentTime = System.currentTimeMillis()
        val isAppPaused = shield != null && isPaused(shield)
        val allowedUntil = allowedApps[currentApp] ?: 0L
        val isBedtimeBlocking = SharedMonitoringState.isBedtimeActive || (SharedMonitoringState.isWindDownActive && (SharedMonitoringState.currentPreferences?.bedtimeWindDownEnabled == true))
        val canCloseDuringMinutes = SharedMonitoringState.canCloseDuringMinutes(currentApp)
        val shouldCheckAppSchedules = ((isBedtimeBlocking && currentApp !in SharedMonitoringState.bedtimeWhitelistedPackages) || SharedMonitoringState.isPomodoroActive || canCloseDuringMinutes || currentTime > allowedUntil)

        // Group/scheduled blocking always takes priority over individual app blocking
        if (!shouldCheckAppSchedules || isOverlayCheckInProgress) return
        if ((!InterceptOverlayManager.isShowing || !InterceptOverlayManager.isScheduleOverlayShowing) && checkSchedules(currentApp)) return

        if (!isAppPaused && !InterceptOverlayManager.isShowing && currentTime > allowedUntil &&
            (shield != null || SharedMonitoringState.isBlacklisted(currentApp))
        ) {
            checkIfAppIsShielded(currentApp)
        }
    }

    private fun updateUsageTime(packageName: String, startTime: Long, baseUsage: Long, shield: ShieldEntity?) {
        if (shield == null) return
        val currentTime = System.currentTimeMillis()

        val sessionElapsed = currentTime - startTime
        val currentTotalUsage = baseUsage + sessionElapsed
        cachedTotalUsage = currentTotalUsage

        if (currentTime - lastUsageFetchTime > SharedMonitoringState.performanceConfig.usageStatsCacheMs) {
            cachedTotalUsage = getTotalUsageToday(packageName)
            lastUsageFetchTime = currentTime
        }

        val limitMillis = shield.timeLimitMinutes * 60 * 1000L
        val remainingMillis = (limitMillis - cachedTotalUsage).coerceAtLeast(0L)

        val cfg = SharedMonitoringState.performanceConfig
        val timeSinceLastUsed = currentTime - shield.lastUsedTimestamp
        val isNearLimit = remainingMillis < 60000
        val shouldUpdateDB = timeSinceLastUsed > cfg.shieldDbWriteMs || (isNearLimit && timeSinceLastUsed > cfg.shieldDbWriteNearMs)

        if (shouldUpdateDB) {
            val updatedShield = shield.copy(
                remainingTimeMillis = remainingMillis,
                lastUsedTimestamp = currentTime,
            )
            serviceScope.launch {
                try {
                    val exists = shieldRepository.getShieldByPackageName(updatedShield.packageName)
                    if (exists != null) {
                        shieldRepository.updateShield(updatedShield)
                    } else {
                        if (lastForegroundApp == updatedShield.packageName) {
                            currentShieldCache = null
                        }
                    }
                } catch (e: Exception) {
                }
            }
            if (currentShieldCache?.packageName == packageName) {
                currentShieldCache = updatedShield
            }

        }
    }

    private suspend fun checkIfAppIsShielded(targetPackageName: String) {
        if (isOverlayCheckInProgress) {
            ShieldLatencyTracker.onCheckSkipped(targetPackageName, "check-in-progress")
            return
        }
        isOverlayCheckInProgress = true
        try {
            if (SharedMonitoringState.isBlockingExempt(targetPackageName)) return

            if (targetPackageName != lastForegroundApp) {
                val visiblePkgs = getVisibleApplicationPackages()
                val actualPkg = if (SharedMonitoringState.accessibilityLimitedMode) {
                    null
                } else {
                    withContext(Dispatchers.Main) {
                        rootInActiveWindow?.packageName?.toString()
                    }
                }
                if (targetPackageName != actualPkg && targetPackageName !in visiblePkgs) return
            }

            if (JustClosed.isClosing(targetPackageName)) return
            val shield = SharedMonitoringState.allShieldsCache[targetPackageName]
                ?: currentShieldCache?.takeIf { it.packageName == targetPackageName }
            if (shield != null && !overlayActionHandler.appliesNow(shield)) return
            val activeAllowedUntil = allowedApps[targetPackageName] ?: 0L
            if (System.currentTimeMillis() < activeAllowedUntil) return

            val prefs = SharedMonitoringState.currentPreferences ?: return
            val isBlockListApp = shield == null && SharedMonitoringState.isBlacklisted(targetPackageName)
            val appName = shield?.appName ?: overlayActionHandler.getAppName(targetPackageName)
            val effectiveShield = if (isBlockListApp) overlayActionHandler.getBlockListShield(targetPackageName, appName) else shield

            if (effectiveShield != null && (!InterceptOverlayManager.isShowing || InterceptOverlayManager.currentPackage != targetPackageName)) {
                val totalUsageToday = getTotalUsageToday(targetPackageName)
                val totalGlobalUsageToday = getTotalGlobalUsageToday()

                OverlayLogBuffer.d("Zenith_HPC", "SHOWING overlay for: $targetPackageName (shield=${effectiveShield?.type})")
                ShieldLatencyTracker.onShowRequested(targetPackageName, "shield")
                overlayActionHandler.showShieldOverlay(
                    targetPackageName = targetPackageName,
                    shield = effectiveShield,
                    isBlockListApp = isBlockListApp,
                    totalUsageToday = totalUsageToday,
                    totalGlobalUsageToday = totalGlobalUsageToday,
                    updateShieldCache = { updated -> currentShieldCache = updated },
                )
            }
        } finally {
            isOverlayCheckInProgress = false
        }
    }

    private fun refreshLauncherCache() {
        try {
            val snapshot = com.etrisad.zenith.util.UsagePackageFilter.getSnapshot(this)
            if (snapshot.isReady) {
                SharedMonitoringState.launcherAppsCache = snapshot.launcherApps
                SharedMonitoringState.launcherPackages = snapshot.homePackages
                SharedMonitoringState.defaultLauncherPackage = snapshot.defaultLauncherPackage
                SharedMonitoringState.lastLauncherAppsRefreshTime = System.currentTimeMillis()
            }
        } catch (_: Exception) {}
    }

    private fun today(now: Long): String = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(
        now, SharedMonitoringState.cachedDayStartHour, SharedMonitoringState.cachedDayStartMinute
    )

    /** Newer numbers can mean that a limit is reached after all, so look at the app in front again. */
    private fun checkAgain() {
        if (!InterceptOverlayManager.isShowing) lastForegroundApp?.let { packageChangeFlow.tryEmit(it) }
    }

    private fun getTotalGlobalUsageToday(): Long {
        val now = System.currentTimeMillis()
        globalUsage.ensure(today(now), now, onFresh = ::checkAgain)
        return cachedTotalGlobalUsage
    }

    private fun loadGlobalUsage() {
        val currentTime = System.currentTimeMillis()
        val snapshot = com.etrisad.zenith.util.UsagePackageFilter.getSnapshot(this)
        if (snapshot.isReady) {
            SharedMonitoringState.launcherAppsCache = snapshot.launcherApps
            SharedMonitoringState.launcherPackages = snapshot.homePackages
            SharedMonitoringState.defaultLauncherPackage = snapshot.defaultLauncherPackage
            SharedMonitoringState.lastLauncherAppsRefreshTime = currentTime
        }
        val excludePackages = com.etrisad.zenith.util.UsagePackageFilter.buildExcludedPackages(
            context = this,
            excludedFromTracking = SharedMonitoringState.excludedFromTrackingPackages,
            privatePackages = SharedMonitoringState.privatePackages,
            snapshot = snapshot
        )

        val detailedUsage = com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(
            usageStatsManager,
            dayStartHour = SharedMonitoringState.cachedDayStartHour,
            dayStartMinute = SharedMonitoringState.cachedDayStartMinute
        )
        var totalToday = 0L
        detailedUsage.appUsageMap.forEach { (pkg, time) ->
            if (time > 0L && com.etrisad.zenith.util.UsagePackageFilter.isTrackableUserApp(this, pkg, excludePackages, snapshot)) {
                totalToday += time
            }
        }

        val elapsedToday = (currentTime - SharedMonitoringState.getStartOfDay()).coerceAtLeast(0L)
        val globalCap = elapsedToday
        cachedTotalGlobalUsage = totalToday.coerceAtMost(globalCap)
    }

    private fun getTotalUsageToday(packageName: String): Long {
        val saved = SharedMonitoringState.lastKnownPackageUsage[packageName]
        if (saved != null && saved > 0L) return saved
        val systemNow = getSystemUsageToday(packageName)
        val shield = SharedMonitoringState.allShieldsCache[packageName]
        if (shield != null && shield.limitPeriod == LimitPeriod.WEEKLY) {
            val now = System.currentTimeMillis()
            if (now - (periodUsageFetchTime[packageName] ?: 0L) > 60_000L) {
                periodUsageFetchTime[packageName] = now
                serviceScope.launch {
                try {
                    val loaded = shieldRepository.getWeeklyUsageLive(packageName, systemNow)
                    if (loaded > 0) periodUsageCache[packageName] = loaded
                } catch (_: Exception) { }
                }
            }
            return maxOf(periodUsageCache[packageName] ?: 0L, systemNow)
        }

        val now = System.currentTimeMillis()
        appUsage.ensure(today(now), now, hasNumbers = SharedMonitoringState.dailyUsageCache.isNotEmpty(), onFresh = ::checkAgain)
        return SharedMonitoringState.dailyUsageCache[packageName] ?: 0L
    }

    private fun loadAppUsage() {
        val now = System.currentTimeMillis()
        val soFar = now - SharedMonitoringState.getStartOfDay()
        val used = com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(
            usageStatsManager, dayStartHour = SharedMonitoringState.cachedDayStartHour, dayStartMinute = SharedMonitoringState.cachedDayStartMinute
        ).appUsageMap.mapValues { (_, time) -> time.coerceAtMost(soFar) }.filterValues { it > 0 }
        // Never empty in between: another thread may be reading.
        SharedMonitoringState.dailyUsageCache.putAll(used)
        SharedMonitoringState.dailyUsageCache.keys.retainAll(used.keys)
        SharedMonitoringState.lastDailyUsageFetchTime = now
    }

    private fun getSystemUsageToday(packageName: String): Long {
        return SharedMonitoringState.dailyUsageCache[packageName] ?: 0L
    }

    private fun isHomeLauncherPackage(pkg: String): Boolean = SharedMonitoringState.isHomeScreen(pkg)

    private fun hideForHome(launcher: String) {
        if (!InterceptOverlayManager.isShowing) return
        val blocked = InterceptOverlayManager.currentPackage ?: return
        val since = System.currentTimeMillis()
        overlayManager.scheduleHideForLauncher(
            shouldStillHide = { isStillOnLauncher(since) },
            onStillBlocked = { blockedPkg ->
                lastForegroundApp = blockedPkg
                AppStateHolder.foregroundApp.value = blockedPkg
            },
            recordCooldown = true,
            onHidden = { lookAfterSwipe(blocked) }
        )
    }

    /** The closing app still looks visible for a moment, so nothing may show its block screen again over the home screen. But a swipe can also go back into the app. */
    private fun lookAfterSwipe(blockedPackage: String) {
        afterSwipeJob?.cancel()
        swipedAway = blockedPackage
        afterSwipeJob = serviceScope.launch {
            // Often at first. Later for a swipe that is held for long: half a minute, unless another app opens before.
            repeat(70) { round ->
                delay(if (round < 10) 200L else 500L)
                if (!AppStateHolder.isScreenOn.value || InterceptOverlayManager.isShowing) return@launch
                // Only the usage events count here: after a swipe back they name the app again.
                if (queryCurrentForegroundApp() == blockedPackage) {
                    JustClosed.forget()
                    lastForegroundApp = blockedPackage
                    AppStateHolder.foregroundApp.value = blockedPackage
                    packageChangeFlow.tryEmit(blockedPackage)
                    return@launch
                }
            }
        }
        // One that floats is still there after two seconds.
        schedulePostCloseMultiWindowRecheck(blockedPackage)
    }

    private var swipeHomeJob: kotlinx.coroutines.Job? = null
    private var afterSwipeJob: kotlinx.coroutines.Job? = null
    private var swipedAway: String? = null

    /**
     * Android tells the service about the home screen only when its animation is over. The usage events know it earlier,
     * so they are asked while a block screen stands there.
     */
    fun watchForHome(blockedPackage: String) {
        swipeHomeJob?.cancel()
        swipeHomeJob = serviceScope.launch {
            // First the app has to be seen in front: right after it opened, the events still end with the home screen it was opened from.
            var wasInFront = false
            while (InterceptOverlayManager.isShowing && InterceptOverlayManager.currentPackage == blockedPackage) {
                val front = queryCurrentForegroundApp()
                if (front == blockedPackage) wasInFront = true
                else if (wasInFront && front != null && isHomeLauncherPackage(front)) hideForHome(front)
                delay(if (AppStateHolder.isScreenOn.value) 120L else 1_000L)
            }
        }
    }

    /**
     * The usage events know who opened last, the active window who really has the screen: in a swipe that is not over yet that is still the app.
     * That the closing app looks visible for a second longer doesn't count. That second was felt after every swipe.
     */
    private suspend fun isStillOnLauncher(since: Long): Boolean {
        if (!AppStateHolder.isScreenOn.value) return false
        val opened = queryCurrentForegroundApp()
        if (opened != null && opened != packageName && !isHomeLauncherPackage(opened)) return false
        if (SharedMonitoringState.accessibilityLimitedMode || System.currentTimeMillis() - since > SWIPE_MS) return true
        val active = withContext(Dispatchers.Main) { rootInActiveWindow?.packageName?.toString() } ?: return true
        return active == packageName || InterceptOverlayManager.isSystemUiPackage(active) || isKeyboardApp(active) || isHomeLauncherPackage(active)
    }

    private fun getVisibleApplicationPackagesOnMain(): List<String> {
        if (SharedMonitoringState.accessibilityLimitedMode) return emptyList()
        val allWindows = try {
            this.windows
        } catch (_: Exception) {
            null
        } ?: return emptyList()

        val rect = android.graphics.Rect()
        val entries = ArrayList<Pair<Int, String>>(allWindows.size)
        for (window in allWindows) {
            if (window.type != android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION) continue
            try {
                window.getBoundsInScreen(rect)
                if (rect.isEmpty || rect.width() <= 0 || rect.height() <= 0) continue
            } catch (_: Exception) {
                continue
            }
            val root = try {
                window.root
            } catch (_: Exception) {
                null
            } ?: continue
            val pkg = try {
                root.packageName?.toString()
            } finally {
                try {
                    @Suppress("DEPRECATION")
                    root.recycle()
                } catch (_: Exception) {}
            }
            if (pkg.isNullOrEmpty() || pkg == packageName ||
                InterceptOverlayManager.isSystemUiPackage(pkg) || isKeyboardApp(pkg)
            ) {
                continue
            }
            val priority = (if (window.isFocused || window.isActive) 1_000_000 else 0) + window.layer
            entries.add(priority to pkg)
        }
        entries.sortByDescending { it.first }
        val result = LinkedHashSet<String>(entries.size)
        for ((_, pkg) in entries) {
            result.add(pkg)
        }
        return result.toList()
    }

    private suspend fun getVisibleApplicationPackages(): List<String> {
        if (SharedMonitoringState.accessibilityLimitedMode) return emptyList()
        return withContext(Dispatchers.Main) {
            getVisibleApplicationPackagesOnMain()
        }
    }

    private fun isTargetCurrentlyVisibleOnMain(targetPackage: String): Boolean {
        val visiblePkgs = getVisibleApplicationPackagesOnMain()
        val fallbackPkgs = if (visiblePkgs.isEmpty()) foregroundTracker.activePackages() else visiblePkgs
        return targetPackage in fallbackPkgs
    }

    private fun isBlockingCandidate(pkg: String): Boolean {
        if (pkg.isEmpty() || pkg == packageName) return false
        val now = System.currentTimeMillis()
        val today: Int
        val minuteOfDay: Int
        synchronized(reusableCalendar) {
            reusableCalendar.timeInMillis = now
            today = reusableCalendar.get(Calendar.DAY_OF_WEEK)
            minuteOfDay = reusableCalendar.get(Calendar.HOUR_OF_DAY) * 60 + reusableCalendar.get(Calendar.MINUTE)
        }
        if (shouldBypassBlocking(pkg)) return false
        val allowedUntil = allowedApps[pkg] ?: 0L
        val prefs = SharedMonitoringState.currentPreferences

        val isBedtimeBlocking = SharedMonitoringState.isBedtimeActive ||
            (SharedMonitoringState.isWindDownActive && prefs?.bedtimeWindDownEnabled == true)
        if (isBedtimeBlocking && pkg !in SharedMonitoringState.bedtimeWhitelistedPackages) return true

        if (SharedMonitoringState.isClosedByPomodoro(pkg)) return true

        if (prefs != null && prefs.blockAppsOnTargetReached && prefs.screenTimeTargetMinutes > 0 &&
            pkg !in SharedMonitoringState.excludedFromTrackingPackages &&
            getTotalGlobalUsageToday() >= prefs.screenTimeTargetMinutes * 60_000L
        ) {
            return true
        }
        if (overlayActionHandler.usedUpGroup(pkg) != null) return true

        if (now < allowedUntil) return false

        if (MultiWindowPackageResolver.isAnyParsedScheduleActiveFor(
                packageName = pkg,
                schedules = SharedMonitoringState.parsedSchedulesCache,
                dayOfWeek = today,
                minuteOfDay = minuteOfDay
            )
        ) {
            return true
        }

        val shield = SharedMonitoringState.allShieldsCache[pkg]
        if (shield != null && !isPaused(shield) && today in shield.activeDays) {
            return true

        }

        if (SharedMonitoringState.isBlacklisted(pkg)) {
            return true
        }

        return false
    }

    private suspend fun resolveCurrentForegroundApp(): String? {
        val a11yVisible = getVisibleApplicationPackages()
        val a11yPkg = if (SharedMonitoringState.accessibilityLimitedMode) {
            null
        } else {
            withContext(Dispatchers.Main) {
                rootInActiveWindow?.packageName?.toString()
            }
        }
        val trackedActive = foregroundTracker.queryActivePackages(usageStatsManager)
        val trackedPkg = trackedActive.firstOrNull()
        val focused = if (a11yPkg != null && a11yPkg != packageName &&
            !InterceptOverlayManager.isSystemUiPackage(a11yPkg) && !isKeyboardApp(a11yPkg)
        ) {
            a11yPkg
        } else {
            trackedPkg
        }
        val combinedVisible = LinkedHashSet<String>(a11yVisible.size + trackedActive.size).apply {
            addAll(a11yVisible)
            addAll(trackedActive)
        }.toList()
        return MultiWindowPackageResolver.selectBlockingCandidate(
            focusedPackage = focused,
            visiblePackages = combinedVisible,
            isBlockingCandidate = ::isBlockingCandidate
        )
    }

    private fun scheduleBypassRecheck(bypassedPkg: String) {
        bypassRecheckJob?.cancel()
        bypassRecheckJob = serviceScope.launch {
            for (delayMs in longArrayOf(350L, 600L)) {
                delay(delayMs)
                if (!AppStateHolder.isScreenOn.value || InterceptOverlayManager.isShowing) {
                    return@launch
                }
                val actualPkg = resolveCurrentForegroundApp() ?: continue
                if (JustClosed.isClosing(actualPkg)) continue
                if (actualPkg != packageName && actualPkg != bypassedPkg &&
                    !isHomeLauncherPackage(actualPkg) && !shouldBypassBlocking(actualPkg)
                ) {
                    lastForegroundApp = actualPkg
                    AppStateHolder.foregroundApp.value = actualPkg
                    packageChangeFlow.tryEmit(actualPkg)
                    return@launch
                }
            }
        }
    }

    private fun queryCurrentForegroundApp(): String? {
        return foregroundTracker.query(usageStatsManager)
    }

    /** With the curtain up the video has stopped already. */
    private fun mayFloatOn(): Boolean = !MediaCurtain.isUp && !isSplitScreen() && getSystemService(android.media.AudioManager::class.java)?.isMusicActive == true

    /** The home button tells a video that the user leaves, and it goes on in a small floating window. Opening the home screen this way doesn't. */
    private fun leaveQuietly(closedPackage: String?) {
        try {
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION))
        } catch (_: Exception) {
            performGlobalAction(GLOBAL_ACTION_HOME)
            return
        }
        // Some phones refuse it without a word, and the app must not stay open.
        serviceScope.launch {
            delay(600L)
            if (closedPackage != null && !InterceptOverlayManager.isShowing && queryCurrentForegroundApp() == closedPackage) performGlobalAction(GLOBAL_ACTION_HOME)
        }
    }

    private fun goToHomeScreen() {
        val currentPkg = lastForegroundApp
        val closedTarget = JustClosed.current() ?: currentPkg
        if (mayFloatOn()) leaveQuietly(closedTarget) else performGlobalAction(GLOBAL_ACTION_HOME)
        if (closedTarget != null && !isHomeLauncherPackage(closedTarget) && closedTarget != packageName) {
            schedulePostCloseMultiWindowRecheck(closedTarget)
        }
    }

    private fun schedulePostCloseMultiWindowRecheck(closedPackage: String) {
        postCloseRecheckJob?.cancel()
        postCloseRecheckJob = serviceScope.launch {
            delay(900L)
            closeFloatingVideo(isJustClosed = true)
            delay(1_250L)
            if (!AppStateHolder.isScreenOn.value || InterceptOverlayManager.isShowing) {
                return@launch
            }
            // The windows are what can be seen. The usage events keep a closed app for some more seconds, so they only help out.
            val visibleNow = if (SharedMonitoringState.accessibilityLimitedMode) foregroundTracker.queryActivePackages(usageStatsManager) else getVisibleApplicationPackages()
            if (closedPackage in visibleNow && isBlockingCandidate(closedPackage)) {
                OverlayLogBuffer.d("Zenith_HPC", "Floating/multi-window app survived HOME: $closedPackage -> re-blocking")
                JustClosed.forget()
                lastForegroundApp = closedPackage
                AppStateHolder.foregroundApp.value = closedPackage
                packageChangeFlow.tryEmit(closedPackage)
            }
        }
    }

    /** Bedtime starts and ends on time, not when some setting happens to change. */
    private fun syncBedtime(): Boolean {
        val preferences = SharedMonitoringState.currentPreferences ?: return false
        if (!BedtimeClock.hasChanged(preferences)) return false
        updateBedtimeStatus(preferences)
        return true
    }

    private fun updateBedtimeStatus(prefs: UserPreferences) {
        val (active, windDownActive) = BedtimeClock.now(prefs)

        val wasWindDownActive = SharedMonitoringState.isWindDownActive
        if (windDownActive && !wasWindDownActive) {
            SharedMonitoringState.windDownUsedPackages.clear()
            if (prefs.bedtimeNotificationEnabled) {
                sendWindDownNotification()
            }
        }
        // Bedtime has come or was moved: "in 7 minutes" is no longer true.
        if (!windDownActive && wasWindDownActive) notificationManager.cancel(WIND_DOWN_NOTIFICATION_ID)

        SharedMonitoringState.isBedtimeActive = active
        SharedMonitoringState.isWindDownActive = windDownActive
        SharedMonitoringState.isBedtimeBlockingActive = active || (windDownActive && prefs.bedtimeWindDownEnabled)

        updateDndAndWindDown(
            active && prefs.bedtimeDndEnabled,
            (active || windDownActive) && prefs.bedtimeWindDownEnabled
        )
    }

    private fun updatePomodoroStatus(prefs: UserPreferences) {
        PomodoroRunner.restorePause(prefs)
        val now = PomodoroRunner.clock()
        val isActive = prefs.pomodoroEnabled && prefs.pomodoroSessionEndTimestamp > now
        val isBreak = isActive && prefs.pomodoroBreakEndTimestamp > now
        val isPaused = SharedMonitoringState.isPomodoroPaused

        SharedMonitoringState.isPomodoroActive = isActive
        SharedMonitoringState.isPomodoroBlockingActive = isActive && !isPaused && !prefs.pomodoroRelaxedMode
        SharedMonitoringState.isPomodoroRelaxedMode = isActive && prefs.pomodoroRelaxedMode
        SharedMonitoringState.pomodoroSessionEndTimestamp = if (isActive) prefs.pomodoroSessionEndTimestamp else 0L
        SharedMonitoringState.isPomodoroBreakActive = isBreak
        SharedMonitoringState.pomodoroRestUntil = PomodoroRunner.restUntil(prefs.pomodoroBreakEndTimestamp, prefs.pomodoroSessionEndTimestamp, prefs.pomodoroSessionDurationMinutes, now)
        SharedMonitoringState.pomodoroAllowedPackages = prefs.pomodoroAllowedPackages
        SharedMonitoringState.pomodoroBlockAllowedApps = prefs.pomodoroBlockAllowedApps
    }

    private fun createBedtimeNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            if (notificationManager.getNotificationChannel(BEDTIME_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    BEDTIME_CHANNEL_ID, "Bedtime & Wind Down", NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Notifications for bedtime and wind down mode"
                }
                notificationManager.createNotificationChannel(channel)
            }
        }
    }

    private fun sendWindDownNotification() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, BEDTIME_CHANNEL_ID)
            .setContentTitle("Time for Wind Down")
            .setContentText(BedtimeClock.windDownLine(SharedMonitoringState.currentPreferences))
            .setTimeoutAfter(BedtimeClock.minutesUntilBedtime(SharedMonitoringState.currentPreferences) * 60_000L)
            .setSmallIcon(R.drawable.ic_fire_department_outlined)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setGroup("zenith_bedtime")
            .build()

        notificationManager.notify(WIND_DOWN_NOTIFICATION_ID, notification)
    }

    private fun updateDndAndWindDown(dnd: Boolean, windDown: Boolean) {
        DndStateManager.applyBedtimeDnd(this, notificationManager, dnd)
    }

    private fun checkSchedules(packageName: String): Boolean {
        return overlayActionHandler.checkSchedules(packageName)
    }

    private fun isPaused(shield: ShieldEntity): Boolean = !overlayActionHandler.appliesNow(shield)

    private fun isKeyboardApp(packageName: String): Boolean = overlayActionHandler.isKeyboardApp(packageName)

    private fun shouldBypassBlocking(packageName: String): Boolean {
        return overlayActionHandler.shouldBypassBlocking(packageName)
    }

    override fun onKeyEvent(event: android.view.KeyEvent): Boolean {
        if (SharedMonitoringState.accessibilityLimitedMode) return false
        if (event.keyCode == android.view.KeyEvent.KEYCODE_BACK &&
            event.action == android.view.KeyEvent.ACTION_DOWN &&
            InterceptOverlayManager.isShowing
        ) {
            val pkg = InterceptOverlayManager.currentPackage
            JustClosed.onClosed(pkg)
            serviceScope.launch(Dispatchers.Main) {
                overlayManager.hideOverlay(recordCooldown = false)
                goToHomeScreen()
            }
            return true
        }
        return super.onKeyEvent(event)
    }

    override fun onInterrupt() {}

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            currentShieldCache = null
            lastUsageFetchTime = 0L
            usageStatsCache = null
            periodUsageCache.clear()
            SharedMonitoringState.systemAppCache.clear()
            serviceScope.launch {
                try {
                    ZenithDatabase.getDatabase(this@ZenithService).openHelper.writableDatabase.execSQL("PRAGMA shrink_memory")
                } catch (_: Exception) {}
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) {
            instance = null
        }
        isServiceRunning = false
        periodUsageCache.clear()
        bypassRecheckJob?.cancel()
        bypassRecheckJob = null
        postCloseRecheckJob?.cancel()
        postCloseRecheckJob = null
        try {
            overlayManager.hideOverlay(recordCooldown = false)
            overlayManager.destroy()
        } catch (_: Exception) {}
        serviceJob.cancel()
    }
}
