package com.etrisad.zenith.service

import com.etrisad.zenith.data.preferences.AodMode
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.repository.ShieldRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** True when a setting alone needs the monitor running. */
fun UserPreferences.needMonitor(): Boolean =
    limitGroups.isNotEmpty() || bedtimeEnabled || pomodoroEnabled || aodMode == AodMode.ALWAYS ||
        (blockAppsOnTargetReached && screenTimeTargetMinutes > 0) ||
        (blockingMode == BlockingMode.BLACKLIST && blacklistedPackages.isNotEmpty())

/** True when a setting, a limit or a schedule needs the monitor. If the limits can't be read, it says yes: running for nothing beats not blocking. */
suspend fun needsMonitor(preferences: UserPreferences, repository: ShieldRepository): Boolean {
    if (preferences.needMonitor()) return true
    return try {
        withTimeoutOrNull(5000) {
            repository.isShieldsLoaded.first { it }
            repository.allShields.first().isNotEmpty() || repository.getActiveSchedules().isNotEmpty()
        } ?: true
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        true
    }
}
