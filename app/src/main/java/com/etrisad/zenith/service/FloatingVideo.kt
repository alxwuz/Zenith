package com.etrisad.zenith.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import com.etrisad.zenith.data.local.database.OverlayLogBuffer

/**
 * A video that goes on in a small floating window although its app is closed: the minutes ran out while it floated,
 * or it floated before the limit was reached. No block screen comes for it, because another app is in front.
 *
 * [isClosed] tells whether an app may not be used now. [openApp] is the way out when the window doesn't listen:
 * opened fully, the app gets its block screen like always.
 */
class FloatingVideo(private val service: AccessibilityService, private val isClosed: (String) -> Boolean, private val openApp: (String) -> Unit) {
    private val askedAt = HashMap<String, Long>()
    private val openedAt = HashMap<String, Long>()

    /** Returns the app whose window was just asked to go. Only on the main thread. */
    fun closeBlocked(now: Long = System.currentTimeMillis()): String? {
        val floating = try {
            service.windows.filter { it.isInPictureInPictureMode }.mapNotNull { it.root }
        } catch (_: Exception) {
            return null
        }
        for (window in floating) {
            val app = window.packageName?.toString() ?: continue
            if (!isClosed(app)) continue
            val asked = askedAt[app]
            if (asked != null && now - asked < WAIT_MS) continue
            if (asked != null && now - asked < STILL_THERE_MS) {
                // It was asked and is still there. Never more than once a minute, or two apps could push each other away.
                if (now - (openedAt[app] ?: 0L) > OPEN_AGAIN_MS) {
                    openedAt[app] = now
                    OverlayLogBuffer.d("Float", "$app stays, opening it")
                    openApp(app)
                }
                continue
            }
            askedAt[app] = now
            // The same as the cross on the window.
            val isGone = window.performAction(AccessibilityNodeInfo.ACTION_DISMISS)
            OverlayLogBuffer.d("Float", "$app floats although it is closed, dismissed=$isGone")
            return app
        }
        return null
    }

    companion object {
        private const val WAIT_MS = 1_200L
        private const val STILL_THERE_MS = 6_000L
        private const val OPEN_AGAIN_MS = 60_000L
    }
}
