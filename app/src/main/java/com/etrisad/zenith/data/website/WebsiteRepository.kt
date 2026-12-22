package com.etrisad.zenith.data.website

import androidx.core.net.toUri
import android.content.Context
import android.content.Intent
import java.net.URI
import java.util.regex.Pattern

object WebsiteRepository {

    const val WEBSITE_PREFIX = "zenith-web:"

    // Three or more characters, so "m." and "en." are left out and ordinary text is not read as a site.
    private const val HOST_LABEL = """[a-zA-Z0-9][a-zA-Z0-9\-]{1,61}[a-zA-Z0-9]"""
    private val SHORTENED_HOST = Regex("""$HOST_LABEL\.[a-zA-Z]{2,}""")

    fun isWebsitePackageName(packageName: String): Boolean {
        return packageName.startsWith(WEBSITE_PREFIX)
    }

    fun extractDomainFromPackageName(packageName: String): String {
        return packageName.removePrefix(WEBSITE_PREFIX)
    }

    fun createPackageName(domain: String): String {
        return "$WEBSITE_PREFIX$domain"
    }

    fun normalizeUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        val hasProtocol = trimmed.startsWith("http://") || trimmed.startsWith("https://")
        return if (hasProtocol) trimmed else "https://$trimmed"
    }

    fun extractDomain(url: String): String {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return ""
        val normalized = normalizeUrl(trimmed)
        val rawHost = try {
            URI(normalized).host
        } catch (_: Exception) {
            null
        }
        val host = rawHost
            ?: trimmed
                .removePrefix("https://")
                .removePrefix("http://")
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore('#')
                .substringBefore(':')
        return host.trim().trimEnd('.').lowercase().removePrefix("www.")
    }

    /**
     * Returns true when [visitedDomain] is the same domain as [ruleDomain] or a subdomain of it
     * (e.g. `m.reddit.com` and `old.reddit.com` match `reddit.com`, while `notreddit.com` does not).
     */
    fun domainsMatch(visitedDomain: String, ruleDomain: String): Boolean {
        val visited = visitedDomain.trim().trimEnd('.').lowercase().removePrefix("www.")
        val rule = ruleDomain.trim().trimEnd('.').lowercase().removePrefix("www.")
        if (visited.isEmpty() || rule.isEmpty()) return false
        return visited == rule || visited.endsWith(".$rule")
    }

    /**
     * Finds the matching entry in [entries] for [packageName].
     * For `zenith-web:` packages, matches exact domain first and then parent domains
     * (so blocking `zenith-web:reddit.com` also matches `zenith-web:m.reddit.com`).
     */
    fun findMatchingWebsitePackage(packageName: String, entries: Collection<String>): String? {
        if (packageName in entries) return packageName
        if (!isWebsitePackageName(packageName)) return null
        val visitedDomain = extractDomainFromPackageName(packageName)
        if (visitedDomain.isEmpty()) return null
        for (entry in entries) {
            if (isWebsitePackageName(entry) && domainsMatch(visitedDomain, extractDomainFromPackageName(entry))) {
                return entry
            }
        }
        // Rules saved before full hosts were read were cut short ("old.reddit", "bbc.co"); keep them working.
        return SHORTENED_HOST.find(visitedDomain)?.let { createPackageName(it.value) }?.takeIf { it in entries }
    }

    data class SiteIdentifier(val domain: String, val urlIdentifier: String)

    fun extractSiteIdentifier(urlText: String): SiteIdentifier {
        return try {
            var url = urlText
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                url = "https://$url"
            }
            val uri = URI(url)
            val domain = (uri.host ?: urlText).lowercase().removePrefix("www.")

            val firstSegment = uri.path
                ?.split('/')
                ?.firstOrNull { it.isNotEmpty() }
                ?.let { "/$it" }
                .orEmpty()
            val identifier = if (firstSegment.isEmpty()) domain else "$domain$firstSegment"

            SiteIdentifier(domain, identifier)
        } catch (e: Exception) {
            SiteIdentifier(urlText, urlText)
        }
    }

    fun filterUrlFromText(inputText: String?): String? {
        if (inputText.isNullOrBlank()) return null
        val urlRegex = """(?:https?://|www\.)?(?:$HOST_LABEL\.)*$HOST_LABEL\.[a-zA-Z]{2,}(?:\.[a-zA-Z]{2,})*(?:[/\?#][a-zA-Z0-9\-._~:/?#\[\]@!${'$'}&'()*+,;=%]*)?"""
        val pattern = Pattern.compile(urlRegex, Pattern.CASE_INSENSITIVE)
        val matcher = pattern.matcher(inputText)
        if (matcher.find()) {
            return matcher.group(0)?.trimEnd('.', ',', ')', ']', '\'', '"', '>')
        }
        return null
    }

    /** "reddit.com" is Reddit, and so are "m.reddit.com" and "en.reddit.com": a short first part is not the name. */
    fun getDisplayName(domain: String): String {
        val parts = domain.removePrefix("www.").split(".")
        val hasShortPrefix = parts.size > 2 && parts[0].length <= 2 && parts[1].length > 3
        return parts[if (hasShortPrefix) 1 else 0].replaceFirstChar { it.uppercase() }
    }

    fun validateUrl(input: String): String? {
        val normalized = normalizeUrl(input)
        return try {
            val uri = URI(normalized)
            if (uri.host != null && uri.host.contains(".")) normalized else null
        } catch (_: Exception) {
            null
        }
    }

    private fun createLaunchIntent(url: String): Intent =
        Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Opens the app, or the site in a browser; null when the app has no launcher screen. */
    fun launchIntentFor(context: Context, packageName: String): Intent? =
        if (isWebsitePackageName(packageName)) createLaunchIntent("https://${extractDomainFromPackageName(packageName)}")
        else context.packageManager.getLaunchIntentForPackage(packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    val KNOWN_BROWSERS = setOf(
        "com.android.chrome",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "org.chromium.chrome",
        "com.brave.browser",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.sec.android.app.sbrowser",
        "com.microsoft.emmx",
        "org.mozilla.firefox",
        "org.mozilla.firefox_beta",
        "org.mozilla.fenix",
        "org.mozilla.focus",
        "com.vivaldi.browser",
        "com.kiwibrowser.browser",
        "com.duckduckgo.mobile.android",
        "com.android.browser",
        "com.google.android.apps.giant",
        "mark.via",
        "mark.via.gp",
        "com.mmbox.browser",
        "com.mi.globalbrowser",
        "com.android.chrome.beta",
        "com.uc.browser.en",
        "com.uc.browser.id",
        "com.opera.browser.beta",
        "com.sec.android.app.sbrowser.beta",
        "com.microsoft.emmx.beta",
        "com.microsoft.edge.canary",
        "com.microsoft.edge.beta",
        "org.cromite.cromite",
        "app.vanadium.browser",
        "org.mozilla.fennec_fdroid",
        "org.ironfoxoss.ironfox",
        "io.github.forkmaintainers.iceraven",
        "com.jqssun.titanium",
        "io.github.jqssun.titanium",
        "com.jqssun.android.titanium",
        "jqssun.titanium"
    )

    private val BROWSER_NAME_PARTS = setOf(
        "chrome", "firefox", "opera", "brave", "vivaldi", "duckduckgo", "titanium", "jqssun",
        "cromite", "vanadium", "ucmobile", "fenix", "fennec"
    )

    private val browserCheckCache = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    fun isKnownBrowser(packageName: String): Boolean {
        if (packageName in KNOWN_BROWSERS) return true
        val lower = packageName.lowercase()
        // Whole name parts only: "chrome" also sits in "chromecast".
        return lower.contains("browser") || lower.split('.', '_').any { it in BROWSER_NAME_PARTS }
    }

    fun isKnownBrowser(context: Context, packageName: String): Boolean {
        if (isKnownBrowser(packageName)) return true
        return browserCheckCache.getOrPut(packageName) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, "https://example.com".toUri()).apply {
                    setPackage(packageName)
                }
                val activities = context.packageManager.queryIntentActivities(intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
                activities.isNotEmpty()
            } catch (_: Exception) {
                false
            }
        }
    }

    /** Blanks the page in [browserPackage]; without the package Android would open the default browser instead. */
    fun redirectBrowserToBlankPage(context: Context, browserPackage: String?) {
        val intent = createLaunchIntent("about:blank")
        try {
            context.startActivity(Intent(intent).setPackage(browserPackage))
        } catch (_: Exception) {
            try { context.startActivity(intent) } catch (_: Exception) { }
        }
    }
}
