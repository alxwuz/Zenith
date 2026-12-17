package com.etrisad.zenith.service.reels

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.etrisad.zenith.data.local.database.OverlayLogBuffer

/** Runs the reel detector of the app behind an accessibility event against its live window. */
class ReelDetector(private val service: AccessibilityService) {

    private var screenWidth = 0
    private var screenHeight = 0

    fun setup() {
        val metrics = service.resources.displayMetrics
        screenWidth = metrics.widthPixels
        screenHeight = metrics.heightPixels
    }

    /** The current reel's comparator, "" while between reels, or null when the app isn't showing reels. */
    fun detect(event: AccessibilityEvent): String? {
        val packageName = event.packageName?.toString() ?: return null
        val data = ReelAppConfig.dataFor(packageName) ?: return null
        val root = try {
            service.rootInActiveWindow
        } catch (_: Exception) {
            null
        } ?: return null
        val screen = AccessibilityReelScreen(root)
        return try {
            if (root.packageName?.toString() != packageName) return null
            val context = ReelContext(screen, screenWidth, screenHeight, event.fromIndex)
            data.detect(context)?.let(data.comparisonResultCleanser)
        } catch (error: Exception) {
            OverlayLogBuffer.w(TAG, "Reel detector failed for $packageName: ${error.message}")
            null
        } finally {
            screen.recycleAll()
        }
    }

    private companion object {
        const val TAG = "ReelsShield"
    }
}

/** Wraps a live window. Every node it hands out is recycled by [recycleAll]. */
private class AccessibilityReelScreen(private val rootInfo: AccessibilityNodeInfo) : ReelScreen {
    private val owned = ArrayList<AccessibilityNodeInfo>()
    private var visits = 0

    override val root: ReelNode = wrap(rootInfo)

    // Each node read is a binder call; a runaway walk on a huge tree gives up instead of stalling events.
    private fun visit() {
        if (++visits > MAX_VISITED_NODES) throw IllegalStateException("visited more than $MAX_VISITED_NODES nodes")
    }

    fun wrap(info: AccessibilityNodeInfo): ReelNode {
        owned.add(info)
        return Node(info)
    }

    override fun findAllById(id: String): List<ReelNode> =
        ReelNodeFinder.findAll(rootInfo, mapOf("id" to id), ::visit).map(::wrap)

    override fun findByClass(className: String): ReelNode? = findFirst("class", className)
    override fun findByDesc(desc: String): ReelNode? = findFirst("desc", desc)
    override fun findByPath(path: String): ReelNode? = findFirst("path", path)

    private fun findFirst(key: String, value: String): ReelNode? =
        ReelNodeFinder.findFirst(rootInfo, mapOf(key to value), ::visit)?.let(::wrap)

    fun recycleAll() {
        owned.forEach(ReelNodeFinder::recycle)
        owned.clear()
    }

    private inner class Node(private val info: AccessibilityNodeInfo) : ReelNode {
        private val bounds by lazy { Rect().also(info::getBoundsInScreen) }
        override val id: String? get() = info.viewIdResourceName
        override val text: String? get() = info.text?.toString()
        override val desc: String? get() = info.contentDescription?.toString()
        override val className: String? get() = info.className?.toString()
        override val left get() = bounds.left
        override val top get() = bounds.top
        override val right get() = bounds.right
        override val bottom get() = bounds.bottom
        override val visible get() = info.isVisibleToUser
        override val childCount get() = info.childCount
        override fun child(index: Int): ReelNode? {
            visit()
            return info.getChild(index)?.let(::wrap)
        }
        override fun parent(): ReelNode? = info.parent?.let(::wrap)
    }

    companion object {
        const val MAX_VISITED_NODES = 20_000
    }
}
