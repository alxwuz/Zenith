package com.etrisad.zenith.service

import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.preferences.UserPreferences

/** Tells whether a change makes a rule weaker. Only then the app asks to wait; making a rule stricter is always quick. */
object WeakerRules {
    fun weakens(old: ScheduleEntity, new: ScheduleEntity): Boolean =
        old.mode != new.mode ||
            new.maxEmergencyUses > old.maxEmergencyUses ||
            (old.interceptNotifications && !new.interceptNotifications) ||
            // The apps of an "allow" schedule are the ones that stay open.
            (if (old.mode == ScheduleMode.BLOCK) !new.packageNames.containsAll(old.packageNames) else !old.packageNames.containsAll(new.packageNames)) ||
            leavesTimeOut(ParsedSchedule.from(old), ParsedSchedule.from(new))

    fun weakensBedtime(old: UserPreferences, new: UserPreferences): Boolean =
        !old.bedtimeWhitelistedPackages.containsAll(new.bedtimeWhitelistedPackages) ||
            (old.bedtimeWindDownEnabled && !new.bedtimeWindDownEnabled) ||
            leavesTimeOut(night(old), night(new))

    private fun night(preferences: UserPreferences) = ParsedSchedule.from(
        ScheduleEntity(
            name = "", packageNames = emptyList(), startTime = preferences.bedtimeStartTime, endTime = preferences.bedtimeEndTime,
            mode = ScheduleMode.BLOCK, activeDays = preferences.bedtimeDays
        )
    )

    /** Looks at every minute of a week, so nights and the days they belong to need no rules of their own. */
    private fun leavesTimeOut(old: ParsedSchedule, new: ParsedSchedule): Boolean =
        (1..7).any { day -> (0 until 1440).any { minute -> old.isOn(day, minute) && !new.isOn(day, minute) } }
}
