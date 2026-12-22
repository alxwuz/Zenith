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
        assertEquals(500L, ShieldEnforcementPolicy.suppressionRemainingMs(pkg, 10_000L, recent))
        assertEquals(200L, ShieldEnforcementPolicy.suppressionRemainingMs(pkg, 10_300L, recent))
        assertEquals(0L, ShieldEnforcementPolicy.suppressionRemainingMs(pkg, 10_500L, recent))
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
            hiddenPackage = pkg, hiddenTime = 10_050L,
        )
        // kick: 500 - 100 = 400 left; hide: 500 - 50 = 450 left
        assertEquals(450L, ShieldEnforcementPolicy.suppressionRemainingMs(pkg, 10_100L, recent))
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

    private fun shieldFor(p: String, type: FocusType = FocusType.SHIELD, days: Set<Int> = (1..7).toSet(), goalOverlay: Boolean = true) =
        ShieldEntity(packageName = p, appName = p, type = type, timeLimitMinutes = 30, activeDays = days, isGoalOverlayEnabled = goalOverlay)

    private fun resolve(
        app: String = "browser", initial: String = app, isWebsite: Boolean = false, day: Int = 2,
        shields: Map<String, ShieldEntity> = emptyMap(), allowed: Map<String, Long> = emptyMap(),
        gateway: Boolean = false, reached: Set<String> = emptySet(),
    ) = ShieldEnforcementPolicy.resolveTarget(app, initial, isWebsite, 1_000L, day, { shields[it] }, { allowed[it] ?: 0L }, { gateway }, { it in reached })

    // One instance: ShieldEntity.timeAdded defaults to the current time, so two built a millisecond apart differ.
    @Test fun shieldedAppIsShown() {
        val shield = shieldFor("browser")
        assertEquals(ShieldEnforcementPolicy.Target.Show("browser", shield, false), resolve(shields = mapOf("browser" to shield)))
    }

    @Test fun allowanceSkips() =
        assertTrue(resolve(shields = mapOf("browser" to shieldFor("browser")), allowed = mapOf("browser" to 2_000L)) is ShieldEnforcementPolicy.Target.Skip)

    @Test fun pausedShieldSkips() {
        val paused = shieldFor("browser").copy(isPaused = true, pauseEndTimestamp = 2_000L)
        assertTrue(resolve(shields = mapOf("browser" to paused)) is ShieldEnforcementPolicy.Target.Skip)
        val expired = paused.copy(pauseEndTimestamp = 500L)
        assertTrue(resolve(shields = mapOf("browser" to expired)) is ShieldEnforcementPolicy.Target.Show)
    }

    @Test fun inactiveDaySkips() =
        assertTrue(resolve(shields = mapOf("browser" to shieldFor("browser", days = setOf(1))), day = 2) is ShieldEnforcementPolicy.Target.Skip)

    @Test fun websiteSessionReportsItself() =
        assertEquals(ShieldEnforcementPolicy.Target.Skip("zenith-web:x.com"),
            resolve(initial = "zenith-web:x.com", isWebsite = true, shields = mapOf("zenith-web:x.com" to shieldFor("zenith-web:x.com")), allowed = mapOf("zenith-web:x.com" to 5_000L)))

    @Test fun unshieldedSiteFallsBackToBrowserShield() =
        assertEquals("browser", (resolve(initial = "zenith-web:x.com", isWebsite = true, shields = mapOf("browser" to shieldFor("browser"))) as ShieldEnforcementPolicy.Target.Show).pkg)

    @Test fun siteLimitThatIsOffTodayStillLeavesTheBrowserLimit() {
        val shields = mapOf("browser" to shieldFor("browser"), "zenith-web:x.com" to shieldFor("zenith-web:x.com", days = setOf(1)))
        assertEquals("browser", (resolve(initial = "zenith-web:x.com", isWebsite = true, shields = shields, day = 2) as ShieldEnforcementPolicy.Target.Show).pkg)
        assertEquals("zenith-web:x.com", (resolve(initial = "zenith-web:x.com", isWebsite = true, shields = shields, day = 1) as ShieldEnforcementPolicy.Target.Show).pkg)
    }

    @Test fun earlyKickSendsHomeOnceWhenFiveMinutesAreLeft() {
        val manager = com.etrisad.zenith.service.earlykick.EarlyKickManager()
        fun target(usedMinutes: Int, shield: ShieldEntity = shieldFor("app")) =
            manager.targetToKick("app", null, mapOf("app" to shield), isPaused = { false }, usageOf = { usedMinutes * 60_000L })
        assertEquals(null, target(24))
        assertEquals(null, target(30))
        assertEquals(null, target(27, shieldFor("app").copy(timeLimitMinutes = 5)))
        assertEquals("app", target(25))
        assertEquals(null, target(26))
    }

    @Test fun mindfulGatewayWhenNoShield() {
        assertEquals(ShieldEnforcementPolicy.Target.Show("browser", null, true), resolve(gateway = true))
        assertTrue(resolve(gateway = false) is ShieldEnforcementPolicy.Target.Skip)
    }

    @Test fun reachedGoalSkips() =
        assertTrue(resolve(shields = mapOf("browser" to shieldFor("browser", type = FocusType.GOAL)), reached = setOf("browser")) is ShieldEnforcementPolicy.Target.Skip)
}
