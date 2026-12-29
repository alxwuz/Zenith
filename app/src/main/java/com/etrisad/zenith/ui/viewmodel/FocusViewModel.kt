package com.etrisad.zenith.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.etrisad.zenith.service.WeakerRules
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.entity.emergencyUsesAfterSave
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.local.database.DbLogBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppInfo(
    val packageName: String,
    val appName: String
)

data class FocusUiState(
    val activeShields: List<ShieldEntity> = emptyList(),
    val installedApps: List<AppInfo> = emptyList(),
    val installedPackages: Set<String> = emptySet(),
    val searchQuery: String = "",
    val isLoadingApps: Boolean = false,
    val selectedAppForFocus: AppInfo? = null,
    val isSettingsSheetOpen: Boolean = false,
    val topApps: List<AppInfo> = emptyList(),
    val shieldSortType: ShieldSortType = ShieldSortType.REMAINING_TIME,
    val selectedAppUsageToday: Long = 0L,
    val activeSchedules: List<ScheduleEntity> = emptyList(),
    val isSchedulePickerOpen: Boolean = false,
    val selectedAppsForSchedule: Set<String> = emptySet(),
    val isScheduleSettingsOpen: Boolean = false,
    val editingSchedule: ScheduleEntity? = null,
    /** A change that makes a schedule weaker, waiting for a yes. */
    val weakerSchedule: ScheduleEntity? = null,
    val isSelectionMode: Boolean = false,
    val selectedShields: Set<String> = emptySet(),
    val selectedSchedules: Set<Long> = emptySet(),
    val uninstalledShields: Set<String> = emptySet(),
)

