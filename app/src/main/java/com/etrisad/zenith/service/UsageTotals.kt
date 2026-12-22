package com.etrisad.zenith.service

import android.app.usage.UsageStatsManager
import android.content.Context
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.util.DateTimeUtils
import com.etrisad.zenith.util.ScreenUsageHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Date
import java.util.concurrent.ConcurrentHashMap

/** Usage totals for both monitoring services: one copy of the caches, dropped as soon as a new app day starts. */
class UsageTotals(private val context: Context, private val repository: ShieldRepository) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    private val weeklyCache = ConcurrentHashMap<String, Long>()
    private val websiteCache = ConcurrentHashMap<String, Long>()
    private val websiteFetchedAt = ConcurrentHashMap<String, Long>()
    @Volatile private var globalCache = 0L
    @Volatile private var globalFetchedAt = 0L
    @Volatile private var cachedDay = 0L

    /** This week's use per app, for weekly limits. */
    val weekly: ConcurrentHashMap<String, Long>
        get() {
            clearOnNewDay()
            return weeklyCache
        }

    fun clear() {
        weeklyCache.clear()
        websiteCache.clear()
        websiteFetchedAt.clear()
        globalFetchedAt = 0L
        SharedMonitoringState.lastKnownPackageUsage.clear()
        SharedMonitoringState.dailyUsageCache.clear()
    }

    private fun clearOnNewDay() {
        val day = SharedMonitoringState.getStartOfDay()
        if (day == cachedDay) return
        cachedDay = day
        clear()
    }

    fun today(packageName: String): Long {
        clearOnNewDay()
        if (WebsiteRepository.isWebsitePackageName(packageName)) {
            val domain = WebsiteRepository.extractDomainFromPackageName(packageName)
            if (SharedMonitoringState.allShieldsCache[packageName]?.limitPeriod != LimitPeriod.WEEKLY) return website(domain)
            return websiteMillis("week|$domain") { date ->
                repository.getWeeklyUsageLive(packageName, repository.getWebsiteUsage(date, domain)?.usageTimeMillis ?: 0L)
            }
        }
        SharedMonitoringState.lastKnownPackageUsage[packageName]?.let { if (it > 0L) return it }
        val systemNow = system(packageName)
        if (SharedMonitoringState.allShieldsCache[packageName]?.limitPeriod == LimitPeriod.WEEKLY) {
            weeklyCache[packageName]?.let { if (it > 0L) return it }
            scope.launch {
                try {
                    val loaded = repository.getWeeklyUsageLive(packageName, systemNow)
                    if (loaded > 0) weeklyCache[packageName] = loaded
                } catch (_: Exception) { }
            }
        }
        return systemNow
    }

    /** Today's use alone; for a weekly limit [today] gives the whole week. */
    suspend fun todayOnly(packageName: String): Long =
        if (WebsiteRepository.isWebsitePackageName(packageName)) {
            // Straight from the database: [website] answers 0 until its first load is done.
            val today = DateTimeUtils.getDateFormat().format(Date())
            repository.getWebsiteUsage(today, WebsiteRepository.extractDomainFromPackageName(packageName))?.usageTimeMillis ?: 0L
        } else system(packageName)

    fun system(packageName: String): Long {
        SharedMonitoringState.refreshDailyUsageCache(usageStatsManager)
        return SharedMonitoringState.dailyUsageCache[packageName] ?: 0L
    }

    fun website(domain: String): Long =
        websiteMillis(domain) { date -> repository.getWebsiteUsage(date, domain)?.usageTimeMillis ?: 0L }

    // Website rows are saved per calendar date, so the date is part of the key.
    private fun websiteMillis(key: String, load: suspend (String) -> Long): Long {
        clearOnNewDay()
        val now = System.currentTimeMillis()
        val date = DateTimeUtils.getDateFormat().format(Date(now))
        val dated = "$date|$key"
        if (now - (websiteFetchedAt[dated] ?: 0L) >= 60_000L) {
            websiteFetchedAt[dated] = now
            scope.launch { try { websiteCache[dated] = load(date) } catch (_: Exception) { } }
        }
        return websiteCache[dated] ?: 0L
    }

    /** All tracked apps together. */
    fun global(): Long {
        clearOnNewDay()
        val now = System.currentTimeMillis()
        val maxAge = (SharedMonitoringState.performanceConfig.usageStatsCacheMs / 2).coerceIn(15000L, 60000L)
        if (now - globalFetchedAt < maxAge) return globalCache
        val apps = globalApps(
            ScreenUsageHelper.fetchDetailedUsageToday(
                usageStatsManager,
                dayStartHour = SharedMonitoringState.cachedDayStartHour,
                dayStartMinute = SharedMonitoringState.cachedDayStartMinute
            ).appUsageMap
        )
        globalCache = apps // websites are already in their browser's time
        globalFetchedAt = now
        return globalCache
    }

    /** Sums the tracked apps in [appUsage], never more than the day is old. */
    fun globalApps(appUsage: Map<String, Long>): Long {
        val now = System.currentTimeMillis()
        if (now - SharedMonitoringState.lastLauncherAppsRefreshTime > 3600000 || SharedMonitoringState.launcherAppsCache.isEmpty()) {
            SharedMonitoringState.refreshLauncherCache(context)
        }
        val excluded = setOfNotNull(context.packageName, SharedMonitoringState.defaultLauncherPackage) +
            SharedMonitoringState.excludedFromTrackingPackages + SharedMonitoringState.privatePackages
        return appUsage.entries
            .sumOf { (pkg, time) -> if (time > 0 && pkg !in excluded && pkg in SharedMonitoringState.launcherAppsCache) time else 0L }
            .coerceAtMost((now - SharedMonitoringState.getStartOfDay()).coerceAtLeast(0L))
    }
}
