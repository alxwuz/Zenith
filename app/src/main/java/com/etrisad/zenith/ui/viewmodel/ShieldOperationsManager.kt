package com.etrisad.zenith.ui.viewmodel

import android.content.Context
import android.content.Intent
import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.entity.emergencyUsesAfterSave
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.data.local.database.DbLogBuffer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class ShieldOperationsManager(
    private val context: Context,
    private val shieldRepository: ShieldRepository
) {
    fun saveFocus(
        packageName: String, appName: String, timeLimitMinutes: Int, maxEmergencyUses: Int,
        maxUsesPerPeriod: Int, refreshPeriodMinutes: Int,
        limitPeriod: LimitPeriod = LimitPeriod.DAILY,
        scope: CoroutineScope,
        onComplete: () -> Unit,
        activeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
        openMinutes: Set<Int> = com.etrisad.zenith.data.local.entity.DEFAULT_OPEN_MINUTES
    ) {
        scope.launch {
            try {
                DbLogBuffer.d("ZenithShield", "OPS_SAVE_START: pkg=$packageName appName=$appName timeLimit=${timeLimitMinutes}m")
                val existing = shieldRepository.getShieldByPackageName(packageName)
                DbLogBuffer.d("ZenithShield", "OPS_SAVE_EXISTING: ${if (existing != null) "UPDATE existing" else "NEW insert"}")
                val periodChanged = existing != null && existing.limitPeriod != limitPeriod
                val newRemainingMillis = if (periodChanged) timeLimitMinutes * 60 * 1000L else (existing?.remainingTimeMillis ?: (timeLimitMinutes * 60 * 1000L))
                val shield = existing?.copy(
                    appName = appName,
                    timeLimitMinutes = timeLimitMinutes, limitPeriod = limitPeriod,
                    remainingTimeMillis = newRemainingMillis, emergencyUseCount = emergencyUsesAfterSave(existing, maxEmergencyUses), maxEmergencyUses = maxEmergencyUses,
                    maxUsesPerPeriod = maxUsesPerPeriod,
                    refreshPeriodMinutes = refreshPeriodMinutes,
                    activeDays = activeDays,
                    openMinutes = openMinutes
                ) ?: ShieldEntity(
                    packageName = packageName, appName = appName,
                    timeLimitMinutes = timeLimitMinutes, limitPeriod = limitPeriod,
                    remainingTimeMillis = newRemainingMillis, emergencyUseCount = emergencyUsesAfterSave(existing, maxEmergencyUses), maxEmergencyUses = maxEmergencyUses,
                    maxUsesPerPeriod = maxUsesPerPeriod,
                    refreshPeriodMinutes = refreshPeriodMinutes,
                    activeDays = activeDays,
                    openMinutes = openMinutes
                )
                shieldRepository.insertShield(shield)
                DbLogBuffer.d("ZenithShield", "OPS_SAVE_DONE: pkg=$packageName - insertShield called, cache will update via Flow")
                triggerServiceRefresh()
            } catch (e: Exception) {
                DbLogBuffer.e("ZenithShield", "OPS_SAVE_ERROR: pkg=$packageName error=${e.message}")
            } finally {
                onComplete()
            }
        }
    }

    suspend fun pauseShield(shield: ShieldEntity, durationHours: Int?): ShieldEntity {
        val end = if (durationHours != null) System.currentTimeMillis() + (durationHours * 3600000L) else 0L
        val updated = shield.copy(isPaused = true, pauseEndTimestamp = end)
        shieldRepository.updateShield(updated)
        return updated
    }

    suspend fun resumeShield(shield: ShieldEntity): ShieldEntity {
        val updated = shield.copy(isPaused = false, pauseEndTimestamp = 0L)
        shieldRepository.updateShield(updated)
        return updated
    }

    suspend fun deleteShield(shield: ShieldEntity) {
        shieldRepository.deleteShield(shield)
        triggerServiceRefresh()
    }

    suspend fun deleteShieldFromDetail(shield: ShieldEntity) {
        shieldRepository.deleteShield(shield)
        triggerServiceRefresh()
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
