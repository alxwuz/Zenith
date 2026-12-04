package com.etrisad.zenith.data.website

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewTabDetectorTest {

    @Test
    fun emptyBarOrPlaceholderMeansNoWebsite() {
        assertTrue(NewTabDetector.showsNoWebsite(null, null))
        assertTrue(NewTabDetector.showsNoWebsite("   ", null))
        assertTrue(NewTabDetector.showsNoWebsite("Search or type web address", null))
        assertTrue(NewTabDetector.showsNoWebsite("Search Google or type URL", null))
        assertTrue(NewTabDetector.showsNoWebsite("Ask anything", "Ask anything"))
    }

    @Test
    fun internalPagesMeanNoWebsite() {
        assertTrue(NewTabDetector.showsNoWebsite("about:blank", null))
        assertTrue(NewTabDetector.showsNoWebsite("chrome://newtab", null))
        assertTrue(NewTabDetector.showsNoWebsite("about:home", null))
    }

    @Test
    fun realSitesAndTitlesAreNeverTreatedAsNoWebsite() {
        assertFalse(NewTabDetector.showsNoWebsite("reddit.com", null))
        assertFalse(NewTabDetector.showsNoWebsite("https://www.reddit.com/r/android", null))
        assertFalse(NewTabDetector.showsNoWebsite("newtab.com", null))
        // A page title shown in place of the URL must not unblock the site.
        assertFalse(NewTabDetector.showsNoWebsite("Reddit - Dive into anything", null))
    }
}
