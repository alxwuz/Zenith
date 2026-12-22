package com.etrisad.zenith.ui.screens.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LifetimeApp(
    val packageName: String,
    val appName: String,
    val totalMillis: Long
)

data class ProfileUiState(
    val isLoading: Boolean = true,
    val topApps: List<LifetimeApp> = emptyList(),
    val lifetimeTotal: Long = 0L,
    val lifetimeAppCount: Int = 0,
    val streakCurrent: Int = 0,
    val streakBest: Int = 0
)

private val AGGREGATE_EXCLUDE = setOf("TOTAL", "SHIELD_TOTAL", "GOAL_TOTAL", "OTHER_TOTAL")

class ProfileViewModel(
    context: Context,
    private val shieldRepository: ShieldRepository,
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val appContext = context.applicationContext
    private val appNameCache = java.util.concurrent.ConcurrentHashMap<String, String>()

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()
    private val refreshMutex = Mutex()

    init {
        refresh()
    }

    fun removeLifetimeApp(packageName: String) {
        if (packageName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                shieldRepository.deleteAllUsageHistoryForPackage(packageName)
                val prefs = userPreferencesRepository.userPreferencesFlow.first()
                val totals = decodeSnapshot(prefs.lifetimeSnapshot).toMutableMap()
                totals.remove(packageName)
                userPreferencesRepository.setLifetimeSnapshot(
                    encodeSnapshot(totals),
                    prefs.lifetimeLastSyncDate
                )
            } catch (_: Exception) {
            }
            refresh(silent = true)
        }
    }

    fun refresh(silent: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            refreshMutex.withLock {
                if (!silent) {
                    _uiState.update { it.copy(isLoading = true) }
                }
                try {
                    val lifetime = syncLifetime()
                    val prefs = userPreferencesRepository.userPreferencesFlow.first()
                    _uiState.update {
                        it.copy(
                            isLoading = if (silent) it.isLoading else false,
                            topApps = lifetime.top3,
                            lifetimeTotal = lifetime.total,
                            lifetimeAppCount = lifetime.appCount,
                            streakCurrent = prefs.globalCurrentStreak,
                            streakBest = prefs.globalBestStreak
                        )
                    }
                } catch (_: Exception) {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    private data class LifetimeResult(
        val top3: List<LifetimeApp>,
        val total: Long,
        val appCount: Int
    )
    private suspend fun syncLifetime(): LifetimeResult = withContext(Dispatchers.IO) {
        val prefs = userPreferencesRepository.userPreferencesFlow.first()
        val totals = decodeSnapshot(prefs.lifetimeSnapshot).toMutableMap()
        val since = prefs.lifetimeLastSyncDate.ifEmpty { "0000-00-00" }
        try {
            // Only finished days go into the saved total; the running day still grows, so it is added on top each time.
            val today = com.etrisad.zenith.util.DateTimeUtils.getDayStartDateString(
                dayStartHour = prefs.dayStartHour, dayStartMinute = prefs.dayStartMinute
            )
            val (finished, running) = shieldRepository.getDailyUsagesSinceSync(since)
                .filter { it.packageName !in AGGREGATE_EXCLUDE }
                .partition { it.date < today }
            finished.forEach { totals.merge(it.packageName, it.usageTimeMillis, Long::plus) }
            if (finished.isNotEmpty()) {
                userPreferencesRepository.setLifetimeSnapshot(encodeSnapshot(totals), finished.maxOf { it.date })
            }
            running.forEach { totals.merge(it.packageName, it.usageTimeMillis, Long::plus) }
        } catch (_: Exception) {
        }
        val sorted = totals.entries.sortedByDescending { it.value }
        val top3 = sorted.take(3).map { (pkg, total) ->
            LifetimeApp(pkg, resolveAppName(pkg), total)
        }
        // A website's time is already part of its browser's time.
        val total = sorted.sumOf { if (com.etrisad.zenith.data.website.WebsiteRepository.isWebsitePackageName(it.key)) 0L else it.value }
        LifetimeResult(top3, total, totals.size)
    }

    private fun resolveAppName(pkg: String): String {
        appNameCache[pkg]?.let { return it }
        return try {
            val pm = appContext.packageManager
            val info = pm.getApplicationInfo(pkg, 0)
            val name = pm.getApplicationLabel(info).toString()
            appNameCache[pkg] = name
            name
        } catch (_: Exception) {
            if (com.etrisad.zenith.data.website.WebsiteRepository.isWebsitePackageName(pkg)) {
                val domain = com.etrisad.zenith.data.website.WebsiteRepository.extractDomainFromPackageName(pkg)
                com.etrisad.zenith.data.website.WebsiteRepository.getDisplayName(domain, "https://$domain")
            } else pkg
        }
    }

    companion object {
        fun decodeSnapshot(raw: String): Map<String, Long> {
            if (raw.isBlank()) return emptyMap()
            return buildMap {
                raw.lines().forEach { line ->
                    val tab = line.lastIndexOf('\t')
                    if (tab <= 0) return@forEach
                    val pkg = line.substring(0, tab)
                    val total = line.substring(tab + 1).toLongOrNull() ?: return@forEach
                    if (pkg.isNotEmpty() && total > 0) put(pkg, total)
                }
            }
        }

        fun encodeSnapshot(map: Map<String, Long>): String =
            map.entries.sortedByDescending { it.value }
                .joinToString("\n") { "${it.key}\t${it.value}" }
    }
}
