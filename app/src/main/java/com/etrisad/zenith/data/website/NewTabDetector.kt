package com.etrisad.zenith.data.website

/**
 * Recognises a browser address bar that positively shows no website: an empty bar, its own
 * placeholder hint, or an internal page such as a new tab.
 *
 * Used to clear a stale website domain after the user closes the limited site's tab or opens a
 * new tab (#121). It is deliberately conservative: a page title or anything that could be a site
 * is never treated as "no website", so a hidden or unusual address bar never unblocks a site.
 */
object NewTabDetector {
    private val INTERNAL_PREFIXES = listOf(
        "about:", "chrome://", "chrome-native://", "edge://", "brave://", "vivaldi://",
        "opera://", "kiwi://", "samsung://", "internet-native://", "moz-extension://"
    )

    private val PLACEHOLDER_PHRASES = listOf(
        "search or type", "search google or type", "search or enter", "type url",
        "enter url", "search the web", "new tab", "start page", "home page"
    )

    fun showsNoWebsite(text: String?, hint: String?): Boolean {
        val value = text?.trim().orEmpty()
        if (value.isEmpty()) return true
        if (!hint.isNullOrBlank() && value.equals(hint.trim(), ignoreCase = true)) return true
        val lower = value.lowercase()
        if (INTERNAL_PREFIXES.any { lower.startsWith(it) }) return true
        // Placeholders are phrases with spaces; a bare host like "newtab.com" is a real site.
        return lower.contains(' ') && PLACEHOLDER_PHRASES.any { lower.contains(it) }
    }
}
