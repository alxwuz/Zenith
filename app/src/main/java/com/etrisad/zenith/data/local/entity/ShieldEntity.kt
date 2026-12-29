package com.etrisad.zenith.data.local.entity

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Keep
enum class FocusType {
    SHIELD, GOAL
}

@Keep
enum class LimitPeriod {
    DAILY, WEEKLY
}

@Keep
@Entity(
    tableName = "shields",
    indices = [Index(value = ["packageName"], unique = true)]
)
data class ShieldEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val type: FocusType = FocusType.SHIELD,
    val timeLimitMinutes: Int,
    val emergencyUseCount: Int = 0,
    val maxEmergencyUses: Int = 3,
    // These four are not used any more. They stay because old databases and backups have them.
    val isRemindersEnabled: Boolean = true,
    val isStrictModeEnabled: Boolean = false,
    val isAutoQuitEnabled: Boolean = false,
    @androidx.room.ColumnInfo(defaultValue = "1")
    val isEndOverlayEnabled: Boolean = true,
    @androidx.room.ColumnInfo(defaultValue = "1")
    val isPausePointEnabled: Boolean = true,
    val remainingTimeMillis: Long = 0L,
    val lastUsedTimestamp: Long = 0L,
    val maxUsesPerPeriod: Int = 5,
    val refreshPeriodMinutes: Int = 60,
    val currentPeriodUses: Int = 0,
    val lastPeriodResetTimestamp: Long = 0L,
    val lastEmergencyRechargeTimestamp: Long = 0L,
    val goalReminderPeriodMinutes: Int = 0,
    @androidx.room.ColumnInfo(defaultValue = "0")
    val lastGoalReminderTimestamp: Long = 0L,
    // Not used any more. They stay because old databases and backups have them.
    val isDelayAppEnabled: Boolean = false,
    val lastDelayStartTimestamp: Long = 0L,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val lastStreakUpdateTimestamp: Long = 0L,
    @androidx.room.ColumnInfo(defaultValue = "0")
    val lastSessionEndTimestamp: Long = 0L,
    @androidx.room.ColumnInfo(defaultValue = "0")
    val isPaused: Boolean = false,
    @androidx.room.ColumnInfo(defaultValue = "0")
    val pauseEndTimestamp: Long = 0L,
    @androidx.room.ColumnInfo(defaultValue = "1")
    val isHUDEnabled: Boolean = true,
    @androidx.room.ColumnInfo(defaultValue = "0")
    val isGoalCallerEnabled: Boolean = false,
    @androidx.room.ColumnInfo(defaultValue = "1")
    val isGoalCallerSoundEnabled: Boolean = true,
    val goalCallerSoundUri: String? = null,
    @androidx.room.ColumnInfo(defaultValue = "DAILY")
    val limitPeriod: LimitPeriod = LimitPeriod.DAILY,
    @androidx.room.ColumnInfo(defaultValue = "0")
    val timeAdded: Long = System.currentTimeMillis(),
    @androidx.room.ColumnInfo(defaultValue = "0")
    val isWebsite: Boolean = false,
    val url: String? = null,
    @androidx.room.ColumnInfo(defaultValue = "1,2,3,4,5,6,7")
    val activeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    @androidx.room.ColumnInfo(defaultValue = "1")
    val isGoalOverlayEnabled: Boolean = true,
    /** The times to choose from before the app opens, in minutes. */
    @androidx.room.ColumnInfo(defaultValue = "2,5,15")
    val openMinutes: Set<Int> = DEFAULT_OPEN_MINUTES
)

val DEFAULT_OPEN_MINUTES = setOf(2, 5, 15)

/** The longest time to open an app for at once. One visit is mostly 3 to 7 minutes, so this is plenty for a video. */
const val MAX_OPEN_MINUTES = 20

/** Emergency uses left after saving: a new limit starts full, and changing the maximum adds or removes the difference. */
fun emergencyUsesAfterSave(existing: ShieldEntity?, newMaximum: Int): Int =
    if (existing == null) newMaximum
    else (existing.emergencyUseCount + newMaximum - existing.maxEmergencyUses).coerceIn(0, newMaximum)
