package com.etrisad.zenith.service

import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.model.LimitGroup
import com.etrisad.zenith.data.preferences.BlockingMode
import com.etrisad.zenith.data.preferences.UserPreferences

/** Tells whether a change makes a rule weaker. Only then the app asks to wait; making a rule stricter is always quick. */
object WeakerRules {
    fun weakens(old: ShieldEntity, minutes: Int, opens: Int, emergencies: Int, refreshMinutes: Int, period: LimitPeriod, days: Set<Int>, openMinutes: Set<Int> = old.openMinutes): Boolean =
        // No minutes at all means that only the opens count.
        (old.timeLimitMinutes > 0 && (minutes <= 0 || minutes > mostMinutes(old, period))) ||
            opens > old.maxUsesPerPeriod ||
            emergencies > old.maxEmergencyUses ||
            refreshMinutes < old.refreshPeriodMinutes ||
            !days.containsAll(old.activeDays) ||
            // The same number of opens, but longer ones.
            openMinutes.max() > old.openMinutes.max()

    /**
     * The most minutes that are not weaker than [old]. A week may have what one day had. The other way round nothing is safe:
     * with the week used up, every new day would open the app again.
     */
    private fun mostMinutes(old: ShieldEntity, period: LimitPeriod): Int =
        if (old.limitPeriod == LimitPeriod.WEEKLY && period == LimitPeriod.DAILY) 0 else old.timeLimitMinutes

    /** The daily target is only a rule while it closes apps. */
    fun weakensTarget(old: UserPreferences, minutes: Int, blocks: Boolean): Boolean =
        old.blockAppsOnTargetReached && old.screenTimeTargetMinutes > 0 && (!blocks || minutes <= 0 || minutes > old.screenTimeTargetMinutes)

    fun weakens(old: LimitGroup, new: LimitGroup): Boolean = new.minutes > old.minutes || !new.packages.containsAll(old.packages)

    /** 0 means that emergency uses never come back. */
    fun weakensRecharge(oldMinutes: Int, newMinutes: Int): Boolean = newMinutes > 0 && (oldMinutes <= 0 || newMinutes < oldMinutes)

    /** Moving the start of the day to just before now forgets most of today: every used-up limit would open again. All in minutes of the day. */
    fun startsNewDay(oldStart: Int, newStart: Int, now: Int): Boolean {
        val sinceOld = (now - oldStart + 1440) % 1440
        val sinceNew = (now - newStart + 1440) % 1440
        return sinceNew < sinceOld && (sinceOld - sinceNew) * 2 > sinceOld
    }

    /** Private apps are never blocked; hidden ones skip the daily target. */
    fun weakensExclusions(old: UserPreferences, privateApps: Set<String>, hiddenApps: Set<String>): Boolean =
        !old.privatePackages.containsAll(privateApps) ||
            (old.blockAppsOnTargetReached && old.screenTimeTargetMinutes > 0 && !(old.excludedFromTrackingPackages + old.privatePackages).containsAll(hiddenApps))

    /** True when anything can close an app. Null means: not known yet. */
    fun exist(preferences: UserPreferences?, shields: List<ShieldEntity>?, schedules: List<ScheduleEntity>?): Boolean =
        preferences == null || shields == null || schedules == null || shields.isNotEmpty() || schedules.isNotEmpty() ||
            preferences.bedtimeEnabled || preferences.pomodoroEnabled || preferences.limitGroups.isNotEmpty() ||
            (preferences.blockAppsOnTargetReached && preferences.screenTimeTargetMinutes > 0) ||
            (preferences.blockingMode == BlockingMode.BLACKLIST && preferences.blacklistedPackages.isNotEmpty())

    fun weakens(old: ScheduleEntity, new: ScheduleEntity): Boolean =
        (old.mode == ScheduleMode.ALLOW && new.mode == ScheduleMode.BLOCK) ||
            new.maxEmergencyUses > old.maxEmergencyUses ||
            (old.interceptNotifications && !new.interceptNotifications) ||
            // The apps of an "allow" schedule are the ones that stay open.
            when {
                old.mode == ScheduleMode.ALLOW -> !old.packageNames.containsAll(new.packageNames)
                // From "close these" to "close all but these": only weaker for an app that was closed.
                new.mode == ScheduleMode.ALLOW -> old.packageNames.any { it in new.packageNames }
                else -> !new.packageNames.containsAll(old.packageNames)
            } ||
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
