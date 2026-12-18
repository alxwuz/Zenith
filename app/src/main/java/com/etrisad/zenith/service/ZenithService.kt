package com.etrisad.zenith.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.accessibilityservice.AccessibilityService
import android.app.usage.UsageStatsManager
import android.app.usage.UsageEvents
import android.content.Context
import android.content.Intent
import android.app.PendingIntent
import android.app.usage.UsageStats
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationCompat
import java.util.Calendar
import com.etrisad.zenith.R
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.database.OverlayLogBuffer
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.website.WebsiteBlocker
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.data.website.WebsiteStateHolder
import com.etrisad.zenith.ui.components.overlay.ReelsShieldOverlayManager
import com.etrisad.zenith.ui.components.overlay.SessionUsageOverlayManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

class ZenithService : AccessibilityService() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)
    private val packageChangeFlow = MutableSharedFlow<String>(
        replay = 0,
        extraBufferCapacity = 8,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST
    )
    private lateinit var shieldRepository: ShieldRepository
    private lateinit var preferencesRepository: UserPreferencesRepository
    private lateinit var overlayManager: InterceptOverlayManager
    private lateinit var reelsShieldOverlay: ReelsShieldOverlayManager
    private lateinit var reelsShield: ReelsShieldController
    private lateinit var sessionUsageOverlayManager: SessionUsageOverlayManager
    private lateinit var overlayActionHandler: OverlayActionHandler
    private val usageStatsManager by lazy { getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager }
    private val notificationManager by lazy { getSystemService(NotificationManager::class.java) }
    private val ownActivityClasses: Set<String> by lazy {
        try {
            packageManager.getPackageInfo(
                packageName,
                android.content.pm.PackageManager.GET_ACTIVITIES
            ).activities?.mapNotNull { it.name }?.toSet().orEmpty()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private var lastForegroundApp: String? = null
    @Volatile
    private var currentShieldCache: ShieldEntity? = null
    private var lastUsageFetchTime = 0L
    private var cachedTotalUsage = 0L
    private val allowedApps get() = shieldRepository.allowedApps
    @Volatile
    private var usageStatsCache: List<UsageStats>? = null

    private var lastKickTime = 0L
    private var lastKickedPackage: String? = null

    private var monitoringJob: kotlinx.coroutines.Job? = null
    private var deferredRecheckJob: kotlinx.coroutines.Job? = null
    private var bypassCheckRunnable: Runnable? = null
    private var bypassRecheckAttempts = 0
    private var postCloseRecheckJob: kotlinx.coroutines.Job? = null
    private val foregroundTracker = ForegroundAppTracker(
        isLauncherPackage = { pkg -> isHomeLauncherPackage(pkg) },
        isIgnoredPackage = { pkg -> pkg == packageName }
    )
    private val websiteUrlTracker = WebsiteUrlTracker(this)
    private val websiteBlocker = WebsiteBlocker()
    private val redirectShield = RedirectShieldController()
    private var urlPollJob: kotlinx.coroutines.Job? = null
    @Volatile
    private var isOverlayCheckInProgress = false

    private var lastCheckedWebsiteDomain: String? = null
    private var lastWebsiteBlockKey = ""
    private var lastWebsiteBlockAt = 0L

    private var cachedTotalGlobalUsage: Long = 0L
    private var lastGlobalUsageCacheTime: Long = 0L
    @Volatile
    private var cachedWebsiteGlobalUsage: Long = 0L
    @Volatile
    private var lastWebsiteGlobalFetch: Long = 0L
    private val websiteDomainUsageCache = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val websiteDomainFetchTime = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val periodUsageCache = java.util.concurrent.ConcurrentHashMap<String, Long>()

    companion object {
        private const val BYPASS_RECHECK_INTERVAL_MS = 800L
        private const val BYPASS_RECHECK_MAX_ATTEMPTS = 15 // about 12s of waiting for the gesture to end
        var isServiceRunning = false
            set(value) { field = value; AppStateHolder.isAccessibilityServiceRunning.value = value }
        @Volatile
        var lastEventTime = 0L
        private var instance: ZenithService? = null
        const val BEDTIME_CHANNEL_ID = "zenith_bedtime_channel"
        const val WIND_DOWN_NOTIFICATION_ID = 2006
        private const val WEBSITE_BLOCK_COOLDOWN_MS = 2_000L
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
                reelsTrackingWanted = prefs.reelsShieldEnabled && !prefs.accessibilityLimitedMode
                reelsShield.updatePreferences(prefs)
                redirectShield.updatePreferences(prefs)
                applyAccessibilityServiceInfo(prefs.accessibilityLimitedMode)
                SharedMonitoringState.performanceLevel = prefs.performanceLevel
                val initCfg = prefs.buildPerformanceConfig()
                SharedMonitoringState.performanceConfig = initCfg
                com.etrisad.zenith.util.ScreenUsageHelper.updateCacheDuration(initCfg.usageStatsCacheMs)
                SharedMonitoringState.whitelistedPackages = prefs.whitelistedPackages
                SharedMonitoringState.blacklistedPackages = prefs.blacklistedPackages
                SharedMonitoringState.blockingMode = prefs.blockingMode
                SharedMonitoringState.bedtimeWhitelistedPackages = prefs.bedtimeWhitelistedPackages

                shieldRepository.isShieldsLoaded.first { it }
                SharedMonitoringState.allShieldsCache = shieldRepository.allShields.first().associateBy { it.packageName }

                val schedules = shieldRepository.allSchedules.first()
                SharedMonitoringState.setSchedules(schedules)

                SharedMonitoringState.updateRestrictedPackages()
                ModeStatus.cacheTimes(prefs)
                updateBedtimeStatus(prefs)
                updateGracePeriodStatus(prefs)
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

    private var bankingCountSnapshotAt = -1L
    private var bankingCountCached = 0

    /**
     * Installed banking apps, recounted only when the installed-app snapshot changes. This used to
     * probe every known banking package on each monitor tick, flooding the privacy dashboard with
     * package queries and draining battery (#126).
     */
    private fun getBankingAppsCount(): Int {
        val apps = com.etrisad.zenith.util.LauncherAppsRegistry.get(this)
        if (apps.loadedAt != bankingCountSnapshotAt) {
            bankingCountCached = SharedMonitoringState.FINANCIAL_APPS.count { it in apps.launchableApps }
            bankingCountSnapshotAt = apps.loadedAt
        }
        return bankingCountCached
    }

    private fun checkBankingAppsNotification() {
        val currentCount = getBankingAppsCount()
        if (currentCount > 0 && currentCount != SharedMonitoringState.lastBankingAppsCount) {
            showFinancialAppPreventionNotification()
        }
        
        if (currentCount != SharedMonitoringState.lastBankingAppsCount) {
            SharedMonitoringState.lastBankingAppsCount = currentCount
            serviceScope.launch {
                preferencesRepository.setLastBankingAppsCount(currentCount)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        lastEventTime = System.currentTimeMillis()

        applyAccessibilityServiceInfo(SharedMonitoringState.accessibilityLimitedMode)

        isServiceRunning = true

        val app = application as com.etrisad.zenith.ZenithApplication
        shieldRepository = app.shieldRepository
        preferencesRepository = app.userPreferencesRepository
        overlayManager = InterceptOverlayManager(this, preferencesRepository)
        sessionUsageOverlayManager = SessionUsageOverlayManager(this, preferencesRepository)
        reelsShieldOverlay = ReelsShieldOverlayManager(this)
        reelsShield = ReelsShieldController(this, preferencesRepository, reelsShieldOverlay)
        overlayActionHandler = OverlayActionHandler(
            shieldRepository = shieldRepository,
            overlayManager = overlayManager,
            sessionUsageOverlayManager = sessionUsageOverlayManager,
            packageManager = packageManager,
            inputMethodManager = getSystemService(InputMethodManager::class.java),
            contextPkg = packageName,
            scope = serviceScope,
            goToHomeScreen = { goToHomeScreen() },
            quitWebsite = { quitWebsite() },
            getForegroundAppName = { lastForegroundApp },
            recheckShield = { pkg -> serviceScope.launch { checkIfAppIsShielded(pkg) } },
            getTotalUsageToday = { pkg -> getTotalUsageToday(pkg) },
            getTotalGlobalUsageToday = { getTotalGlobalUsageToday() },
            preferencesRepository = preferencesRepository,
        )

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
                SharedMonitoringState.setSchedules(schedules)
            }
        }

        serviceScope.launch {
            preferencesRepository.userPreferencesFlow.collect { preferences ->
                SharedMonitoringState.currentPreferences = preferences
                SharedMonitoringState.performanceLevel = preferences.performanceLevel
                val cfg = preferences.buildPerformanceConfig()
                SharedMonitoringState.performanceConfig = cfg
                com.etrisad.zenith.util.ScreenUsageHelper.updateCacheDuration(cfg.usageStatsCacheMs)
                SharedMonitoringState.whitelistedPackages = preferences.whitelistedPackages
                SharedMonitoringState.blacklistedPackages = preferences.blacklistedPackages
                SharedMonitoringState.blockingMode = preferences.blockingMode
                SharedMonitoringState.bedtimeWhitelistedPackages = preferences.bedtimeWhitelistedPackages
                SharedMonitoringState.excludedFromTrackingPackages = preferences.excludedFromTrackingPackages
                val privateAppsChanged = SharedMonitoringState.privatePackages != preferences.privatePackages
                SharedMonitoringState.privatePackages = preferences.privatePackages
                SharedMonitoringState.accessibilityLimitedMode = preferences.accessibilityLimitedMode
                SharedMonitoringState.notificationInterceptionEnabled = preferences.notificationInterceptionEnabled
                SharedMonitoringState.notificationExcludedPackages = preferences.notificationExcludedPackages
                SharedMonitoringState.storeInterceptedNotificationContent = preferences.storeInterceptedNotificationContent
                reelsTrackingWanted = preferences.reelsShieldEnabled && !preferences.accessibilityLimitedMode
                reelsShield.updatePreferences(preferences)
                websiteBlocker.updatePreferences(preferences)
                redirectShield.updatePreferences(preferences)
                applyAccessibilityServiceInfo(preferences.accessibilityLimitedMode)
                SharedMonitoringState.updateRestrictedPackages()
                if (privateAppsChanged) {
                    com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                }

                val isFirstLoad = SharedMonitoringState.lastBankingAppsCount == -1
                if (isFirstLoad) {
                    SharedMonitoringState.lastBankingAppsCount = preferences.lastBankingAppsCount
                    checkBankingAppsNotification()
                }

                if (preferences.accessibilityActiveNotificationEnabled && isServiceRunning) {
                    showAccessibilityActivePersistentNotification()
                } else {
                    cancelAccessibilityActivePersistentNotification()
                }

                if (preferences.incentiveLockDisableRequestTimestamp > 0) {
                    val now = System.currentTimeMillis()
                    if (now >= preferences.incentiveLockDisableRequestTimestamp + 3600000L) {
                        serviceScope.launch {
                            preferencesRepository.setIncentiveLockEnabled(false)
                            preferencesRepository.setIncentiveLockDisableRequestTimestamp(0L)
                        }
                    }
                }

                ModeStatus.cacheTimes(preferences)

                updateBedtimeStatus(preferences)
                updateGracePeriodStatus(preferences)
                updatePomodoroStatus(preferences)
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
    @Volatile
    private var reelsTrackingWanted: Boolean = false
    @Volatile
    private var appliedReelsTracking: Boolean? = null
    private fun applyAccessibilityServiceInfo(limited: Boolean) {
        val reelsTracking = reelsTrackingWanted && !limited
        if (appliedLimitedMode == limited && appliedReelsTracking == reelsTracking) return
        appliedReelsTracking = reelsTracking
        appliedLimitedMode = limited
        val scrollEvents = if (reelsTracking) {
            AccessibilityEvent.TYPE_VIEW_SCROLLED or AccessibilityEvent.TYPE_VIEW_SELECTED
        } else {
            0
        }
        val info = android.accessibilityservice.AccessibilityServiceInfo().apply {
            if (limited) {
                flags = 0
                eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            } else {
                flags = android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS or
                        android.accessibilityservice.AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
                        android.accessibilityservice.AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                        android.accessibilityservice.AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
                eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                        AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED or
                        AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or scrollEvents
            }
            feedbackType = android.accessibilityservice.AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 100
        }
        setServiceInfo(info)
    }

    private fun startEventDrivenMonitoring() {
        monitoringJob = serviceScope.launch {
            while (true) {
                if (!AppStateHolder.isScreenOn.value) {
                    reelsShield.onScreenOff()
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
                        sessionUsageOverlayManager.pauseAllSessions()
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
                        val isBypass = shouldBypassBlocking(currentPkg)
                        if (isBypass) {
                            if (SharedMonitoringState.launcherPackages.contains(currentPkg) || 
                                SharedMonitoringState.defaultLauncherPackage == currentPkg) {
                                sessionUsageOverlayManager.pauseAllSessions()
                            }
                            sessionUsageOverlayManager.updateForegroundApp(currentPkg)
                            if (!InterceptOverlayManager.isShowing &&
                                WebsiteRepository.isKnownBrowser(currentPkg) &&
                                WebsiteStateHolder.currentWebsiteDomain.value != null
                            ) {
                                try {
                                    checkBlockingInstant(currentPkg, null)
                                } catch (_: Exception) {}
                            }
                        } else if (!InterceptOverlayManager.isShowing) {
                            OverlayLogBuffer.d("Monitor", "Session check for: $currentPkg (stale may cause duplicate)")
                            val shield = currentShieldCache?.takeIf { it.packageName == currentPkg }
                                ?: SharedMonitoringState.allShieldsCache[currentPkg]
                            currentShieldCache = shield
                            sessionUsageOverlayManager.ensureSessionHUDActive(currentPkg)
                            try {
                                checkAndHandleSessionExpiry(currentPkg, shield)
                                enforceShieldIfBypassed(currentPkg)
                            } catch (_: Exception) {}
                        }
                    }
                    SharedMonitoringState.performPeriodicCleanup()
                    checkBankingAppsNotification()
                } catch (_: Exception) {}
            }
        }
    }

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private var lastA11yEventProcessedTime = 0L
    private val lastA11yPackageTime = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val lastBankingNotificationTime = java.util.concurrent.ConcurrentHashMap<String, Long>()

    private var lastContentChangeUrlCheck = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        lastEventTime = System.currentTimeMillis()
        if (!AppStateHolder.isScreenOn.value) return
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SELECTED) {
            reelsShield.handleViewSelectedEvent(event)
            return
        }

        val now = System.currentTimeMillis()
        val isWindowState = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        val isScrollEvent = event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED
        if (!isWindowState && !isScrollEvent && now - lastA11yEventProcessedTime < 40) return
        if (!isScrollEvent) lastA11yEventProcessedTime = now

        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName) {
            val ownActivityClass = event.className?.toString().orEmpty()
            val isOwnActivityWindow = ownActivityClass in ownActivityClasses ||
                (ownActivityClasses.isEmpty() && ownActivityClass.endsWith("Activity"))
            if (isWindowState && isOwnActivityWindow) {
                reelsShield.onForegroundChanged(packageName)
            }
            return
        }
        if (isScrollEvent) {
            reelsShield.handleScriptEvent(event)
            reelsShield.handleScrollEvent(event)
            return
        }
        if (SharedMonitoringState.isPrivatePackage(packageName)) {
            lastForegroundApp = packageName
            AppStateHolder.foregroundApp.value = packageName
            reelsShield.onForegroundChanged(packageName)
            overlayManager.hideOverlay()
            return
        }

        if (SharedMonitoringState.accessibilityLimitedMode && !isWindowState) return

        val className = event.className?.toString() ?: ""
        if (className.contains("Toast") || className.contains("Notification") || className.contains("Tooltip")) {
            return
        }

        if (isKeyboardApp(packageName)) return

        if (SharedMonitoringState.isFinancialApp(packageName)) {
            val now = System.currentTimeMillis()
            val lastNotified = lastBankingNotificationTime[packageName] ?: 0L
            if (now - lastNotified > 15000) {
                if (lastBankingNotificationTime.size > 500) lastBankingNotificationTime.clear()
                lastBankingNotificationTime[packageName] = now
                showFinancialAppInUseNotification(packageName)
            }
            return
        }

        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            reelsShield.handleScriptEvent(event)
            handleWindowStateChanged(packageName, event)
        } else if (event.eventType == AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) {
            if (packageName == lastForegroundApp) {
                handleViewTextChanged(packageName, event)
            }
        } else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            reelsShield.handleScriptEvent(event)
            reelsShield.onContentChanged(event, packageName)
            if (packageName == lastForegroundApp && com.etrisad.zenith.data.website.WebsiteRepository.isKnownBrowser(packageName)) {
                var domain = websiteUrlTracker.checkAccessibilityEvent(event)
                if (domain == null && now - lastContentChangeUrlCheck > 1000) {
                    lastContentChangeUrlCheck = now
                    domain = websiteUrlTracker.extractFromActiveWindow(packageName)
                }

                if (domain != null && domain != WebsiteStateHolder.currentWebsiteDomain.value) {
                    setCurrentWebsiteDomain(domain)
                    serviceScope.launch(Dispatchers.Main) {
                        packageChangeFlow.tryEmit(packageName)
                    }
                }
            }
        }
    }

    private fun handleWindowStateChanged(packageName: String, event: AccessibilityEvent) {
        val now = System.currentTimeMillis()
        reelsShield.onForegroundChanged(
            packageName,
            event.className?.toString(),
            event.text?.joinToString(" ")
        )

        val lastPkgTime = lastA11yPackageTime[packageName] ?: 0L
        if (packageName == lastForegroundApp && now - lastPkgTime < 150) return
        if (lastA11yPackageTime.size > 500) lastA11yPackageTime.clear()
        lastA11yPackageTime[packageName] = now

        if (packageName !in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES && !isKeyboardApp(packageName)) {
            lastForegroundApp = packageName
        } else {
        }
        AppStateHolder.foregroundApp.value = packageName

        val isLauncher = isHomeLauncherPackage(packageName)
        if (!SharedMonitoringState.accessibilityLimitedMode &&
            com.etrisad.zenith.data.website.WebsiteRepository.isKnownBrowser(packageName)
        ) {
            WebsiteStateHolder.currentWebsiteDomain.value?.let { domain ->
                overlayActionHandler.cancelWebsiteSessionDismiss("zenith-web:$domain")
            }
            val domain = websiteUrlTracker.extractFromWindowStateChange(packageName, event)
            if (domain != null) {
                setCurrentWebsiteDomain(domain)
                serviceScope.launch(Dispatchers.Main) {
                    packageChangeFlow.tryEmit(packageName)
                }
            }
            startUrlPolling(packageName)
        } else {
            if (isLauncher) {
                val domain = WebsiteStateHolder.currentWebsiteDomain.value
                if (domain != null) {
                    overlayActionHandler.pauseWebsiteSession("zenith-web:$domain")
                    setCurrentWebsiteDomain(null)
                }
                sessionUsageOverlayManager.pauseAllSessions()
                sessionUsageOverlayManager.updateForegroundApp(packageName, force = true)
            } else {
                val isSystemUI = InterceptOverlayManager.isSystemUiPackage(packageName)
                if (!isSystemUI && !isKeyboardApp(packageName) && packageName != this.packageName) {
                    WebsiteStateHolder.currentWebsiteDomain.value?.let { domain ->
                        overlayActionHandler.scheduleWebsiteSessionDismiss("zenith-web:$domain")
                    }
                    setCurrentWebsiteDomain(null)
                }
                sessionUsageOverlayManager.updateForegroundApp(packageName)
            }
            stopUrlPolling()
        }

        if (!isLauncher && !InterceptOverlayManager.isSystemUiPackage(packageName) && !isKeyboardApp(packageName)) {
            overlayManager.cancelPendingLauncherHide()
        }

        serviceScope.launch(Dispatchers.Main) {
            // A launcher window may be a held or cancelled gesture: hide only once it is confirmed in front.
            if (isLauncher) {
                if (InterceptOverlayManager.isShowing) {
                    overlayManager.scheduleHideForLauncher(
                        delayMs = 250L,
                        shouldStillHide = { isStillOnLauncher(packageName) },
                        onStillBlocked = { blockedPkg ->
                            lastForegroundApp = blockedPkg
                            AppStateHolder.foregroundApp.value = blockedPkg
                        }
                    )
                }
            } else {
                overlayManager.checkAndHide(
                    newPackage = packageName,
                    isTargetStillVisible = { target -> isTargetCurrentlyVisibleOnMain(target) }
                )
            }
            packageChangeFlow.tryEmit(packageName)
        }
    }

    private fun handleViewTextChanged(packageName: String, event: AccessibilityEvent) {
        val domain = websiteUrlTracker.checkViewTextChanged(packageName, event)
        if (domain != null) {
            setCurrentWebsiteDomain(domain)
            serviceScope.launch(Dispatchers.Main) {
                packageChangeFlow.tryEmit(packageName)
            }
        }
    }

    private fun extractUrlFromAccessibilityNode(browserPackage: String? = null): String? =
        websiteUrlTracker.extractUrlFromAccessibilityNode(browserPackage)

    private fun extractUrlDomain(text: String): String? =
        websiteUrlTracker.extractUrlDomain(text)

    private fun checkWebsiteUrl(browserPackage: String) {
        urlPollJob?.let { if (it.isActive) return }
        urlPollJob = serviceScope.launch(Dispatchers.Main) {
            val domain = websiteUrlTracker.extractUrlFromAccessibilityNode(browserPackage)
            if (domain != null && domain != WebsiteStateHolder.currentWebsiteDomain.value) {
                setCurrentWebsiteDomain(domain)
                packageChangeFlow.tryEmit(browserPackage)
            }
        }
    }

    private fun startUrlPolling(browserPackage: String) {
        urlPollJob?.cancel()
        urlPollJob = serviceScope.launch(Dispatchers.IO) {
            val pollStart = System.currentTimeMillis()
            val maxPollMs = 10 * 60 * 1000L
            try {
                var consecutiveNullCount = 0
                val firstDomain = websiteUrlTracker.extractFromActiveWindow(browserPackage)
                if (firstDomain != null) {
                    consecutiveNullCount = 0
                    withContext(Dispatchers.Main) {
                        setCurrentWebsiteDomain(firstDomain)
                        packageChangeFlow.tryEmit(browserPackage)
                    }
                }
                repeat(30) {
                    delay(100)
                    if (lastForegroundApp != browserPackage) return@launch
                    val d = websiteUrlTracker.extractFromActiveWindow(browserPackage)
                    if (d != null) {
                        consecutiveNullCount = 0
                        if (d != WebsiteStateHolder.currentWebsiteDomain.value) {
                            withContext(Dispatchers.Main) {
                                setCurrentWebsiteDomain(d)
                                packageChangeFlow.tryEmit(browserPackage)
                            }
                        }
                    } else if (!InterceptOverlayManager.isShowing && WebsiteStateHolder.currentWebsiteDomain.value != null) {
                        consecutiveNullCount++
                        if (consecutiveNullCount >= 3) {
                            withContext(Dispatchers.Main) {
                                setCurrentWebsiteDomain(null)
                            }
                        }
                    }
                }
                var noSiteReadings = 0
                while (System.currentTimeMillis() - pollStart < maxPollMs) {
                    delay(2000)
                    if (!AppStateHolder.isScreenOn.value || lastForegroundApp != browserPackage) break
                    val d = websiteUrlTracker.extractFromActiveWindow(browserPackage)
                    if (d != null) {
                        consecutiveNullCount = 0
                        if (d != WebsiteStateHolder.currentWebsiteDomain.value) {
                            withContext(Dispatchers.Main) {
                                setCurrentWebsiteDomain(d)
                                packageChangeFlow.tryEmit(browserPackage)
                            }
                        }
                    } else if (!InterceptOverlayManager.isShowing && WebsiteStateHolder.currentWebsiteDomain.value != null) {
                        consecutiveNullCount++
                        if (consecutiveNullCount >= 2) {
                            withContext(Dispatchers.Main) {
                                setCurrentWebsiteDomain(null)
                            }
                        }
                    }
                    noSiteReadings = if (d == null &&
                        WebsiteStateHolder.currentWebsiteDomain.value != null &&
                        websiteUrlTracker.isShowingNoWebsite(browserPackage)
                    ) noSiteReadings + 1 else 0
                    if (noSiteReadings >= 2) {
                        noSiteReadings = 0
                        withContext(Dispatchers.Main) { clearStaleWebsiteDomain(browserPackage) }
                    }
                }
            } catch (_: kotlinx.coroutines.CancellationException) {
            } catch (e: Exception) {
            }
        }
    }

    private fun stopUrlPolling() {
        urlPollJob?.cancel()
        urlPollJob = null
    }

    private fun setCurrentWebsiteDomain(domain: String?) {
        val oldDomain = WebsiteStateHolder.currentWebsiteDomain.value
        if (oldDomain != null && oldDomain != domain) {
            overlayActionHandler.scheduleWebsiteSessionDismiss("zenith-web:$oldDomain")
            overlayActionHandler.restoreBrowserFromWebsite()
        }
        WebsiteStateHolder.currentWebsiteDomain.value = domain
        WebsiteStateHolder.currentWebsiteIdentifier.value =
            domain?.let { resolveWebsiteIdentifier(it) }
        if (domain != null) {
            val identifier = WebsiteStateHolder.currentWebsiteIdentifier.value ?: domain
            if (enforceWebsiteBlocker(domain, identifier)) return
            val websitePkg = "zenith-web:$domain"
            overlayActionHandler.cancelWebsiteSessionDismiss(websitePkg)
            checkAndRedirectBlockedUrl(domain)
            if (SharedMonitoringState.allShieldsCache[websitePkg] == null &&
                (SharedMonitoringState.currentPreferences?.websiteAutoTrackingEnabled == true) &&
                !WebsiteStateHolder.websiteSessionStarts.containsKey(websitePkg)) {
                WebsiteStateHolder.recordWebsiteSessionStart(websitePkg)
            }
        }
    }

    /**
     * The browser is showing a new tab or blank page, so the tracked site is no longer open.
     * [setCurrentWebsiteDomain] ignores a null domain while a browser is in front (the URL bar is
     * often just hidden), which left the old site's limit overlay and timer stuck (#121).
     */
    private fun clearStaleWebsiteDomain(browserPackage: String) {
        val oldDomain = WebsiteStateHolder.currentWebsiteDomain.value ?: return
        val websitePkg = "zenith-web:$oldDomain"
        OverlayLogBuffer.d("WebBlocker", "No site in $browserPackage, clearing stale domain $oldDomain")
        overlayActionHandler.scheduleWebsiteSessionDismiss(websitePkg)
        overlayActionHandler.restoreBrowserFromWebsite()
        WebsiteStateHolder.currentWebsiteDomain.value = null
        WebsiteStateHolder.currentWebsiteIdentifier.value = null
        lastCheckedWebsiteDomain = null
        if (InterceptOverlayManager.isShowingFor(websitePkg)) overlayManager.hideOverlay()
        packageChangeFlow.tryEmit(browserPackage)
    }

    private fun resolveWebsiteIdentifier(domain: String): String {
        val tracked = websiteUrlTracker.currentSiteIdentifier()
        return if (tracked != null &&
            (tracked == domain || tracked.startsWith("$domain/"))
        ) {
            tracked
        } else {
            domain
        }
    }

    private fun enforceWebsiteBlocker(domain: String, urlIdentifier: String): Boolean {
        val reason = websiteBlocker.blockReason(domain, urlIdentifier) ?: return false
        val now = System.currentTimeMillis()
        val key = urlIdentifier.lowercase()
        if (key == lastWebsiteBlockKey && now - lastWebsiteBlockAt < WEBSITE_BLOCK_COOLDOWN_MS) {
            return true
        }
        lastWebsiteBlockKey = key
        lastWebsiteBlockAt = now
        OverlayLogBuffer.d("WebsiteBlocker", "blocked $urlIdentifier ($reason)")

        val websitePkg = "zenith-web:$domain"
        if (SharedMonitoringState.allShieldsCache[websitePkg] == null) {
            val websiteShield = ShieldEntity(
                packageName = websitePkg,
                appName = WebsiteRepository.getDisplayName(domain, "https://$domain"),
                type = FocusType.SHIELD,
                timeLimitMinutes = 0,
                isWebsite = true,
                url = domain,
                isAutoQuitEnabled = true,
            )
            SharedMonitoringState.allShieldsCache =
                SharedMonitoringState.allShieldsCache + (websitePkg to websiteShield)
            SharedMonitoringState.updateRestrictedPackages()
        }

        val message = if (reason == WebsiteBlocker.REASON_ADULT) {
            "Adult website blocked by Zenith"
        } else {
            "Website blocked by Zenith"
        }
        mainHandler.post {
            android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_SHORT).show()
        }
        try {
            WebsiteRepository.redirectBrowserToBlankPage(this)
        } catch (_: Exception) {
        }
        return true
    }

    private fun checkAndRedirectBlockedUrl(domain: String) {
        val websitePkg = "zenith-web:$domain"
        val shield = SharedMonitoringState.allShieldsCache[websitePkg]
        if (shield != null && shield.isAutoQuitEnabled) {
            val allowedEnd = allowedApps[websitePkg]
            val isAllowed = allowedEnd != null && System.currentTimeMillis() < allowedEnd
            if (!isAllowed) {
                WebsiteRepository.redirectBrowserToBlankPage(this)
            }
        }
    }

    private fun showFinancialAppPreventionNotification() {
        val channelId = "zenith_banking_channel"
        if (notificationManager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId, "Banking App Safety", NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.remindersTurnOffAccessibility)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openSettingsIntent = android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Banking Apps Detected")
            .setContentText("Turn off Zenith accessibility before opening banking apps for safety.")
            .setSmallIcon(R.drawable.ic_warning)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 1, openSettingsIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .build()

        try {
            notificationManager.notify(3002, notification)
        } catch (_: Exception) {}
    }

    private fun showFinancialAppInUseNotification(packageName: String) {
        val appName = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        } catch (_: Exception) { "banking app" }

        val channelId = "zenith_banking_channel"
        if (notificationManager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId, "Banking App Safety", NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.remindersTurnOffAccessibility)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openSettingsIntent = android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Banking App in Use")
            .setContentText("$appName is open. Turn off Zenith accessibility for safety.")
            .setSmallIcon(R.drawable.ic_warning)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, packageName.hashCode(), openSettingsIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .build()

        try {
            notificationManager.notify(packageName.hashCode(), notification)
        } catch (_: Exception) {}
    }

    private var isAccessibilityActiveNotifPosted = false

    private fun showAccessibilityActivePersistentNotification() {
        val channelId = "zenith_accessibility_active_channel"
        if (notificationManager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId, "Accessibility Active Warning", NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.persistentReminderAccessibility)
                setSound(null, null)
                enableVibration(false)
            }
            notificationManager.createNotificationChannel(channel)
        }

        val openSettingsIntent = android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Zenith Accessibility Active")
            .setContentText("Please disable Zenith accessibility before opening sensitive apps to avoid unexpected restrictions.")
            .setSmallIcon(R.drawable.ic_warning)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSound(null)
            .setVibrate(longArrayOf(0L))
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 3004, openSettingsIntent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
            )
            .build()

        try {
            if (!isAccessibilityActiveNotifPosted) {
                notificationManager.notify(3004, notification)
                isAccessibilityActiveNotifPosted = true
            }
        } catch (_: Exception) {}
    }

    private fun cancelAccessibilityActivePersistentNotification() {
        if (isAccessibilityActiveNotifPosted) {
            try {
                notificationManager.cancel(3004)
            } catch (_: Exception) {}
            isAccessibilityActiveNotifPosted = false
        }
    }

    private suspend fun handlePackageChange(currentApp: String) {
        OverlayLogBuffer.d("Zenith_HPC", "handlePackageChange: $currentApp (lfga=$lastForegroundApp, isShowing=${InterceptOverlayManager.isShowing})")
        reelsShield.onForegroundChanged(currentApp)
        val isNoise = InterceptOverlayManager.isSystemUiPackage(currentApp) ||
            isKeyboardApp(currentApp) || currentApp == packageName
        if (!isNoise) {
            ShieldLatencyTracker.onDetected(currentApp, "a11y")
            val redirect = redirectShield.onForegroundChanged(currentApp)
            if (redirect.redirect) {
                OverlayLogBuffer.d(
                    "RedirectShield",
                    "redirect $currentApp -> ${redirect.returnToPackage ?: "home"} (${redirect.reason})"
                )
                returnToPreviousApp(redirect.returnToPackage)
                return
            }
            if (redirect.reason in redirectDiagnosticReasons) {
                OverlayLogBuffer.d("RedirectShield", "allow $currentApp (${redirect.reason})")
            }
        }
        if (SharedMonitoringState.isPrivatePackage(currentApp)) return
        val visiblePkgs = getVisibleApplicationPackages()
        val actualPkg = if (SharedMonitoringState.accessibilityLimitedMode) {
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
        if (com.etrisad.zenith.data.website.WebsiteRepository.isKnownBrowser(currentApp) &&
            WebsiteStateHolder.currentWebsiteDomain.value == null) {
            delay(150)
        }

        val currentDomain = WebsiteStateHolder.currentWebsiteDomain.value
        if (currentApp == lastForegroundApp && InterceptOverlayManager.isShowing) {
            if (WebsiteRepository.isKnownBrowser(currentApp) && currentDomain != lastCheckedWebsiteDomain) {
            } else {
                return
            }
        }
        lastCheckedWebsiteDomain = currentDomain

        if (shouldBypassBlocking(currentApp)) {
            if (InterceptOverlayManager.isShowing && (InterceptOverlayManager.isSystemUiPackage(currentApp) || isKeyboardApp(currentApp))) {
                return
            }

            val multiWindowBlocked = MultiWindowPackageResolver.selectBlockingCandidate(
                focusedPackage = null,
                visiblePackages = visiblePkgs,
                isBlockingCandidate = ::isBlockingCandidate
            )
            if (multiWindowBlocked != null && multiWindowBlocked != currentApp && !shouldBypassBlocking(multiWindowBlocked)) {
                OverlayLogBuffer.d("Zenith_HPC", "Multi-window blocked app still visible alongside $currentApp: $multiWindowBlocked")
                bypassCheckRunnable?.let { mainHandler.removeCallbacks(it) }
                overlayManager.cancelPendingLauncherHide()
                lastForegroundApp = multiWindowBlocked
                AppStateHolder.foregroundApp.value = multiWindowBlocked
                val multiShield = SharedMonitoringState.allShieldsCache[multiWindowBlocked]
                currentShieldCache = multiShield
                sessionUsageOverlayManager.ensureSessionHUDActive(multiWindowBlocked)
                checkAndHandleSessionExpiry(multiWindowBlocked, multiShield)
                checkBlockingInstant(multiWindowBlocked, multiShield)
                return
            }

            val isLauncher = isHomeLauncherPackage(currentApp)

            if (isLauncher || currentApp == packageName) {
                val nowMs = System.currentTimeMillis()
                if (nowMs - InterceptOverlayManager.lastKickTime >= 500) {
                    InterceptOverlayManager.lastKickTime = 0L
                    InterceptOverlayManager.lastKickedPackage = null
                }
                if (nowMs - InterceptOverlayManager.lastClosedTime >= 500) {
                    InterceptOverlayManager.lastClosedTime = 0L
                    InterceptOverlayManager.lastClosedPackage = null
                }
                if (isLauncher) {
                    sessionUsageOverlayManager.pauseAllSessions()
                }
            }

            val previousApp = lastForegroundApp
            previousApp?.let { prevPkg ->
                SharedMonitoringState.allShieldsCache[prevPkg]?.let { shield ->
                    if (shield.isDelayAppEnabled) {
                        serviceScope.launch {
                            shieldRepository.updateShield(shield.copy(lastDelayStartTimestamp = 0L))
                        }
                    }
                }
            }
            currentShieldCache = null
            if (SharedMonitoringState.isFinancialApp(currentApp)) {
                sessionUsageOverlayManager.removeAllHUDViews()
            }
            if (WebsiteRepository.isKnownBrowser(currentApp)) {
                val activeDomain = WebsiteStateHolder.currentWebsiteDomain.value
                if (activeDomain != null) {
                    lastForegroundApp = currentApp
                    checkBlockingInstant(currentApp, null)
                    if (InterceptOverlayManager.isShowing) {
                        return
                    }
                }
            }
            val bypassedPkg = currentApp
            if (isLauncher) {
                // Holding the gesture bar shows the launcher without leaving the app: hide only once that is confirmed.
                if (InterceptOverlayManager.isShowing) {
                    overlayManager.scheduleHideForLauncher(
                        delayMs = 250L,
                        shouldStillHide = { isStillOnLauncher(bypassedPkg) },
                        onStillBlocked = { blockedPkg ->
                            lastForegroundApp = blockedPkg
                            AppStateHolder.foregroundApp.value = blockedPkg
                        }
                    )
                }
            } else {
                serviceScope.launch(Dispatchers.Main) {
                    // A website overlay covers its browser, which is otherwise a bypassed app.
                    val activeOverlayPkg = InterceptOverlayManager.currentPackage
                    val isWebsiteOverlayForThisBrowser = WebsiteRepository.isKnownBrowser(bypassedPkg) &&
                        activeOverlayPkg != null && WebsiteRepository.isWebsitePackageName(activeOverlayPkg) &&
                        WebsiteStateHolder.currentWebsiteDomain.value != null
                    if (!isWebsiteOverlayForThisBrowser) overlayManager.hideOverlay()
                }
            }
            bypassCheckRunnable?.let { mainHandler.removeCallbacks(it) }
            bypassRecheckAttempts = 0
            bypassCheckRunnable = Runnable {
                if (SharedMonitoringState.accessibilityLimitedMode) return@Runnable
                if (!AppStateHolder.isScreenOn.value) {
                    return@Runnable
                }
                val actualPkg = rootInActiveWindow?.packageName?.toString() ?: return@Runnable
                if (actualPkg == bypassedPkg) {
                    // Still on the launcher or system UI, e.g. the gesture bar is being held. Keep looking
                    // for a while: letting go puts the app back without any new window event.
                    if (++bypassRecheckAttempts <= BYPASS_RECHECK_MAX_ATTEMPTS) {
                        mainHandler.postDelayed(bypassCheckRunnable!!, BYPASS_RECHECK_INTERVAL_MS)
                    }
                    return@Runnable
                }
                if (actualPkg == packageName) return@Runnable
                if (InterceptOverlayManager.isShowingFor(actualPkg)) return@Runnable
                if (shouldBypassBlocking(actualPkg)) return@Runnable
                // Re-check whatever app is really in front after a launcher/system UI transition,
                // even when no overlay is showing: swiping to recents and straight back into a
                // blocked app hides its overlay without producing a fresh window event (#111).
                // Limited to guarded apps so other foreground trackers don't see spurious changes.
                val isGuarded = InterceptOverlayManager.isShowing ||
                    SharedMonitoringState.allShieldsCache.containsKey(actualPkg) ||
                    actualPkg in SharedMonitoringState.restrictedPackages ||
                    SharedMonitoringState.appliesMindfulGateway(
                        actualPkg,
                        SharedMonitoringState.currentPreferences?.mindfulGatewayEnabled == true,
                        false
                    )
                if (!isGuarded) return@Runnable
                AppStateHolder.foregroundApp.value = actualPkg
                packageChangeFlow.tryEmit(actualPkg)
            }
            mainHandler.postDelayed(bypassCheckRunnable!!, BYPASS_RECHECK_INTERVAL_MS)
            if (WebsiteRepository.isKnownBrowser(currentApp)) {
                restoreWebsiteHUD()
            }
            return
        }

        overlayManager.cancelPendingLauncherHide()
        OverlayLogBuffer.d("Zenith_HPC", "Non-bypass: $currentApp -> checking blocking")
        lastForegroundApp = currentApp

        val shield = SharedMonitoringState.allShieldsCache[currentApp]
        currentShieldCache = shield

        sessionUsageOverlayManager.ensureSessionHUDActive(currentApp)
        checkAndHandleSessionExpiry(currentApp, shield)
        checkBlockingInstant(currentApp, shield)
    }

    private fun restoreWebsiteHUD() {
        val domain = WebsiteStateHolder.currentWebsiteDomain.value ?: return
        val websitePkg = "zenith-web:$domain"
        val endTime: Long
        synchronized(allowedApps) {
            endTime = allowedApps[websitePkg] ?: return
        }
        val remainingMs = endTime - System.currentTimeMillis()
        if (remainingMs <= 0) return

        val shield = SharedMonitoringState.allShieldsCache[websitePkg] ?: return
        val prefs = SharedMonitoringState.currentPreferences ?: return
        if (!prefs.sessionUsageOverlayEnabled) return

        val isGoal = shield.type == FocusType.GOAL
        val remainingMinutes = (remainingMs / 60000).toInt().coerceAtLeast(1)

        if (!isGoal || shield.isHUDEnabled) {
            serviceScope.launch(Dispatchers.Main) {
                sessionUsageOverlayManager.showHUD(
                    websitePkg,
                    if (isGoal) shield.timeLimitMinutes else remainingMinutes,
                    prefs.sessionUsageOverlaySize,
                    prefs.sessionUsageOverlayOpacity,
                    isGoal = isGoal,
                    initialSeconds = if (isGoal) (getTotalUsageToday(websitePkg) / 1000).toInt() else 0,
                    onSessionEnd = {
                        allowedApps.remove(websitePkg)
                        overlayActionHandler.restoreBrowserFromWebsite()
                    }
                )
                if (isGoal) {
                    sessionUsageOverlayManager.updateHUDUsage(websitePkg, getTotalUsageToday(websitePkg))
                }
            }
        }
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
            val s = shield ?: SharedMonitoringState.allShieldsCache[currentPkg] ?: shieldRepository.getShieldByPackageName(currentPkg)
            if (s?.isAutoQuitEnabled == true) {
                if (!SharedMonitoringState.earlyKickManager.wasKicked(currentPkg)) {
                    SharedMonitoringState.earlyKickManager.markKicked(currentPkg)
                    synchronized(allowedApps) { allowedApps.remove(currentPkg) }
                    lastKickTime = System.currentTimeMillis()
                    lastKickedPackage = currentPkg
                    goToHomeScreen()
                    sessionUsageOverlayManager.hideHUD(currentPkg, invokeOnSessionEnd = false)
                    if (s.isDelayAppEnabled) {
                        val updated = s.copy(lastDelayStartTimestamp = 0L)
                        shieldRepository.updateShield(updated)
                        currentShieldCache = updated
                    }
                } else if (!InterceptOverlayManager.isShowing) {
                    sessionUsageOverlayManager.hideHUD(currentPkg, invokeOnSessionEnd = false)
                    if (!checkSchedules(currentPkg)) {
                        checkIfAppIsShielded(currentPkg)
                    }
                }
            } else if (!InterceptOverlayManager.isShowing) {
                sessionUsageOverlayManager.hideHUD(currentPkg, invokeOnSessionEnd = false)
                if (!checkSchedules(currentPkg)) {
                    checkIfAppIsShielded(currentPkg)
                }
            }
        } else {
            val s = shield ?: SharedMonitoringState.allShieldsCache[currentPkg]
            if (s != null && s.type != FocusType.GOAL && !isPaused(s)) {
                val limitMs = s.timeLimitMinutes * 60 * 1000L
                if (limitMs > 0) {
                    val totalUsage = getTotalUsageToday(currentPkg)
                    if (totalUsage >= limitMs) {
                        val allowedUntil = allowedApps[currentPkg]
                        if (allowedUntil == null || allowedUntil == 0L || currentTime > allowedUntil) {
                            if (s.isAutoQuitEnabled) {
                                if (!SharedMonitoringState.earlyKickManager.wasKicked(currentPkg)) {
                                    SharedMonitoringState.earlyKickManager.markKicked(currentPkg)
                                    synchronized(allowedApps) { allowedApps.remove(currentPkg) }
                                    lastKickTime = System.currentTimeMillis()
                                    lastKickedPackage = currentPkg
                                    goToHomeScreen()
                                    sessionUsageOverlayManager.hideHUD(currentPkg, invokeOnSessionEnd = false)
                                } else if (!InterceptOverlayManager.isShowing) {
                                    sessionUsageOverlayManager.hideHUD(currentPkg, invokeOnSessionEnd = false)
                                    if (!checkSchedules(currentPkg)) {
                                        checkIfAppIsShielded(currentPkg)
                                    }
                                }
                            } else if (!InterceptOverlayManager.isShowing) {
                                if (!checkSchedules(currentPkg)) {
                                    checkIfAppIsShielded(currentPkg)
                                }
                            }
                        }
                    }
                }
            } else if (s == null) {
                val prefs = SharedMonitoringState.currentPreferences
                if (prefs != null && SharedMonitoringState.appliesMindfulGateway(
                        currentPkg,
                        prefs.mindfulGatewayEnabled,
                        shouldBypassBlocking(currentPkg)
                    )
                ) {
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
        val wd = WebsiteStateHolder.currentWebsiteDomain.value
        val isBrowserWithDomain = wd != null && WebsiteRepository.isKnownBrowser(currentApp)
        val appBypassed = shouldBypassBlocking(currentApp)
        if (appBypassed && !isBrowserWithDomain) return

        val currentTime = System.currentTimeMillis()
        val isAppPaused = shield != null && isPaused(shield)
        val allowedUntil = allowedApps[currentApp] ?: 0L
        val isBedtimeBlocking = SharedMonitoringState.isBedtimeActive || (SharedMonitoringState.isWindDownActive && (SharedMonitoringState.currentPreferences?.bedtimeWindDownEnabled == true))
        val shouldCheckAppSchedules = !appBypassed && ((isBedtimeBlocking && currentApp !in SharedMonitoringState.bedtimeWhitelistedPackages) || SharedMonitoringState.isPomodoroActive || currentTime > allowedUntil)

        // Group/scheduled blocking always takes priority over individual app blocking
        var isScheduled = false
        if (shouldCheckAppSchedules && !isOverlayCheckInProgress && (isBrowserWithDomain || !InterceptOverlayManager.isShowing || !InterceptOverlayManager.isScheduleOverlayShowing)) {
            isScheduled = checkSchedules(currentApp)
            if (isScheduled) return
        }

        if (isBrowserWithDomain && wd != null && !isOverlayCheckInProgress) {
            val websitePkg = "zenith-web:$wd"
            isScheduled = checkSchedules(websitePkg)
            if (isScheduled) return

            val matchedWebsiteGrantKey = WebsiteRepository.findMatchingWebsitePackage(websitePkg, allowedApps.keys)
            val websiteGrant = matchedWebsiteGrantKey?.let { allowedApps[it] }
            val hasActiveGrant = websiteGrant != null && System.currentTimeMillis() < websiteGrant
            if (!hasActiveGrant) {
                checkIfAppIsShielded(currentApp)
            }
        }

        if (!appBypassed && !isAppPaused && shouldCheckAppSchedules && !isOverlayCheckInProgress) {
            if (isBrowserWithDomain || !InterceptOverlayManager.isShowing) {
                val prefs = SharedMonitoringState.currentPreferences ?: return
                val gatewayApplies = SharedMonitoringState.appliesMindfulGateway(
                    currentApp,
                    prefs.mindfulGatewayEnabled,
                    shouldBypassBlocking(currentApp)
                )
                if (!isScheduled && (shield != null || isBrowserWithDomain || gatewayApplies) && currentTime > allowedUntil) {
                    checkIfAppIsShielded(currentApp)
                }
            }
        }
    }

    private fun updateUsageTime(packageName: String, startTime: Long, baseUsage: Long, shield: ShieldEntity?) {
        if (shield == null) return
        val currentTime = System.currentTimeMillis()

        val sessionElapsed = currentTime - startTime
        val currentTotalUsage = baseUsage + sessionElapsed
        cachedTotalUsage = currentTotalUsage

        if (shield.type == FocusType.GOAL) {
            val limitMillis = shield.timeLimitMinutes * 60 * 1000L
            val remaining = (limitMillis - currentTotalUsage).coerceAtLeast(0L)

            val uiUpdateInterval = when {
                remaining < 60000 -> 5000L
                remaining < 300000 -> 10000L
                remaining < 900000 -> 20000L
                else -> 30000L
            }

            if (currentTime - lastUsageFetchTime >= uiUpdateInterval) {
                val usageToReport = currentTotalUsage
                serviceScope.launch(Dispatchers.Main) {
                    sessionUsageOverlayManager.updateHUDUsage(packageName, usageToReport)
                }
                lastUsageFetchTime = currentTime
            }
        } else {
            if (currentTime - lastUsageFetchTime > SharedMonitoringState.performanceConfig.usageStatsCacheMs) {
                cachedTotalUsage = getTotalUsageToday(packageName)
                lastUsageFetchTime = currentTime
            }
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
                lastGoalReminderTimestamp = if (shield.type == FocusType.GOAL) currentTime else shield.lastGoalReminderTimestamp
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

            if (shield.type == FocusType.GOAL && !isPaused(shield)) {
                if (currentTotalUsage >= limitMillis && !SharedMonitoringState.notifiedGoals.contains(packageName)) {
                    sendGoalReachedNotification(shield.appName, packageName)
                    SharedMonitoringState.notifiedGoals.add(packageName)
                }
            }
        }
    }

    private fun sendGoalReachedNotification(appName: String, packageName: String) {
        val channelId = "zenith_goal_channel"
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (manager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId, "Goal Reminders", NotificationManager.IMPORTANCE_DEFAULT
            )
            manager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("Goal Achieved!")
            .setContentText("You've reached your target usage for $appName. Keep it up!")
            .setSmallIcon(R.drawable.ic_flag)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        try {
            manager.notify(packageName.hashCode(), notification)
        } catch (_: Exception) {}
    }

    private fun getMindfulShield(packageName: String, appName: String): ShieldEntity =
        overlayActionHandler.getMindfulShield(packageName, appName)

    /** Package currently in front, preferring the live accessibility window over cached state. */
    private suspend fun resolveForegroundPackage(): String? {
        if (!SharedMonitoringState.accessibilityLimitedMode) {
            val windowPkg = withContext(Dispatchers.Main) {
                try { rootInActiveWindow?.packageName?.toString() } catch (_: Exception) { null }
            }
            if (windowPkg != null && windowPkg != packageName) return windowPkg
        }
        return lastForegroundApp
    }

    /**
     * Re-runs the shield check for [targetPackageName] once a suppression window has passed, if
     * the app is still in front and still uncovered. Fixes reopening an app straight after its
     * limit overlay was closed or hidden, which otherwise left it usable.
     */
    private fun scheduleDeferredShieldRecheck(targetPackageName: String, delayMs: Long) {
        deferredRecheckJob?.cancel()
        deferredRecheckJob = serviceScope.launch {
            delay(delayMs + ShieldEnforcementPolicy.RECHECK_MARGIN_MS)
            if (!AppStateHolder.isScreenOn.value) return@launch
            if (resolveForegroundPackage() != targetPackageName) return@launch
            if (InterceptOverlayManager.isShowingFor(targetPackageName)) return@launch
            OverlayLogBuffer.d("Zenith_HPC", "Deferred recheck: $targetPackageName")
            checkBlockingInstant(targetPackageName, SharedMonitoringState.allShieldsCache[targetPackageName])
        }
    }

    /**
     * Safety net run from the periodic monitor: a shielded app in front with no overlay and no
     * active allowance has escaped its shield (e.g. open limit reached and the overlay was
     * swiped away). Re-show the overlay.
     */
    private suspend fun enforceShieldIfBypassed(currentPkg: String) {
        if (isOverlayCheckInProgress || InterceptOverlayManager.isShowing) return
        // A browser's own allowance is parked while a website session runs; leave browsers to
        // the website logic rather than misreading that as a bypass.
        if (WebsiteRepository.isKnownBrowser(currentPkg)) return
        if (resolveForegroundPackage() != currentPkg) return
        val shield = SharedMonitoringState.allShieldsCache[currentPkg] ?: return
        val now = System.currentTimeMillis()
        val bypassed = ShieldEnforcementPolicy.isShieldBypassed(
            shield = shield,
            now = now,
            dayOfWeek = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK),
            allowedUntil = allowedApps[currentPkg],
            isOverlayShowingForApp = InterceptOverlayManager.isShowingFor(currentPkg),
            isPaused = isPaused(shield),
        )
        if (!bypassed) return
        OverlayLogBuffer.d("Zenith_HPC", "Shield bypass detected, re-enforcing: $currentPkg")
        checkBlockingInstant(currentPkg, shield)
    }

    private suspend fun checkIfAppIsShielded(targetPackageName: String) {
        if (isOverlayCheckInProgress) {
            ShieldLatencyTracker.onCheckSkipped(targetPackageName, "check-in-progress")
            return
        }
        isOverlayCheckInProgress = true
        try {
            val isBrowser = WebsiteRepository.isKnownBrowser(targetPackageName)
            val exemptFromBlocking = SharedMonitoringState.isBlockingExempt(targetPackageName)
            if (exemptFromBlocking && !SharedMonitoringState.isBlacklistMode && !isBrowser) return

            var websiteDomain: String? = WebsiteStateHolder.currentWebsiteDomain.value
            if (isBrowser && websiteDomain == null) {
                for (i in 1..3) {
                    websiteDomain = websiteUrlTracker.extractFromActiveWindow(targetPackageName)
                    if (websiteDomain != null) {
                        setCurrentWebsiteDomain(websiteDomain)
                        break
                    }
                    delay(150L * i)
                }
            }

            if (exemptFromBlocking) {
                val websiteIsTargeted = isBrowser && websiteDomain != null &&
                    !SharedMonitoringState.isBlockingExempt("zenith-web:$websiteDomain")
                if (!websiteIsTargeted) return
            }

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

            val isWebsite = isBrowser && websiteDomain != null
            var actualTargetPackage = if (isWebsite && websiteDomain != null) {
                "zenith-web:$websiteDomain"
            } else {
                targetPackageName
            }

            val suppressedForMs = InterceptOverlayManager.suppressionRemainingMs(actualTargetPackage)
            if (suppressedForMs > 0L) {
                // The overlay was just closed/hidden for this app. Don't flicker it back now, but
                // re-check once the window passes: if the user reopened the app meanwhile, it
                // must be blocked again instead of slipping through.
                scheduleDeferredShieldRecheck(targetPackageName, suppressedForMs)
                return
            }
            // A shield on a domain also covers its subdomains (m.site.com, old.site.com).
            if (isWebsite) {
                WebsiteRepository.findMatchingWebsitePackage(actualTargetPackage, SharedMonitoringState.allShieldsCache.keys)
                        ?.let { actualTargetPackage = it }
            }
            val prefs = SharedMonitoringState.currentPreferences ?: return
            val target = ShieldEnforcementPolicy.resolveTarget(
                appPackage = targetPackageName,
                initialTarget = actualTargetPackage,
                isWebsite = isWebsite,
                now = System.currentTimeMillis(),
                dayOfWeek = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK),
                shieldOf = { pkg -> SharedMonitoringState.allShieldsCache[pkg] ?: currentShieldCache?.takeIf { it.packageName == pkg } },
                allowedUntil = { pkg -> allowedApps[pkg] ?: 0L },
                gatewayApplies = { pkg -> SharedMonitoringState.appliesMindfulGateway(pkg, prefs.mindfulGatewayEnabled, shouldBypassBlocking(pkg)) },
                goalAlreadyReached = { pkg -> SharedMonitoringState.notifiedGoals.contains(pkg) },
            )
            if (target is ShieldEnforcementPolicy.Target.Skip) {
                target.websiteSession?.let { sessionUsageOverlayManager.ensureSessionHUDActive(it) }
                return
            }
            target as ShieldEnforcementPolicy.Target.Show
            actualTargetPackage = target.pkg
            val isMindfulGateway = target.isMindfulGateway
            val effectiveShield = target.shield
                ?: overlayActionHandler.getMindfulShield(target.pkg, overlayActionHandler.getAppName(target.pkg))

            if (!InterceptOverlayManager.isShowing || InterceptOverlayManager.currentPackage != actualTargetPackage) {
                if (isWebsite && effectiveShield.isAutoQuitEnabled) {
                    if (!SharedMonitoringState.earlyKickManager.wasKicked(actualTargetPackage)) {
                        SharedMonitoringState.earlyKickManager.markKicked(actualTargetPackage)
                        WebsiteRepository.redirectBrowserToBlankPage(this)
                        goToHomeScreen()
                        return
                    }
                }
                if (effectiveShield.type == FocusType.GOAL && !isWebsite) {
                    if (!SharedMonitoringState.notifiedGoals.contains(actualTargetPackage)) {
                        com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                        SharedMonitoringState.lastDailyUsageFetchTime = 0L
                    }
                }
                var totalUsageToday = if (isWebsite && actualTargetPackage.startsWith("zenith-web:")) {
                    val domain = WebsiteRepository.extractDomainFromPackageName(actualTargetPackage)
                    getWebsiteUsageToday(domain)
                } else {
                    getTotalUsageToday(targetPackageName)
                }
                val totalGlobalUsageToday = getTotalGlobalUsageToday()
                val delayDurationSeconds = if (isMindfulGateway) 0 else prefs.delayAppDurationSeconds

                if (actualTargetPackage.startsWith("zenith-web:")) {
                    WebsiteStateHolder.lastBrowserPackage = targetPackageName
                    sessionUsageOverlayManager.updateForegroundApp(actualTargetPackage)
                    overlayActionHandler.pauseBrowserSession(targetPackageName)
                }

                if (effectiveShield.type == FocusType.GOAL && !isWebsite) {
                    val limitMillis = effectiveShield.timeLimitMinutes * 60 * 1000L
                    if (SharedMonitoringState.notifiedGoals.contains(actualTargetPackage)) {
                        totalUsageToday = limitMillis
                    } else {
                        val hudSeconds = sessionUsageOverlayManager.getHUDElapsedSeconds(actualTargetPackage)
                        if (hudSeconds != null) {
                            val hudMillis = hudSeconds * 1000L
                            if (hudMillis > totalUsageToday) {
                                totalUsageToday = hudMillis
                            }
                        }
                        if (totalUsageToday >= limitMillis) {
                            SharedMonitoringState.notifiedGoals.add(actualTargetPackage)
                        }
                    }
                }

                if (!isWebsite && effectiveShield.type == FocusType.SHIELD && effectiveShield.isAutoQuitEnabled &&
                    effectiveShield.timeLimitMinutes > 0 &&
                    totalUsageToday >= effectiveShield.timeLimitMinutes * 60 * 1000L &&
                    !SharedMonitoringState.earlyKickManager.wasKicked(actualTargetPackage)
                ) {
                    SharedMonitoringState.earlyKickManager.markKicked(actualTargetPackage)
                    synchronized(allowedApps) { allowedApps.remove(actualTargetPackage) }
                    lastKickTime = System.currentTimeMillis()
                    lastKickedPackage = actualTargetPackage
                    sessionUsageOverlayManager.hideHUD(actualTargetPackage, invokeOnSessionEnd = false)
                    goToHomeScreen()
                    return
                }

                OverlayLogBuffer.d("Zenith_HPC", "SHOWING overlay for: $actualTargetPackage (shield=${effectiveShield?.type})")
                ShieldLatencyTracker.onShowRequested(actualTargetPackage, "shield")
                overlayActionHandler.showShieldOverlay(
                    targetPackageName = actualTargetPackage,
                    shield = effectiveShield,
                    isMindfulGateway = isMindfulGateway,
                    delayDurationSeconds = delayDurationSeconds,
                    totalUsageToday = totalUsageToday,
                    totalGlobalUsageToday = totalGlobalUsageToday,
                    updateShieldCache = { updated -> currentShieldCache = updated },
                    getTotalUsageTodayFn = {
                        if (effectiveShield.type == FocusType.GOAL && SharedMonitoringState.notifiedGoals.contains(actualTargetPackage)) {
                            Long.MAX_VALUE
                        } else if (isWebsite && actualTargetPackage.startsWith("zenith-web:")) {
                            val domain = WebsiteRepository.extractDomainFromPackageName(actualTargetPackage)
                            getWebsiteUsageToday(domain)
                        } else {
                            com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                            SharedMonitoringState.lastDailyUsageFetchTime = 0L
                            getTotalUsageToday(targetPackageName)
                        }
                    },
                )
            }
        } finally {
            isOverlayCheckInProgress = false
        }
    }

    private fun refreshLauncherCache() = SharedMonitoringState.refreshLauncherCache(this)

    private fun getWebsiteGlobalUsageToday(): Long {
        val now = System.currentTimeMillis()
        if (now - lastWebsiteGlobalFetch > 60_000L) {
            lastWebsiteGlobalFetch = now
            serviceScope.launch {
                try {
                    val todayDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                    cachedWebsiteGlobalUsage = shieldRepository.getWebsiteUsageListForDate(todayDate).sumOf { it.usageTimeMillis }
                } catch (_: Exception) { }
            }
        }
        return cachedWebsiteGlobalUsage
    }

    private fun getTotalGlobalUsageToday(): Long {
        val currentTime = System.currentTimeMillis()
        val cfg = SharedMonitoringState.performanceConfig
        val cacheDuration = (cfg.usageStatsCacheMs / 2).coerceIn(15000L, 60000L)
        
        if (currentTime - lastGlobalUsageCacheTime < cacheDuration) {
            return cachedTotalGlobalUsage
        }

        if (currentTime - SharedMonitoringState.lastLauncherAppsRefreshTime > 3600000 || SharedMonitoringState.launcherAppsCache.isEmpty()) {
            refreshLauncherCache()
        }

        val excludePackages = setOfNotNull(packageName, SharedMonitoringState.defaultLauncherPackage) +
            SharedMonitoringState.excludedFromTrackingPackages + SharedMonitoringState.privatePackages

        val detailedUsage = com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(usageStatsManager, dayStartHour = SharedMonitoringState.cachedDayStartHour, dayStartMinute = SharedMonitoringState.cachedDayStartMinute)
        val accurateUsageMap = detailedUsage.appUsageMap

        var totalToday = 0L
        accurateUsageMap.forEach { (pkg, time) ->
            if (pkg !in excludePackages && pkg in SharedMonitoringState.launcherAppsCache) {
                if (time > 0) {
                    totalToday += time
                }
            }
        }

        val websiteTotal = getWebsiteGlobalUsageToday()
        totalToday += websiteTotal

        cachedTotalGlobalUsage = totalToday.coerceAtMost(currentTime - SharedMonitoringState.getStartOfDay())
        lastGlobalUsageCacheTime = currentTime
        return cachedTotalGlobalUsage
    }

    private fun getWebsiteUsageToday(domain: String): Long {
        val now = System.currentTimeMillis()
        val cached = websiteDomainUsageCache[domain]
        if (cached != null && now - (websiteDomainFetchTime[domain] ?: 0L) < 60_000L) return cached
        websiteDomainFetchTime[domain] = now
        serviceScope.launch {
            try {
                val todayDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
                val usage = shieldRepository.getWebsiteUsage(todayDate, domain)
                if (usage != null) websiteDomainUsageCache[domain] = usage.usageTimeMillis
            } catch (_: Exception) { }
        }
        return cached ?: 0L
    }

    private fun getTotalUsageToday(packageName: String): Long {
        if (WebsiteRepository.isWebsitePackageName(packageName)) {
            val domain = WebsiteRepository.extractDomainFromPackageName(packageName)
            return getWebsiteUsageToday(domain)
        }
        val saved = SharedMonitoringState.lastKnownPackageUsage[packageName]
        if (saved != null && saved > 0L) return saved
        val systemNow = getSystemUsageToday(packageName)
        val shield = SharedMonitoringState.allShieldsCache[packageName]
        if (shield != null && shield.limitPeriod == LimitPeriod.WEEKLY) {
            val cached = periodUsageCache[packageName]
            if (cached != null && cached > 0) return cached
            serviceScope.launch {
                try {
                    val loaded = shieldRepository.getWeeklyUsageLive(packageName, systemNow)
                    if (loaded > 0) periodUsageCache[packageName] = loaded
                } catch (_: Exception) { }
            }
        }
        return systemNow
    }

    private fun getSystemUsageToday(packageName: String): Long {
        SharedMonitoringState.refreshDailyUsageCache(usageStatsManager)
        return SharedMonitoringState.dailyUsageCache[packageName] ?: 0L
    }

    private fun isHomeLauncherPackage(pkg: String): Boolean = SharedMonitoringState.isLauncherPackage(pkg)

    private suspend fun isStillOnLauncher(expectedLauncher: String): Boolean {
        if (!AppStateHolder.isScreenOn.value) return false
        val current = resolveCurrentForegroundApp()
        if (current != null) {
            return current == expectedLauncher || isHomeLauncherPackage(current) || current == packageName
        }
        return lastForegroundApp == expectedLauncher || (lastForegroundApp?.let(::isHomeLauncherPackage) == true)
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
        return MultiWindowPackageResolver.isTargetStillVisible(
            targetPackage = targetPackage,
            visiblePackages = fallbackPkgs,
            lastBrowserPackage = WebsiteStateHolder.lastBrowserPackage
        )
    }

    private fun isWebsiteBlockedCandidate(webPkg: String, now: Long, today: Int, minuteOfDay: Int): Boolean {
        val matchedGrant = WebsiteRepository.findMatchingWebsitePackage(webPkg, allowedApps.keys)
        if (matchedGrant != null && now < (allowedApps[matchedGrant] ?: 0L)) return false
        if (MultiWindowPackageResolver.isAnyParsedScheduleActiveFor(
                packageName = webPkg,
                schedules = SharedMonitoringState.parsedSchedulesCache,
                dayOfWeek = today,
                minuteOfDay = minuteOfDay
            )
        ) {
            return true
        }
        val matchedShieldKey = WebsiteRepository.findMatchingWebsitePackage(webPkg, SharedMonitoringState.allShieldsCache.keys)
        val shield = matchedShieldKey?.let { SharedMonitoringState.allShieldsCache[it] }
        if (shield != null && !isPaused(shield) && today in shield.activeDays) {
            if (shield.type == FocusType.GOAL) {
                return shield.isGoalOverlayEnabled && !SharedMonitoringState.notifiedGoals.contains(matchedShieldKey)
            }
            return true
        }
        return false
    }

    private fun isBlockingCandidate(pkg: String): Boolean {
        if (pkg.isEmpty() || pkg == packageName) return false
        val now = System.currentTimeMillis()
        val today: Int
        val minuteOfDay: Int
        java.util.Calendar.getInstance().apply { timeInMillis = now }.let { cal ->
            today = cal.get(java.util.Calendar.DAY_OF_WEEK)
            minuteOfDay = cal.get(java.util.Calendar.HOUR_OF_DAY) * 60 + cal.get(java.util.Calendar.MINUTE)
        }
        val wd = WebsiteStateHolder.currentWebsiteDomain.value
        val isBrowserWithDomain = wd != null && WebsiteRepository.isKnownBrowser(pkg)
        if (isBrowserWithDomain && wd != null && isWebsiteBlockedCandidate("zenith-web:$wd", now, today, minuteOfDay)) {
            return true
        }
        if (shouldBypassBlocking(pkg)) return false
        val allowedUntil = allowedApps[pkg] ?: 0L
        val prefs = SharedMonitoringState.currentPreferences

        val isBedtimeBlocking = SharedMonitoringState.isBedtimeActive ||
            (SharedMonitoringState.isWindDownActive && prefs?.bedtimeWindDownEnabled == true)
        if (isBedtimeBlocking && pkg !in SharedMonitoringState.bedtimeWhitelistedPackages) return true

        if (SharedMonitoringState.isPomodoroActive &&
            !SharedMonitoringState.isPomodoroBreakActive &&
            !SharedMonitoringState.isPomodoroPaused
        ) {
            val allowedInPomodoro = pkg in SharedMonitoringState.pomodoroAllowedPackages &&
                !SharedMonitoringState.pomodoroBlockAllowedApps
            if (!allowedInPomodoro) return true
        }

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
            if (shield.type == FocusType.GOAL) {
                if (shield.isGoalOverlayEnabled && !SharedMonitoringState.notifiedGoals.contains(pkg)) {
                    return true
                }
            } else {
                return true
            }
        }

        if (prefs != null && SharedMonitoringState.appliesMindfulGateway(pkg, prefs.mindfulGatewayEnabled, false)) {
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
            a11yVisible.firstOrNull() ?: trackedPkg
        }
        // The window list is live; usage events lag, and still list an app you just swiped home from.
        return MultiWindowPackageResolver.selectBlockingCandidate(
            focusedPackage = focused,
            visiblePackages = a11yVisible.ifEmpty { trackedActive },
            isBlockingCandidate = ::isBlockingCandidate
        )
    }

    private fun queryCurrentForegroundApp(): String? {
        return foregroundTracker.query(usageStatsManager)
    }

    private val redirectDiagnosticReasons = setOf(
        "shielded",
        "cooldown",
        "from_whitelisted",
        "not_armed"
    )

    private fun returnToPreviousApp(packageName: String?) {
        val target = packageName?.takeIf { it != this.packageName }
        serviceScope.launch(Dispatchers.Main) {
            delay(250)
            performGlobalAction(GLOBAL_ACTION_BACK)
            delay(450)
            val current = rootInActiveWindow?.packageName?.toString()
            if (target != null && current != target) {
                val launchIntent = packageManager.getLaunchIntentForPackage(target)
                if (launchIntent != null) {
                    launchIntent.addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                    )
                    try {
                        startActivity(launchIntent)
                        return@launch
                    } catch (_: Exception) {
                    }
                }
            }
            if (current != target) {
                goToHomeScreen()
            }
        }
    }

    private fun goToHomeScreen() {
        val currentPkg = lastForegroundApp
        val closedTarget = InterceptOverlayManager.lastClosedPackage?.let { closed ->
            if (WebsiteRepository.isWebsitePackageName(closed)) {
                WebsiteStateHolder.lastBrowserPackage ?: currentPkg
            } else {
                closed
            }
        } ?: currentPkg
        if (currentPkg != null && WebsiteRepository.isKnownBrowser(currentPkg)) {
            val domain = WebsiteStateHolder.currentWebsiteDomain.value
            if (domain != null) {
                WebsiteRepository.redirectBrowserToBlankPage(this)
            }
        }
        performGlobalAction(GLOBAL_ACTION_HOME)
        if (closedTarget != null && !isHomeLauncherPackage(closedTarget) && closedTarget != packageName) {
            schedulePostCloseMultiWindowRecheck(closedTarget)
        }
    }

    private fun schedulePostCloseMultiWindowRecheck(closedPackage: String) {
        postCloseRecheckJob?.cancel()
        postCloseRecheckJob = serviceScope.launch {
            delay(800L) // past the home animation and the 500ms close grace
            if (!AppStateHolder.isScreenOn.value || InterceptOverlayManager.isShowing) {
                return@launch
            }
            val visibleNow = getVisibleApplicationPackages().ifEmpty { foregroundTracker.queryActivePackages(usageStatsManager) }
            if (closedPackage in visibleNow && isBlockingCandidate(closedPackage)) {
                // A floating window survives HOME. Press its own close button; block again only if that fails.
                if (withContext(Dispatchers.Main) { clickFloatingWindowClose(closedPackage) }) {
                    delay(700L)
                    if (closedPackage !in getVisibleApplicationPackages()) {
                        OverlayLogBuffer.d("Zenith_HPC", "Floating window closed: $closedPackage")
                        return@launch
                    }
                }
                OverlayLogBuffer.d("Zenith_HPC", "Floating/multi-window app survived HOME: $closedPackage -> re-blocking")
                InterceptOverlayManager.lastClosedTime = 0L
                InterceptOverlayManager.lastClosedPackage = null
                InterceptOverlayManager.lastKickTime = 0L
                InterceptOverlayManager.lastKickedPackage = null
                lastForegroundApp = closedPackage
                AppStateHolder.foregroundApp.value = closedPackage
                packageChangeFlow.tryEmit(closedPackage)
            }
        }
    }

    /**
     * Android can't close another app's floating window, but the window's title bar has a close
     * button. Finds it near [pkg]'s top edge and clicks it. Main thread only. Logs what it found.
     */
    private fun clickFloatingWindowClose(pkg: String): Boolean {
        if (SharedMonitoringState.accessibilityLimitedMode) return false
        val all = try { windows } catch (_: Exception) { null } ?: return false
        val target = android.graphics.Rect()
        val targetWindow = all.firstOrNull { w ->
            w.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_APPLICATION &&
                try { w.root?.packageName?.toString() == pkg } catch (_: Exception) { false }
        } ?: return false
        targetWindow.getBoundsInScreen(target)
        val screen = resources.displayMetrics
        if (target.width() >= screen.widthPixels && target.height() >= screen.heightPixels * 0.9f) return false
        val band = (64 * screen.density).toInt()
        val nodeBounds = android.graphics.Rect()
        for (w in all) {
            val root = try { w.root } catch (_: Exception) { null } ?: continue
            val queue = ArrayDeque<android.view.accessibility.AccessibilityNodeInfo>().apply { add(root) }
            var visited = 0
            while (queue.isNotEmpty() && visited++ < 400) {
                val node = queue.removeFirst()
                node.getBoundsInScreen(nodeBounds)
                if (MultiWindowPackageResolver.isFloatingCloseButton(
                        node.viewIdResourceName, node.contentDescription?.toString(), node.packageName?.toString(), pkg,
                        nodeBounds.centerX(), nodeBounds.centerY(), target.left, target.top, target.right, band
                    )
                ) {
                    var clickable: android.view.accessibility.AccessibilityNodeInfo? = node
                    while (clickable != null && !clickable.isClickable) clickable = clickable.parent
                    val clicked = clickable?.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK) == true
                    OverlayLogBuffer.d("Zenith_HPC", "Floating close button ${node.viewIdResourceName} in ${node.packageName}: clicked=$clicked")
                    if (clicked) return true
                }
                for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
            }
        }
        OverlayLogBuffer.d("Zenith_HPC", "Floating close button not found for $pkg (${target.width()}x${target.height()})")
        return false
    }

    private fun quitWebsite() {
        val browserPkg = WebsiteStateHolder.lastBrowserPackage
        if (browserPkg != null && WebsiteRepository.isKnownBrowser(browserPkg)) {
            if (BrowserNewTabAction.performNewTabClick(this, browserPkg)) {
                return
            }
        }
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun updateBedtimeStatus(prefs: UserPreferences) {
        if (ModeStatus.updateBedtime(prefs) && prefs.bedtimeNotificationEnabled) sendWindDownNotification()
        val active = SharedMonitoringState.isBedtimeActive
        updateDndAndWindDown(
            active && prefs.bedtimeDndEnabled,
            (active || SharedMonitoringState.isWindDownActive) && prefs.bedtimeWindDownEnabled
        )
    }

    private fun updateGracePeriodStatus(prefs: UserPreferences) = ModeStatus.updateGracePeriod(prefs)

    private fun updatePomodoroStatus(prefs: UserPreferences) = ModeStatus.updatePomodoro(prefs)

    private fun createBedtimeNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            if (notificationManager.getNotificationChannel(BEDTIME_CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    BEDTIME_CHANNEL_ID, "Bedtime & Wind Down", NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.notificationsBedtimeWindDown)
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
            .setContentText("Bedtime is in 30 minutes. Prepare and get ready for bed.")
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
        return overlayActionHandler.checkSchedules(
            packageName = packageName,
            updateShieldCache = { updated -> currentShieldCache = updated },
            recheckSchedules = { pkg -> checkSchedules(pkg) }
        )
    }

    private fun showBedtimeOverlay(packageName: String) {
        overlayActionHandler.showBedtimeOverlay(packageName)
    }

    private fun showWindDownOverlay(packageName: String) {
        val sessionUsed = SharedMonitoringState.windDownUsedPackages[packageName] ?: false
        overlayActionHandler.showWindDownOverlay(
            packageName = packageName,
            sessionUsed = sessionUsed,
            recheckSchedules = { pkg -> checkSchedules(pkg) }
        )
    }


    private fun showScheduleOverlayFromParsed(packageName: String, ps: ParsedSchedule) {
        val originalSchedule = SharedMonitoringState.activeSchedules.find { it.id == ps.id } ?: return
        showScheduleOverlay(packageName, originalSchedule)
    }

    private fun isPaused(shield: ShieldEntity): Boolean = overlayActionHandler.isPaused(shield)

    private fun isKeyboardApp(packageName: String): Boolean = overlayActionHandler.isKeyboardApp(packageName)

    private fun shouldBypassBlocking(packageName: String): Boolean {
        return overlayActionHandler.shouldBypassBlocking(packageName)
    }

    private fun showScheduleOverlay(packageName: String, schedule: ScheduleEntity) {
        val totalGlobalUsageToday = getTotalGlobalUsageToday()
        overlayActionHandler.showScheduleOverlay(
            packageName = packageName,
            schedule = schedule,
            totalGlobalUsageToday = totalGlobalUsageToday,
            updateShieldCache = { updated -> currentShieldCache = updated }
        )
    }
    override fun onKeyEvent(event: android.view.KeyEvent): Boolean {
        if (SharedMonitoringState.accessibilityLimitedMode) return false
        if (event.keyCode == android.view.KeyEvent.KEYCODE_BACK &&
            event.action == android.view.KeyEvent.ACTION_DOWN &&
            InterceptOverlayManager.isShowing
        ) {
            // Back is swallowed during an eye-care break so it can't reach the app underneath.
            if (InterceptOverlayManager.isShowingFor(InterceptOverlayManager.EYE_CARE_TAG)) return true
            val pkg = InterceptOverlayManager.currentPackage
            val now = System.currentTimeMillis()
            if (pkg != null) {
                InterceptOverlayManager.lastKickTime = now
                InterceptOverlayManager.lastKickedPackage = pkg
            }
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
        if (level >= TRIM_MEMORY_MODERATE) {
            currentShieldCache = null
            lastUsageFetchTime = 0L
            usageStatsCache = null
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
        isServiceRunning = false
        cancelAccessibilityActivePersistentNotification()
        bypassCheckRunnable?.let { mainHandler.removeCallbacks(it) }
        bypassCheckRunnable = null
        postCloseRecheckJob?.cancel()
        postCloseRecheckJob = null
        try {
            overlayManager.hideOverlay(recordCooldown = false)
            overlayManager.destroy()
            reelsShield.destroy()
            sessionUsageOverlayManager.destroy()
        } catch (_: Exception) {}
        serviceJob.cancel()
    }
}
