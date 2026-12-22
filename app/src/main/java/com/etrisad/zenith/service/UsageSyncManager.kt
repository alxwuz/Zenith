package com.etrisad.zenith.service

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.etrisad.zenith.data.local.entity.HourlyUsageEntity
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.website.WebsiteRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.*

class UsageSyncManager(
    private val context: Context,
    private val repository: ShieldRepository,
    private val preferencesRepository: UserPreferencesRepository
) {
    companion object {
        private val syncMutex = Mutex()
        @Volatile
        private var cachedLastSyncTimestamp = 0L
    }

    private val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private data class UsageChunk(val packageName: String, var duration: Long)

    /** Reads new use since the last sync, or everything since [from]. */
    suspend fun syncUsageData(from: Long? = null) = syncMutex.withLock {
        val currentTime = System.currentTimeMillis()
        if (from != null) cachedLastSyncTimestamp = from
        if (cachedLastSyncTimestamp == 0L) {
            cachedLastSyncTimestamp = preferencesRepository.userPreferencesFlow.first().lastSyncTimestamp
        }
        val lastSyncTime = cachedLastSyncTimestamp

        if (currentTime - lastSyncTime < 20000) return@withLock

        val pm = context.packageManager
        
        val launcherInfo = com.etrisad.zenith.util.LauncherAppsRegistry.get(context)
        val launcherPackage = launcherInfo.defaultHomePackage
        val launcherApps = launcherInfo.launchableApps
        val prefs = preferencesRepository.userPreferencesFlow.first()
        val excludedFromTracking = prefs.excludedFromTrackingPackages + prefs.privatePackages
        val excludePackages = setOfNotNull(context.packageName, launcherPackage) + excludedFromTracking

        val startOfToday = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Reach back past midnight, or late-evening use since the last sync is lost. Android keeps events for a few days.
        val queryStart = if (lastSyncTime == 0L) startOfToday
            else maxOf(startOfToday - 3 * 86400000L, lastSyncTime - 600000L)
        val events = try {
            usageStatsManager.queryEvents(queryStart, currentTime)
        } catch (e: Exception) {
            null
        }
        val event = UsageEvents.Event()
        val rawEvents = ArrayList<UsageEventLite>()
        while (events?.hasNextEvent() == true) {
            events.getNextEvent(event)
            rawEvents += UsageEventLite(event.packageName, event.timeStamp, event.eventType, event.className)
        }

        val hourlyBuckets = mutableMapOf<String, MutableMap<Int, MutableList<UsageChunk>>>()
        foregroundSegments(rawEvents, lastSyncTime, currentTime, carryAllowed = queryStart < lastSyncTime) { pkg -> pkg !in excludePackages && pkg in launcherApps }
            .forEach { (pkg, start, end) -> processSession(pkg, start, end, hourlyBuckets) }

        repository.isShieldsLoaded.first { it }
        val allShields = repository.allShields.first()

        saveBucketsToDatabase(hourlyBuckets, allShields)
        preferencesRepository.setLastSyncTimestamp(currentTime)
    }

    private fun processSession(
        pkg: String,
        start: Long,
        end: Long,
        buckets: MutableMap<String, MutableMap<Int, MutableList<UsageChunk>>>
    ) {
        splitByHour(start, end).forEach { (date, hour, millis) ->
            buckets.getOrPut(date) { hashMapOf() }
                .getOrPut(hour) { mutableListOf() }
                .add(UsageChunk(pkg, millis))
        }
    }

    private suspend fun saveBucketsToDatabase(
        buckets: MutableMap<String, MutableMap<Int, MutableList<UsageChunk>>>,
        allShields: List<com.etrisad.zenith.data.local.entity.ShieldEntity>
    ) {
        val now = System.currentTimeMillis()
        val calendarNow = Calendar.getInstance().apply { timeInMillis = now }
        val currentHour = calendarNow.get(Calendar.HOUR_OF_DAY)
        val currentDateStr = dateFormat.format(calendarNow.time)

        val limit = 3600000L
        val finalEntities = mutableListOf<HourlyUsageEntity>()
        val carryOver = mutableListOf<UsageChunk>()

        val sortedDates = buckets.keys.sorted().toMutableList()
        if (sortedDates.isEmpty() && carryOver.isEmpty()) return

        val initialDates = sortedDates.toList()
        val existingByDate = if (initialDates.isNotEmpty()) {
            repository.getHourlyUsageForDatesSync(initialDates).groupBy { it.date }
        } else {
            emptyMap()
        }

        var dateIdx = 0
        while (dateIdx < sortedDates.size || (carryOver.isNotEmpty() && dateIdx < 3)) {
            val date = if (dateIdx < sortedDates.size) {
                sortedDates[dateIdx]
            } else {
                val lastDate = sortedDates.lastOrNull() ?: break
                calendarNow.time = try { dateFormat.parse(lastDate) } catch (_: Exception) { null } ?: break
                calendarNow.add(Calendar.DAY_OF_YEAR, 1)
                val nextDate = dateFormat.format(calendarNow.time)

                if (nextDate > currentDateStr) {
                    carryOver.clear()
                    break
                }

                sortedDates.add(nextDate)
                nextDate
            }
            dateIdx++

            val existingRecords = existingByDate[date] ?: emptyList()
            val existingMap = existingRecords.associateBy { it.hour to it.packageName }
            val dayBuckets = buckets[date] ?: hashMapOf()

            for (hour in 0..23) {
                if (date == currentDateStr && hour > currentHour) {
                    carryOver.clear()
                    break
                }

                val newChunks = dayBuckets[hour] ?: mutableListOf()
                val isPastHour = date < currentDateStr || (date == currentDateStr && hour < currentHour)

                if (newChunks.isEmpty() && carryOver.isEmpty()) {
                    continue
                }

                val combined = mutableListOf<UsageChunk>()
                combined.addAll(carryOver)
                carryOver.clear()
                combined.addAll(newChunks)

                val existingHourRecords = existingRecords.filter { it.hour == hour && it.packageName != "TOTAL" && !WebsiteRepository.isWebsitePackageName(it.packageName) } // a website's time is already part of its browser's time
                val currentHourAppState = existingHourRecords.associate { it.packageName to it.usageTimeMillis }.toMutableMap()

                combined.forEach { chunk ->
                    currentHourAppState[chunk.packageName] = (currentHourAppState[chunk.packageName] ?: 0L) + chunk.duration
                }

                val totalInHour = currentHourAppState.values.sum()
                val isToday = date == currentDateStr

                if (isPastHour && totalInHour > limit) {
                    var excess = totalInHour - limit
                    val sortedEntries = currentHourAppState.entries.sortedByDescending { it.value }

                    for (entry in sortedEntries) {
                        if (excess <= 0) break
                        val pkg = entry.key
                        val currentValue = currentHourAppState[pkg] ?: 0L
                        val toMove = minOf(currentValue, excess)

                        currentHourAppState[pkg] = currentValue - toMove
                        if (toMove > 0) {
                            carryOver.add(UsageChunk(pkg, toMove))
                        }
                        excess -= toMove
                    }
                } else if (isToday && totalInHour > limit) {
                    var excess = totalInHour - limit
                    val sortedEntries = currentHourAppState.entries.sortedByDescending { it.value }
                    for (entry in sortedEntries) {
                        if (excess <= 0) break
                        val pkg = entry.key
                        val currentValue = currentHourAppState[pkg] ?: 0L
                        val toRemove = minOf(currentValue, excess)
                        currentHourAppState[pkg] = currentValue - toRemove
                        excess -= toRemove
                    }
                }

                var finalHourTotal = 0L
                currentHourAppState.forEach { (pkg, duration) ->
                    val existing = existingMap[hour to pkg]
                    if (existing == null || existing.usageTimeMillis != duration) {
                        finalEntities.add(
                            HourlyUsageEntity(
                                id = existing?.id ?: 0,
                                date = date,
                                hour = hour,
                                packageName = pkg,
                                usageTimeMillis = duration,
                                lastUpdated = now
                            )
                        )
                    }
                    finalHourTotal += duration
                }

                val finalTotalCapped = minOf(finalHourTotal, limit)
                val existingTotalRec = existingMap[hour to "TOTAL"]
                if (existingTotalRec == null || existingTotalRec.usageTimeMillis != finalTotalCapped) {
                    finalEntities.add(
                        HourlyUsageEntity(
                            id = existingTotalRec?.id ?: 0,
                            date = date,
                            hour = hour,
                            packageName = "TOTAL",
                            usageTimeMillis = finalTotalCapped,
                            lastUpdated = now
                        )
                    )
                }
            }
            if (dateIdx > 50) break
        }

        if (finalEntities.isNotEmpty()) {
            repository.insertHourlyUsage(finalEntities)
        }

        syncDailyFromHourly(buckets, allShields)
        cachedLastSyncTimestamp = System.currentTimeMillis()
        preferencesRepository.setLastSyncTimestamp(System.currentTimeMillis())
    }

    private suspend fun syncDailyFromHourly(buckets: Map<String, Map<Int, List<UsageChunk>>>, allShields: List<com.etrisad.zenith.data.local.entity.ShieldEntity>) {
        val now = System.currentTimeMillis()
        val dailyEntities = mutableListOf<com.etrisad.zenith.data.local.entity.DailyUsageEntity>()
        val prefs = preferencesRepository.userPreferencesFlow.first()
        // Daily rows follow the app's "day starts at" setting; hourly rows stay in calendar dates.
        // shortcut: hourly rows have whole-hour resolution, so dayStartMinute is ignored; store minutes per hour to honour it.
        val dayStartHour = prefs.dayStartHour
        val dates = buckets.keys.flatMap { listOf(dayStartDateOf(it, 23, dayStartHour), dayStartDateOf(it, 0, dayStartHour)) }.toSet()
        val datesWithNewUsage = buckets.flatMapTo(HashSet()) { (date, hours) -> hours.keys.map { dayStartDateOf(date, it, dayStartHour) } }
        val todayDateStr = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(now, dayStartHour, 0)

        val shieldPkgs = allShields.asSequence().filter { it.type == com.etrisad.zenith.data.local.entity.FocusType.SHIELD }.map { it.packageName }.toSet()
        val goalPkgs = allShields.asSequence().filter { it.type == com.etrisad.zenith.data.local.entity.FocusType.GOAL }.map { it.packageName }.toSet()

        dates.forEach { date ->
            val isToday = date == todayDateStr

            val existingDaily = repository.getDailyUsagesForDateSync(date)
            val existingDailyMap = existingDaily.associateBy { it.packageName }

            if (!isToday && date !in datesWithNewUsage && existingDailyMap["TOTAL"]?.usageTimeMillis ?: 0L > 0) {
                return@forEach
            }

            val hourlyData = if (dayStartHour == 0) repository.getHourlyUsageForDateSync(date) else
                repository.getHourlyUsageForDateSync(date).filter { it.hour >= dayStartHour } +
                    repository.getHourlyUsageForDateSync(shiftDate(date, 1)).filter { it.hour < dayStartHour }
            if (hourlyData.isEmpty()) return@forEach

            val appTotals = hourlyData.filter { it.packageName != "TOTAL" }
                .groupBy { it.packageName }
                .mapValues { it.value.sumOf { h -> h.usageTimeMillis } }
            if (appTotals.isEmpty()) return@forEach

            var totalTime = appTotals.filterKeys { !WebsiteRepository.isWebsitePackageName(it) }.values.sum()

            val timeSinceMidnight = if (isToday) {
                now - com.etrisad.zenith.util.DateTimeUtils.getDayStartTime(now, dayStartHour, 0)
            } else 86400000L

            totalTime = totalTime.coerceAtMost(timeSinceMidnight)

            val existingTotal = existingDailyMap["TOTAL"]?.usageTimeMillis ?: 0L

            var shieldTime = 0L
            var goalTime = 0L
            val allPackages = (appTotals.keys + existingDailyMap.keys)
                .filter { it !in setOf("TOTAL", "SHIELD_TOTAL", "GOAL_TOTAL", "OTHER_TOTAL") }
            val pkgFinals = mutableMapOf<String, Long>()
            allPackages.forEach { pkg ->
                val newTime = (appTotals[pkg] ?: 0L).coerceAtMost(timeSinceMidnight)
                val existingPkgTime = existingDailyMap[pkg]?.usageTimeMillis ?: 0L
                val finalPkgTime = maxOf(newTime, existingPkgTime)

                pkgFinals[pkg] = finalPkgTime
                if (pkg in shieldPkgs) shieldTime += finalPkgTime
                else if (pkg in goalPkgs) goalTime += finalPkgTime
            }

            val finalTotal = maxOf(totalTime, existingTotal, pkgFinals.filterKeys { !WebsiteRepository.isWebsitePackageName(it) }.values.sum())

            allPackages.forEach { pkg ->
                val finalPkgTime = pkgFinals[pkg] ?: return@forEach
                if (finalPkgTime != (existingDailyMap[pkg]?.usageTimeMillis ?: 0L)) {
                    dailyEntities.add(
                        com.etrisad.zenith.data.local.entity.DailyUsageEntity(
                            id = existingDailyMap[pkg]?.id ?: 0,
                            date = date,
                            packageName = pkg,
                            usageTimeMillis = finalPkgTime,
                            lastUpdated = now
                        )
                    )
                }
            }

            val finalShieldTotal = shieldTime.coerceAtMost(finalTotal)
            val finalGoalTotal = goalTime.coerceAtMost(finalTotal)
            val otherTime = (finalTotal - (finalShieldTotal + finalGoalTotal)).coerceAtMost(finalTotal).coerceAtLeast(0L)
            if (finalTotal != existingTotal) {
                dailyEntities.add(com.etrisad.zenith.data.local.entity.DailyUsageEntity(id = existingDailyMap["TOTAL"]?.id ?: 0, date = date, packageName = "TOTAL", usageTimeMillis = finalTotal, lastUpdated = now))
            }
            if (finalShieldTotal != (existingDailyMap["SHIELD_TOTAL"]?.usageTimeMillis ?: 0L)) {
                dailyEntities.add(com.etrisad.zenith.data.local.entity.DailyUsageEntity(id = existingDailyMap["SHIELD_TOTAL"]?.id ?: 0, date = date, packageName = "SHIELD_TOTAL", usageTimeMillis = finalShieldTotal, lastUpdated = now))
            }
            if (finalGoalTotal != (existingDailyMap["GOAL_TOTAL"]?.usageTimeMillis ?: 0L)) {
                dailyEntities.add(com.etrisad.zenith.data.local.entity.DailyUsageEntity(id = existingDailyMap["GOAL_TOTAL"]?.id ?: 0, date = date, packageName = "GOAL_TOTAL", usageTimeMillis = finalGoalTotal, lastUpdated = now))
            }
            if (otherTime != (existingDailyMap["OTHER_TOTAL"]?.usageTimeMillis ?: 0L)) {
                dailyEntities.add(com.etrisad.zenith.data.local.entity.DailyUsageEntity(id = existingDailyMap["OTHER_TOTAL"]?.id ?: 0, date = date, packageName = "OTHER_TOTAL", usageTimeMillis = otherTime, lastUpdated = now))
            }
        }

        if (dailyEntities.isNotEmpty()) {
            repository.insertAllDailyUsage(dailyEntities)
        }
        if (prefs.incentiveLockEnabled && !prefs.incentiveLockGoalsMetToday) {
            if (dates.contains(todayDateStr)) {
                val goals = allShields.filter { it.type == com.etrisad.zenith.data.local.entity.FocusType.GOAL }
                if (goals.isNotEmpty()) {
                    val currentUsages = repository.getDailyUsagesForDateSync(todayDateStr).associateBy { it.packageName }
                    val allMet = goals.all { goal ->
                        val usage = currentUsages[goal.packageName]?.usageTimeMillis ?: 0L
                        usage >= goal.timeLimitMinutes * 60000L
                    }
                    if (allMet) {
                        preferencesRepository.setIncentiveLockGoalsMetToday(true)
                        preferencesRepository.setIncentiveLockGoalsMetDate(todayDateStr)
                    }
                }
            }
        }
    }

}

