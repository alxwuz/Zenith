package com.etrisad.zenith.service

import com.etrisad.zenith.ui.components.overlay.limitMinutesLeft
import com.etrisad.zenith.ui.components.overlay.limitReason
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.content.pm.PackageManager
import android.view.inputmethod.InputMethodManager
import com.etrisad.zenith.data.local.database.OverlayLogBuffer
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.model.LimitGroup
import com.etrisad.zenith.data.model.tightestFor
import com.etrisad.zenith.data.preferences.BlockListDefaults
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.ui.components.overlay.PomodoroAfterType
import com.etrisad.zenith.service.AppStateHolder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.ConcurrentHashMap

class OverlayActionHandler(
    private val shieldRepository: ShieldRepository,
    private val overlayManager: InterceptOverlayManager,
    private val packageManager: PackageManager,
    private val inputMethodManager: InputMethodManager,
    private val contextPkg: String,
    private val scope: CoroutineScope,
    private val goToHomeScreen: () -> Unit,
    private val getForegroundAppName: () -> String?,
    private val recheckShield: (String) -> Unit,
    private val getTotalUsageToday: (String) -> Long,
    private val getTotalGlobalUsageToday: () -> Long,
    private val preferencesRepository: UserPreferencesRepository? = null,
    private val isInteractiveCheck: (() -> Boolean)? = null,
    private val onAlmostOver: (appName: String) -> Unit = {},
    /** Today's time of every app. */
    private val loadUsedToday: () -> Map<String, Long> = { emptyMap() },
) {
    private val allowedApps get() = shieldRepository.allowedApps
    private val blockListStates get() = shieldRepository.blockListStates
    private val reusableCalendar = Calendar.getInstance()
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val allowedSessionHandlers = ConcurrentHashMap<String, Runnable>()
    private val headsUpHandlers = ConcurrentHashMap<String, Runnable>()

    private fun publishShieldUpdate(
        updated: ShieldEntity?,
        updateShieldCache: (ShieldEntity?) -> Unit
    ) {
        try {
            if (updated != null) {
                SharedMonitoringState.allShieldsCache =
                    SharedMonitoringState.allShieldsCache + (updated.packageName to updated)
            }
        } catch (_: Exception) {}
        updateShieldCache(updated)
    }

    fun cancelPendingTimers() {
        allowedSessionHandlers.values.forEach { mainHandler.removeCallbacks(it) }
        allowedSessionHandlers.clear()
        headsUpHandlers.values.forEach { mainHandler.removeCallbacks(it) }
        headsUpHandlers.clear()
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

    /** False while a limit is paused or on a weekday it is switched off for. */
    fun appliesNow(shield: ShieldEntity): Boolean =
        !isPaused(shield) && Calendar.getInstance().get(Calendar.DAY_OF_WEEK) in shield.activeDays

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
        return com.etrisad.zenith.util.InstalledAppsCache.getAppLabel(packageManager, packageName)
    }

    fun showShieldOverlay(
        targetPackageName: String,
        shield: ShieldEntity,
        isBlockListApp: Boolean,
        totalUsageToday: Long,
        totalGlobalUsageToday: Long,
        updateShieldCache: (ShieldEntity?) -> Unit,
    ) {
        val screenActive = AppStateHolder.isScreenOn.value || (isInteractiveCheck?.invoke() == true)
        if (!screenActive) {
            return
        }
        OverlayLogBuffer.d("OverlayAct", "showShieldOverlay: $targetPackageName (shield type=${shield.type})")

        scope.launch(Dispatchers.Main) {
            overlayManager.showOverlay(
                packageName = targetPackageName,
                appName = shield.appName,
                shield = shield,
                totalUsageToday = totalUsageToday,
                totalGlobalUsageToday = totalGlobalUsageToday,
                onAllowUse = { minutes, isEmergency ->
                    handleAllowUse(
                        targetPackageName, shield, isBlockListApp,
                        minutes, isEmergency, updateShieldCache
                    )
                },
                onCloseApp = {
                    handleCloseApp(targetPackageName)
                }
            )
        }
    }

    private fun handleAllowUse(
        targetPackageName: String,
        shield: ShieldEntity,
        isBlockListApp: Boolean,
        minutes: Int,
        isEmergency: Boolean,
        updateShieldCache: (ShieldEntity?) -> Unit,
    ) {
        val currentTimeOnAllow = System.currentTimeMillis()
        val endTime = currentTimeOnAllow + (minutes * 60 * 1000L)
        allowedApps[targetPackageName] = endTime
        overlayManager.letAppBack()
        postSessionTimer(targetPackageName, endTime, minutes * 60 * 1000L)

        scope.launch {
            if (isBlockListApp) {
                val currentState = blockListStates[targetPackageName] ?: shield
                val updatedState = if (isEmergency) {
                    currentState.copy(
                        emergencyUseCount = (currentState.emergencyUseCount - 1).coerceAtLeast(0),
                    )
                } else {
                    val periodExpired = currentTimeOnAllow - currentState.lastPeriodResetTimestamp > currentState.refreshPeriodMinutes * 60 * 1000L
                    currentState.copy(
                        currentPeriodUses = if (periodExpired) 1 else currentState.currentPeriodUses + 1,
                        lastPeriodResetTimestamp = if (periodExpired) currentTimeOnAllow else currentState.lastPeriodResetTimestamp,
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
                        )
                    } else {
                        currentShield.copy(
                            currentPeriodUses = if (System.currentTimeMillis() - currentShield.lastPeriodResetTimestamp > currentShield.refreshPeriodMinutes * 60 * 1000L) 1 else currentShield.currentPeriodUses + 1,
                            lastPeriodResetTimestamp = if (System.currentTimeMillis() - currentShield.lastPeriodResetTimestamp > currentShield.refreshPeriodMinutes * 60 * 1000L) System.currentTimeMillis() else currentShield.lastPeriodResetTimestamp,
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
        overlayManager.letAppBack()
        postSessionTimer(packageName, endTime, duration)
    }

    private fun postSessionTimer(packageName: String, endTime: Long, delayMs: Long) {
        allowedSessionHandlers[packageName]?.let { mainHandler.removeCallbacks(it) }
        val runnable = createSessionTimerRunnable(packageName, endTime)
        mainHandler.postDelayed(runnable, delayMs)
        allowedSessionHandlers[packageName] = runnable

        headsUpHandlers.remove(packageName)?.let { mainHandler.removeCallbacks(it) }
        if (delayMs < HeadsUp.SHORTEST_MILLIS) return
        val headsUp = Runnable {
            // The timer stands still while the phone sleeps, so it can be late.
            val isOnTime = endTime - System.currentTimeMillis() > HeadsUp.BEFORE_MILLIS / 2
            if (isOnTime && AppStateHolder.isScreenOn.value && allowedApps[packageName] == endTime && getForegroundAppName() == packageName) onAlmostOver(getAppName(packageName))
        }
        headsUpHandlers[packageName] = headsUp
        mainHandler.postDelayed(headsUp, delayMs - HeadsUp.BEFORE_MILLIS)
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
            if (fg != packageName) return@Runnable
            if (InterceptOverlayManager.isShowing && InterceptOverlayManager.currentPackage != packageName) {
                return@Runnable
            }
            allowedApps.remove(packageName)
            // A schedule, bedtime or wind down that is still on comes before the app's own limit.
            if (checkSchedules(packageName)) return@Runnable
            val ownShield = SharedMonitoringState.allShieldsCache[packageName]
            val shield = ownShield ?: blockListStates[packageName]
            if (shield == null || !appliesNow(shield)) {
                recheckShield(packageName)
                return@Runnable
            }
            showShieldOverlay(
                targetPackageName = packageName,
                shield = shield,
                isBlockListApp = ownShield == null,
                totalUsageToday = getTotalUsageToday(packageName),
                totalGlobalUsageToday = getTotalGlobalUsageToday(),
                updateShieldCache = {}
            )
        }
    }

    private fun handleCloseApp(targetPackageName: String) {
        JustClosed.onClosed(targetPackageName)
        OverlayLogBuffer.d("OverlayAct", "handleCloseApp: $targetPackageName")
        goToHomeScreen()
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
                    JustClosed.onClosed(packageName)
                    goToHomeScreen()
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
                    JustClosed.onClosed(packageName)
                    goToHomeScreen()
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
            // Nor what its own limit closes, and not for longer than the limit has left.
            val shield = SharedMonitoringState.allShieldsCache[packageName]?.takeIf(::appliesNow)
                ?: if (SharedMonitoringState.isBlacklisted(packageName)) getBlockListShield(packageName, appName) else null
            val today = getTotalUsageToday(packageName)
            val used = if (shield == null) today else shieldRepository.usageForLimit(shield, today)
            if (shield != null && limitReason(shield, used, System.currentTimeMillis()).isBlocked) {
                showShieldOverlay(packageName, shield, shield.packageName !in SharedMonitoringState.allShieldsCache, today, getTotalGlobalUsageToday()) {}
                return@launch
            }

            overlayManager.showWindDownOverlay(
                packageName = packageName,
                appName = appName,
                sessionUsed = sessionUsed,
                minutesLeft = listOfNotNull(
                    shield?.let { limitMinutesLeft(it, used) },
                    SharedMonitoringState.currentPreferences?.limitGroups.orEmpty().tightestFor(packageName, SharedMonitoringState.usedToday)?.minutesLeft(SharedMonitoringState.usedToday)
                ).minOrNull(),
                onAllowUse = { minutes ->
                    grantUse(packageName, minutes)
                    SharedMonitoringState.windDownUsedPackages[packageName] = true
                },
                onCloseApp = {
                    JustClosed.onClosed(packageName)
                    goToHomeScreen()
                }
            )
        }
    }

    /** Part of the phone, like the clock or the camera. A browser is not, also when it came with the phone: with it every other app is one tap away. */
    private fun isSystemTool(packageName: String): Boolean = SharedMonitoringState.systemAppCache.getOrPut(packageName) {
        try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0 && !isBrowser(packageName)
        } catch (_: Exception) { false }
    }

    /** Opens any web address, not only those of one site. */
    private fun isBrowser(packageName: String): Boolean {
        val anyPage = Intent(Intent.ACTION_VIEW, Uri.parse("http://example.com/")).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(packageName)
        return packageManager.queryIntentActivities(anyPage, PackageManager.MATCH_DEFAULT_ONLY).isNotEmpty()
    }

    fun shouldBypassBlocking(packageName: String): Boolean {
        if (AodActivity.isInFront) return true
        if (SharedMonitoringState.isPrivatePackage(packageName)) return true

        if (SharedMonitoringState.isPomodoroInCharge) {
            if (packageName in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES) return true
            if (isKeyboardApp(packageName)) return true
            if (packageName.contains("dialer", ignoreCase = true) ||
                packageName.contains("telecom", ignoreCase = true) ||
                packageName.contains("incallui", ignoreCase = true)) return true
            if (packageName == contextPkg) return true
            if (SharedMonitoringState.isBlockingExempt(packageName)) return true
            if (SharedMonitoringState.isHomeScreen(packageName)) return true
            if (packageName in SharedMonitoringState.restrictedPackages) return false
            if (SharedMonitoringState.isBlacklistMode) return false
            if (packageName !in SharedMonitoringState.pomodoroAllowedPackages) return !SharedMonitoringState.isPomodoroBreakActive && isSystemTool(packageName)
            if (!SharedMonitoringState.isPomodoroBreakActive && SharedMonitoringState.pomodoroBlockAllowedApps) return false
            // Allowed in the focus: then it is an app like at any other time, with the same rules.
        }

        if (packageName == contextPkg) return true

        if (SharedMonitoringState.isFinancialApp(packageName)) return true

        val prefs = SharedMonitoringState.currentPreferences
        val isBedtimeOrWindDown = SharedMonitoringState.isBedtimeActive || (SharedMonitoringState.isWindDownActive && prefs?.bedtimeWindDownEnabled == true)

        if (SharedMonitoringState.isBlockingExempt(packageName)) return true
        if (isKeyboardApp(packageName)) return true

        if (packageName in SharedMonitoringState.CRITICAL_SYSTEM_PACKAGES) return true

        if (SharedMonitoringState.isHomeScreen(packageName)) return true

        if (packageName in SharedMonitoringState.restrictedPackages) return false

        if (SharedMonitoringState.isBlacklistMode) return false

        val isSystem = isSystemTool(packageName)

        return if (isSystem) {
            if (packageName.contains("car.mode", ignoreCase = true)) true
            else if (isBedtimeOrWindDown) packageName !in SharedMonitoringState.restrictedPackages
            else !(packageName in SharedMonitoringState.restrictedPackages || SharedMonitoringState.hasGlobalAllowSchedule)
        } else false
    }

    private fun showPomodoroScreen(packageName: String, isBlocked: Boolean = false) {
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
                // The focus may have ended while the question stood there. Then there is a break already.
                if (preferencesRepository != null && prefs != null && SharedMonitoringState.isPomodoroInCharge && !SharedMonitoringState.isPomodoroBreakActive) {
                    val breakDuration = prefs.pomodoroBreakDurationMinutes.coerceAtLeast(1)
                    val breakEnd = System.currentTimeMillis() + (breakDuration * 60 * 1000L)
                    scope.launch {
                        // The focus stands still meanwhile, or the break would eat it up and run into the next one.
                        preferencesRepository.setPomodoroProgress(prefs.pomodoroCurrentSessionNumber, breakEnd, prefs.pomodoroSessionEndTimestamp + breakDuration * 60 * 1000L)
                        val cooldownUntil = breakEnd + (SharedMonitoringState.POMODORO_BREAK_COOLDOWN_MINUTES * 60 * 1000L)
                        preferencesRepository.setPomodoroNextBreakAllowedTimestamp(cooldownUntil)
                        SharedMonitoringState.isPomodoroBreakActive = true
                        SharedMonitoringState.pomodoroNextBreakAllowedTimestamp = cooldownUntil
                    }
                }
            }

            overlayManager.showPomodoroOverlay(
                packageName = packageName,
                appName = appName,
                afterContentType = afterType,
                skipWait = isBlocked || inCooldown,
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
                    JustClosed.onClosed(packageName)
                    goToHomeScreen()
                }
            )
        }
    }

    fun checkSchedules(packageName: String): Boolean {
        if (shouldBypassBlocking(packageName)) return false
        // Or the block screen would come back over the home screen.
        if (JustClosed.isClosing(packageName)) return false

        if (SharedMonitoringState.isPomodoroInCharge) {
            if (packageName !in SharedMonitoringState.pomodoroAllowedPackages) {
                showPomodoroScreen(packageName, isBlocked = true)
                return true
            }
            // Allowed in the focus, but not at bedtime: or a Pomodoro would open every app at night.
            if (closeByRules(packageName)) return true
            // Minutes just given on another block screen must not be asked about again: an emergency would be spent for nothing.
            val hasMinutes = System.currentTimeMillis() < (allowedApps[packageName] ?: 0L)
            if (!hasMinutes && !SharedMonitoringState.isPomodoroBreakActive && SharedMonitoringState.pomodoroBlockAllowedApps) {
                showPomodoroScreen(packageName)
                return true
            }
            return false
        }
        return closeByRules(packageName)
    }

    private val usedToday = FreshEnough(30_000L, scope) { SharedMonitoringState.usedToday = loadUsedToday() }

    /** The shared limit of this app that has no time left. */
    fun usedUpGroup(packageName: String): LimitGroup? {
        val groups = SharedMonitoringState.currentPreferences?.limitGroups.orEmpty().filter { packageName in it.packages }
        if (groups.isEmpty()) return null
        usedToday.ensure(SharedMonitoringState.getStartOfDay().toString(), System.currentTimeMillis())
        return groups.firstOrNull { it.isUsedUp(SharedMonitoringState.usedToday) }
    }

    /** The daily target, shared limits, Bedtime, wind down and schedules. */
    private fun closeByRules(packageName: String): Boolean {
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
                    id = com.etrisad.zenith.ui.components.overlay.DAILY_TARGET_ID,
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

        usedUpGroup(packageName)?.let { group ->
            val sharedLimit = ScheduleEntity(
                id = com.etrisad.zenith.ui.components.overlay.groupScheduleId(group),
                name = group.name,
                packageNames = group.packages.toList(),
                startTime = "00:00",
                endTime = "23:59",
                mode = ScheduleMode.BLOCK,
                isActive = true,
                emergencyUseCount = 0,
                maxEmergencyUses = 0
            )
            showScheduleOverlay(packageName, sharedLimit, getTotalGlobalUsageToday())
            return true
        }

        // Before the extra minutes: those end when the night starts.
        if (SharedMonitoringState.isBedtimeActive) {
            if (packageName !in SharedMonitoringState.bedtimeWhitelistedPackages) {
                showBedtimeOverlay(packageName)
                return true
            }
        }

        val nowForAllow = System.currentTimeMillis()
        val exactAllowedUntil = allowedApps[packageName] ?: 0L
        if (nowForAllow < exactAllowedUntil) return false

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

            // The one that ends last first: "ends at 18:00" and its emergencies are wrong while another one goes on until 20:00.
            for (ps in schedules.filter { it.covers(packageName, currentDayOfWeek, currentTotalMinutes) }.sortedByDescending { it.minutesLeft(currentTotalMinutes) }) {
                // Deleted or switched off a moment ago: the next schedule still counts.
                val schedule = SharedMonitoringState.activeSchedules.find { it.id == ps.id } ?: continue
                showScheduleOverlay(packageName, schedule, getTotalGlobalUsageToday())
                return true
            }
        }
        // Last: "one more time" must not open what a schedule closes.
        if (SharedMonitoringState.isWindDownActive && prefs.bedtimeWindDownEnabled) {
            if (packageName !in SharedMonitoringState.bedtimeWhitelistedPackages) {
                val sessionUsed = SharedMonitoringState.windDownUsedPackages[packageName] ?: false
                showWindDownOverlay(packageName, sessionUsed)
                return true
            }
        }
        return false
    }
}
