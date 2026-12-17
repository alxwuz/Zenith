package com.etrisad.zenith.data.website

import com.etrisad.zenith.data.preferences.UserPreferences

class WebsiteBlocker {

    @Volatile private var enabled = false
    @Volatile private var blockAdult = true
    @Volatile private var userPatterns = WebsiteKeywordMatcher.Patterns(emptyList(), emptyList())

    private val adultPatterns =
        WebsiteKeywordMatcher.compile(AdultWebsitePreset.KEYWORDS)

    fun updatePreferences(preferences: UserPreferences) {
        blockAdult = preferences.websiteBlockerBlockAdult
        userPatterns = WebsiteKeywordMatcher.compile(preferences.websiteBlockerKeywords)
        enabled = blockAdult || !userPatterns.isEmpty
    }

    fun blockReason(domain: String?, urlIdentifier: String?): String? {
        if (!enabled) return null
        val identifier = urlIdentifier?.takeIf { it.isNotBlank() } ?: domain ?: return null
        if (isInternalBrowserPage(identifier)) return null

        val candidates = if (domain != null && domain != identifier) {
            listOf(identifier, domain)
        } else {
            listOf(identifier)
        }

        if (blockAdult && candidates.any { WebsiteKeywordMatcher.matchesPatterns(adultPatterns, it) }) {
            return REASON_ADULT
        }
        if (candidates.any { WebsiteKeywordMatcher.matchesPatterns(userPatterns, it) }) {
            return REASON_KEYWORD
        }
        return null
    }

    fun isEnabled(): Boolean = enabled

    private fun isInternalBrowserPage(url: String): Boolean {
        val lower = url.lowercase()
        if (INTERNAL_SCHEMES.any { lower.startsWith(it) }) return true
        // Only the host decides: "site.com/?newtab" must still be checked.
        val host = lower.substringAfter("://").substringBefore('/').substringBefore('?').substringBefore('#')
        return host.contains("newtab") || host.contains("new-tab") || !host.contains('.')
    }

    companion object {
        private val INTERNAL_SCHEMES = listOf(
            "chrome://", "chrome-native://", "about:", "file://", "data:",
            "edge://", "brave://", "opera://", "vivaldi://"
        )
        const val REASON_ADULT = "adult"
        const val REASON_KEYWORD = "keyword"
    }
}