internal data class UsageEventLite(val pkg: String?, val time: Long, val type: Int, val className: String?)

/**
 * Turns raw usage events into foreground segments clipped to [lastSyncTime, now].
 * - Screen-off and the lock screen end every open session (#6, #123).
 * - An app paused with no resume in this window was already in front at the last sync
 *   (the previous sync counted it up to then), so it is counted from lastSyncTime instead of
 *   being dropped (#50), unless the screen went off or another app came forward first.
 */
internal fun foregroundSegments(
    events: List<UsageEventLite>,
    lastSyncTime: Long,
    now: Long,
    carryAllowed: Boolean,
    isTracked: (String) -> Boolean
): List<Triple<String, Long, Long>> {
    val out = ArrayList<Triple<String, Long, Long>>()
    val active = LinkedHashMap<String, Long>()
    // Only when the events reach back before the last sync can we tell nothing else happened since.
    var carriedForegroundPossible = carryAllowed
    fun emit(pkg: String, start: Long, end: Long) {
        val s = maxOf(start, lastSyncTime)
        val e = minOf(end, now)
        if (s < e) out += Triple(pkg, s, e)
    }
    fun closeAll(time: Long) {
        active.forEach { (p, start) -> emit(p, start, time) }
        active.clear()
    }
    for (ev in events) {
        val pkg = ev.pkg
        when (ev.type) {
            UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN -> {
                closeAll(ev.time)
                carriedForegroundPossible = false
            }
            UsageEvents.Event.MOVE_TO_FOREGROUND, UsageEvents.Event.ACTIVITY_RESUMED -> {
                if (pkg == null) continue
                val cls = ev.className ?: ""
                if (cls.contains("Notification", ignoreCase = true) || cls.contains("Toast", ignoreCase = true)) continue
                if (!isTracked(pkg)) {
                    closeAll(ev.time)
                    carriedForegroundPossible = false
                    continue
                }
                active.keys.filter { it != pkg }.forEach { p -> emit(p, active.remove(p)!!, ev.time) }
                active[pkg]?.let { emit(pkg, it, ev.time) }
                active[pkg] = ev.time
                carriedForegroundPossible = false
            }
            UsageEvents.Event.MOVE_TO_BACKGROUND, UsageEvents.Event.ACTIVITY_PAUSED -> {
                if (pkg == null) continue
                val start = active.remove(pkg)
                if (start != null) emit(pkg, start, ev.time)
                else if (carriedForegroundPossible && isTracked(pkg)) emit(pkg, lastSyncTime, ev.time)
                carriedForegroundPossible = false
            }
        }
    }
    closeAll(now)
    return out
}

