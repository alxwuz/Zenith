package com.etrisad.zenith.ui.viewmodel

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GracePeriodViewModel(
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModel() {

    val userPreferences: StateFlow<UserPreferences> = userPreferencesRepository.userPreferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = userPreferencesRepository.lastKnown
        )

    private val _editError = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val editError: StateFlow<String?> = _editError

    fun clearEditError() { _editError.value = null }

    fun canEditGracePeriod(prefs: UserPreferences): Boolean {
        val remaining = userPreferencesRepository.getGracePeriodCooldownRemaining(prefs)
        return remaining <= 0L
    }

    fun getCooldownText(prefs: UserPreferences): String? {
        val remaining = userPreferencesRepository.getGracePeriodCooldownRemaining(prefs)
        if (remaining <= 0L) return null
        val days = remaining / (24 * 60 * 60 * 1000L)
        val hours = (remaining % (24 * 60 * 60 * 1000L)) / (60 * 60 * 1000L)
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> "${hours}h"
            else -> "${remaining / 60_000L + 1}m"
        }
    }

    // Grace Period lifts every block, so turning it on or moving its window would get around Lockdown.
    private fun refusedByLockdown(): Boolean {
        if (!userPreferences.value.isInLockdown()) return false
        _editError.value = AppStringsHolder.current.t(StringKey.Text.lockedDuringLockdownHours)
        return true
    }

    fun setGracePeriodEnabled(enabled: Boolean) {
        if (enabled && refusedByLockdown()) return
        viewModelScope.launch {
            if (!enabled) {
                val prefs = userPreferences.value
                val remaining = userPreferencesRepository.getGracePeriodCooldownRemaining(prefs)
                if (remaining > 0L) {
                    _editError.value = AppStringsHolder.current.t(StringKey.Text.gracePeriodSettingsAreEditLocked, AppStringsHolder.current.t(StringKey.GracePeriod.nextChangeAvailable, getCooldownText(prefs)))
                    return@launch
                }
            }
            userPreferencesRepository.setGracePeriodEnabled(enabled)
        }
    }

    fun setEditLockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setGracePeriodEditLockEnabled(enabled)
        }
    }

    fun setGracePeriodStartTime(time: String) {
        if (refusedByLockdown()) return
        viewModelScope.launch {
            val prefs = userPreferences.value
            val remaining = userPreferencesRepository.getGracePeriodCooldownRemaining(prefs)
            if (remaining > 0L) {
                _editError.value = AppStringsHolder.current.t(StringKey.Text.gracePeriodSettingsAreEditLocked, AppStringsHolder.current.t(StringKey.GracePeriod.nextChangeAvailable, getCooldownText(prefs)))
                return@launch
            }
            val ok = userPreferencesRepository.setGracePeriodStartTime(time)
            if (!ok) _editError.value = windowErrorMessage(prefs, time, prefs.gracePeriodEndTime)
        }
    }

    fun setGracePeriodEndTime(time: String) {
        if (refusedByLockdown()) return
        viewModelScope.launch {
            val prefs = userPreferences.value
            val remaining = userPreferencesRepository.getGracePeriodCooldownRemaining(prefs)
            if (remaining > 0L) {
                _editError.value = AppStringsHolder.current.t(StringKey.Text.gracePeriodSettingsAreEditLocked, AppStringsHolder.current.t(StringKey.GracePeriod.nextChangeAvailable, getCooldownText(prefs)))
                return@launch
            }
            val ok = userPreferencesRepository.setGracePeriodEndTime(time)
            if (!ok) _editError.value = windowErrorMessage(prefs, prefs.gracePeriodStartTime, time)
        }
    }

    private fun windowErrorMessage(prefs: UserPreferences, start: String, end: String): String =
        if (prefs.gracePeriodEditLockEnabled && !userPreferencesRepository.isGracePeriodDurationValid(start, end)) {
            AppStringsHolder.current.t(StringKey.Text.withTheWeeklyEditLockOn) +
                AppStringsHolder.current.t(StringKey.Text.hoursLongThatKeepsTheOther, UserPreferencesRepository.GRACE_PERIOD_MAX_DURATION_MINUTES / 60)
        } else {
            AppStringsHolder.current.t(StringKey.Text.failedToUpdateGracePeriod)
        }

    fun setGracePeriodDays(days: Set<Int>) {
        if (refusedByLockdown()) return
        viewModelScope.launch {
            val prefs = userPreferences.value
            val remaining = userPreferencesRepository.getGracePeriodCooldownRemaining(prefs)
            if (remaining > 0L) {
                _editError.value = AppStringsHolder.current.t(StringKey.Text.gracePeriodSettingsAreEditLocked, AppStringsHolder.current.t(StringKey.GracePeriod.nextChangeAvailable, getCooldownText(prefs)))
                return@launch
            }
            val ok = userPreferencesRepository.setGracePeriodDays(days)
            if (!ok) _editError.value = AppStringsHolder.current.t(StringKey.Text.failedToUpdateGracePeriod)
        }
    }
}

class GracePeriodViewModelFactory(
    private val userPreferencesRepository: UserPreferencesRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GracePeriodViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return GracePeriodViewModel(userPreferencesRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
