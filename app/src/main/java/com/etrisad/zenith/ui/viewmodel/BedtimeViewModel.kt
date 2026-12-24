package com.etrisad.zenith.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Immutable
data class BedtimeUiState(
    val hourlyUsage: List<HourlyUsageInfo> = emptyList(),
    val bedtimeUsagePercentage: Float = 0f,
    val bedtimeUsageTotalMillis: Long = 0L,
    val bedtimeDurationTotalMillis: Long = 0L,
    val bedtimeHistory: List<DailyUsage> = emptyList(),
    val bedtimeDateRange: String = "",
    val hasNightData: Boolean = false
)

class BedtimeViewModel(
    context: Context,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val shieldRepository: ShieldRepository
) : ViewModel() {

    private val context = context.applicationContext
    private val appInfoCache = mutableMapOf<String, String>()
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val oldTimes by lazy { this.context.getSharedPreferences("bedtime_old_times", Context.MODE_PRIVATE) }
    private fun oldBedtimes() = decodeOldBedtimes(oldTimes.getString("log", "").orEmpty())


    val userPreferences: StateFlow<UserPreferences> = userPreferencesRepository.userPreferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = UserPreferences()
        )

    private val _uiState = MutableStateFlow(BedtimeUiState())
    val uiState: StateFlow<BedtimeUiState> = _uiState.asStateFlow()

    init {
        loadHourlyUsage()
        loadBedtimeHistory()
        viewModelScope.launch {
            userPreferences
                .debounce(2000)
                .collectLatest {
                    loadHourlyUsage()
                    loadBedtimeHistory()
                }
        }
    }

    private suspend fun getLauncherInfo(): Pair<Set<String>, String?> = withContext(Dispatchers.IO) {
        try {
            val snapshot = com.etrisad.zenith.util.UsagePackageFilter.getSnapshot(context)
            snapshot.launcherApps to snapshot.defaultLauncherPackage
        } catch (_: Exception) {
            emptySet<String>() to null
        }
    }

    fun loadHourlyUsage() {
        viewModelScope.launch {
            try {
                val syncManager = com.etrisad.zenith.service.UsageSyncManager(context, shieldRepository, userPreferencesRepository)
                syncManager.syncUsageData()
            } catch (_: Exception) {}

            val prefs = userPreferencesRepository.userPreferencesFlow.first()
            val now = System.currentTimeMillis()
            
            val (launcherApps, launcherPackage) = getLauncherInfo()
            val excludePackages = setOfNotNull(context.packageName, launcherPackage) +
                com.etrisad.zenith.service.SharedMonitoringState.excludedFromTrackingPackages +
                com.etrisad.zenith.service.SharedMonitoringState.privatePackages

            // The last night that has begun, with the times it had. A night still to come shows nothing.
            val calendar = Calendar.getInstance()
            val currentHour = calendar.get(Calendar.HOUR_OF_DAY)
            val log = oldBedtimes()
            fun timesOf(day: Calendar) = bedtimeOfNight(dateFormat.format(day.time), log, prefs.bedtimeStartTime, prefs.bedtimeEndTime)
            val sessionStartCal = calendar.clone() as Calendar
            if (timesOf(sessionStartCal).let { bedtimeNight(sessionStartCal, it.first, it.second).first } > now) {
                sessionStartCal.add(Calendar.DAY_OF_YEAR, -1)
            }
            val (nightStart, nightEnd) = timesOf(sessionStartCal)
            val (startMillis, endMillis) = bedtimeNight(sessionStartCal, nightStart, nightEnd)
            sessionStartCal.timeInMillis = startMillis
            val sessionEndCal = Calendar.getInstance().apply { timeInMillis = endMillis }

            val startH = sessionStartCal.get(Calendar.HOUR_OF_DAY)
            val endH = sessionEndCal.get(Calendar.HOUR_OF_DAY)
            val endM = sessionEndCal.get(Calendar.MINUTE)

            val bedtimeHours = mutableListOf<Int>()
            var h = startH
            val stopH = if (endM > 0) (endH + 1) % 24 else endH
            
            while (h != stopH) {
                bedtimeHours.add(h)
                h = (h + 1) % 24
            }

            val startDateStr = dateFormat.format(sessionStartCal.time)
            val nextDateCal = (sessionStartCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
            val nextDateStr = dateFormat.format(nextDateCal.time)

            val pm = context.packageManager
            val date1Data = withContext(Dispatchers.IO) {
                shieldRepository.getHourlyUsageForDateSync(startDateStr)
            }
            val date2Data = if (startDateStr != nextDateStr) {
                withContext(Dispatchers.IO) {
                    shieldRepository.getHourlyUsageForDateSync(nextDateStr)
                }
            } else date1Data

            val hourlyDataByDate = mapOf(startDateStr to date1Data, nextDateStr to date2Data)

            val usageInfoList = bedtimeHours.map { hour ->
                val targetDate = if (hour >= startH) startDateStr else nextDateStr
                val hourlyData = hourlyDataByDate[targetDate] ?: emptyList()

                val hourTotal = hourlyData.find { it.hour == hour && it.packageName == "TOTAL" }?.usageTimeMillis ?: 0L
                val appsForHour = withContext(Dispatchers.IO) {
                    hourlyData.filter { it.hour == hour && it.packageName != "TOTAL" && it.packageName !in excludePackages && it.packageName in launcherApps }
                        .mapNotNull { entity ->
                            if (entity.usageTimeMillis <= 0) return@mapNotNull null

                            val pkg = entity.packageName
                            val cached = appInfoCache[pkg]
                            if (cached != null) {
                                AppUsageInfo(pkg, cached, entity.usageTimeMillis)
                            } else {
                                try {
                                    val appInfo = pm.getApplicationInfo(pkg, 0)
                                    val label = pm.getApplicationLabel(appInfo).toString()
                                    appInfoCache[pkg] = label
                                    AppUsageInfo(pkg, label, entity.usageTimeMillis)
                                } catch (e: Exception) {
                                    val label = pkg
                                    AppUsageInfo(pkg, label, entity.usageTimeMillis)
                                }
                            }
                        }.sortedByDescending { it.totalTimeVisible }
                }

                HourlyUsageInfo(
                    hour = hour,
                    usageTimeMillis = hourTotal,
                    apps = appsForHour,
                    isLive = hour == currentHour && targetDate == startDateStr
                )
            }

            val totalUsage = usageInfoList.sumOf { it.usageTimeMillis }
            val totalDurationMillis = sessionEndCal.timeInMillis - sessionStartCal.timeInMillis
            val usagePercentage = if (totalDurationMillis > 0) {
                (totalUsage.toFloat() / totalDurationMillis).coerceIn(0f, 1f)
            } else 0f

            val dayFormat = SimpleDateFormat("dd", Locale.getDefault())
            val monthFormat = SimpleDateFormat("MMM", Locale.getDefault())
            
            val startDay = dayFormat.format(sessionStartCal.time)
            val endDay = dayFormat.format(sessionEndCal.time)
            val startMonth = monthFormat.format(sessionStartCal.time)
            val endMonth = monthFormat.format(sessionEndCal.time)
            
            val dateRange = if (startMonth == endMonth) {
                if (startDay == endDay) "$startDay $startMonth"
                else "$startDay-$endDay $startMonth"
            } else {
                "$startDay $startMonth - $endDay $endMonth"
            }

            _uiState.update {
                it.copy(
                    hourlyUsage = usageInfoList,
                    bedtimeUsageTotalMillis = totalUsage,
                    bedtimeDurationTotalMillis = totalDurationMillis,
                    bedtimeDateRange = dateRange,
                    // Judged in the morning: "very low usage" says nothing about a night that has just begun.
                    hasNightData = endMillis <= now && (date1Data.isNotEmpty() || totalUsage > 0L),
                    bedtimeUsagePercentage = usagePercentage
                )
            }
        }
    }

    fun loadBedtimeHistory() {
        viewModelScope.launch {
            val prefs = userPreferencesRepository.userPreferencesFlow.first()
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val uniqueDates = mutableSetOf<String>()
            val dayEntries = mutableListOf<Triple<Long, String, String>>()

            for (i in 0 until 21) {
                val sessionStartCal = (calendar.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, -i)
                }
                val startDateStr = dateFormat.format(sessionStartCal.time)
                val nextDateCal = (sessionStartCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
                val nextDateStr = dateFormat.format(nextDateCal.time)
                uniqueDates.add(startDateStr)
                uniqueDates.add(nextDateStr)
                dayEntries.add(Triple(sessionStartCal.timeInMillis, startDateStr, nextDateStr))
            }
            val allHourlyData = withContext(Dispatchers.IO) {
                shieldRepository.getHourlyUsageForDatesSync(uniqueDates.toList())
                    .groupBy { it.date }
            }

            val log = oldBedtimes()
            val now = System.currentTimeMillis()
            val length = bedtimeMinutes(prefs.bedtimeStartTime, prefs.bedtimeEndTime)
            val historyList = dayEntries.map { (timeInMillis, startDateStr, nextDateStr) ->
                val (start, end) = bedtimeOfNight(startDateStr, log, prefs.bedtimeStartTime, prefs.bedtimeEndTime)
                val day = Calendar.getInstance().apply { this.timeInMillis = timeInMillis }
                val began = bedtimeNight(day, start, end).first <= now
                var sessionTotal = 0L
                if (began) {
                    val startH = start.substringBefore(':').toIntOrNull() ?: 22
                    val endH = end.substringBefore(':').toIntOrNull() ?: 7
                    val stopH = if ((end.substringAfter(':').toIntOrNull() ?: 0) > 0) (endH + 1) % 24 else endH
                    var hour = startH
                    while (hour != stopH) {
                        val targetDate = if (hour >= startH) startDateStr else nextDateStr
                        val hourlyData = allHourlyData[targetDate] ?: emptyList()
                        sessionTotal += hourlyData.find { it.hour == hour && it.packageName == "TOTAL" }?.usageTimeMillis ?: 0L
                        hour = (hour + 1) % 24
                    }
                }
                val hasData = began && (!allHourlyData[startDateStr].isNullOrEmpty() || sessionTotal > 0L)
                DailyUsage(
                    date = timeInMillis,
                    totalTime = sessionTotal,
                    // Judged only with data, and only against a night as long as the ones the line is drawn for.
                    hasDatabaseRecord = hasData && bedtimeMinutes(start, end) == length,
                    isLive = began && timeInMillis == dayEntries[0].first
                )
            }

            _uiState.update { it.copy(bedtimeHistory = historyList.reversed()) }
        }
    }

    fun formatDuration(millis: Long): String {
        val hours = millis / (1000 * 60 * 60)
        val minutes = (millis / (1000 * 60)) % 60
        val seconds = (millis / 1000) % 60
        return when {
            hours > 0 -> "${hours}h ${minutes}m"
            minutes > 0 -> "${minutes}m"
            else -> "${seconds}s"
        }
    }

    fun setBedtimeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setBedtimeEnabled(enabled)
            if (!enabled) cancelWindDownNote()
        }
    }

    /** "Bedtime is in 18 minutes" is no longer true. */
    private fun cancelWindDownNote() =
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager).cancel(com.etrisad.zenith.service.ZenithService.WIND_DOWN_NOTIFICATION_ID)

    private suspend fun keepOldTimes() {
        val prefs = userPreferencesRepository.userPreferencesFlow.first()
        val log = withOldBedtime(oldBedtimes(), dateFormat.format(System.currentTimeMillis()), prefs.bedtimeStartTime, prefs.bedtimeEndTime)
        oldTimes.edit().putString("log", encodeOldBedtimes(log)).apply()
    }

    fun setBedtimeStartTime(time: String) {
        viewModelScope.launch {
            keepOldTimes()
            userPreferencesRepository.setBedtimeStartTime(time)
            cancelWindDownNote()
        }
    }

    fun setBedtimeEndTime(time: String) {
        viewModelScope.launch {
            keepOldTimes()
            userPreferencesRepository.setBedtimeEndTime(time)
        }
    }

    fun setBedtimeDays(days: Set<Int>) {
        viewModelScope.launch {
            userPreferencesRepository.setBedtimeDays(days)
        }
    }

    fun setBedtimeDndEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setBedtimeDndEnabled(enabled)
        }
    }

    fun setBedtimeWindDownEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setBedtimeWindDownEnabled(enabled)
        }
    }

    fun setBedtimeNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setBedtimeNotificationEnabled(enabled)
        }
    }

    fun setBedtimeWhitelistedPackages(packages: Set<String>) {
        viewModelScope.launch {
            userPreferencesRepository.setBedtimeWhitelistedPackages(packages)
        }
    }
}