/** Start of the next local clock hour; UTC hours are wrong in zones like India (UTC+5:30). */
internal fun nextHourStart(millis: Long): Long {
    val offset = java.util.TimeZone.getDefault().getOffset(millis)
    return ((millis + offset) / 3600000 + 1) * 3600000 - offset
}

internal data class HourPart(val date: String, val hour: Int, val millis: Long)

/** Cuts a stretch of use at every local clock hour, so also at midnight. */
internal fun splitByHour(start: Long, end: Long): List<HourPart> = buildList {
    val cal = Calendar.getInstance()
    var current = start
    while (current < end) {
        val next = minOf(end, nextHourStart(current))
        cal.timeInMillis = current
        val date = com.etrisad.zenith.util.DateTimeUtils.getDateFormat().format(cal.time)
        add(HourPart(date, cal.get(Calendar.HOUR_OF_DAY), next - current))
        current = next
    }
}

/** Use of [packageName] ("TOTAL" for everything) between two moments, or null when those days have no hourly records. */
suspend fun com.etrisad.zenith.data.local.dao.HourlyUsageDao.usageBetween(packageName: String, start: Long, end: Long): Long? {
    val parts = splitByHour(start, end)
    val rows = getHourlyUsageForDatesSync(parts.map { it.date }.distinct())
    if (rows.isEmpty()) return null
    val byHour = rows.filter { it.packageName == packageName }.associate { (it.date to it.hour) to it.usageTimeMillis }
    // shortcut: part of an hour is taken evenly from that hour's total; store minutes per hour to be exact.
    return parts.sumOf { (byHour[it.date to it.hour] ?: 0L) * it.millis / 3_600_000L }
}

/** The app day a calendar (date, hour) belongs to: hours before [dayStartHour] count toward the previous day. */
internal fun dayStartDateOf(calendarDate: String, hour: Int, dayStartHour: Int): String =
    if (hour < dayStartHour) shiftDate(calendarDate, -1) else calendarDate

internal fun shiftDate(date: String, days: Int): String =
    java.time.LocalDate.parse(date).plusDays(days.toLong()).toString()
