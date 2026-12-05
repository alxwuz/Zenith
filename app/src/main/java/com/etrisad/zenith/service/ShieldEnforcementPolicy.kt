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

    /** After the user taps "close app" on an overlay, ignore checks for it this long. */
    const val CLOSE_SUPPRESSION_MS = 2_000L

    /** After an overlay is hidden (e.g. the user left the app), ignore checks for it this long. */
    const val HIDE_SUPPRESSION_MS = 2_000L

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

    /**
     * Guarded apps that are on screen but not focused, e.g. in a floating window or picture in
     * picture while another app has focus. The focused app is checked by the normal paths; these
     * would otherwise keep playing until the window is touched.
     */
    fun visibleShieldedApps(visible: Collection<String>, focused: String?, isGuarded: (String) -> Boolean): List<String> =
        visible.distinct().filter { it != focused && isGuarded(it) }
}
