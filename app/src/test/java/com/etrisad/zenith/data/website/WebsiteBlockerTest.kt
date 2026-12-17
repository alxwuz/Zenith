package com.etrisad.zenith.data.website

import com.etrisad.zenith.data.preferences.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebsiteBlockerTest {
    private val blocker = WebsiteBlocker().apply {
        updatePreferences(UserPreferences(websiteBlockerBlockAdult = false, websiteBlockerKeywords = listOf("reddit.com")))
    }

    @Test
    fun blocksTheSiteAndItsSubdomains() {
        assertEquals(WebsiteBlocker.REASON_KEYWORD, blocker.blockReason("reddit.com", "reddit.com/r/all"))
        assertEquals(WebsiteBlocker.REASON_KEYWORD, blocker.blockReason("old.reddit.com", "https://old.reddit.com"))
    }

    @Test
    fun newtabInThePathDoesNotSkipBlocking() {
        assertEquals(WebsiteBlocker.REASON_KEYWORD, blocker.blockReason("reddit.com", "reddit.com/?newtab"))
        assertEquals(WebsiteBlocker.REASON_KEYWORD, blocker.blockReason("reddit.com", "reddit.com/r/new-tab"))
    }

    @Test
    fun trailingDotAndPortDoNotDodgeTheRule() {
        assertEquals(WebsiteBlocker.REASON_KEYWORD, blocker.blockReason("reddit.com.", "reddit.com./r/all"))
        assertEquals(WebsiteBlocker.REASON_KEYWORD, blocker.blockReason("reddit.com", "reddit.com:443/r/all"))
    }

    @Test
    fun browserPagesAreNotBlocked() {
        assertNull(blocker.blockReason(null, "chrome://newtab"))
        assertNull(blocker.blockReason(null, "about:blank"))
        assertNull(blocker.blockReason(null, "Search or type web address"))
        assertNull(blocker.blockReason("example.org", "example.org"))
    }
}
