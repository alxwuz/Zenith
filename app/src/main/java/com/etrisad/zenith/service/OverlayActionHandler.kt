package com.etrisad.zenith.service

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.view.inputmethod.InputMethodManager
import com.etrisad.zenith.data.local.database.OverlayLogBuffer
import com.etrisad.zenith.data.local.entity.HourlyUsageEntity
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.entity.WebsiteUsageEntity
import com.etrisad.zenith.data.preferences.BlockListDefaults
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.ui.components.overlay.PomodoroAfterType
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.data.website.WebsiteStateHolder
import com.etrisad.zenith.service.AppStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class OverlayActionHandler(
    private val shieldRepository: ShieldRepository,
    private val overlayManager: InterceptOverlayManager,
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
    private val isInteractiveCheck: (() -> Boolean)? = null,
) {
    private val allowedApps get() = shieldRepository.allowedApps
    private val blockListStates get() = shieldRepository.blockListStates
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

    /** In "blocked apps" list mode an app without its own limit still gets a block screen; this is the limit it uses. */
    fun getBlockListShield(packageName: String, appName: String): ShieldEntity {
        val existing = blockListStates[packageName]
        val currentTime = System.currentTimeMillis()

        if (existing == null) {
            val newShield = ShieldEntity(
                packageName = packageName,
                appName = appName,
                timeLimitMinutes = -1,
                maxUsesPerPeriod = BlockListDefaults.MAX_USES_PER_PERIOD,
                refreshPeriodMinutes = BlockListDefaults.REFRESH_PERIOD_MINUTES,
                maxEmergencyUses = BlockListDefaults.MAX_EMERGENCY_USES,
                emergencyUseCount = BlockListDefaults.MAX_EMERGENCY_USES,
                lastPeriodResetTimestamp = currentTime,
                lastEmergencyRechargeTimestamp = currentTime,
                lastUsedTimestamp = currentTime
            )
            blockListStates[packageName] = newShield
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

        blockListStates[packageName] = updated
        return updated
    }

    fun getAppName(packageName: String): String {
        if (WebsiteRepository.isWebsitePackageName(packageName)) {
            val domain = WebsiteRepository.extractDomainFromPackageName(packageName)
            return WebsiteRepository.getDisplayName(domain, domain)
        }
        return com.etrisad.zenith.util.InstalledAppsCache.getAppLabel(packageManager, packageName)
    }

    fun showShieldOverlay(
        targetPackageName: String,
        shield: ShieldEntity,
        isBlockListApp: Boolean,
        delayDurationSeconds: Int,
        totalUsageToday: Long,
        totalGlobalUsageToday: Long,
        updateShieldCache: (ShieldEntity?) -> Unit,
    ) {
        val screenActive = AppStateHolder.isScreenOn.value || (isInteractiveCheck?.invoke() == true)
        if (!screenActive) {
            return
        }
        OverlayLogBuffer.d("OverlayAct", "showShieldOverlay: $targetPackageName (shield type=${shield.type})")
        val shieldWithTimestamp = processDelayForShield(shield, isBlockListApp, delayDurationSeconds, targetPackageName)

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
                        targetPackageName, shieldWithTimestamp, isBlockListApp,
                        minutes, isEmergency, updateShieldCache
                    )
                },
                onCloseApp = {
                    handleCloseApp(targetPackageName, updateShieldCache)
                }
            )
        }
    }

    fun restoreBrowserFromWebsite() {
        val browserPkg = WebsiteStateHolder.lastBrowserPackage
        val fg = getForegroundAppName()
        if (browserPkg != null && (fg == browserPkg || (fg != null && WebsiteRepository.isKnownBrowser(fg)))) {
            if (!resumeBrowserSession(browserPkg)) {
                recheckShield(browserPkg)
            }
        }
    }

    private fun processDelayForShield(
        shield: ShieldEntity,
        isBlockListApp: Boolean,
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
            if (!isBlockListApp) scope.launch { shieldRepository.updateShield(updated) }
            else blockListStates[targetPackageName] = updated
            updated
        } else if (lastAction == 0L) {
            val updated = shield.copy(lastDelayStartTimestamp = currentTime)
            if (!isBlockListApp) scope.launch { shieldRepository.updateShield(updated) }
            else blockListStates[targetPackageName] = updated
            updated
        } else {
            shield
        }
    }

    private fun handleAllowUse(
        targetPackageName: String,
        shieldWithTimestamp: ShieldEntity,
        isBlockListApp: Boolean,
        minutes: Int,
        isEmergency: Boolean,
        updateShieldCache: (ShieldEntity?) -> Unit,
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
            if (isBlockListApp) {
                val currentState = blockListStates[targetPackageName] ?: shieldWithTimestamp
                val updatedState = if (isEmergency) {
                    currentState.copy(
                        emergencyUseCount = (currentState.emergencyUseCount - 1).coerceAtLeast(0),
                        lastSessionEndTimestamp = currentTimeOnAllow
                    )
                } else {
                    val periodExpired = currentTimeOnAllow - currentState.lastPeriodResetTimestamp > currentState.refreshPeriodMinutes * 60 * 1000L
                    currentState.copy(
                        currentPeriodUses = if (periodExpired) 1 else currentState.currentPeriodUses + 1,
                        lastPeriodResetTimestamp = if (periodExpired) currentTimeOnAllow else currentState.lastPeriodResetTimestamp,
                        lastSessionEndTimestamp = currentTimeOnAllow
                    )
                }
                blockListStates[targetPackageName] = updatedState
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
        }
    }

    internal fun grantUse(packageName: String, minutes: Int) {
        val duration = minutes * 60 * 1000L
        val endTime = System.currentTimeMillis() + duration
        allowedApps[packageName] = endTime
        postSessionTimer(packageName, endTime, duration)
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
            if (allowedApps[packageName] != expectedEndTime) {
                return@Runnable
            }
            val fg = getForegroundAppName()
            val isWebsitePackage = packageName.startsWith("zenith-web:")
            if (isWebsitePackage) {
                val activeDomain = WebsiteStateHolder.currentWebsiteDomain.value
                val sessionDomain = packageName.removePrefix("zenith-web:")
                if (activeDomain != sessionDomain) {
                    allowedApps.remove(packageName)
                    return@Runnable
                }
                if (fg == null || !WebsiteRepository.isKnownBrowser(fg)) {
                    saveWebsiteSessionUsage(packageName)
                    allowedApps.remove(packageName)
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
            // A schedule, bedtime or wind down that is still on comes before the app's own limit.
            if (checkSchedules(packageName)) return@Runnable
            val ownShield = SharedMonitoringState.allShieldsCache[packageName]
            val shield = ownShield ?: blockListStates[packageName]
            if (shield == null) {
                recheckShield(packageName)
                return@Runnable
            }
            if (shield.isAutoQuitEnabled) {
                goToHomeScreen()
            } else {
                showShieldOverlay(
                    targetPackageName = packageName,
                    shield = shield,
                    isBlockListApp = ownShield == null,
                    delayDurationSeconds = 0,
                    totalUsageToday = getTotalUsageToday(packageName),
                    totalGlobalUsageToday = getTotalGlobalUsageToday(),
                    updateShieldCache = {}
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
        }
    }

    private fun resumeBrowserSession(browserPackage: String): Boolean {
        val remaining = pausedBrowserSessions.remove(browserPackage) ?: return false
        if (remaining <= 0) return false
        val savedEndTime = System.currentTimeMillis() + remaining
        allowedApps[browserPackage] = savedEndTime
        postSessionTimer(browserPackage, savedEndTime, remaining)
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
    }

    fun cancelWebsiteSessionDismiss(websitePkg: String) {
        if (!websitePkg.startsWith("zenith-web:")) return
        val runnable = websiteDismissHandlers.remove(websitePkg)
        if (runnable != null) {
            mainHandler.removeCallbacks(runnable)
        }
        val remaining = pausedWebsiteSessions.remove(websitePkg) ?: return
        if (remaining > 0) {
            WebsiteStateHolder.recordWebsiteSessionStart(websitePkg)
            val endTime = System.currentTimeMillis() + remaining
            allowedApps[websitePkg] = endTime
            postSessionTimer(websitePkg, endTime, remaining)
        }
    }

    fun saveWebsiteSessionUsage(websitePkg: String): Long {
        val startTime = WebsiteStateHolder.consumeWebsiteSessionStart(websitePkg) ?: return 0L
        val now = System.currentTimeMillis()
        val elapsed = now - startTime
        if (elapsed <= 1000) return 0L

        val domain = websitePkg.removePrefix("zenith-web:")
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(now))

        scope.launch {
            try {
                val existing = shieldRepository.getWebsiteUsage(date, domain)
                shieldRepository.insertWebsiteUsage(
                    WebsiteUsageEntity(
                        date = date,
                        domain = domain,
                        usageTimeMillis = (existing?.usageTimeMillis ?: 0L) + elapsed,
                        lastUpdated = now
                    )
                )

                val cal = Calendar.getInstance()
                cal.timeInMillis = startTime
                var currentHour = cal.get(Calendar.HOUR_OF_DAY)
                var currentHourStart = cal.timeInMillis
                val startCal = Calendar.getInstance().apply { timeInMillis = startTime }
                val startDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(startTime))
                var currentDate = startDate
                var remaining = elapsed

                val hourlyEntities = mutableListOf<HourlyUsageEntity>()
                var allExistingHourlies: List<HourlyUsageEntity>? = null

                while (remaining > 0) {
                    val nextHour = currentHour + 1
                    val nextHourCal = Calendar.getInstance().apply {
                        timeInMillis = currentHourStart
                        set(Calendar.HOUR_OF_DAY, nextHour % 24)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                        if (nextHour >= 24) add(Calendar.DAY_OF_YEAR, 1)
                    }
                    val nextHourStart = nextHourCal.timeInMillis
                    val nextDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(nextHourCal.time)

                    val periodEnd = nextHourStart.coerceAtMost(now)
                    val timeInThisHour = periodEnd - currentHourStart

                    if (timeInThisHour > 0) {
                        if (allExistingHourlies == null || currentDate != date) {
                            allExistingHourlies = shieldRepository.getHourlyUsageForDateSync(currentDate)
                        }
                        val existingEntry = allExistingHourlies.find {
                            it.hour == currentHour && it.packageName == websitePkg
                        }
                        hourlyEntities.add(
                            HourlyUsageEntity(
                                date = currentDate,
                                hour = currentHour,
                                packageName = websitePkg,
                                usageTimeMillis = (existingEntry?.usageTimeMillis ?: 0L) + timeInThisHour,
                                lastUpdated = now
                            )
                        )
                    }

                    remaining -= timeInThisHour
                    currentHourStart = periodEnd
                    currentHour = nextHour % 24
                    currentDate = if (nextHour >= 24) nextDate else currentDate
                }

                if (hourlyEntities.isNotEmpty()) {
                    shieldRepository.insertHourlyUsage(hourlyEntities)
                }
            } catch (e: Exception) {
            }
        }

        return elapsed
    }

    private fun handleCloseApp(
        targetPackageName: String,
        updateShieldCache: (ShieldEntity?) -> Unit,
    ) {
        val now = System.currentTimeMillis()
        InterceptOverlayManager.lastKickTime = now
        InterceptOverlayManager.lastKickedPackage = targetPackageName
        InterceptOverlayManager.lastClosedPackage = targetPackageName
        InterceptOverlayManager.lastClosedTime = now
        OverlayLogBuffer.d("OverlayAct", "handleCloseApp: $targetPackageName")

        scope.launch {
            val s = SharedMonitoringState.allShieldsCache[targetPackageName]
                ?: shieldRepository.getShieldByPackageName(targetPackageName)
            if (s != null && s.isDelayAppEnabled) {
                val updated = s.copy(lastDelayStartTimestamp = 0L, lastSessionEndTimestamp = 0L)
                shieldRepository.updateShield(updated)
                publishShieldUpdate(updated, updateShieldCache)
            }
        }
        if (WebsiteRepository.isWebsitePackageName(targetPackageName)) {
            quitWebsite()
        } else {
            goToHomeScreen()
        }
    }

    fun showScheduleOverlay(
        packageName: String,
        schedule: ScheduleEntity,
        totalGlobalUsageToday: Long,
    ) {
        val screenActive = AppStateHolder.isScreenOn.value || (isInteractiveCheck?.invoke() == true)
        if (!screenActive) {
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
                        grantUse(packageName, minutes)
                        scope.launch {
                            val currentSchedule = shieldRepository.getScheduleById(schedule.id) ?: return@launch
                            shieldRepository.updateSchedule(currentSchedule.copy(
                                emergencyUseCount = (currentSchedule.emergencyUseCount - 1).coerceAtLeast(0)
                            ))
                        }
                    }
                },
                onCloseApp = {
                    val now = System.currentTimeMillis()
                    InterceptOverlayManager.lastKickTime = now
                    InterceptOverlayManager.lastKickedPackage = packageName
                    InterceptOverlayManager.lastClosedPackage = packageName
                    InterceptOverlayManager.lastClosedTime = now
                    if (WebsiteRepository.isWebsitePackageName(packageName)) {
                        quitWebsite()
                    } else {
                        goToHomeScreen()
                    }
                }
            )
        }
    }

    fun showBedtimeOverlay(packageName: String) {
        val screenActive = AppStateHolder.isScreenOn.value || (isInteractiveCheck?.invoke() == true)
        if (!screenActive) {
            return
        }
        scope.launch(Dispatchers.Main) {
            val appName = getAppName(packageName)

            overlayManager.showBedtimeOverlay(
                packageName = packageName,
                appName = appName,
                onCloseApp = {
                    val now = System.currentTimeMillis()
                    InterceptOverlayManager.lastKickTime = now
                    InterceptOverlayManager.lastKickedPackage = packageName
                    InterceptOverlayManager.lastClosedPackage = packageName
                    InterceptOverlayManager.lastClosedTime = now
                    if (WebsiteRepository.isWebsitePackageName(packageName)) {
                        quitWebsite()
                    } else {
                        goToHomeScreen()
                    }
                }
            )
        }
    }

    fun showWindDownOverlay(
        packageName: String,
        sessionUsed: Boolean,
    ) {
        val screenActive = AppStateHolder.isScreenOn.value || (isInteractiveCheck?.invoke() == true)
        if (!screenActive) {
            return
        }
        scope.launch(Dispatchers.Main) {
            val appName = getAppName(packageName)

            overlayManager.showWindDownOverlay(
                packageName = packageName,
                appName = appName,
                sessionUsed = sessionUsed,
                onAllowUse = { minutes ->
                    grantUse(packageName, minutes)
                    SharedMonitoringState.windDownUsedPackages[packageName] = true
                },
                onCloseApp = {
                    val now = System.currentTimeMillis()
                    InterceptOverlayManager.lastKickTime = now
                    InterceptOverlayManager.lastKickedPackage = packageName
                    InterceptOverlayManager.lastClosedPackage = packageName
                    InterceptOverlayManager.lastClosedTime = now
                    if (WebsiteRepository.isWebsitePackageName(packageName)) {
                        quitWebsite()
                    } else {
                        goToHomeScreen()
                    }
                }
            )
        }
    }

    fun shouldBypassBlocking(packageName: String): Boolean {
        if (SharedMonitoringState.isPrivatePackage(packageName)) return true

        if (SharedMonitoringState.isPomodoroActive && !SharedMonitoringState.isPomodoroRelaxedMode) {
            val strictLockActive = SharedMonitoringState.isPomodoroStrictLockMode &&
                !SharedMonitoringState.isPomodoroBreakActive &&
                !SharedMonitoringState.isPomodoroPaused
            if (packageName in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES) return true
            if (isKeyboardApp(packageName)) return true
            if (packageName.contains("dialer", ignoreCase = true) ||
                packageName.contains("telecom", ignoreCase = true) ||
                packageName.contains("incallui", ignoreCase = true)) return true
            if (strictLockActive) {
                if (packageName == contextPkg && SharedMonitoringState.strictLockAllowZenith) return true
                return packageName in SharedMonitoringState.pomodoroAllowedPackages
            }
            if (packageName == contextPkg) return true
            if (SharedMonitoringState.isBlockingExempt(packageName)) return true
            if (SharedMonitoringState.launcherPackages.contains(packageName) ||
                SharedMonitoringState.defaultLauncherPackage == packageName ||
                packageName.contains("launcher", ignoreCase = true) ||
                packageName.contains("home", ignoreCase = true)) return true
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
            return if (isSystem) {
                packageName !in SharedMonitoringState.restrictedPackages
            } else false
        }

        if (packageName == contextPkg) return true

        if (SharedMonitoringState.isFinancialApp(packageName)) return true

        val prefs = SharedMonitoringState.currentPreferences
        val isBedtimeOrWindDown = SharedMonitoringState.isBedtimeActive || (SharedMonitoringState.isWindDownActive && prefs?.bedtimeWindDownEnabled == true)

        if (SharedMonitoringState.isBlockingExempt(packageName)) return true
        if (isKeyboardApp(packageName)) return true

        if (packageName in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES) return true

        if (SharedMonitoringState.launcherPackages.contains(packageName) ||
            SharedMonitoringState.defaultLauncherPackage == packageName ||
            packageName.contains("launcher", ignoreCase = true) ||
            packageName.contains("home", ignoreCase = true)) return true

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
            else if (isBedtimeOrWindDown) packageName !in SharedMonitoringState.restrictedPackages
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
                        grantUse(packageName, minutes)
                    }
                },
                onComplete = {
                    if (!isBlocked) {
                        startBreak()
                    }
                },
                onCloseApp = {
                    val now = System.currentTimeMillis()
                    InterceptOverlayManager.lastKickTime = now
                    InterceptOverlayManager.lastKickedPackage = packageName
                    InterceptOverlayManager.lastClosedPackage = packageName
                    InterceptOverlayManager.lastClosedTime = now
                    if (WebsiteRepository.isWebsitePackageName(packageName)) quitWebsite()
                    else goToHomeScreen()
                }
            )
        }
    }

    fun checkSchedules(packageName: String): Boolean {
        if (shouldBypassBlocking(packageName)) return false

        if (SharedMonitoringState.isPomodoroActive && !SharedMonitoringState.isPomodoroRelaxedMode) {
            val strictLockActive = SharedMonitoringState.isPomodoroStrictLockMode &&
                !SharedMonitoringState.isPomodoroBreakActive &&
                !SharedMonitoringState.isPomodoroPaused
            if (strictLockActive && packageName !in SharedMonitoringState.pomodoroAllowedPackages) {
                val endTs = SharedMonitoringState.pomodoroSessionEndTimestamp
                if (endTs > System.currentTimeMillis()) {
                    scope.launch(Dispatchers.Main) {
                        overlayManager.showStrictPhoneLockOverlay(
                            packageName = packageName,
                            sessionEndTimestamp = endTs,
                            allowedPackages = SharedMonitoringState.pomodoroAllowedPackages,
                            onLaunchAllowedApp = {},
                            onTimerFinished = {}
                        )
                    }
                    return true
                }
            }
            if (packageName !in SharedMonitoringState.pomodoroAllowedPackages) {
                showPomodoroPuzzle(packageName, isBlocked = true)
                return true
            }
            if (!SharedMonitoringState.isPomodoroBreakActive && SharedMonitoringState.pomodoroBlockAllowedApps) {
                showPomodoroPuzzle(packageName)
                return true
            }
            return false
        }

        val prefs = SharedMonitoringState.currentPreferences ?: return false

        if (prefs.blockAppsOnTargetReached && prefs.screenTimeTargetMinutes > 0 &&
            packageName !in SharedMonitoringState.excludedFromTrackingPackages &&
            !SharedMonitoringState.isPrivatePackage(packageName) &&
            !SharedMonitoringState.isBlockingExempt(packageName)
        ) {
            val targetMs = prefs.screenTimeTargetMinutes * 60_000L
            val totalGlobalUsageToday = getTotalGlobalUsageToday()
            if (totalGlobalUsageToday >= targetMs) {
                val dailyLimitSchedule = ScheduleEntity(
                    id = -999L,
                    name = "Daily Screen Time Limit",
                    packageNames = listOf(packageName),
                    startTime = "00:00",
                    endTime = "23:59",
                    mode = ScheduleMode.BLOCK,
                    isActive = true,
                    emergencyUseCount = 0,
                    maxEmergencyUses = 0
                )
                showScheduleOverlay(packageName, dailyLimitSchedule, totalGlobalUsageToday)
                return true
            }
        }

        val nowForAllow = System.currentTimeMillis()
        val exactAllowedUntil = allowedApps[packageName] ?: 0L
        if (nowForAllow < exactAllowedUntil) return false
        if (WebsiteRepository.isWebsitePackageName(packageName)) {
            val matchedAllowedKey = WebsiteRepository.findMatchingWebsitePackage(packageName, allowedApps.keys)
            if (matchedAllowedKey != null && nowForAllow < (allowedApps[matchedAllowedKey] ?: 0L)) {
                return false
            }
        }

        if (SharedMonitoringState.isBedtimeActive) {
            if (packageName !in SharedMonitoringState.bedtimeWhitelistedPackages) {
                showBedtimeOverlay(packageName)
                return true
            }
        }

        if (SharedMonitoringState.isWindDownActive && prefs.bedtimeWindDownEnabled) {
            if (packageName !in SharedMonitoringState.bedtimeWhitelistedPackages) {
                val sessionUsed = SharedMonitoringState.windDownUsedPackages[packageName] ?: false
                showWindDownOverlay(packageName, sessionUsed)
                return true
            }
        }

        val schedules = SharedMonitoringState.parsedSchedulesCache
        if (schedules.isNotEmpty()) {
            val now = System.currentTimeMillis()
            val currentDayOfWeek = synchronized(reusableCalendar) {
                reusableCalendar.timeInMillis = now
                reusableCalendar.get(Calendar.DAY_OF_WEEK)
            }
            val currentTotalMinutes = synchronized(reusableCalendar) {
                reusableCalendar.timeInMillis = now
                reusableCalendar.get(Calendar.HOUR_OF_DAY) * 60 + reusableCalendar.get(Calendar.MINUTE)
            }

            for (ps in schedules) {
                if (currentDayOfWeek !in ps.activeDays) continue

                val isInInterval = if (ps.startMinutes <= ps.endMinutes) {
                    currentTotalMinutes in ps.startMinutes until ps.endMinutes
                } else {
                    currentTotalMinutes >= ps.startMinutes || currentTotalMinutes < ps.endMinutes
                }

                val originalSchedule = SharedMonitoringState.activeSchedules.find { it.id == ps.id }
                if (!isInInterval) continue
                if (originalSchedule == null) return false
                when (ps.mode) {
                    ScheduleMode.BLOCK -> {
                        val matchedPkg = WebsiteRepository.findMatchingWebsitePackage(packageName, ps.packageNames)
                        if (matchedPkg != null) {
                            val totalGlobalUsageToday = getTotalGlobalUsageToday()
                            showScheduleOverlay(matchedPkg, originalSchedule, totalGlobalUsageToday)
                            return true
                        }
                    }
                    ScheduleMode.ALLOW -> {
                        val isAllowedBySchedule = WebsiteRepository.findMatchingWebsitePackage(packageName, ps.packageNames) != null
                        if (!isAllowedBySchedule) {
                            val totalGlobalUsageToday = getTotalGlobalUsageToday()
                            showScheduleOverlay(packageName, originalSchedule, totalGlobalUsageToday)
                            return true
                        }
                    }
                }
            }
        }
        return false
    }
}
