package com.etrisad.zenith.ui.components

import com.etrisad.zenith.data.local.entity.LimitPeriod
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.website.WebsiteKeywordMatcher
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.ui.components.focus.loosensShield
import com.etrisad.zenith.ui.components.pausepoint.solvableTiles
import com.etrisad.zenith.ui.components.pausepoint.tileInversions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComponentLogicTest {
    @Test
    fun everySlidePuzzleCanBeSolved() = repeat(200) {
        val tiles = solvableTiles(3)
        assertEquals((0..8).toSet(), tiles.toSet())
        assertEquals(0, tiles.last())
        assertEquals(0, tileInversions(tiles) % 2)
    }

    @Test
    fun aLockedShieldCanOnlyGetStricter() {
        val shield = ShieldEntity(packageName = "a", appName = "a", timeLimitMinutes = 30, activeDays = setOf(1, 2, 3), refreshPeriodMinutes = 60)
        assertTrue(loosensShield(shield, shield.copy(activeDays = setOf(1, 2))))
        assertTrue(loosensShield(shield, shield.copy(timeLimitMinutes = 0)))
        assertTrue(loosensShield(shield, shield.copy(timeLimitMinutes = 31)))
        assertTrue(loosensShield(shield, shield.copy(refreshPeriodMinutes = 30)))
        assertTrue(loosensShield(shield, shield.copy(limitPeriod = LimitPeriod.WEEKLY)))
        assertFalse(loosensShield(shield, shield.copy(timeLimitMinutes = 20, activeDays = setOf(1, 2, 3, 4), refreshPeriodMinutes = 120)))
    }

    @Test
    fun ordinaryAppsAreNotBrowsers() {
        listOf("com.instructure.candroid", "com.google.android.apps.chromecast.app", "com.viator.mobile.android", "com.duolingo.education", "com.kiwi.travel")
            .forEach { assertFalse(it, WebsiteRepository.isKnownBrowser(it)) }
        listOf("com.android.chrome", "mark.via.gp", "com.UCMobile.intl", "org.mozilla.firefox_beta", "com.brave.browser", "com.microsoft.emmx", "com.opera.mini.native")
            .forEach { assertTrue(it, WebsiteRepository.isKnownBrowser(it)) }
    }

    @Test
    fun shortVideoPresetBlocksOnlyTheShortsPages() {
        val patterns = WebsiteKeywordMatcher.compile(listOf("/shorts", "/reel", "tiktok.com"))
        assertTrue(WebsiteKeywordMatcher.matchesPatterns(patterns, "youtube.com/shorts/abc"))
        assertTrue(WebsiteKeywordMatcher.matchesPatterns(patterns, "instagram.com/reel/abc"))
        assertFalse(WebsiteKeywordMatcher.matchesPatterns(patterns, "youtube.com/watch?v=abc"))
    }

    @Test
    fun linksInUpdateNotesAreNotBadges() {
        assertNull(extractUpdateBadge("> [!IMPORTANT]\nSee [the guide](https://a.b)", null))
        assertEquals("QOL", extractUpdateBadge("[QOL]\nSee [the guide](https://a.b)", null))
        assertEquals("See [the guide](https://a.b)", cleanMarkdownBody("[type: fix] See [the guide](https://a.b)"))
    }
}
