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
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.database.OverlayLogBuffer
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.ui.components.overlay.ReelsShieldOverlayManager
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
    private lateinit var reelsShieldOverlay: ReelsShieldOverlayManager
    private lateinit var reelsShield: ReelsShieldController
    private lateinit var overlayActionHandler: OverlayActionHandler
    private val usageStatsManager by lazy { getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager }
    private val notificationManager by lazy { getSystemService(NotificationManager::class.java) }
    private val reusableCalendar = Calendar.getInstance()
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
    private var lastUsageCacheTime = 0L

    private var lastKickTime = 0L
    private var lastKickedPackage: String? = null

    private var monitoringJob: kotlinx.coroutines.Job? = null
    private var bypassRecheckJob: kotlinx.coroutines.Job? = null
    private var postCloseRecheckJob: kotlinx.coroutines.Job? = null
    private val foregroundTracker = ForegroundAppTracker(
        isLauncherPackage = { pkg -> isHomeLauncherPackage(pkg) },
        isIgnoredPackage = { pkg -> pkg == packageName }
    )
    @Volatile
    private var isOverlayCheckInProgress = false

    private var cachedTotalGlobalUsage: Long = 0L
    private var lastGlobalUsageCacheTime: Long = 0L
    private val periodUsageCache = java.util.concurrent.ConcurrentHashMap<String, Long>()

    companion object {
        var isServiceRunning = false
            set(value) { field = value; AppStateHolder.isAccessibilityServiceRunning.value = value }
        @Volatile
        var lastEventTime = 0L
        private var instance: ZenithService? = null
        const val BEDTIME_CHANNEL_ID = "zenith_bedtime_channel"
        const val WIND_DOWN_NOTIFICATION_ID = 2006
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
                SharedMonitoringState.activeSchedules = schedules.filter { it.isActive }
                SharedMonitoringState.parsedSchedulesCache = SharedMonitoringState.activeSchedules.map(ParsedSchedule::from)

                SharedMonitoringState.updateRestrictedPackages()
                updateBedtimeStatus(prefs)
                updatePomodoroStatus(prefs)

                usageStatsCache = null
                lastUsageCacheTime = 0L
                lastUsageFetchTime = 0L
                SharedMonitoringState.dailyUsageCache.clear()

                lastForegroundApp?.let { pkg ->
                    packageChangeFlow.tryEmit(pkg)
                }

            } catch (e: Exception) {
            }
        }
    }

    private fun getBankingAppsCount(): Int {
        return SharedMonitoringState.FINANCIAL_APPS.count { pkg ->
            com.etrisad.zenith.util.InstalledAppsCache.isPackageInstalled(this, pkg)
        }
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
        reelsShieldOverlay = ReelsShieldOverlayManager(this)
        reelsShield = ReelsShieldController(this, preferencesRepository, reelsShieldOverlay)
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
                SharedMonitoringState.performanceLevel = preferences.performanceLevel
                val cfg = preferences.buildPerformanceConfig()
                SharedMonitoringState.performanceConfig = cfg
                com.etrisad.zenith.util.ScreenUsageHelper.updateCacheDuration(cfg.usageStatsCacheMs)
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
                reelsTrackingWanted = preferences.reelsShieldEnabled && !preferences.accessibilityLimitedMode
                reelsShield.updatePreferences(preferences)
                applyAccessibilityServiceInfo(preferences.accessibilityLimitedMode)
                SharedMonitoringState.updateRestrictedPackages()
                if (trackingPrefsChanged) {
                    com.etrisad.zenith.util.ScreenUsageHelper.clearCache()
                    lastGlobalUsageCacheTime = 0L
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

                val startParts = preferences.bedtimeStartTime.split(":")
                val endParts = preferences.bedtimeEndTime.split(":")
                SharedMonitoringState.cachedBedtimeStartMinutes = (startParts.getOrNull(0)?.toIntOrNull() ?: 22) * 60 + (startParts.getOrNull(1)?.toIntOrNull() ?: 0)
                SharedMonitoringState.cachedBedtimeEndMinutes = (endParts.getOrNull(0)?.toIntOrNull() ?: 7) * 60 + (endParts.getOrNull(1)?.toIntOrNull() ?: 0)

                updateBedtimeStatus(preferences)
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
                    checkBankingAppsNotification()
                } catch (_: Exception) {}
            }
        }
    }

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

    private var lastA11yEventProcessedTime = 0L
    private val lastA11yPackageTime = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val lastBankingNotificationTime = java.util.concurrent.ConcurrentHashMap<String, Long>()

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        lastEventTime = System.currentTimeMillis()
        if (!AppStateHolder.isScreenOn.value && !AppStateHolder.refreshInteractiveState(this)) return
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
        } else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            reelsShield.handleScriptEvent(event)
            reelsShield.onContentChanged(event, packageName)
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
        }
        AppStateHolder.foregroundApp.value = packageName

        val isLauncher = isHomeLauncherPackage(packageName)
        if (!isLauncher && !InterceptOverlayManager.isSystemUiPackage(packageName) && !isKeyboardApp(packageName)) {
            bypassRecheckJob?.cancel()
            overlayManager.cancelPendingLauncherHide()
        }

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

    private fun showFinancialAppPreventionNotification() {
        val channelId = "zenith_banking_channel"
        if (notificationManager.getNotificationChannel(channelId) == null) {
            val channel = NotificationChannel(
                channelId, "Banking App Safety", NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Reminders to turn off Zenith accessibility before using banking apps"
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
                description = "Reminders to turn off Zenith accessibility before using banking apps"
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
                description = "Persistent reminder when Zenith accessibility service is active"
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
        if (currentApp != packageName && !InterceptOverlayManager.isSystemUiPackage(currentApp) && !isKeyboardApp(currentApp)) {
            SharedMonitoringState.strictLockAllowZenith = false
        }
        val isNoise = InterceptOverlayManager.isSystemUiPackage(currentApp) ||
            isKeyboardApp(currentApp) || currentApp == packageName
        if (!isNoise) {
            ShieldLatencyTracker.onDetected(currentApp, "a11y")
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
        if (currentApp == lastForegroundApp && InterceptOverlayManager.isShowing) return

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
            val bypassedPkg = currentApp
            if (isLauncher) {
                if (InterceptOverlayManager.isShowing && !InterceptOverlayManager.isStrictLockOverlayShowing) {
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
            val s = shield ?: SharedMonitoringState.allShieldsCache[currentPkg] ?: shieldRepository.getShieldByPackageName(currentPkg)
            if (s?.isAutoQuitEnabled == true) {
                if (!SharedMonitoringState.autoQuitTracker.wasClosed(currentPkg)) {
                    SharedMonitoringState.autoQuitTracker.markClosed(currentPkg)
                    synchronized(allowedApps) { allowedApps.remove(currentPkg) }
                    lastKickTime = System.currentTimeMillis()
                    lastKickedPackage = currentPkg
                    goToHomeScreen()
                    if (s.isDelayAppEnabled) {
                        val updated = s.copy(lastDelayStartTimestamp = 0L)
                        shieldRepository.updateShield(updated)
                        currentShieldCache = updated
                    }
                } else if (!InterceptOverlayManager.isShowing) {
                    if (!checkSchedules(currentPkg)) {
                        checkIfAppIsShielded(currentPkg)
                    }
                }
            } else if (!InterceptOverlayManager.isShowing) {
                if (!checkSchedules(currentPkg)) {
                    checkIfAppIsShielded(currentPkg)
                }
            }
        } else {
            val s = shield ?: SharedMonitoringState.allShieldsCache[currentPkg]
            if (s != null && !isPaused(s)) {
                val limitMs = s.timeLimitMinutes * 60 * 1000L
                if (limitMs > 0) {
                    val totalUsage = getTotalUsageToday(currentPkg)
                    if (totalUsage >= limitMs) {
                        val allowedUntil = allowedApps[currentPkg]
                        if (allowedUntil == null || allowedUntil == 0L || currentTime > allowedUntil) {
                            if (s.isAutoQuitEnabled) {
                                if (!SharedMonitoringState.autoQuitTracker.wasClosed(currentPkg)) {
                                    SharedMonitoringState.autoQuitTracker.markClosed(currentPkg)
                                    synchronized(allowedApps) { allowedApps.remove(currentPkg) }
                                    lastKickTime = System.currentTimeMillis()
                                    lastKickedPackage = currentPkg
                                    goToHomeScreen()
                                } else if (!InterceptOverlayManager.isShowing) {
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
        val isDailyTargetBlocking = SharedMonitoringState.currentPreferences?.let { it.blockAppsOnTargetReached && it.screenTimeTargetMinutes > 0 } == true
        val shouldCheckAppSchedules = ((isBedtimeBlocking && currentApp !in SharedMonitoringState.bedtimeWhitelistedPackages) || SharedMonitoringState.isPomodoroActive || isDailyTargetBlocking || currentTime > allowedUntil)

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

            if (targetPackageName == InterceptOverlayManager.lastKickedPackage && System.currentTimeMillis() - InterceptOverlayManager.lastKickTime < 500) {
                return
            }
            if (targetPackageName == InterceptOverlayManager.lastClosedPackage && System.currentTimeMillis() - InterceptOverlayManager.lastClosedTime < 2000) {
                return
            }
            if (targetPackageName == InterceptOverlayManager.lastHiddenPackage && System.currentTimeMillis() - InterceptOverlayManager.lastHiddenTime < 2000) {
                return
            }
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
                val delayDurationSeconds = if (isBlockListApp) 0 else prefs.delayAppDurationSeconds

                if (effectiveShield.type == FocusType.SHIELD && effectiveShield.isAutoQuitEnabled &&
                    effectiveShield.timeLimitMinutes > 0 &&
                    totalUsageToday >= effectiveShield.timeLimitMinutes * 60 * 1000L &&
                    !SharedMonitoringState.autoQuitTracker.wasClosed(targetPackageName)
                ) {
                    SharedMonitoringState.autoQuitTracker.markClosed(targetPackageName)
                    synchronized(allowedApps) { allowedApps.remove(targetPackageName) }
                    lastKickTime = System.currentTimeMillis()
                    lastKickedPackage = targetPackageName
                    goToHomeScreen()
                    return
                }

                OverlayLogBuffer.d("Zenith_HPC", "SHOWING overlay for: $targetPackageName (shield=${effectiveShield?.type})")
                ShieldLatencyTracker.onShowRequested(targetPackageName, "shield")
                overlayActionHandler.showShieldOverlay(
                    targetPackageName = targetPackageName,
                    shield = effectiveShield,
                    isBlockListApp = isBlockListApp,
                    delayDurationSeconds = delayDurationSeconds,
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

    private fun getTotalGlobalUsageToday(): Long {
        val currentTime = System.currentTimeMillis()
        val cfg = SharedMonitoringState.performanceConfig
        val cacheDuration = (cfg.usageStatsCacheMs / 2).coerceIn(15000L, 60000L)

        if (currentTime - lastGlobalUsageCacheTime < cacheDuration) {
            return cachedTotalGlobalUsage
        }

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

        val todayDateStr = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(
            currentTime,
            SharedMonitoringState.cachedDayStartHour,
            SharedMonitoringState.cachedDayStartMinute
        )
        val elapsedToday = (currentTime - SharedMonitoringState.getStartOfDay()).coerceAtLeast(0L)
        val globalCap = elapsedToday
        cachedTotalGlobalUsage = totalToday.coerceAtMost(globalCap)
        lastGlobalUsageCacheTime = currentTime
        return cachedTotalGlobalUsage
    }

    private fun getTotalUsageToday(packageName: String): Long {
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
            return systemNow
        }

        val currentTime = System.currentTimeMillis()
        val cfg = SharedMonitoringState.performanceConfig
        val cacheDuration = cfg.usageStatsCacheMs.coerceIn(30000L, 3600000L)

        if (currentTime - lastUsageCacheTime > cacheDuration && currentTime - SharedMonitoringState.lastDailyUsageFetchTime > cacheDuration) {
            val detailedUsage = com.etrisad.zenith.util.ScreenUsageHelper.fetchDetailedUsageToday(usageStatsManager, dayStartHour = SharedMonitoringState.cachedDayStartHour, dayStartMinute = SharedMonitoringState.cachedDayStartMinute)
            val tempMap = detailedUsage.appUsageMap

            SharedMonitoringState.dailyUsageCache.clear()
            val todayStart = SharedMonitoringState.getStartOfDay()
            val timeSinceMidnight = currentTime - todayStart

            val todayDateStr = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(
                currentTime,
                SharedMonitoringState.cachedDayStartHour,
                SharedMonitoringState.cachedDayStartMinute
            )
            tempMap.forEach { (pkg, time) ->
                val cap = timeSinceMidnight
                val cappedTime = if (time > cap) cap else time
                if (cappedTime > 0) SharedMonitoringState.dailyUsageCache[pkg] = cappedTime
            }
            lastUsageCacheTime = currentTime
            SharedMonitoringState.lastDailyUsageFetchTime = currentTime
        }

        return SharedMonitoringState.dailyUsageCache[packageName] ?: 0L
    }

    private fun getSystemUsageToday(packageName: String): Long {
        return SharedMonitoringState.dailyUsageCache[packageName] ?: 0L
    }

    private fun isHomeLauncherPackage(pkg: String): Boolean = SharedMonitoringState.isHomeScreen(pkg)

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

        if (SharedMonitoringState.isPomodoroActive &&
            !SharedMonitoringState.isPomodoroBreakActive &&
            !SharedMonitoringState.isPomodoroPaused
        ) {
            val allowedInPomodoro = pkg in SharedMonitoringState.pomodoroAllowedPackages &&
                !SharedMonitoringState.pomodoroBlockAllowedApps
            if (!allowedInPomodoro) return true
        }

        if (prefs != null && prefs.blockAppsOnTargetReached && prefs.screenTimeTargetMinutes > 0 &&
            getTotalGlobalUsageToday() >= prefs.screenTimeTargetMinutes * 60_000L
        ) {
            return true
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

    private fun goToHomeScreen() {
        val currentPkg = lastForegroundApp
        val closedTarget = InterceptOverlayManager.lastClosedPackage ?: currentPkg
        performGlobalAction(GLOBAL_ACTION_HOME)
        if (closedTarget != null && !isHomeLauncherPackage(closedTarget) && closedTarget != packageName) {
            schedulePostCloseMultiWindowRecheck(closedTarget)
        }
    }

    private fun schedulePostCloseMultiWindowRecheck(closedPackage: String) {
        postCloseRecheckJob?.cancel()
        postCloseRecheckJob = serviceScope.launch {
            delay(2_150L)
            if (!AppStateHolder.isScreenOn.value || InterceptOverlayManager.isShowing) {
                return@launch
            }
            val visibleNow = LinkedHashSet<String>().apply {
                addAll(getVisibleApplicationPackages())
                addAll(foregroundTracker.queryActivePackages(usageStatsManager))
            }
            if (closedPackage in visibleNow && isBlockingCandidate(closedPackage)) {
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

    private fun updateBedtimeStatus(prefs: UserPreferences) {
        val currentTime = System.currentTimeMillis()
        val currentDay: Int
        val currentMinutes: Int
        val yesterdayDay: Int

        synchronized(reusableCalendar) {
            reusableCalendar.timeInMillis = currentTime
            currentDay = reusableCalendar.get(Calendar.DAY_OF_WEEK)
            currentMinutes = reusableCalendar.get(Calendar.HOUR_OF_DAY) * 60 + reusableCalendar.get(Calendar.MINUTE)
            reusableCalendar.add(Calendar.DAY_OF_YEAR, -1)
            yesterdayDay = reusableCalendar.get(Calendar.DAY_OF_WEEK)
        }

        val startMinutes = SharedMonitoringState.cachedBedtimeStartMinutes
        val endMinutes = SharedMonitoringState.cachedBedtimeEndMinutes

        var active = false
        var windDownActive = false

        if (prefs.bedtimeEnabled) {
            if (startMinutes <= endMinutes) {
                if (currentDay in prefs.bedtimeDays) {
                    active = currentMinutes in startMinutes until endMinutes
                }
            } else {
                if (currentDay in prefs.bedtimeDays && currentMinutes >= startMinutes) {
                    active = true
                } else if (yesterdayDay in prefs.bedtimeDays && currentMinutes < endMinutes) {
                    active = true
                }
            }

            if (!active) {
                val windDownStartMinutes = (startMinutes - 30 + 1440) % 1440
                if (windDownStartMinutes < startMinutes) {
                    if (currentDay in prefs.bedtimeDays) {
                        windDownActive = currentMinutes in windDownStartMinutes until startMinutes
                    }
                } else {
                    if (currentDay in prefs.bedtimeDays && currentMinutes >= windDownStartMinutes) {
                        windDownActive = true
                    } else if (yesterdayDay in prefs.bedtimeDays && currentMinutes < startMinutes) {
                        windDownActive = true
                    }
                }
            }
        }

        val wasWindDownActive = SharedMonitoringState.isWindDownActive
        if (windDownActive && !wasWindDownActive) {
            SharedMonitoringState.windDownUsedPackages.clear()
            if (prefs.bedtimeNotificationEnabled) {
                sendWindDownNotification()
            }
        }

        SharedMonitoringState.isBedtimeActive = active
        SharedMonitoringState.isWindDownActive = windDownActive
        SharedMonitoringState.isBedtimeBlockingActive = active || (windDownActive && prefs.bedtimeWindDownEnabled)

        updateDndAndWindDown(
            active && prefs.bedtimeDndEnabled,
            (active || windDownActive) && prefs.bedtimeWindDownEnabled
        )
    }

    private fun updatePomodoroStatus(prefs: UserPreferences) {
        val now = System.currentTimeMillis()
        val isActive = prefs.pomodoroEnabled && prefs.pomodoroSessionEndTimestamp > now
        val isBreak = isActive && prefs.pomodoroBreakEndTimestamp > now
        val isPaused = SharedMonitoringState.isPomodoroPaused

        SharedMonitoringState.isPomodoroActive = isActive
        SharedMonitoringState.isPomodoroBlockingActive = isActive && !isPaused && !prefs.pomodoroRelaxedMode
        SharedMonitoringState.isPomodoroRelaxedMode = isActive && prefs.pomodoroRelaxedMode
        SharedMonitoringState.isPomodoroStrictLockMode = isActive && prefs.pomodoroStrictLockMode && !prefs.pomodoroRelaxedMode
        SharedMonitoringState.pomodoroSessionEndTimestamp = if (isActive) prefs.pomodoroSessionEndTimestamp else 0L
        SharedMonitoringState.isPomodoroBreakActive = isBreak
        SharedMonitoringState.pomodoroAllowedPackages = prefs.pomodoroAllowedPackages
        SharedMonitoringState.pomodoroBlockAllowedApps = prefs.pomodoroBlockAllowedApps
        if (InterceptOverlayManager.isStrictLockOverlayShowing &&
            (!isActive || isBreak || isPaused || !SharedMonitoringState.isPomodoroStrictLockMode)) {
            overlayManager.hideOverlay(animated = false, recordCooldown = false)
        } else if (SharedMonitoringState.isPomodoroStrictLockMode && !isBreak && !isPaused &&
            !InterceptOverlayManager.isStrictLockOverlayShowing) {
            val fg = lastForegroundApp ?: packageName
            if (fg !in SharedMonitoringState.pomodoroAllowedPackages) {
                serviceScope.launch {
                    checkSchedules(fg)
                }
            }
        }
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
            InterceptOverlayManager.isShowing &&
            !InterceptOverlayManager.isStrictLockOverlayShowing
        ) {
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
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            currentShieldCache = null
            lastUsageFetchTime = 0L
            usageStatsCache = null
            lastUsageCacheTime = 0L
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
        cancelAccessibilityActivePersistentNotification()
        bypassRecheckJob?.cancel()
        bypassRecheckJob = null
        postCloseRecheckJob?.cancel()
        postCloseRecheckJob = null
        try {
            overlayManager.hideOverlay(recordCooldown = false)
            overlayManager.destroy()
            reelsShield.destroy()
        } catch (_: Exception) {}
        serviceJob.cancel()
    }
}
