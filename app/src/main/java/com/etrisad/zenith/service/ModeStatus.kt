package com.etrisad.zenith.service

import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.util.TimeWindow
import java.util.Calendar

/**
 * Bedtime, wind-down, grace-period and Pomodoro flags, computed in one place for both monitoring
 * services so they never disagree about which mode is on.
 */
object ModeStatus {
    private const val WIND_DOWN_MINUTES = 30

    /** Parses the bedtime and grace-period times from settings once, for the per-tick checks. */
    fun cacheTimes(prefs: UserPreferences) {
        SharedMonitoringState.cachedBedtimeStartMinutes = TimeWindow.parseMinutes(prefs.bedtimeStartTime, 22 * 60)
        SharedMonitoringState.cachedBedtimeEndMinutes = TimeWindow.parseMinutes(prefs.bedtimeEndTime, 7 * 60)
        SharedMonitoringState.cachedGracePeriodStartMinutes = TimeWindow.parseMinutes(prefs.gracePeriodStartTime, 12 * 60)
        SharedMonitoringState.cachedGracePeriodEndMinutes = TimeWindow.parseMinutes(prefs.gracePeriodEndTime, 13 * 60)
    }

    /** Updates the bedtime flags; returns true when wind-down has just started. */
    fun updateBedtime(prefs: UserPreferences, now: Calendar = Calendar.getInstance()): Boolean {
        val start = SharedMonitoringState.cachedBedtimeStartMinutes
        val end = SharedMonitoringState.cachedBedtimeEndMinutes
        val active = prefs.bedtimeEnabled && TimeWindow(start, end, prefs.bedtimeDays).isActive(now)
        val windDown = prefs.bedtimeEnabled && !active &&
            TimeWindow((start - WIND_DOWN_MINUTES + 1440) % 1440, start, prefs.bedtimeDays).isActive(now)

        val started = windDown && !SharedMonitoringState.isWindDownActive
        if (started) SharedMonitoringState.windDownUsedPackages.clear()
        SharedMonitoringState.isBedtimeActive = active
        SharedMonitoringState.isWindDownActive = windDown
        SharedMonitoringState.isBedtimeBlockingActive = active || (windDown && prefs.bedtimeWindDownEnabled)
        return started
    }

    fun updateGracePeriod(prefs: UserPreferences, now: Calendar = Calendar.getInstance()) {
        SharedMonitoringState.isGracePeriodActive = prefs.gracePeriodEnabled && TimeWindow(
            SharedMonitoringState.cachedGracePeriodStartMinutes,
            SharedMonitoringState.cachedGracePeriodEndMinutes,
            prefs.gracePeriodDays
        ).isActive(now)
    }

    fun updatePomodoro(prefs: UserPreferences) {
        val now = prefs.pomodoroNow()
        val active = prefs.pomodoroEnabled && prefs.pomodoroSessionEndTimestamp > now
        SharedMonitoringState.isPomodoroPaused = active && prefs.pomodoroPausedAt > 0L
        SharedMonitoringState.isPomodoroActive = active
        SharedMonitoringState.isPomodoroBlockingActive = active && !SharedMonitoringState.isPomodoroPaused && !prefs.pomodoroRelaxedMode
        SharedMonitoringState.isPomodoroRelaxedMode = active && prefs.pomodoroRelaxedMode
        SharedMonitoringState.isPomodoroBreakActive = active && prefs.pomodoroBreakEndTimestamp > now
        SharedMonitoringState.pomodoroAllowedPackages = prefs.pomodoroAllowedPackages
        SharedMonitoringState.pomodoroBlockAllowedApps = prefs.pomodoroBlockAllowedApps
    }
}