@OptIn(kotlinx.coroutines.FlowPreview::class)
class FocusViewModel(
    context: Context,
    private val shieldRepository: ShieldRepository,
    private val preferencesRepository: UserPreferencesRepository
) : ViewModel() {

    private val context: Context = context.applicationContext

    /** "Add a limit" on Home: the Focus page opens with the list of apps. */
    var isLimitWanted = false

    private val _uiState = MutableStateFlow(FocusUiState())
    val uiState: StateFlow<FocusUiState> = _uiState.asStateFlow()

    private val _allInstalledApps = MutableStateFlow<List<AppInfo>>(emptyList())
    private val _installedPackages = MutableStateFlow<Set<String>>(emptySet())
    private var allShields: List<ShieldEntity> = emptyList()
    private var loadAppsJob: kotlinx.coroutines.Job? = null
    private var dismissedUninstalledApps: Map<String, String> = emptyMap()

    init {
        viewModelScope.launch {
            shieldRepository.allShields
                .debounce(300)
                .flowOn(Dispatchers.Default)
                .collect { shields ->
                    try {
                        allShields = shields
                        DbLogBuffer.d("ZenithShield", "VM_COLLECT: received ${shields.size} shields from repo Flow")
                        updateShieldedLists(shields)
                        updateInstalledAppsFilter()
                    } catch (e: Exception) {
                    }
                }
        }
        viewModelScope.launch {
            shieldRepository.allSchedules
                .flowOn(Dispatchers.Default)
                .collect { schedules ->
                    _uiState.update { it.copy(activeSchedules = schedules) }
                }
        }
        viewModelScope.launch {
            var lastPickerFilter: Pair<BlockingMode, Set<String>>? = null
            preferencesRepository.userPreferencesFlow
                .flowOn(Dispatchers.Default)
                .collect { prefs ->
                    dismissedUninstalledApps = prefs.dismissedUninstalledApps
                    val pickerFilter = prefs.blockingMode to prefs.whitelistedPackages + prefs.privatePackages
                    if (lastPickerFilter != pickerFilter) {
                        lastPickerFilter = pickerFilter
                        loadInstalledApps()
                    }
                }
        }
        startRealTimeUpdates()
    }

    fun onShieldSortTypeChange(sortType: ShieldSortType) {
        _uiState.value = _uiState.value.copy(shieldSortType = sortType)
        updateShieldedLists(allShields)
    }

    private var updateShieldedJob: kotlinx.coroutines.Job? = null

    private fun updateShieldedLists(latestShields: List<ShieldEntity>) {
        updateShieldedJob?.cancel()
        updateShieldedJob = viewModelScope.launch {
            try {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager

                val accurateUsageMap = withContext(Dispatchers.IO) {
                    try {
                        com.etrisad.zenith.util.ScreenUsageHelper.fetchAppUsageTodayTillNow(usm, dayStartHour = com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartHour, dayStartMinute = com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartMinute)
                    } catch (e: Exception) {
                        emptyMap<String, Long>()
                    }
                }

                val liveShields = latestShields.map { shield ->
                    val usage = shieldRepository.usageForLimit(shield, accurateUsageMap[shield.packageName] ?: 0L)
                    val limitMillis = shield.timeLimitMinutes * 60 * 1000L
                    val liveRemaining = (limitMillis - usage).coerceAtLeast(0L)
                    shield.copy(remainingTimeMillis = liveRemaining)
                }

                _uiState.update { currentState ->
                    currentState.copy(
                        activeShields = sortShields(liveShields, currentState.shieldSortType)
                    )
                }
            } catch (e: Exception) {
                DbLogBuffer.e("ZenithShield", "UI_UPDATE_ERROR: ${e.message}")
                _uiState.update { currentState ->
                    currentState.copy(
                        activeShields = sortShields(latestShields, currentState.shieldSortType)
                    )
                }
            }
        }
    }

    private var isActive = true

    fun setActive(active: Boolean) {
        isActive = active
    }

    private fun startRealTimeUpdates() {
        viewModelScope.launch {
            while (true) {
                if (!isActive) {
                    delay(60_000L)
                    continue
                }
                try {
                    withContext(Dispatchers.IO) { shieldRepository.refreshRhythm() }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The pace keeps the rhythm it has.
                }
                updateShieldedLists(allShields)
                delay(120000)
            }
        }
    }

    private fun sortShields(shields: List<ShieldEntity>, sortType: ShieldSortType): List<ShieldEntity> {
        return when (sortType) {
            ShieldSortType.ALPHABETICAL -> shields.sortedBy { it.appName.lowercase() }
            ShieldSortType.REMAINING_TIME -> runningOutFirst(shields)
        }
    }

    private fun loadInstalledApps() {
        loadAppsJob?.cancel()
        loadAppsJob = viewModelScope.launch {
            if (_allInstalledApps.value.isEmpty()) {
                _uiState.value = _uiState.value.copy(isLoadingApps = true)
            }

            try {
                val (apps, installedPackages) = withContext(Dispatchers.IO) {
                    val launchableApps = com.etrisad.zenith.util.InstalledAppsCache.getLaunchableApps(context)
                    val allInstalledPackages = com.etrisad.zenith.util.InstalledAppsCache.getInstalledPackageNames(context)

                    val exemptFromPicking = try {
                        val prefs = preferencesRepository.userPreferencesFlow.first()
                        // Zenith never closes a private app, so a limit for it would be a promise it breaks.
                        prefs.privatePackages + if (prefs.blockingMode == BlockingMode.BLACKLIST) emptySet() else prefs.whitelistedPackages
                    } catch (e: Exception) {
                        emptySet()
                    }

                    val visibleApps = launchableApps
                        .asSequence()
                        .filter { app ->
                            val pkg = app.packageName
                            val isCoreComponent = pkg == "android" ||
                                pkg.startsWith("com.android.settings") ||
                                pkg.startsWith("com.android.systemui") ||
                                pkg.startsWith("com.android.shell") ||
                                pkg.startsWith("com.android.phone") ||
                                pkg.startsWith("com.android.angle") ||
                                pkg.startsWith("com.android.providers") ||
                                pkg.startsWith("com.google.android.angle") ||
                                pkg.startsWith("com.google.android.setupwizard") ||
                                pkg.contains("restore") ||
                                pkg.contains("overlay") ||
                                pkg.contains("documentsui")
                            val isCoreSystemApp = app.isSystemApp && isCoreComponent
                            pkg !in exemptFromPicking && !isCoreSystemApp
                        }
                        .map { AppInfo(packageName = it.packageName, appName = it.label) }
                        .toList()
                    visibleApps to allInstalledPackages
                }
                _allInstalledApps.value = apps
                _installedPackages.value = installedPackages
                updateInstalledAppsFilter()
            } catch (e: Exception) {
            } finally {
                _uiState.value = _uiState.value.copy(isLoadingApps = false)
            }
        }
    }

    private var filterJob: kotlinx.coroutines.Job? = null
    private fun updateInstalledAppsFilter() {
        filterJob?.cancel()
        filterJob = viewModelScope.launch {
            val query = _uiState.value.searchQuery

            val filtered = withContext(Dispatchers.Default) {
                if (query.isBlank()) {
                    _allInstalledApps.value
                } else {
                    _allInstalledApps.value.filter {
                        it.appName.contains(query, ignoreCase = true) ||
                                it.packageName.contains(query, ignoreCase = true)
                    }
                }
            }

            val topApps = withContext(Dispatchers.IO) {
                getTopUsedApps(limit = 6)
            }

            _uiState.update { currentState ->
                currentState.copy(
                    installedApps = filtered,
                    installedPackages = _installedPackages.value,
                    topApps = topApps,
                    isLoadingApps = false
                )
            }
            updateUninstalledShields()
        }
    }

    private fun updateUninstalledShields() {
        // Not the list of the picker: that one leaves out apps that skip limits, and they are still there.
        val installedPkgs = _installedPackages.value.ifEmpty { return }
        val todayStr = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val uninstalled = allShields
            .map { it.packageName }
            .filter { pkg -> pkg !in installedPkgs }
            .filter { pkg -> dismissedUninstalledApps[pkg] != todayStr }
            .toSet()
        _uiState.update { it.copy(uninstalledShields = uninstalled) }
    }

    private suspend fun getTopUsedApps(limit: Int): List<AppInfo> = withContext(Dispatchers.IO) {
        try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
            val accurateUsageMap = com.etrisad.zenith.util.ScreenUsageHelper.fetchAppUsageTodayTillNow(usm, dayStartHour = com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartHour, dayStartMinute = com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartMinute)
            accurateUsageMap.entries
                .sortedByDescending { it.value }
                .mapNotNull { (pkg, _) ->
                    _allInstalledApps.value.find { it.packageName == pkg }
                }
                .take(limit)
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
        updateInstalledAppsFilter()
    }

    fun selectAppForFocus(app: AppInfo?) {
        if (app == null) {
            _uiState.update {
                it.copy(
                    selectedAppForFocus = null,
                    isSettingsSheetOpen = false,
                    selectedAppUsageToday = 0L,
                    searchQuery = "",
                    isSchedulePickerOpen = false,
                    isScheduleSettingsOpen = false
                )
            }
            return
        }
        _uiState.update {
            it.copy(
                selectedAppForFocus = app,
                isSettingsSheetOpen = true,
                selectedAppUsageToday =
                    if (it.selectedAppForFocus?.packageName == app.packageName) it.selectedAppUsageToday else 0L,
                isSchedulePickerOpen = false,
                isScheduleSettingsOpen = false
            )
        }
        viewModelScope.launch {
            val usage = try {
                withContext(Dispatchers.IO) {
                    getUsageTodayForPackage(app.packageName)
                }
            } catch (_: Exception) {
                0L
            }
            if (_uiState.value.selectedAppForFocus?.packageName == app.packageName) {
                _uiState.update { it.copy(selectedAppUsageToday = usage) }
            }
        }
    }

    fun openSchedulePicker(resetSelection: Boolean = true) {
        _uiState.value = _uiState.value.copy(
            isSchedulePickerOpen = true,
            selectedAppsForSchedule = if (resetSelection) emptySet() else _uiState.value.selectedAppsForSchedule,
            isSettingsSheetOpen = false,
            editingSchedule = if (resetSelection) null else _uiState.value.editingSchedule,
            searchQuery = "",
        )
        loadInstalledApps()
    }

    fun toggleAppSelectionForSchedule(packageName: String) {
        val current = _uiState.value.selectedAppsForSchedule
        val newSelection = if (packageName in current) {
            current - packageName
        } else {
            current + packageName
        }
        _uiState.value = _uiState.value.copy(selectedAppsForSchedule = newSelection)
    }

    fun proceedToScheduleSettings() {
        if (_uiState.value.selectedAppsForSchedule.isEmpty()) return
        _uiState.value = _uiState.value.copy(
            isSchedulePickerOpen = false,
            isScheduleSettingsOpen = true
        )
    }

    fun closeSchedulePicker() {
        _uiState.value = _uiState.value.copy(isSchedulePickerOpen = false, searchQuery = "")
    }

    fun closeScheduleSettings() {
        _uiState.value = _uiState.value.copy(isScheduleSettingsOpen = false, editingSchedule = null)
    }

    fun editSchedule(schedule: ScheduleEntity) {
        _uiState.value = _uiState.value.copy(
            isScheduleSettingsOpen = true,
            editingSchedule = schedule,
            selectedAppsForSchedule = schedule.packageNames.toSet(),
            isSchedulePickerOpen = false,
            isSettingsSheetOpen = false
        )
    }

    fun saveSchedule(
        name: String,
        startTime: String,
        endTime: String,
        mode: ScheduleMode,
        maxEmergencyUses: Int = 3,
        interceptNotifications: Boolean = false,
        activeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7)
    ) {
        val packageNames = _uiState.value.selectedAppsForSchedule.toList()
        if (packageNames.isEmpty()) return

        // Read now: the sheet is closing, and that forgets which schedule it was.
        val editing = _uiState.value.editingSchedule
        val schedule = if (editing != null) {
            val delta = maxEmergencyUses - editing.maxEmergencyUses
            val updatedEmergencyCount = (editing.emergencyUseCount + delta).coerceIn(0, maxEmergencyUses)
            editing.copy(
                name = name,
                packageNames = packageNames,
                startTime = startTime,
                endTime = endTime,
                mode = mode,
                interceptNotifications = interceptNotifications,
                emergencyUseCount = updatedEmergencyCount,
                maxEmergencyUses = maxEmergencyUses,
                activeDays = activeDays
            )
        } else {
            ScheduleEntity(
                name = name,
                packageNames = packageNames,
                startTime = startTime,
                endTime = endTime,
                mode = mode,
                interceptNotifications = interceptNotifications,
                emergencyUseCount = maxEmergencyUses,
                maxEmergencyUses = maxEmergencyUses,
                activeDays = activeDays
            )
        }

        closeScheduleSettings()
        viewModelScope.launch {
            if (preferencesRepository.refusedByLockdown()) return@launch
            when {
                editing == null -> shieldRepository.insertSchedule(schedule)
                WeakerRules.weakens(editing, schedule) -> _uiState.value = _uiState.value.copy(weakerSchedule = schedule)
                else -> shieldRepository.updateSchedule(schedule)
            }
        }
    }

    /** The answer after the wait. */
    fun answerWeakerSchedule(isYes: Boolean) {
        val schedule = _uiState.value.weakerSchedule ?: return
        _uiState.value = _uiState.value.copy(weakerSchedule = null)
        if (isYes) viewModelScope.launch {
            if (!preferencesRepository.refusedByLockdown()) shieldRepository.updateSchedule(schedule)
        }
    }

    fun deleteSchedule(schedule: ScheduleEntity) {
        viewModelScope.launch {
            if (preferencesRepository.refusedByLockdown()) return@launch
            shieldRepository.deleteSchedule(schedule)
        }
    }

    private fun getUsageTodayForPackage(packageName: String): Long {
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as android.app.usage.UsageStatsManager
            val accurateUsageMap = com.etrisad.zenith.util.ScreenUsageHelper.fetchAppUsageTodayTillNow(usm, dayStartHour = com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartHour, dayStartMinute = com.etrisad.zenith.service.SharedMonitoringState.cachedDayStartMinute)
            accurateUsageMap[packageName] ?: 0L
        } catch (_: Exception) {
            0L
        }
    }

    fun closeSettingsSheet() {
        _uiState.value = _uiState.value.copy(
            isSettingsSheetOpen = false,
            selectedAppForFocus = null,
        )
    }

    fun saveFocus(
        packageName: String,
        appName: String,
        timeLimitMinutes: Int,
        maxEmergencyUses: Int = 3,
        maxUsesPerPeriod: Int = 5,
        refreshPeriodMinutes: Int = 60,
        limitPeriod: LimitPeriod = LimitPeriod.DAILY,
        activeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
        openMinutes: Set<Int> = com.etrisad.zenith.data.local.entity.DEFAULT_OPEN_MINUTES
    ) {
        viewModelScope.launch {
            try {
                if (preferencesRepository.refusedByLockdown()) return@launch
                DbLogBuffer.d("ZenithShield", "SAVE_START: pkg=$packageName appName=$appName timeLimit=${timeLimitMinutes}m")
                val existing = allShields.find { it.packageName == packageName }
                DbLogBuffer.d("ZenithShield", "SAVE_EXISTING: ${if (existing != null) "UPDATE existing" else "NEW insert"}")

                val periodChanged = existing != null && existing.limitPeriod != limitPeriod
                val shield = ShieldEntity(
                    packageName = packageName,
                    appName = appName,
                    timeLimitMinutes = timeLimitMinutes,
                    limitPeriod = limitPeriod,
                    emergencyUseCount = emergencyUsesAfterSave(existing, maxEmergencyUses),
                    maxEmergencyUses = maxEmergencyUses,
                    remainingTimeMillis = if (periodChanged) timeLimitMinutes * 60 * 1000L else (existing?.remainingTimeMillis ?: (timeLimitMinutes * 60 * 1000L)),
                    lastUsedTimestamp = System.currentTimeMillis(),
                    maxUsesPerPeriod = maxUsesPerPeriod,
                    refreshPeriodMinutes = refreshPeriodMinutes,
                    currentPeriodUses = existing?.currentPeriodUses ?: 0,
                    lastPeriodResetTimestamp = existing?.lastPeriodResetTimestamp ?: System.currentTimeMillis(),
                    lastEmergencyRechargeTimestamp = existing?.lastEmergencyRechargeTimestamp ?: System.currentTimeMillis(),
                    isPaused = existing?.isPaused ?: false,
                    pauseEndTimestamp = existing?.pauseEndTimestamp ?: 0L,
                    timeAdded = existing?.timeAdded?.takeIf { it > 0L } ?: System.currentTimeMillis(),
                    activeDays = activeDays,
                    openMinutes = openMinutes
                )
                shieldRepository.insertShield(shield)
                DbLogBuffer.d("ZenithShield", "SAVE_DONE: pkg=$packageName - insertShield called, cache will update via Flow")
            } catch (e: Exception) {
                DbLogBuffer.e("ZenithShield", "SAVE_ERROR: pkg=$packageName error=${e.message}")
            } finally {
                closeSettingsSheet()
            }
        }
    }

    fun deleteShield(shield: ShieldEntity) {
        viewModelScope.launch {
            if (preferencesRepository.refusedByLockdown()) return@launch
            shieldRepository.deleteShield(shield)
        }
    }

    fun editShield(shield: ShieldEntity) {
        val appInfo = AppInfo(shield.packageName, shield.appName)
        _uiState.update {
            it.copy(
                selectedAppForFocus = appInfo,
                isSettingsSheetOpen = true,
                selectedAppUsageToday =
                    if (it.selectedAppForFocus?.packageName == shield.packageName) it.selectedAppUsageToday else 0L
            )
        }
        viewModelScope.launch {
            val usage = try {
                withContext(Dispatchers.IO) {
                    getUsageTodayForPackage(shield.packageName)
                }
            } catch (_: Exception) {
                0L
            }
            if (_uiState.value.selectedAppForFocus?.packageName == shield.packageName) {
                _uiState.update { it.copy(selectedAppUsageToday = usage) }
            }
        }
    }

    fun toggleSelectionMode() {
        _uiState.value = _uiState.value.copy(
            isSelectionMode = !_uiState.value.isSelectionMode,
            selectedShields = emptySet(),
            selectedSchedules = emptySet()
        )
    }

    fun toggleShieldSelection(packageName: String) {
        val current = _uiState.value.selectedShields
        val newSelection = if (packageName in current) {
            current - packageName
        } else {
            current + packageName
        }
        val isSelectionStillActive = newSelection.isNotEmpty() || _uiState.value.selectedSchedules.isNotEmpty()
        _uiState.value = _uiState.value.copy(
            selectedShields = newSelection,
            isSelectionMode = if (_uiState.value.isSelectionMode) isSelectionStillActive else _uiState.value.isSelectionMode
        )
    }

    fun toggleScheduleSelection(id: Long) {
        val current = _uiState.value.selectedSchedules
        val newSelection = if (id in current) {
            current - id
        } else {
            current + id
        }
        val isSelectionStillActive = _uiState.value.selectedShields.isNotEmpty() || newSelection.isNotEmpty()
        _uiState.value = _uiState.value.copy(
            selectedSchedules = newSelection,
            isSelectionMode = if (_uiState.value.isSelectionMode) isSelectionStillActive else _uiState.value.isSelectionMode
        )
    }

    fun deleteSelected() {
        viewModelScope.launch {
            if (preferencesRepository.refusedByLockdown()) return@launch
            val shieldsToDelete = _uiState.value.selectedShields
            val schedulesToDelete = _uiState.value.selectedSchedules
            shieldsToDelete.forEach { pkg ->
                allShields.find { it.packageName == pkg }?.let {
                    shieldRepository.deleteShield(it)
                }
            }
            schedulesToDelete.forEach { id ->
                _uiState.value.activeSchedules.find { it.id == id }?.let {
                    shieldRepository.deleteSchedule(it)
                }
            }
            toggleSelectionMode()
        }
    }

    fun resumeSelected() {
        viewModelScope.launch {
            _uiState.value.selectedShields.forEach { pkg ->
                allShields.find { it.packageName == pkg }?.let { shieldRepository.updateShield(it.copy(isPaused = false, pauseEndTimestamp = 0L)) }
            }
            toggleSelectionMode()
        }
    }

    fun pauseSelected(durationMinutes: Int) {
        viewModelScope.launch {
            if (preferencesRepository.refusedByLockdown()) return@launch
            val shieldsToPause = _uiState.value.selectedShields
            val pauseEndTimestamp = if (durationMinutes == -1) 0L else System.currentTimeMillis() + (durationMinutes * 60 * 1000L)
            shieldsToPause.forEach { pkg ->
                allShields.find { it.packageName == pkg }?.let { shield ->
                    shieldRepository.updateShield(shield.copy(
                        isPaused = true,
                        pauseEndTimestamp = pauseEndTimestamp
                    ))
                }
            }
            toggleSelectionMode()
        }
    }
}
