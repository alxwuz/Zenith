package com.etrisad.zenith.service

/**
 * Resolves which visible application package should be evaluated for blocking
 * when multiple app windows are simultaneously visible on screen (split screen
 * or floating / freeform windows).
 */
object MultiWindowPackageResolver {

    /**
     * Picks the blocking target across [focusedPackage] and all [visiblePackages].
     *
     * Priority:
     * 1. [focusedPackage] if it is itself a blocking candidate.
     * 2. The first other package in [visiblePackages] that is a blocking candidate
     *    (e.g. a restricted app in the unfocused split-screen pane or a floating
     *    window sitting above the launcher).
     * 3. Otherwise [focusedPackage] (or the first visible package when none is focused).
     */
    fun selectBlockingCandidate(
        focusedPackage: String?,
        visiblePackages: List<String>,
        isBlockingCandidate: (String) -> Boolean
    ): String? {
        if (focusedPackage != null && isBlockingCandidate(focusedPackage)) {
            return focusedPackage
        }
        for (pkg in visiblePackages) {
            if (pkg != focusedPackage && isBlockingCandidate(pkg)) {
                return pkg
            }
        }
        return focusedPackage ?: visiblePackages.firstOrNull()
    }

    /**
     * Returns true if [targetPackage] (or its underlying browser package when
     * [targetPackage] is a `zenith-web:` website target) is still present in
     * [visiblePackages].
     */
    fun isTargetStillVisible(
        targetPackage: String,
        visiblePackages: Collection<String>,
        lastBrowserPackage: String? = null
    ): Boolean {
        if (targetPackage in visiblePackages) return true
        if (targetPackage.startsWith("zenith-web:") && !lastBrowserPackage.isNullOrEmpty()) {
            return lastBrowserPackage in visiblePackages
        }
        return false
    }
}
