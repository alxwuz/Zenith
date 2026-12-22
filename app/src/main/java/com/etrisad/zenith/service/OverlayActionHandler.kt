package com.etrisad.zenith.service

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.view.inputmethod.InputMethodManager
import com.etrisad.zenith.data.local.database.OverlayLogBuffer
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.HourlyUsageEntity
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.entity.isActiveToday
import com.etrisad.zenith.data.local.entity.WebsiteUsageEntity
import com.etrisad.zenith.data.preferences.MindfulGatewayDefaults
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.ui.components.overlay.PomodoroAfterType
import com.etrisad.zenith.ui.components.overlay.SessionUsageOverlayManager
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.data.website.WebsiteStateHolder
import com.etrisad.zenith.service.AppStateHolder
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.ScreenUsageHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

class OverlayActionHandler(
    private val shieldRepository: ShieldRepository,
    private val overlayManager: InterceptOverlayManager,
    private val sessionUsageOverlayManager: SessionUsageOverlayManager,
    private val packageManager: PackageManager,
    private val inputMethodManager: InputMethodManager,
    private val contextPkg: String,
    private val scope: CoroutineScope,
    private val goToHomeScreen: () -> Unit,
    private val quitWebsite: () -> Unit = goToHomeScreen,
    private val getForegroundAppName: () -> String?,
    private val recheckShield: (String) -> Unit,
    private val getTotalUsageToday: (String) -> Long,
    private val getTotalGlobalUsageToday: () -> Long,
    private val preferencesRepository: UserPreferencesRepository? = null,
) {
    private val allowedApps get() = shieldRepository.allowedApps
    private val mindfulGatewayStates get() = shieldRepository.mindfulGatewayStates
    private val reusableCalendar = Calendar.getInstance()
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val allowedSessionHandlers = ConcurrentHashMap<String, Runnable>()
    private val pausedBrowserSessions = ConcurrentHashMap<String, Long>()
    private val websiteDismissHandlers = ConcurrentHashMap<String, Runnable>()
    private val pausedWebsiteSessions = ConcurrentHashMap<String, Long>()

    private companion object {
        private const val WEBSITE_DISMISS_GRACE_MS = 60_000L
    }
    private fun publishShieldUpdate(
        updated: ShieldEntity?,
        updateShieldCache: (ShieldEntity?) -> Unit
    ) {
        try {
            if (updated != null && !WebsiteRepository.isWebsitePackageName(updated.packageName)) {
                SharedMonitoringState.allShieldsCache =
                    SharedMonitoringState.allShieldsCache + (updated.packageName to updated)
            }
        } catch (_: Exception) {}
        updateShieldCache(updated)
    }

    fun cancelPendingTimers() {
        allowedSessionHandlers.values.forEach { mainHandler.removeCallbacks(it) }
        allowedSessionHandlers.clear()
        websiteDismissHandlers.values.forEach { mainHandler.removeCallbacks(it) }
        websiteDismissHandlers.clear()
        pausedWebsiteSessions.clear()
        pausedBrowserSessions.clear()
    }

    private var keyboardPackages = emptySet<String>()
    private var lastKeyboardRefreshTime = 0L

    fun isKeyboardApp(packageName: String): Boolean {
        val currentTime = System.currentTimeMillis()
        if (keyboardPackages.isEmpty() || currentTime - lastKeyboardRefreshTime > 600000) {
            try {
                keyboardPackages = inputMethodManager.enabledInputMethodList.map { it.packageName }.toSet()
                lastKeyboardRefreshTime = currentTime
            } catch (_: Exception) {}
        }
        return packageName in keyboardPackages
    }

    fun isPaused(shield: ShieldEntity): Boolean {
        if (!shield.isPaused) return false
        if (shield.pauseEndTimestamp == 0L) return true
        return System.currentTimeMillis() < shield.pauseEndTimestamp
    }

    fun getMindfulShield(packageName: String, appName: String): ShieldEntity {
        val existing = mindfulGatewayStates[packageName]
        val currentTime = System.currentTimeMillis()

        if (existing == null) {
            val gatewayPrefs = SharedMonitoringState.currentPreferences
            val maxEmergencyUses = gatewayPrefs?.mindfulGatewayMaxEmergencyUses
                ?: MindfulGatewayDefaults.MAX_EMERGENCY_USES
            val endOverlayEnabled = gatewayPrefs?.mindfulGatewayEndOverlayEnabled
                ?: MindfulGatewayDefaults.END_OVERLAY_ENABLED
            val autoQuitEnabled = (gatewayPrefs?.mindfulGatewayAutoQuitEnabled
                ?: MindfulGatewayDefaults.AUTO_QUIT_ENABLED) || !endOverlayEnabled
            val newShield = ShieldEntity(
                packageName = packageName,
                appName = appName,
                timeLimitMinutes = -1,
                maxUsesPerPeriod = gatewayPrefs?.mindfulGatewayMaxUses
                    ?: MindfulGatewayDefaults.MAX_USES_PER_PERIOD,
                refreshPeriodMinutes = gatewayPrefs?.mindfulGatewayRefreshMinutes
                    ?: MindfulGatewayDefaults.REFRESH_PERIOD_MINUTES,
                maxEmergencyUses = maxEmergencyUses,
                emergencyUseCount = maxEmergencyUses,
                isRemindersEnabled = gatewayPrefs?.mindfulGatewayRemindersEnabled
                    ?: MindfulGatewayDefaults.REMINDERS_ENABLED,
                isStrictModeEnabled = gatewayPrefs?.mindfulGatewayStrictModeEnabled
                    ?: MindfulGatewayDefaults.STRICT_MODE_ENABLED,
                isEndOverlayEnabled = endOverlayEnabled,
                isPausePointEnabled = gatewayPrefs?.mindfulGatewayPausePointEnabled
                    ?: MindfulGatewayDefaults.PAUSE_POINT_ENABLED,
                isAutoQuitEnabled = autoQuitEnabled,
                lastPeriodResetTimestamp = currentTime,
                lastEmergencyRechargeTimestamp = currentTime,
                lastUsedTimestamp = currentTime
            )
            mindfulGatewayStates[packageName] = newShield
            return newShield
        }

        var updated = existing
        val rechargeDurationMillis = (SharedMonitoringState.currentPreferences?.emergencyRechargeDurationMinutes ?: 60) * 60 * 1000L
        if (updated.emergencyUseCount < updated.maxEmergencyUses && rechargeDurationMillis > 0) {
            val effectiveLastRecharge = if (updated.lastEmergencyRechargeTimestamp == 0L) currentTime else updated.lastEmergencyRechargeTimestamp
            val timeSinceLastRecharge = currentTime - effectiveLastRecharge
            if (timeSinceLastRecharge >= rechargeDurationMillis) {
                val chargesToAdd = (timeSinceLastRecharge / rechargeDurationMillis).toInt()
                updated = updated.copy(
                    emergencyUseCount = (updated.emergencyUseCount + chargesToAdd).coerceAtMost(updated.maxEmergencyUses),
                    lastEmergencyRechargeTimestamp = effectiveLastRecharge + (chargesToAdd * rechargeDurationMillis)
                )
            }
        }

        if (currentTime - updated.lastPeriodResetTimestamp > updated.refreshPeriodMinutes * 60 * 1000L) {
            updated = updated.copy(
                currentPeriodUses = 0,
                lastPeriodResetTimestamp = currentTime
            )
        }

        mindfulGatewayStates[packageName] = updated
        return updated
    }

    fun getAppName(packageName: String): String {
        if (WebsiteRepository.isWebsitePackageName(packageName)) {
            val domain = WebsiteRepository.extractDomainFromPackageName(packageName)
            return WebsiteRepository.getDisplayName(domain)
        }
        return try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        } catch (_: Exception) { packageName }
    }

    fun showShieldOverlay(
        targetPackageName: String,
        shield: ShieldEntity,
        isMindfulGateway: Boolean,
        delayDurationSeconds: Int,
        totalUsageToday: Long,
        totalGlobalUsageToday: Long,
        updateShieldCache: (ShieldEntity?) -> Unit,
        getTotalUsageTodayFn: () -> Long,
    ) {
        if (!AppStateHolder.isScreenOn.value) {
            return
        }
        if (shield.type == FocusType.GOAL && !shield.isGoalOverlayEnabled) {
            return
        }
        OverlayLogBuffer.d("OverlayAct", "showShieldOverlay: $targetPackageName (shield type=${shield.type})")
        val shieldWithTimestamp = processDelayForShield(shield, isMindfulGateway, delayDurationSeconds, targetPackageName)

        if (targetPackageName.startsWith("zenith-web:")) {
            WebsiteStateHolder.let { holder ->
                if (holder.lastBrowserPackage != null) {
                    scope.launch(Dispatchers.Main) {
                        sessionUsageOverlayManager.pauseSessionTimer(targetPackageName)
                    }
                }
            }
        }

        scope.launch(Dispatchers.Main) {
            overlayManager.showOverlay(
                packageName = targetPackageName,
                appName = shield.appName,
                shield = shieldWithTimestamp,
                totalUsageToday = totalUsageToday,
                totalGlobalUsageToday = totalGlobalUsageToday,
                delayDurationSeconds = delayDurationSeconds,
                onAllowUse = { minutes, isEmergency ->
                    handleAllowUse(
                        targetPackageName, shieldWithTimestamp, isMindfulGateway,
                        minutes, isEmergency, updateShieldCache, getTotalUsageTodayFn
                    )
                },
                onCloseApp = {
                    handleCloseApp(targetPackageName, updateShieldCache)
                },
                onGoalDismiss = {
                    val goalAllowedEnd = System.currentTimeMillis() + (shieldWithTimestamp.timeLimitMinutes * 60 * 1000L)
                    allowedApps[targetPackageName] = goalAllowedEnd

                    val currentPrefs = SharedMonitoringState.currentPreferences
                    if (currentPrefs?.sessionUsageOverlayEnabled == true) {
                        val isGoal = shieldWithTimestamp.type == FocusType.GOAL
                        val limitMillis = (shieldWithTimestamp.timeLimitMinutes) * 60 * 1000L
                        if (isGoal) {
                            ScreenUsageHelper.clearCache()
                            SharedMonitoringState.lastDailyUsageFetchTime = 0L
                        }
                        val currentUsage = getTotalUsageTodayFn()

                        val shouldShowHUD = !(isGoal && (!shieldWithTimestamp.isHUDEnabled || ((currentUsage >= limitMillis || SharedMonitoringState.notifiedGoals.contains(targetPackageName)) && limitMillis > 0)))
                        if (shouldShowHUD) {
                            val duration = shieldWithTimestamp.timeLimitMinutes
                            val currentUsageSeconds = (currentUsage / 1000).toInt()

                            scope.launch(Dispatchers.Main) {
                                sessionUsageOverlayManager.showHUD(
                                    targetPackageName,
                                    duration,
                                    currentPrefs.sessionUsageOverlaySize,
                                    currentPrefs.sessionUsageOverlayOpacity,
                                    isGoal = true,
                                    initialSeconds = currentUsageSeconds,
                                    onSessionEnd = {
                                        allowedApps.remove(targetPackageName)
                                        restoreBrowserFromWebsite()
                                    }
                                )
                                sessionUsageOverlayManager.updateHUDUsage(targetPackageName, currentUsage)
                            }
                        }
                    }
                }
            )
        }
    }

    fun restoreBrowserFromWebsite() {
        val browserPkg = WebsiteStateHolder.lastBrowserPackage
        val fg = getForegroundAppName()
        if (browserPkg != null && (fg == browserPkg || (fg != null && WebsiteRepository.isKnownBrowser(fg)))) {
            scope.launch(Dispatchers.Main) {
                sessionUsageOverlayManager.updateForegroundApp(browserPkg)
            }
            if (!resumeBrowserSession(browserPkg)) {
                recheckShield(browserPkg)
            }
        }
    }

    private fun processDelayForShield(
        shield: ShieldEntity,
        isMindfulGateway: Boolean,
        delayDurationSeconds: Int,
        targetPackageName: String,
    ): ShieldEntity {
        if (!shield.isDelayAppEnabled) return shield

        val currentTime = System.currentTimeMillis()
        val lastAction = shield.lastDelayStartTimestamp
        val lastSessionEnd = shield.lastSessionEndTimestamp
        val gracePeriodMillis = 15 * 1000L
        val isGracePeriodActive = lastSessionEnd != 0L && (currentTime - lastSessionEnd < gracePeriodMillis)

        return if (isGracePeriodActive) {
            val updated = shield.copy(lastDelayStartTimestamp = currentTime - (delayDurationSeconds * 1000L) - 1000)
            if (!isMindfulGateway) scope.launch { shieldRepository.updateShield(updated) }
            else mindfulGatewayStates[targetPackageName] = updated
            updated
        } else if (lastAction == 0L) {
            val updated = shield.copy(lastDelayStartTimestamp = currentTime)
            if (!isMindfulGateway) scope.launch { shieldRepository.updateShield(updated) }
            else mindfulGatewayStates[targetPackageName] = updated
            updated
        } else {
            shield
        }
    }

    private fun handleAllowUse(
        targetPackageName: String,
        shieldWithTimestamp: ShieldEntity,
        isMindfulGateway: Boolean,
        minutes: Int,
        isEmergency: Boolean,
        updateShieldCache: (ShieldEntity?) -> Unit,
        getTotalUsageTodayFn: () -> Long,
    ) {
        val currentTimeOnAllow = System.currentTimeMillis()
        val endTime = currentTimeOnAllow + (minutes * 60 * 1000L)
        allowedApps[targetPackageName] = endTime
        postSessionTimer(targetPackageName, endTime, minutes * 60 * 1000L)
        if (targetPackageName.startsWith("zenith-web:")) {
            cancelWebsiteSessionDismiss(targetPackageName)
            val browserPkg = WebsiteStateHolder.lastBrowserPackage
            if (browserPkg != null && !pausedBrowserSessions.containsKey(browserPkg)) {
                pausedBrowserSessions[browserPkg] = minutes * 60 * 1000L
            }
            WebsiteStateHolder.recordWebsiteSessionStart(targetPackageName)
        }

        scope.launch {
            if (isMindfulGateway) {
                val currentMindful = mindfulGatewayStates[targetPackageName] ?: shieldWithTimestamp
                val updatedMindful = if (isEmergency) {
                    currentMindful.copy(
                        emergencyUseCount = (currentMindful.emergencyUseCount - 1).coerceAtLeast(0),
                        lastEmergencyRechargeTimestamp = if (currentMindful.emergencyUseCount == currentMindful.maxEmergencyUses) currentTimeOnAllow else currentMindful.lastEmergencyRechargeTimestamp,
                        lastSessionEndTimestamp = currentTimeOnAllow
                    )
                } else {
                    val periodExpired = currentTimeOnAllow - currentMindful.lastPeriodResetTimestamp > currentMindful.refreshPeriodMinutes * 60 * 1000L
                    currentMindful.copy(
                        currentPeriodUses = if (periodExpired) 1 else currentMindful.currentPeriodUses + 1,
                        lastPeriodResetTimestamp = if (periodExpired) currentTimeOnAllow else currentMindful.lastPeriodResetTimestamp,
                        lastSessionEndTimestamp = currentTimeOnAllow
                    )
                }
                mindfulGatewayStates[targetPackageName] = updatedMindful
            } else {
                val currentShield = shieldRepository.getShieldByPackageName(targetPackageName)
                if (currentShield != null) {
                    val updatedShield = if (isEmergency) {
                        currentShield.copy(
                            emergencyUseCount = (currentShield.emergencyUseCount - 1).coerceAtLeast(0),
                            lastEmergencyRechargeTimestamp = if (currentShield.emergencyUseCount == currentShield.maxEmergencyUses) System.currentTimeMillis() else currentShield.lastEmergencyRechargeTimestamp,
                            lastDelayStartTimestamp = 0L,
                            lastSessionEndTimestamp = currentTimeOnAllow
                        )
                    } else {
                        currentShield.copy(
                            currentPeriodUses = if (System.currentTimeMillis() - currentShield.lastPeriodResetTimestamp > currentShield.refreshPeriodMinutes * 60 * 1000L) 1 else currentShield.currentPeriodUses + 1,
                            lastPeriodResetTimestamp = if (System.currentTimeMillis() - currentShield.lastPeriodResetTimestamp > currentShield.refreshPeriodMinutes * 60 * 1000L) System.currentTimeMillis() else currentShield.lastPeriodResetTimestamp,
                            lastDelayStartTimestamp = 0L,
                            lastSessionEndTimestamp = currentTimeOnAllow
                        )
                    }
                    shieldRepository.updateShield(updatedShield)
                    publishShieldUpdate(updatedShield, updateShieldCache)
                }
            }

            val currentPrefs = SharedMonitoringState.currentPreferences ?: return@launch
            if (currentPrefs.sessionUsageOverlayEnabled) {
                val isGoal = shieldWithTimestamp.type == FocusType.GOAL
                val limitMillis = (shieldWithTimestamp.timeLimitMinutes) * 60 * 1000L
                if (isGoal) {
                    ScreenUsageHelper.clearCache()
                    SharedMonitoringState.lastDailyUsageFetchTime = 0L
                }
                val currentUsage = getTotalUsageTodayFn()

                val shouldShowHUD = !(isGoal && (!shieldWithTimestamp.isHUDEnabled || ((currentUsage >= limitMillis || SharedMonitoringState.notifiedGoals.contains(targetPackageName)) && limitMillis > 0)))
                if (shouldShowHUD) {
                    val duration = if (isGoal) shieldWithTimestamp.timeLimitMinutes else minutes
                    val currentUsageSeconds = (currentUsage / 1000).toInt()

                    scope.launch(Dispatchers.Main) {
                        sessionUsageOverlayManager.showHUD(
                            targetPackageName,
                            duration,
                            currentPrefs.sessionUsageOverlaySize,
                            currentPrefs.sessionUsageOverlayOpacity,
                            isGoal = isGoal,
                            initialSeconds = if (isGoal) currentUsageSeconds else 0,
                            onSessionEnd = {
                                allowedApps.remove(targetPackageName)
                                restoreBrowserFromWebsite()
                            }
                        )
                        if (isGoal) {
                            sessionUsageOverlayManager.updateHUDUsage(targetPackageName, currentUsage)
                        }
                    }
                }
            }
        }
    }

    private fun postSessionTimer(packageName: String, endTime: Long, delayMs: Long) {
        allowedSessionHandlers[packageName]?.let { mainHandler.removeCallbacks(it) }
        val runnable = createSessionTimerRunnable(packageName, endTime)
        mainHandler.postDelayed(runnable, delayMs)
        allowedSessionHandlers[packageName] = runnable
    }

    private fun createSessionTimerRunnable(packageName: String, expectedEndTime: Long): Runnable {
        return Runnable {
            if (!AppStateHolder.isScreenOn.value) {
                return@Runnable
            }
            if (allowedApps[packageName] != expectedEndTime) return@Runnable // extended or ended meanwhile
            val fg = getForegroundAppName()
            val isWebsitePackage = packageName.startsWith("zenith-web:")
            if (isWebsitePackage) {
                val activeDomain = WebsiteStateHolder.currentWebsiteDomain.value
                val sessionDomain = packageName.removePrefix("zenith-web:")
                if (activeDomain == null || !WebsiteRepository.domainsMatch(activeDomain, sessionDomain)) {
                    allowedApps.remove(packageName)
                    sessionUsageOverlayManager.hideHUD(packageName, invokeOnSessionEnd = false)
                    return@Runnable
                }
                if (fg == null || !WebsiteRepository.isKnownBrowser(fg)) {
                    saveWebsiteSessionUsage(packageName)
                    allowedApps.remove(packageName)
                    scope.launch(Dispatchers.Main) {
                        sessionUsageOverlayManager.hideHUD(packageName)
                    }
                    return@Runnable
                }
            } else if (fg != packageName) {
                return@Runnable
            }
            if (InterceptOverlayManager.isShowing && InterceptOverlayManager.currentPackage != packageName) {
                return@Runnable
            }
            if (packageName.startsWith("zenith-web:")) {
                saveWebsiteSessionUsage(packageName)
            }
            allowedApps.remove(packageName)
            val s = SharedMonitoringState.allShieldsCache[packageName]
            val mindful = mindfulGatewayStates[packageName]
            val shield = s ?: mindful
            if (shield == null) {
                sessionUsageOverlayManager.hideHUD(packageName, invokeOnSessionEnd = false)
                return@Runnable
            }
            sessionUsageOverlayManager.hideHUD(packageName, invokeOnSessionEnd = false)
            if (isPaused(shield) || !shield.isActiveToday()) return@Runnable
            if (shield.isAutoQuitEnabled) {
                goToHomeScreen()
            } else {
                showShieldOverlay(
                    targetPackageName = packageName,
                    shield = shield,
                    isMindfulGateway = s == null,
                    delayDurationSeconds = 0,
                    totalUsageToday = getTotalUsageToday(packageName),
                    totalGlobalUsageToday = getTotalGlobalUsageToday(),
                    updateShieldCache = {},
                    getTotalUsageTodayFn = {
                        if (shield.type == FocusType.GOAL && SharedMonitoringState.notifiedGoals.contains(packageName)) {
                            Long.MAX_VALUE
                        } else {
                            getTotalUsageToday(packageName)
                        }
                    }
                )
            }
        }
    }

    fun pauseBrowserSession(browserPackage: String) {
        val endTime = allowedApps[browserPackage]
        if (endTime != null && System.currentTimeMillis() < endTime) {
            pausedBrowserSessions[browserPackage] = endTime - System.currentTimeMillis()
            allowedSessionHandlers[browserPackage]?.let { mainHandler.removeCallbacks(it) }
            allowedSessionHandlers.remove(browserPackage)
            allowedApps.remove(browserPackage)
            scope.launch(Dispatchers.Main) {
                sessionUsageOverlayManager.pauseSessionTimer(browserPackage)
            }
        }
    }

    private fun resumeBrowserSession(browserPackage: String): Boolean {
        val remaining = pausedBrowserSessions.remove(browserPackage) ?: return false
        if (remaining <= 0) return false
        val savedEndTime = System.currentTimeMillis() + remaining
        allowedApps[browserPackage] = savedEndTime
        postSessionTimer(browserPackage, savedEndTime, remaining)
        scope.launch(Dispatchers.Main) {
            if (sessionUsageOverlayManager.hasActiveSession(browserPackage)) {
                sessionUsageOverlayManager.resumeSessionTimer(browserPackage)
            } else {
                val prefs = SharedMonitoringState.currentPreferences
                if (prefs?.sessionUsageOverlayEnabled == true) {
                    sessionUsageOverlayManager.showHUD(
                        browserPackage,
                        (remaining / 60000L).toInt().coerceAtLeast(1),
                        prefs.sessionUsageOverlaySize,
                        prefs.sessionUsageOverlayOpacity,
                        onSessionEnd = {
                            allowedApps.remove(browserPackage)
                            recheckShield(browserPackage)
                        }
                    )
                }
            }
        }
        return true
    }

    fun endWebsiteSession(websitePkg: String, resumeBrowser: Boolean = true) {
        if (!websitePkg.startsWith("zenith-web:")) return
        websiteDismissHandlers.remove(websitePkg)?.let { mainHandler.removeCallbacks(it) }
        pausedWebsiteSessions.remove(websitePkg)
        saveWebsiteSessionUsage(websitePkg)
        allowedSessionHandlers[websitePkg]?.let { mainHandler.removeCallbacks(it) }
        allowedSessionHandlers.remove(websitePkg)
        allowedApps.remove(websitePkg)
        scope.launch(Dispatchers.Main) {
            sessionUsageOverlayManager.hideHUD(websitePkg)
        }
        if (resumeBrowser) {
            restoreBrowserFromWebsite()
        }
    }

    fun scheduleWebsiteSessionDismiss(websitePkg: String) {
        if (!websitePkg.startsWith("zenith-web:")) return
        val allowedUntil = allowedApps[websitePkg] ?: run {
            if (SharedMonitoringState.currentPreferences?.websiteAutoTrackingEnabled == true) {
                saveWebsiteSessionUsage(websitePkg)
            }
            return
        }
        if (System.currentTimeMillis() >= allowedUntil) return
        if (websiteDismissHandlers.containsKey(websitePkg)) return

        pausedWebsiteSessions[websitePkg] = allowedUntil - System.currentTimeMillis()
        saveWebsiteSessionUsage(websitePkg)
        allowedSessionHandlers[websitePkg]?.let { mainHandler.removeCallbacks(it) }
        allowedSessionHandlers.remove(websitePkg)
        mainHandler.post {
            sessionUsageOverlayManager.pauseSessionTimer(websitePkg)
        }

        val runnable = Runnable {
            websiteDismissHandlers.remove(websitePkg)
            endWebsiteSession(websitePkg, resumeBrowser = true)
        }
        websiteDismissHandlers[websitePkg] = runnable
        mainHandler.postDelayed(runnable, WEBSITE_DISMISS_GRACE_MS)
    }

    fun pauseWebsiteSession(websitePkg: String) {
        if (!websitePkg.startsWith("zenith-web:")) return
        val allowedUntil = allowedApps[websitePkg] ?: run {
            if (SharedMonitoringState.currentPreferences?.websiteAutoTrackingEnabled == true) {
                saveWebsiteSessionUsage(websitePkg)
            }
            return
        }
        if (System.currentTimeMillis() >= allowedUntil) return

        websiteDismissHandlers.remove(websitePkg)?.let { mainHandler.removeCallbacks(it) }
        pausedWebsiteSessions[websitePkg] = allowedUntil - System.currentTimeMillis()
        saveWebsiteSessionUsage(websitePkg)
        allowedSessionHandlers[websitePkg]?.let { mainHandler.removeCallbacks(it) }
        allowedSessionHandlers.remove(websitePkg)
        mainHandler.post {
            sessionUsageOverlayManager.pauseSessionTimer(websitePkg)
        }
    }

    fun cancelWebsiteSessionDismiss(websitePkg: String) {
        if (!websitePkg.startsWith("zenith-web:")) return
        val runnable = websiteDismissHandlers.remove(websitePkg)
        if (runnable != null) {
            mainHandler.removeCallbacks(runnable)
        }
        if (WebsiteStateHolder.stoppedAtScreenOff.remove(websitePkg)) WebsiteStateHolder.recordWebsiteSessionStart(websitePkg)
        val remaining = pausedWebsiteSessions.remove(websitePkg) ?: return
        if (remaining > 0) {
            WebsiteStateHolder.recordWebsiteSessionStart(websitePkg)
            val endTime = System.currentTimeMillis() + remaining
            allowedApps[websitePkg] = endTime
            postSessionTimer(websitePkg, endTime, remaining)
            mainHandler.post {
                sessionUsageOverlayManager.resumeSessionTimer(websitePkg)
                sessionUsageOverlayManager.updateForegroundApp(websitePkg)
            }
        }
    }

    /** Nobody reads a site while the screen is off, so save its time now instead of counting the whole night later. */
    fun stopWebsiteClocks() {
        WebsiteStateHolder.stoppedAtScreenOff.clear()
        WebsiteStateHolder.websiteSessionStarts.keys.toList().forEach {
            saveWebsiteSessionUsage(it)
            WebsiteStateHolder.stoppedAtScreenOff += it
        }
    }

    fun saveWebsiteSessionUsage(websitePkg: String): Long {
        val startTime = WebsiteStateHolder.consumeWebsiteSessionStart(websitePkg) ?: return 0L
        val now = System.currentTimeMillis()
        val elapsed = now - startTime
        if (elapsed <= 1000) return 0L

        val domain = websitePkg.removePrefix("zenith-web:")
        val parts = splitByHour(startTime, now)

        scope.launch {
            try {
                parts.groupBy { it.date }.forEach { (date, dayParts) ->
                    val existing = shieldRepository.getWebsiteUsage(date, domain)
                    shieldRepository.insertWebsiteUsage(
                        WebsiteUsageEntity(
                            date = date,
                            domain = domain,
                            usageTimeMillis = (existing?.usageTimeMillis ?: 0L) + dayParts.sumOf { it.millis },
                            lastUpdated = now
                        )
                    )

                    val existingHours = shieldRepository.getHourlyUsageForDateSync(date)
                        .filter { it.packageName == websitePkg }.associate { it.hour to it.usageTimeMillis }
                    shieldRepository.insertHourlyUsage(dayParts.groupBy { it.hour }.map { (hour, hourParts) ->
                        HourlyUsageEntity(
                            date = date,
                            hour = hour,
                            packageName = websitePkg,
                            usageTimeMillis = (existingHours[hour] ?: 0L) + hourParts.sumOf { it.millis },
                            lastUpdated = now
                        )
                    })
                }
            } catch (e: Exception) {
            }
        }

        return elapsed
    }

    /** "Close App" on any block screen. */
    private fun closeBlockedApp(packageName: String) {
        val now = System.currentTimeMillis()
        InterceptOverlayManager.lastKickTime = now
        InterceptOverlayManager.lastKickedPackage = packageName
        InterceptOverlayManager.lastClosedPackage = packageName
        InterceptOverlayManager.lastClosedTime = now
        OverlayLogBuffer.d("OverlayAct", "closeBlockedApp: $packageName")
        if (WebsiteRepository.isWebsitePackageName(packageName)) quitWebsite() else goToHomeScreen()
    }

    private fun handleCloseApp(
        targetPackageName: String,
        updateShieldCache: (ShieldEntity?) -> Unit,
    ) {
        scope.launch {
            val s = SharedMonitoringState.allShieldsCache[targetPackageName]
                ?: shieldRepository.getShieldByPackageName(targetPackageName)
            if (s != null && s.isDelayAppEnabled) {
                val updated = s.copy(lastDelayStartTimestamp = 0L, lastSessionEndTimestamp = 0L)
                shieldRepository.updateShield(updated)
                publishShieldUpdate(updated, updateShieldCache)
            }
        }
        closeBlockedApp(targetPackageName)
    }

    fun showScheduleOverlay(
        packageName: String,
        schedule: ScheduleEntity,
        totalGlobalUsageToday: Long,
        updateShieldCache: (ShieldEntity?) -> Unit,
        recheckSchedules: (String) -> Unit = {},
    ) {
        if (!AppStateHolder.isScreenOn.value) {
            return
        }
        scope.launch(Dispatchers.Main) {
            val appName = getAppName(packageName)

            overlayManager.showScheduleOverlay(
                packageName = packageName,
                appName = appName,
                schedule = schedule,
                totalGlobalUsageToday = totalGlobalUsageToday,
                onAllowUse = { minutes, isEmergency ->
                    if (isEmergency) {
                        val currentTime = System.currentTimeMillis()
                        allowedApps[packageName] = currentTime + (minutes * 60 * 1000L)

                        scope.launch {
                            val currentSchedule = shieldRepository.getScheduleById(schedule.id) ?: return@launch
                            shieldRepository.updateSchedule(currentSchedule.copy(
                                emergencyUseCount = (currentSchedule.emergencyUseCount - 1).coerceAtLeast(0)
                            ))

                            val currentPrefs = SharedMonitoringState.currentPreferences ?: return@launch
                            if (currentPrefs.sessionUsageOverlayEnabled) {
                                scope.launch(Dispatchers.Main) {
                                    sessionUsageOverlayManager.showHUD(
                                        packageName,
                                        minutes,
                                        currentPrefs.sessionUsageOverlaySize,
                                        currentPrefs.sessionUsageOverlayOpacity,
                                        onSessionEnd = {
                                            allowedApps.remove(packageName)
                                            scope.launch {
                                                checkSchedules(packageName, updateShieldCache, recheckSchedules)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                },
                onCloseApp = { closeBlockedApp(packageName) }
            )
        }
    }

    fun showBedtimeOverlay(packageName: String) {
        if (!AppStateHolder.isScreenOn.value) {
            return
        }
        scope.launch(Dispatchers.Main) {
            val appName = getAppName(packageName)

            overlayManager.showBedtimeOverlay(
                packageName = packageName,
                appName = appName,
                onCloseApp = { closeBlockedApp(packageName) }
            )
        }
    }

    fun showWindDownOverlay(
        packageName: String,
        sessionUsed: Boolean,
        recheckSchedules: (String) -> Unit,
    ) {
        if (!AppStateHolder.isScreenOn.value) {
            return
        }
        scope.launch(Dispatchers.Main) {
            val appName = getAppName(packageName)

            overlayManager.showWindDownOverlay(
                packageName = packageName,
                appName = appName,
                sessionUsed = sessionUsed,
                onAllowUse = { minutes ->
                    val currentTime = System.currentTimeMillis()
                    allowedApps[packageName] = currentTime + (minutes * 60 * 1000L)
                    SharedMonitoringState.windDownUsedPackages[packageName] = true

                    val currentPrefs = SharedMonitoringState.currentPreferences ?: return@showWindDownOverlay
                    if (currentPrefs.sessionUsageOverlayEnabled) {
                        scope.launch(Dispatchers.Main) {
                            sessionUsageOverlayManager.showHUD(
                                packageName,
                                minutes,
                                currentPrefs.sessionUsageOverlaySize,
                                currentPrefs.sessionUsageOverlayOpacity,
                                onSessionEnd = {
                                    allowedApps.remove(packageName)
                                    recheckSchedules(packageName)
                                }
                            )
                        }
                    }
                },
                onCloseApp = { closeBlockedApp(packageName) }
            )
        }
    }

    fun shouldBypassBlocking(packageName: String): Boolean {
        if (packageName == contextPkg) return true
        if (PomodoroAodActivity.isInFront) return true
        if (SharedMonitoringState.isPrivatePackage(packageName)) return true

        if (SharedMonitoringState.isPomodoroActive && !SharedMonitoringState.isPomodoroRelaxedMode) {
            if (packageName in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES) return true
            if (SharedMonitoringState.isBlockingExempt(packageName)) return true
            if (isKeyboardApp(packageName)) return true
            if (SharedMonitoringState.isLauncherPackage(packageName)) return true
            if (WebsiteRepository.findMatchingWebsitePackage(packageName, SharedMonitoringState.restrictedPackages) != null) return false
            if (SharedMonitoringState.isBlacklistMode) return false
            if (SharedMonitoringState.isPomodoroPaused) {
                if (packageName in SharedMonitoringState.pomodoroAllowedPackages) return true
                val isSystem = SharedMonitoringState.systemAppCache.getOrPut(packageName) {
                    try {
                        val appInfo = packageManager.getApplicationInfo(packageName, 0)
                        (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                    } catch (_: Exception) { false }
                }
                return isSystem
            }
            if (packageName in SharedMonitoringState.pomodoroAllowedPackages) {
                if (!SharedMonitoringState.isPomodoroBreakActive && SharedMonitoringState.pomodoroBlockAllowedApps) return false
                return true
            }
            if (SharedMonitoringState.isPomodoroBreakActive) return false
            val isSystem = SharedMonitoringState.systemAppCache.getOrPut(packageName) {
                try {
                    val appInfo = packageManager.getApplicationInfo(packageName, 0)
                    (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                } catch (_: Exception) { false }
            }
            // Preinstalled apps stay open (phone, clock), but a preinstalled browser is the whole web.
            return isSystem && packageName !in SharedMonitoringState.restrictedPackages && !WebsiteRepository.isKnownBrowser(packageName)
        }

        if (SharedMonitoringState.isGracePeriodActive) return true

        if (SharedMonitoringState.isFinancialApp(packageName)) return true

        val prefs = SharedMonitoringState.currentPreferences
        val isBedtimeOrWindDown = SharedMonitoringState.isBedtimeActive || (SharedMonitoringState.isWindDownActive && prefs?.bedtimeWindDownEnabled == true)

        if (SharedMonitoringState.isBlockingExempt(packageName)) return true
        if (isKeyboardApp(packageName)) return true

        if (packageName in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES) return true

        if (SharedMonitoringState.isLauncherPackage(packageName)) return true

        if (WebsiteRepository.findMatchingWebsitePackage(packageName, SharedMonitoringState.restrictedPackages) != null) return false

        if (SharedMonitoringState.isBlacklistMode) return false

        val isSystem = SharedMonitoringState.systemAppCache.getOrPut(packageName) {
            try {
                val appInfo = packageManager.getApplicationInfo(packageName, 0)
                (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            } catch (_: Exception) { false }
        }

        return if (isSystem) {
            if (packageName.contains("car.mode", ignoreCase = true)) true
            else if (isBedtimeOrWindDown) packageName !in SharedMonitoringState.restrictedPackages && !WebsiteRepository.isKnownBrowser(packageName)
            else !(packageName in SharedMonitoringState.restrictedPackages || SharedMonitoringState.hasGlobalAllowSchedule)
        } else false
    }

    private fun showPomodoroPuzzle(packageName: String, isBlocked: Boolean = false) {
        if (!AppStateHolder.isScreenOn.value) return
        scope.launch(Dispatchers.Main) {
            val shield = SharedMonitoringState.allShieldsCache[packageName]
            val now = System.currentTimeMillis()
            val cooldownUntil = SharedMonitoringState.pomodoroNextBreakAllowedTimestamp
                .takeIf { it > 0L }
                ?: SharedMonitoringState.currentPreferences?.pomodoroNextBreakAllowedTimestamp
                ?: 0L
            val inCooldown = shield == null && !isBlocked &&
                cooldownUntil > 0L &&
                now < cooldownUntil

            val afterType = when {
                isBlocked || inCooldown -> PomodoroAfterType.BLOCKED
                shield == null -> PomodoroAfterType.BREAK_STARTED
                shield.type == FocusType.GOAL -> PomodoroAfterType.GOAL
                else -> PomodoroAfterType.SHIELD
            }

            val appName = getAppName(packageName)
            val totalUsageToday = getTotalUsageToday(packageName)
            val totalGlobalUsageToday = getTotalGlobalUsageToday()

            val startBreak: () -> Unit = {
                val prefs = SharedMonitoringState.currentPreferences
                if (preferencesRepository != null && prefs != null) {
                    val breakDuration = prefs.pomodoroBreakDurationMinutes.coerceAtLeast(1)
                    val breakEnd = System.currentTimeMillis() + (breakDuration * 60 * 1000L)
                    scope.launch {
                        preferencesRepository.setPomodoroBreakEndTimestamp(breakEnd)
                        val cooldownUntil = breakEnd + (SharedMonitoringState.POMODORO_BREAK_COOLDOWN_MINUTES * 60 * 1000L)
                        preferencesRepository.setPomodoroNextBreakAllowedTimestamp(cooldownUntil)
                        SharedMonitoringState.isPomodoroBreakActive = true
                        SharedMonitoringState.pomodoroNextBreakAllowedTimestamp = cooldownUntil
                    }
                }
            }

            overlayManager.showPomodoroPuzzleOverlay(
                packageName = packageName,
                appName = appName,
                afterContentType = afterType,
                skipPuzzle = isBlocked || inCooldown,
                shield = shield,
                totalUsageToday = totalUsageToday,
                totalGlobalUsageToday = totalGlobalUsageToday,
                onAllowUse = { minutes, _ ->
                    if (!isBlocked) {
                        startBreak()
                        val endTime = System.currentTimeMillis() + (minutes * 60 * 1000L)
                        allowedApps[packageName] = endTime
                    }
                },
                onGoalDismiss = {
                    if (!isBlocked) {
                        startBreak()
                        if (shield != null) {
                            val goalEnd = System.currentTimeMillis() + (shield.timeLimitMinutes * 60 * 1000L)
                            allowedApps[packageName] = goalEnd
                        }
                    }
                },
                onComplete = {
                    if (!isBlocked) {
                        startBreak()
                    }
                },
                onCloseApp = { closeBlockedApp(packageName) }
            )
        }
    }

    /** A mode that covers an app whatever its own limit says. */
    private sealed interface ModeBlock {
        data class Pomodoro(val isBlocked: Boolean) : ModeBlock
        data object Bedtime : ModeBlock
        data object WindDown : ModeBlock
        data class Schedule(val packageName: String, val schedule: ScheduleEntity) : ModeBlock
    }

    /**
     * Which mode covers [packageName] now. The only place that decides it: for showing the screen and
     * for noticing it is missing. A website goes by the allowance of the [browser] it is open in.
     */
    private fun modeBlockFor(packageName: String, browser: String? = null): ModeBlock? {
        if (shouldBypassBlocking(packageName)) return null
        val holder = browser ?: packageName
        val holderIsFree = browser != null && shouldBypassBlocking(browser)

        if (SharedMonitoringState.isPomodoroActive && !SharedMonitoringState.isPomodoroRelaxedMode) {
            return when {
                holderIsFree -> null
                holder !in SharedMonitoringState.pomodoroAllowedPackages -> ModeBlock.Pomodoro(isBlocked = true)
                !SharedMonitoringState.isPomodoroBreakActive && SharedMonitoringState.pomodoroBlockAllowedApps -> ModeBlock.Pomodoro(isBlocked = false)
                else -> null
            }
        }

        if (SharedMonitoringState.isGracePeriodActive) return null

        val prefs = SharedMonitoringState.currentPreferences ?: return null
        val sleepCanBlock = !holderIsFree && holder !in SharedMonitoringState.bedtimeWhitelistedPackages
        // Before the allowed time: minutes granted by a limit or goal in the evening must not run on into the night.
        if (sleepCanBlock && SharedMonitoringState.isBedtimeActive) return ModeBlock.Bedtime

        val now = System.currentTimeMillis()
        if (now < (allowedApps[packageName] ?: 0L)) return null
        if (WebsiteRepository.isWebsitePackageName(packageName)) {
            val allowedSite = WebsiteRepository.findMatchingWebsitePackage(packageName, allowedApps.keys)
            if (allowedSite != null && now < (allowedApps[allowedSite] ?: 0L)) return null
        }

        if (sleepCanBlock && SharedMonitoringState.isWindDownActive && prefs.bedtimeWindDownEnabled) return ModeBlock.WindDown

        val schedules = SharedMonitoringState.parsedSchedulesCache
        if (schedules.isEmpty()) return null
        val dayOfWeek: Int
        val minuteOfDay: Int
        synchronized(reusableCalendar) {
            reusableCalendar.timeInMillis = now
            dayOfWeek = reusableCalendar.get(Calendar.DAY_OF_WEEK)
            minuteOfDay = reusableCalendar.get(Calendar.HOUR_OF_DAY) * 60 + reusableCalendar.get(Calendar.MINUTE)
        }
        for (ps in schedules) {
            // After midnight, an overnight schedule still belongs to the day it started.
            val isInInterval = ps.window.isActive(dayOfWeek, minuteOfDay)
            val schedule = SharedMonitoringState.activeSchedules.find { it.id == ps.id }
            val isGoalStillLinked = schedule?.linkedGoalPackageName
                ?.let { SharedMonitoringState.allShieldsCache[it]?.type == FocusType.GOAL } == true
            val isExtendedGoalLock = !isInInterval && isGoalStillLinked && dayOfWeek in ps.activeDays &&
                DateTimeUtils.isPastScheduleEnd(ps.startMinutes, ps.endMinutes, minuteOfDay)

            if (!isInInterval && !isExtendedGoalLock) continue
            if (schedule == null) return null
            if (!shouldFireSchedule(schedule)) continue
            val listed = WebsiteRepository.findMatchingWebsitePackage(packageName, ps.packageNames)
            when (ps.mode) {
                ScheduleMode.BLOCK -> if (listed != null) return ModeBlock.Schedule(listed, schedule)
                ScheduleMode.ALLOW -> {
                    // An allowed browser may open any site, unless the schedule names the sites itself.
                    val allowedByBrowser = browser != null && (holderIsFree || browser in ps.packageNames) &&
                        ps.packageNames.none { WebsiteRepository.isWebsitePackageName(it) }
                    if (listed == null && !allowedByBrowser) return ModeBlock.Schedule(packageName, schedule)
                }
            }
        }
        return null
    }

    /** Shows the block screen of the mode that covers [packageName]; false when none does. */
    fun checkSchedules(
        packageName: String,
        updateShieldCache: (ShieldEntity?) -> Unit,
        recheckSchedules: (String) -> Unit,
        browser: String? = WebsiteStateHolder.lastBrowserPackage.takeIf { WebsiteRepository.isWebsitePackageName(packageName) },
    ): Boolean {
        when (val block = modeBlockFor(packageName, browser) ?: return false) {
            is ModeBlock.Pomodoro -> showPomodoroPuzzle(packageName, isBlocked = block.isBlocked)
            ModeBlock.Bedtime -> showBedtimeOverlay(packageName)
            ModeBlock.WindDown ->
                showWindDownOverlay(packageName, SharedMonitoringState.windDownUsedPackages[packageName] ?: false, recheckSchedules)
            is ModeBlock.Schedule ->
                showScheduleOverlay(block.packageName, block.schedule, getTotalGlobalUsageToday(), updateShieldCache, recheckSchedules)
        }
        return true
    }

    /** The limit, goal or Mindful Gateway that covers [appPackage] now, or the site [websiteDomain] open in it. */
    fun limitTargetFor(appPackage: String, websiteDomain: String?, currentShield: ShieldEntity?): ShieldEnforcementPolicy.Target {
        val site = websiteDomain?.takeIf { WebsiteRepository.isKnownBrowser(appPackage) }?.let { "zenith-web:$it" }
        // An exempt browser can still show a blocked site, so ask about the site itself.
        if (SharedMonitoringState.isPrivatePackage(appPackage) || shouldBypassBlocking(site ?: appPackage)) {
            return ShieldEnforcementPolicy.Target.Skip()
        }
        val gatewayEnabled = SharedMonitoringState.currentPreferences?.mindfulGatewayEnabled ?: return ShieldEnforcementPolicy.Target.Skip()
        return ShieldEnforcementPolicy.resolveTarget(
            appPackage = appPackage,
            // A shield on a domain also covers its subdomains (m.site.com, old.site.com).
            initialTarget = site?.let { WebsiteRepository.findMatchingWebsitePackage(it, SharedMonitoringState.allShieldsCache.keys) ?: it } ?: appPackage,
            isWebsite = site != null,
            now = System.currentTimeMillis(),
            dayOfWeek = Calendar.getInstance().get(Calendar.DAY_OF_WEEK),
            shieldOf = { pkg -> SharedMonitoringState.allShieldsCache[pkg] ?: currentShield?.takeIf { it.packageName == pkg } },
            allowedUntil = { pkg -> allowedApps[pkg] ?: 0L },
            gatewayApplies = { pkg -> SharedMonitoringState.appliesMindfulGateway(pkg, gatewayEnabled, shouldBypassBlocking(pkg)) },
            goalAlreadyReached = { pkg -> SharedMonitoringState.notifiedGoals.contains(pkg) },
        )
    }

    /**
     * True when any feature should cover [appPackage] now: Pomodoro, Bedtime, Wind-down, a schedule, a limit, Mindful
     * Gateway, or any of those for the open website. [strict] leaves out what may be uncovered without being a way around
     * a block: goals never block, and a browser's own allowance may be parked for a website session.
     */
    fun isBlocked(
        appPackage: String,
        strict: Boolean = false,
        websiteDomain: String? = WebsiteStateHolder.currentWebsiteDomain.value,
    ): Boolean {
        val domain = websiteDomain?.takeIf { WebsiteRepository.isKnownBrowser(appPackage) }
        if (modeBlockFor(appPackage) != null || (domain != null && modeBlockFor("zenith-web:$domain", browser = appPackage) != null)) return true
        val target = limitTargetFor(appPackage, domain, currentShield = null) as? ShieldEnforcementPolicy.Target.Show ?: return false
        return !strict || (target.shield?.type != FocusType.GOAL && !pausedBrowserSessions.containsKey(target.pkg))
    }

    private fun shouldFireSchedule(schedule: ScheduleEntity): Boolean {
        val goalPkg = schedule.linkedGoalPackageName ?: return true
        val goal = SharedMonitoringState.allShieldsCache[goalPkg]
            ?.takeIf { it.type == FocusType.GOAL } ?: return true
        val target = goal.timeLimitMinutes * 60000L
        if (target <= 0L) return true
        if (SharedMonitoringState.notifiedGoals.contains(goalPkg)) return false
        val usage = getTotalUsageToday(goalPkg)
        return usage < target
    }
}
