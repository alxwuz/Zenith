package com.etrisad.zenith.service

/**
 * An app that was just closed still looks open for a moment, and a block screen would come back over the home screen.
 * So it is left alone for [SETTLE_MS], unless it really opens again after something else was in front: then it is checked at once.
 */
object JustClosed {
    private const val SETTLE_MS = 2_000L

    @Volatile private var app: String? = null
    @Volatile private var closedAt = 0L
    @Volatile private var hasLeft = false

    /** One close is often reported twice: when the button is pressed, and when the block screen is gone. */
    fun onClosed(packageName: String?, now: Long = System.currentTimeMillis()) {
        if (packageName == null || isClosing(packageName, now)) return
        app = packageName
        closedAt = now
        hasLeft = false
    }

    /** [isRealPage] is false for pop-ups and for guesses: a closing app can still show those. */
    fun onInFront(packageName: String, isRealPage: Boolean) {
        if (packageName != app) hasLeft = true else if (hasLeft && isRealPage) forget()
    }

    /** The app that is closing right now, if any. */
    fun current(now: Long = System.currentTimeMillis()): String? = app?.takeIf { isClosing(it, now) }

    fun isClosing(packageName: String, now: Long = System.currentTimeMillis()): Boolean =
        packageName == app && now - closedAt in 0 until SETTLE_MS

    fun forget() {
        app = null
        hasLeft = false
    }
}
