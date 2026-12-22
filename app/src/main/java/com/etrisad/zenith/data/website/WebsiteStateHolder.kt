package com.etrisad.zenith.data.website

import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentHashMap

object WebsiteStateHolder {
    val currentWebsiteDomain = MutableStateFlow<String?>(null)
    val currentWebsiteIdentifier = MutableStateFlow<String?>(null)
    @Volatile
    var lastBrowserPackage: String? = null

    val websiteSessionStarts = ConcurrentHashMap<String, Long>()

    /** Sites whose clock stopped at screen-off; it starts again once their browser is back in front. */
    val stoppedAtScreenOff: MutableSet<String> = ConcurrentHashMap.newKeySet()

    fun recordWebsiteSessionStart(websitePkg: String) {
        websiteSessionStarts[websitePkg] = System.currentTimeMillis()
    }

    fun consumeWebsiteSessionStart(websitePkg: String): Long? {
        return websiteSessionStarts.remove(websitePkg)
    }
}
