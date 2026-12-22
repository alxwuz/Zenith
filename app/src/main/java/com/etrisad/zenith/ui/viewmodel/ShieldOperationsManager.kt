package com.etrisad.zenith.ui.viewmodel

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.local.database.DbLogBuffer
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.website.WebsiteRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal suspend fun showSaveFailed(context: Context) = withContext(Dispatchers.Main) {
    Toast.makeText(context, AppStringsHolder.current.t(StringKey.Text.couldNotSaveYourChange), Toast.LENGTH_LONG).show()
}

/** Runs a database change; when it fails, tells the user instead of crashing, and returns false. */
internal suspend fun trySave(context: Context, change: suspend () -> Unit): Boolean = try {
    change()
    true
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Exception) {
    DbLogBuffer.e("ZenithDB", "SAVE_FAILED: ${e.message}")
    showSaveFailed(context)
    false
}

class ShieldOperationsManager(
    private val context: Context,
    private val shieldRepository: ShieldRepository
) {
    fun saveFocus(
        packageName: String, appName: String, timeLimitMinutes: Int, maxEmergencyUses: Int,
        isRemindersEnabled: Boolean, isStrictModeEnabled: Boolean, isAutoQuitEnabled: Boolean,
        isEndOverlayEnabled: Boolean = true,
        isPausePointEnabled: Boolean = true,
        maxUsesPerPeriod: Int, refreshPeriodMinutes: Int, goalReminderPeriodMinutes: Int,
        isDelayAppEnabled: Boolean, isGoalCallerEnabled: Boolean = false,
        isGoalCallerSoundEnabled: Boolean = true, goalCallerSoundUri: String? = null,
        limitPeriod: LimitPeriod = LimitPeriod.DAILY,
        type: FocusType = FocusType.SHIELD,
        scope: CoroutineScope,
        onComplete: () -> Unit,
        isHUDEnabled: Boolean = true,
        isGoalOverlayEnabled: Boolean = true,
        activeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
        url: String? = null
    ) {
        scope.launch {
            try {
                DbLogBuffer.d("ZenithGoalShield", "OPS_SAVE_START: pkg=$packageName type=$type appName=$appName timeLimit=${timeLimitMinutes}m")
                val existing = shieldRepository.getShieldByPackageName(packageName)
                DbLogBuffer.d("ZenithGoalShield", "OPS_SAVE_EXISTING: ${if (existing != null) "UPDATE existing ${existing.type}" else "NEW insert"}")
                val now = System.currentTimeMillis()
                val isShield = type == FocusType.SHIELD
                val isWebsite = WebsiteRepository.isWebsitePackageName(packageName)
                val limitMillis = timeLimitMinutes * 60 * 1000L
                val sameType = existing?.type == type
                val sameLimit = sameType && existing.timeLimitMinutes == timeLimitMinutes && existing.limitPeriod == limitPeriod
                // A looser limit starts the streak again; so does turning a limit into a goal or back.
                val keepsStreak = sameType &&
                    if (isShield) timeLimitMinutes <= existing.timeLimitMinutes else timeLimitMinutes >= existing.timeLimitMinutes
                val maxEmergency = if (isShield) maxEmergencyUses else 0
                val base = existing ?: ShieldEntity(
                    packageName = packageName, appName = appName, timeLimitMinutes = timeLimitMinutes,
                    lastUsedTimestamp = now, lastPeriodResetTimestamp = now, timeAdded = now
                )
                val shield = base.copy(
                    appName = appName,
                    type = type,
                    timeLimitMinutes = timeLimitMinutes,
                    limitPeriod = limitPeriod,
                    remainingTimeMillis = if (sameLimit) existing.remainingTimeMillis else limitMillis,
                    maxEmergencyUses = maxEmergency,
                    emergencyUseCount = if (sameType) existing.emergencyUseCount.coerceAtMost(maxEmergency) else maxEmergency,
                    lastEmergencyRechargeTimestamp = base.lastEmergencyRechargeTimestamp.takeIf { it > 0L } ?: now,
                    isRemindersEnabled = isRemindersEnabled,
                    isStrictModeEnabled = isShield && isStrictModeEnabled,
                    isAutoQuitEnabled = isShield && (isAutoQuitEnabled || !isEndOverlayEnabled),
                    isEndOverlayEnabled = !isShield || isEndOverlayEnabled,
                    isPausePointEnabled = !isShield || isPausePointEnabled,
                    maxUsesPerPeriod = if (isShield) maxUsesPerPeriod else 0,
                    refreshPeriodMinutes = if (isShield) refreshPeriodMinutes else 0,
                    goalReminderPeriodMinutes = goalReminderPeriodMinutes,
                    isDelayAppEnabled = isShield && isDelayAppEnabled,
                    isGoalCallerEnabled = isGoalCallerEnabled,
                    isGoalCallerSoundEnabled = isGoalCallerSoundEnabled,
                    goalCallerSoundUri = goalCallerSoundUri,
                    isHUDEnabled = isHUDEnabled,
                    isGoalOverlayEnabled = isGoalOverlayEnabled,
                    currentStreak = if (keepsStreak) existing.currentStreak else 0,
                    timeAdded = base.timeAdded.takeIf { it > 0L } ?: now,
                    isWebsite = isWebsite,
                    url = if (isWebsite) url ?: base.url ?: WebsiteRepository.extractDomainFromPackageName(packageName) else null,
                    activeDays = activeDays
                )
                shieldRepository.insertShield(shield)
                DbLogBuffer.d("ZenithGoalShield", "OPS_SAVE_DONE: pkg=$packageName type=$type - insertShield called, cache will update via Flow")
                com.etrisad.zenith.service.SharedMonitoringState.notifiedGoals.remove(packageName)
                triggerServiceRefresh()
            } catch (e: Exception) {
                DbLogBuffer.e("ZenithGoalShield", "OPS_SAVE_ERROR: pkg=$packageName type=$type error=${e.message}")
                showSaveFailed(context)
            } finally {
                onComplete()
            }
        }
    }

    suspend fun pauseShield(shield: ShieldEntity, durationHours: Int?): ShieldEntity {
        val end = if (durationHours != null) System.currentTimeMillis() + (durationHours * 3600000L) else 0L
        return saveOrKeep(shield, shield.copy(isPaused = true, pauseEndTimestamp = end))
    }

    suspend fun resumeShield(shield: ShieldEntity): ShieldEntity {
        return saveOrKeep(shield, shield.copy(isPaused = false, pauseEndTimestamp = 0L))
    }

    private suspend fun saveOrKeep(old: ShieldEntity, updated: ShieldEntity): ShieldEntity {
        if (shieldRepository.updateShield(updated)) return updated
        showSaveFailed(context)
        return old
    }

    suspend fun deleteShield(shield: ShieldEntity): Boolean {
        val deleted = trySave(context) { shieldRepository.deleteShield(shield) }
        triggerServiceRefresh()
        return deleted
    }

    fun resetAppUsage(packageName: String, userPreferencesRepository: UserPreferencesRepository, scope: CoroutineScope) {
        scope.launch {
            userPreferencesRepository.resetAppStats(packageName)
        }
    }

    fun setBatteryStatsResetEnabled(enabled: Boolean, userPreferencesRepository: UserPreferencesRepository, scope: CoroutineScope) {
        scope.launch {
            userPreferencesRepository.setBatteryStatsResetEnabled(enabled)
        }
    }

    fun triggerServiceRefresh() {
        val intent = Intent("com.etrisad.zenith.action.REFRESH_SERVICES").apply { setPackage(context.packageName) }
        context.sendBroadcast(intent)
    }

    fun formatDuration(millis: Long): String {
        val h = millis / 3600000L; val m = (millis / 60000L) % 60L; val s = (millis / 1000L) % 60L
        return when { h > 0 -> "${h}h ${m}m"; m > 0 -> "${m}m"; else -> "${s}s" }
    }

    fun formatLongDuration(millis: Long): String {
        if (millis <= 0) return "0m"
        val mins = millis / 60000L
        val hrs = mins / 60
        val days = hrs / 24
        return when {
            days >= 365 -> {
                val y = days / 365
                val remDays = days % 365
                val mo = remDays / 30
                if (mo > 0) "${y}y ${mo}mo" else "${y}y"
            }
            days >= 30 -> {
                val mo = days / 30
                val remDays = days % 30
                if (remDays > 0) "${mo}mo ${remDays}d" else "${mo}mo"
            }
            days >= 7 -> {
                val w = days / 7
                val remDays = days % 7
                if (remDays > 0) "${w}w ${remDays}d" else "${w}w"
            }
            days >= 1 -> {
                val remHrs = hrs % 24
                if (remHrs > 0) "${days}d ${remHrs}h" else "${days}d"
            }
            else -> formatDuration(millis)
        }
    }
}
