package com.etrisad.zenith.service

import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.preferences.PerformanceConfig
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.util.DateTimeUtils
import java.util.concurrent.ConcurrentHashMap

class ParsedSchedule(
    val id: Long,
    val startMinutes: Int,
    val endMinutes: Int,
    val mode: ScheduleMode,
    val packageNames: Set<String>,
    val activeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
) {
    /** [dayOfWeek] is 1 (Sunday) to 7. After midnight a night schedule still belongs to the day it started on. */
    fun isOn(dayOfWeek: Int, minuteOfDay: Int): Boolean {
        if (startMinutes <= endMinutes) return dayOfWeek in activeDays && minuteOfDay in startMinutes until endMinutes
        val yesterday = if (dayOfWeek == 1) 7 else dayOfWeek - 1
        return (dayOfWeek in activeDays && minuteOfDay >= startMinutes) || (yesterday in activeDays && minuteOfDay < endMinutes)
    }

    fun covers(packageName: String, dayOfWeek: Int, minuteOfDay: Int): Boolean =
        isOn(dayOfWeek, minuteOfDay) && (packageName in packageNames) == (mode == ScheduleMode.BLOCK)

    /** For a schedule that runs now. */
    fun minutesLeft(minuteOfDay: Int): Int = (endMinutes - minuteOfDay + 1440) % 1440

    companion object {
        fun from(schedule: ScheduleEntity): ParsedSchedule = ParsedSchedule(
            id = schedule.id,
            startMinutes = minutesOf(schedule.startTime),
            endMinutes = minutesOf(schedule.endTime),
            mode = schedule.mode,
            packageNames = schedule.packageNames.toSet(),
            activeDays = schedule.activeDays
        )

        private fun minutesOf(time: String): Int {
            val parts = time.split(":")
            return (parts.getOrNull(0)?.toIntOrNull() ?: 0) * 60 + (parts.getOrNull(1)?.toIntOrNull() ?: 0)
        }
    }
}

object SharedMonitoringState {
    @Volatile var allShieldsCache = emptyMap<String, ShieldEntity>()
    @Volatile var parsedSchedulesCache = listOf<ParsedSchedule>()
    @Volatile var currentPreferences: UserPreferences? = null
    @Volatile var whitelistedPackages = emptySet<String>()
    @Volatile var blacklistedPackages = emptySet<String>()
    @Volatile var blockingMode = BlockingMode.WHITELIST
    @Volatile var bedtimeWhitelistedPackages = emptySet<String>()
    @Volatile var excludedFromTrackingPackages = emptySet<String>()
    @Volatile var privatePackages = emptySet<String>()
    @Volatile var accessibilityLimitedMode = true
    @Volatile var notificationInterceptionEnabled = false
    @Volatile var notificationExcludedPackages = emptySet<String>()
    @Volatile var storeInterceptedNotificationContent = false
    @Volatile var restrictedPackages = emptySet<String>()
    @Volatile var targetedPackages = emptySet<String>()
    @Volatile var hasGlobalAllowSchedule = false
    @Volatile var launcherAppsCache = emptySet<String>()
    @Volatile var launcherPackages = emptySet<String>()
    @Volatile var defaultLauncherPackage: String? = null
    @Volatile var lastLauncherAppsRefreshTime = 0L
    @Volatile var isBedtimeActive = false
    @Volatile var isWindDownActive = false
    @Volatile var isBedtimeBlockingActive = false
    @Volatile var isPomodoroActive = false
    @Volatile var isPomodoroBlockingActive = false
    @Volatile var isPomodoroRelaxedMode = false
    @Volatile var pomodoroSessionEndTimestamp: Long = 0L
    @Volatile var isPomodoroBreakActive = false
    /** The end of the break between two focus times, or 0. */
    @Volatile var pomodoroRestUntil = 0L
    @Volatile var isPomodoroPaused = false
    @Volatile var pomodoroPauseTimestamp: Long = 0L
    @Volatile var pomodoroAllowedPackages = emptySet<String>()
    @Volatile var pomodoroBlockAllowedApps = true
    @Volatile var pomodoroNextBreakAllowedTimestamp: Long = 0L
    const val POMODORO_BREAK_COOLDOWN_MINUTES = 30
    val windDownUsedPackages = ConcurrentHashMap<String, Boolean>()
    val systemAppCache = ConcurrentHashMap<String, Boolean>()
    val dailyUsageCache = ConcurrentHashMap<String, Long>()
    val lastKnownPackageUsage = ConcurrentHashMap<String, Long>()
    @Volatile var activeSchedules = listOf<ScheduleEntity>()
    /** Today's time of every app, for the limits that apps share. */
    @Volatile var usedToday = emptyMap<String, Long>()
    val performanceConfig: PerformanceConfig = PerformanceConfig()

    @Volatile var cachedDayStartHour = 0
    @Volatile var cachedDayStartMinute = 0
    private var cachedStartOfDayTime = 0L
    private var cachedStartOfDayValue = 0L
    @Volatile var lastDailyUsageFetchTime = 0L

    fun getStartOfDay(): Long {
        val now = System.currentTimeMillis()
        val cacheKey = cachedDayStartHour * 60 + cachedDayStartMinute
        val currentSlot = now / 60000
        if (currentSlot == cachedStartOfDayTime && cachedStartOfDayValue > 0) {
            return cachedStartOfDayValue
        }
        val result = DateTimeUtils.getDayStartTime(now, cachedDayStartHour, cachedDayStartMinute)
        cachedStartOfDayTime = currentSlot
        cachedStartOfDayValue = result
        return result
    }

