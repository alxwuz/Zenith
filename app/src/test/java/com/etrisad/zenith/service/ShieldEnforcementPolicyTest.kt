package com.etrisad.zenith.service

import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.service.ShieldEnforcementPolicy.RecentDismissals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShieldEnforcementPolicyTest {

    private val pkg = "com.example.social"
    private val none = RecentDismissals(null, 0L, null, 0L, null, 0L)

    @Test
    fun noRecentDismissal_checksRunImmediately() {
        assertEquals(0L, ShieldEnforcementPolicy.suppressionRemainingMs(pkg, 10_000L, none))
    }

    @Test
    fun closedOverlay_suppressesThenReportsRemainingTime() {
        val recent = none.copy(closedPackage = pkg, closedTime = 10_000L)
        assertEquals(2_000L, ShieldEnforcementPolicy.suppressionRemainingMs(pkg, 10_000L, recent))
        assertEquals(500L, ShieldEnforcementPolicy.suppressionRemainingMs(pkg, 11_500L, recent))
        assertEquals(0L, ShieldEnforcementPolicy.suppressionRemainingMs(pkg, 12_000L, recent))
    }

    @Test
    fun dismissalOfAnotherApp_doesNotSuppress() {
        val recent = RecentDismissals("other", 10_000L, "other", 10_000L, "other", 10_000L)
        assertEquals(0L, ShieldEnforcementPolicy.suppressionRemainingMs(pkg, 10_100L, recent))
    }

    @Test
    fun longestActiveWindowWins() {
        val recent = RecentDismissals(
            kickedPackage = pkg, kickTime = 10_000L,
            closedPackage = null, closedTime = 0L,
            hiddenPackage = pkg, hiddenTime = 9_000L,
        )
        // kick: 500 - 100 = 400 left; hide: 2000 - 1100 = 900 left
        assertEquals(900L, ShieldEnforcementPolicy.suppressionRemainingMs(pkg, 10_100L, recent))
    }

    @Test
    fun clockGoingBackwards_isClampedToWindow() {
        val recent = none.copy(hiddenPackage = pkg, hiddenTime = 50_000L)
        assertEquals(
            ShieldEnforcementPolicy.HIDE_SUPPRESSION_MS,
            ShieldEnforcementPolicy.suppressionRemainingMs(pkg, 10_000L, recent)
        )
    }

    private fun shield(type: FocusType = FocusType.SHIELD, activeDays: Set<Int> = (1..7).toSet()) =
        ShieldEntity(packageName = pkg, appName = "Social", type = type, timeLimitMinutes = 30, activeDays = activeDays)

    private fun bypassed(
        shield: ShieldEntity? = shield(),
        now: Long = 100_000L,
        dayOfWeek: Int = 2,
        allowedUntil: Long? = null,
        overlayShowing: Boolean = false,
        paused: Boolean = false,
    ) = ShieldEnforcementPolicy.isShieldBypassed(shield, now, dayOfWeek, allowedUntil, overlayShowing, paused)

    @Test
    fun shieldedAppWithoutAllowanceOrOverlay_isBypassed() {
        assertTrue(bypassed())
    }

    @Test
    fun expiredAllowance_isBypassed() {
        assertTrue(bypassed(allowedUntil = 99_999L))
        assertTrue(bypassed(allowedUntil = 100_000L))
    }

    @Test
    fun activeAllowance_isNotBypassed() {
        assertFalse(bypassed(allowedUntil = 100_001L))
    }

    @Test
    fun overlayShowing_isNotBypassed() {
        assertFalse(bypassed(overlayShowing = true))
    }

    @Test
    fun goalsPausedInactiveDaysAndUnshieldedApps_areNeverBypassed() {
        assertFalse(bypassed(shield = shield(type = FocusType.GOAL)))
        assertFalse(bypassed(paused = true))
        assertFalse(bypassed(shield = shield(activeDays = setOf(1)), dayOfWeek = 2))
        assertFalse(bypassed(shield = null))
    }

    private fun rebuild(
        detected: String? = pkg,
        hasState: Boolean = false,
        tracked: String? = "com.launcher",
        guarded: Boolean = true,
        launcher: Boolean = false,
    ) = ShieldEnforcementPolicy.shouldRebuildSession(detected, "com.etrisad.zenith", hasState, tracked, guarded, launcher)

    @Test
    fun gestureHeldAndReleased_rebuildsTheDroppedSession() = assertTrue(rebuild())

    @Test
    fun sessionStateStillThere_noRebuild() = assertFalse(rebuild(hasState = true))

    @Test
    fun alreadyTrackedAsForeground_noRebuild() = assertFalse(rebuild(tracked = pkg))

    @Test
    fun unguardedApp_noRebuild() = assertFalse(rebuild(guarded = false))

    @Test
    fun launcherOrOwnApp_noRebuild() {
        assertFalse(rebuild(launcher = true))
        assertFalse(rebuild(detected = "com.etrisad.zenith"))
        assertFalse(rebuild(detected = null))
    }

    @Test
    fun floatingGuardedApp_isReturned() =
        assertEquals(listOf("insta"), ShieldEnforcementPolicy.visibleShieldedApps(listOf("claude", "insta"), "claude") { it == "insta" })

    @Test
    fun focusedAppIsLeftToTheNormalPath() =
        assertEquals(emptyList<String>(), ShieldEnforcementPolicy.visibleShieldedApps(listOf("insta"), "insta") { true })

    @Test
    fun unguardedAndDuplicateWindows() {
        assertEquals(emptyList<String>(), ShieldEnforcementPolicy.visibleShieldedApps(listOf("claude", "notes"), "claude") { false })
        assertEquals(listOf("insta"), ShieldEnforcementPolicy.visibleShieldedApps(listOf("insta", "insta", "claude"), "claude") { it == "insta" })
        assertEquals(emptyList<String>(), ShieldEnforcementPolicy.visibleShieldedApps(emptyList(), null) { true })
    }
}
