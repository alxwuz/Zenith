package com.etrisad.zenith.service

import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity

/**
 * Pure decision logic shared by [ZenithService] and [AppUsageMonitorService] for deciding when a
 * shield overlay check may run and when a foreground app has slipped past its shield.
 *
 * Kept free of Android dependencies so it can be unit tested.
 */
object ShieldEnforcementPolicy {
    /** After an app is kicked to the home screen, ignore checks for it this long. */
    const val KICK_SUPPRESSION_MS = 500L

    // Close and hide get the same short grace as a kick, like bedtime, which has none: only the home
    // animation needs covering. A longer grace let "close, then hold the gesture bar" back into the app.
    /** After the user taps "close app" on an overlay, ignore checks for it this long. */
    const val CLOSE_SUPPRESSION_MS = 500L

    /** After an overlay is hidden (e.g. the user left the app), ignore checks for it this long. */
    const val HIDE_SUPPRESSION_MS = 500L

    /** Extra time to wait past a suppression window before re-checking, to let transitions settle. */
    const val RECHECK_MARGIN_MS = 150L

    /** A snapshot of the most recent kick/close/hide of an overlay. */
    data class RecentDismissals(
        val kickedPackage: String?,
        val kickTime: Long,
        val closedPackage: String?,
        val closedTime: Long,
        val hiddenPackage: String?,
        val hiddenTime: Long,
    )

    /**
     * How many milliseconds remain before overlay checks for [packageName] stop being suppressed
     * by a recent kick, close or hide. Returns 0 if checks may run now.
     *
     * Suppression only prevents the overlay from flickering back while the app is animating away.
     * A caller that receives a positive value must re-check afterwards if the app is still in the
     * foreground; otherwise reopening the app inside the window bypasses the shield.
     */
    fun suppressionRemainingMs(packageName: String, now: Long, recent: RecentDismissals): Long {
        fun remaining(pkg: String?, time: Long, window: Long): Long =
            if (pkg == packageName) (time + window - now).coerceIn(0L, window) else 0L

        return maxOf(
            remaining(recent.kickedPackage, recent.kickTime, KICK_SUPPRESSION_MS),
            remaining(recent.closedPackage, recent.closedTime, CLOSE_SUPPRESSION_MS),
            remaining(recent.hiddenPackage, recent.hiddenTime, HIDE_SUPPRESSION_MS),
        )
    }

    /**
     * True when [shield] should be blocking the foreground app right now but nothing is covering
     * it: no overlay is showing for the app and there is no live session allowance.
     *
     * Every path that lets the user into a SHIELD-type app (session, emergency use, delay finished,
     * mindful continue) records an allowance, so a shielded foreground app without one has
     * bypassed its overlay. Goals are excluded because they never block.
     */
    fun isShieldBypassed(
        shield: ShieldEntity?,
        now: Long,
        dayOfWeek: Int,
        allowedUntil: Long?,
        isOverlayShowingForApp: Boolean,
        isPaused: Boolean,
    ): Boolean {
        if (shield == null || shield.type != FocusType.SHIELD) return false
        if (isOverlayShowingForApp || isPaused) return false
        if (dayOfWeek !in shield.activeDays) return false
        return allowedUntil == null || now >= allowedUntil
    }

    /**
     * True when a guarded app is in front but the monitor's session state for it was dropped.
     *
     * Holding the gesture bar (or swiping toward recents and cancelling) makes the launcher look
     * like the foreground app, which clears the app's shield state and hides its overlay. Letting
     * go puts the app back without any new window event, so nothing would rebuild that state and
     * the limit would never be enforced again (#111 follow-up).
     */
    fun shouldRebuildSession(
        detectedApp: String?,
        ownPackage: String,
        hasShieldState: Boolean,
        trackedForeground: String?,
        isGuarded: Boolean,
        isLauncher: Boolean,
    ): Boolean =
        detectedApp != null && detectedApp != ownPackage && !hasShieldState &&
            trackedForeground != detectedApp && isGuarded && !isLauncher

    /** What a shield check settled on, after allowances, active days, Mindful Gateway and goals. */
    sealed interface Target {
        /** Nothing to show. [websiteSession] is set when a website allowance is still running. */
        data class Skip(val websiteSession: String? = null) : Target

        /** Show the overlay for [pkg]; [shield] is null for Mindful Gateway (the caller builds it). */
        data class Show(val pkg: String, val shield: ShieldEntity?, val isMindfulGateway: Boolean) : Target
    }

    /**
     * The decision both monitoring services share. [initialTarget] is "zenith-web:<domain>" when a
     * browser shows a tracked site, otherwise [appPackage]; a site without its own shield, or with one that
     * is paused or off today, falls back to the browser's shield.
     */
    fun resolveTarget(
        appPackage: String,
        initialTarget: String,
        isWebsite: Boolean,
        now: Long,
        dayOfWeek: Int,
        shieldOf: (String) -> ShieldEntity?,
        allowedUntil: (String) -> Long,
        gatewayApplies: (String) -> Boolean,
        goalAlreadyReached: (String) -> Boolean,
    ): Target {
        fun isOff(s: ShieldEntity) =
            (s.isPaused && (s.pauseEndTimestamp == 0L || now < s.pauseEndTimestamp)) || dayOfWeek !in s.activeDays

        var target = initialTarget
        var shield = shieldOf(target)
        if (shield != null && isWebsite && target.startsWith("zenith-web:") && now < allowedUntil(target)) {
            return Target.Skip(websiteSession = target)
        }
        if (isWebsite && (shield == null || isOff(shield))) {
            if (now < allowedUntil(appPackage)) return Target.Skip()
            target = appPackage
            shield = shieldOf(appPackage)
        }
        if (shield != null && isOff(shield)) return Target.Skip()
        if (now < allowedUntil(target)) return Target.Skip()
        if (shield?.type == FocusType.GOAL && (goalAlreadyReached(target) || !shield.isGoalOverlayEnabled)) {
            return Target.Skip()
        }
        if (shield != null) return Target.Show(target, shield, isMindfulGateway = false)
        return if (gatewayApplies(target)) Target.Show(target, null, isMindfulGateway = true) else Target.Skip()
    }
}