    fun clearDailyCaches() {
        dailyUsageCache.clear()
    }

    fun performPeriodicCleanup() {
        val now = System.currentTimeMillis()
        val startOfDay = getStartOfDay()
        windDownUsedPackages.entries.removeIf { it.value && now - startOfDay > 86400000L }
        if (dailyUsageCache.size > 100) dailyUsageCache.entries.removeIf { it.value <= 0L }
        if (systemAppCache.size > 200) systemAppCache.clear()
        if (lastKnownPackageUsage.size > 500) lastKnownPackageUsage.clear()
        if (windDownUsedPackages.size > 500) windDownUsedPackages.clear()
    }

    val CRITICAL_SYSTEM_PACKAGES = setOf(
        "android", "com.android.systemui", "com.android.settings", "com.android.phone",
        "com.android.server.telecom", "com.google.android.packageinstaller",
        "com.android.packageinstaller", "com.google.android.permissioncontroller",
        "com.samsung.android.systemui", "com.miui.systemui", "com.huawei.systemui",
        "com.oppo.systemui", "com.coloros.safecenter", "com.vivo.systemui",
        "com.oneplus.twspackage", "com.android.incallui"
    )

    val BLOCKABLE_SYSTEM_APPS = setOf(
        "com.google.android.youtube", "com.android.chrome",
        "com.google.android.apps.youtube.music", "com.android.vending"
    )

    val FINANCIAL_APPS = setOf(
        "pl.mbank", "pl.pkobp.iko", "pl.ing.bmo", "pl.pekao.bm",
        "pl.bzwbk.bm", "pl.millennium.czyngasie", "pl.aliorbank.aib",
        "pl.bnpparibas.bgzbnp", "pl.creditagricole.lmpl", "pl.bosbank.bbm",
        "pl.plusbank.mobile", "pl.nestbank.mobile", "pl.toyota.mobile",
        "com.google.android.apps.walletnfcrel"
    )

    fun isFinancialApp(packageName: String): Boolean =
        packageName in FINANCIAL_APPS
    fun isPrivatePackage(packageName: String): Boolean =
        packageName.isNotEmpty() && packageName in privatePackages

    /** A running Pomodoro decides what is blocked. Between two focus times, paused or in relaxed mode it leaves that to the other rules. */
    val isPomodoroInCharge: Boolean
        get() = isPomodoroActive && !isPomodoroRelaxedMode && !isPomodoroPaused && !isPomodoroResting

    /** Between two focus times every app is free. A break taken early only opens the allowed apps. Read from the clock, so it ends on time by itself. */
    val isPomodoroResting: Boolean
        get() = pomodoroRestUntil > 0L && pomodoroRestUntil > PomodoroRunner.clock()

    /** A running Pomodoro keeps this app closed. */
    fun isClosedByPomodoro(packageName: String): Boolean =
        isPomodoroInCharge && (packageName !in pomodoroAllowedPackages || (pomodoroBlockAllowedApps && !isPomodoroBreakActive))

    /** No limit ever closes it: it is private, a bank, or on the list of apps that stay open. */
    fun staysOpen(packageName: String): Boolean =
        isPrivatePackage(packageName) || isFinancialApp(packageName) || (blockingMode == BlockingMode.WHITELIST && packageName in whitelistedPackages)

    val isBlacklistMode: Boolean
        get() = blockingMode == BlockingMode.BLACKLIST

    /** The daily target and a shared limit also close an app during minutes that were given for it. */
    fun canCloseDuringMinutes(packageName: String): Boolean = currentPreferences?.let { preferences ->
        (preferences.blockAppsOnTargetReached && preferences.screenTimeTargetMinutes > 0) || preferences.limitGroups.any { packageName in it.packages }
    } == true

    fun isBlacklisted(packageName: String): Boolean = isBlacklistMode && packageName in blacklistedPackages

    fun isBlockingExempt(packageName: String): Boolean = when (blockingMode) {
        BlockingMode.WHITELIST -> packageName in whitelistedPackages
        BlockingMode.BLACKLIST -> packageName !in blacklistedPackages && packageName !in targetedPackages
    }

    /** Only real home screens. The name alone is a guess (Google Home is an app), used until Android told us the list. */
    fun isHomeScreen(packageName: String): Boolean =
        packageName in launcherPackages || packageName == defaultLauncherPackage ||
            (launcherPackages.isEmpty() && defaultLauncherPackage == null && packageName.contains("launcher", ignoreCase = true))

    fun isNotificationExcluded(packageName: String): Boolean =
        packageName.isNotEmpty() &&
            (packageName in privatePackages || packageName in notificationExcludedPackages)

    fun updateRestrictedPackages() {
        val shieldPkgs = allShieldsCache.keys
        val schedulePkgs = activeSchedules.asSequence().filter { it.mode == ScheduleMode.BLOCK }
            .flatMap { it.packageNames }.toSet()
        val groupPkgs = currentPreferences?.limitGroups.orEmpty().flatMap { it.packages }
        hasGlobalAllowSchedule = activeSchedules.any { it.mode == ScheduleMode.ALLOW }
        targetedPackages = (shieldPkgs + schedulePkgs + groupPkgs) - privatePackages
        restrictedPackages = (targetedPackages + BLOCKABLE_SYSTEM_APPS) - privatePackages
    }
}
