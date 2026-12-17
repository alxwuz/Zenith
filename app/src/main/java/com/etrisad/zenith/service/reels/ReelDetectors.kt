package com.etrisad.zenith.service.reels

/** The slice of an accessibility node the reel detectors read. */
interface ReelNode {
    val id: String?
    val text: String?
    val desc: String?
    val className: String?
    val left: Int
    val top: Int
    val right: Int
    val bottom: Int
    val visible: Boolean
    val childCount: Int
    fun child(index: Int): ReelNode?
    fun parent(): ReelNode?
}

val ReelNode.height: Int get() = bottom - top
val ReelNode.width: Int get() = right - left
val ReelNode.centerY: Int get() = (top + bottom) shr 1

/** One window's node tree, with the lookups the detectors use. */
interface ReelScreen {
    val root: ReelNode
    /** Nodes whose view id equals [id], in tree order. */
    fun findAllById(id: String): List<ReelNode>
    /** First node in depth-first order whose class equals [className]. */
    fun findByClass(className: String): ReelNode?
    /** First node whose content description equals [desc]. */
    fun findByDesc(desc: String): ReelNode?
    /** Follows "Class[index]>Class[index]" from the root's children. */
    fun findByPath(path: String): ReelNode?
}

class ReelContext(
    val screen: ReelScreen,
    val screenWidth: Int,
    val screenHeight: Int,
    val eventFromIndex: Int
) {
    fun findById(id: String): ReelNode? = screen.findAllById(id).firstOrNull()

    fun isOnScreen(node: ReelNode?): Boolean =
        node != null && node.right > 0 && node.left < screenWidth &&
            node.bottom > 0 && node.top < screenHeight
}

/** Returns the current reel's identity, "" while on the reel screen without one, or null when not on reels. */
typealias ReelDetect = ReelContext.() -> String?

/** Text and descriptions of [node] and its descendants, one per line, up to [maxDepth] levels and [maxChars]. */
fun subtreeText(node: ReelNode, maxDepth: Int, maxChars: Int): String {
    val out = StringBuilder(minOf(maxChars, 1024))

    fun appendPart(value: String?) {
        val text = value?.trim().orEmpty()
        if (text.isEmpty() || out.length >= maxChars) return
        if (out.isNotEmpty()) out.append('\n')
        val remaining = maxChars - out.length
        if (remaining > 0) out.append(text, 0, minOf(text.length, remaining))
    }

    fun appendNode(target: ReelNode) {
        appendPart(target.text)
        if (target.desc != target.text) appendPart(target.desc)
    }

    fun visit(parent: ReelNode, depth: Int) {
        if (depth > maxDepth || out.length >= maxChars) return
        for (i in 0 until parent.childCount) {
            if (out.length >= maxChars) break
            val child = parent.child(i) ?: continue
            appendNode(child)
            if (depth < maxDepth && out.length < maxChars) visit(child, depth + 1)
        }
    }

    appendNode(node)
    if (out.length < maxChars && maxDepth > 0) visit(node, 1)
    return out.toString()
}

internal object ReelDetectors {

    fun instagram(packageName: String): ReelDetect = {
        // Hidden copies stay in the tree, such as the Reels tab under a reel opened from Explore.
        fun findOnScreen(viewId: String) =
            screen.findAllById("$packageName:id/$viewId").firstOrNull { isOnScreen(it) }

        // Searching inside a reel page misses its children, so match window-wide nodes by bounds.
        // Ad controls can overflow the page a little, so match by centre.
        fun findInPage(page: ReelNode, viewId: String) =
            screen.findAllById("$packageName:id/$viewId").firstOrNull {
                isOnScreen(it) && it.centerY >= page.top && it.centerY <= page.bottom
            }

        // The pager keeps its neighbours attached, so only the page that fills it is current.
        fun findFullPage(viewer: ReelNode) =
            screen.findAllById("$packageName:id/clips_item_overlay_component").firstOrNull {
                it.visible && it.height >= viewer.height * 0.99
            }

        run {
            val viewer = findOnScreen("clips_viewer_view_pager") ?: return@run null
            // A blank result keeps the reel screen active while a swipe is in progress.
            val page = findFullPage(viewer) ?: return@run ""
            findInPage(page, "clips_ufi_component") ?: return@run null

            // The first line must stay the author because the counter dedupes by it.
            val author = findInPage(page, "clips_author_username")?.text ?: return@run ""
            val comparator = StringBuilder(author)
            findInPage(page, "clips_caption_component")?.let {
                comparator.append('\n').append(subtreeText(it, 4, 4000))
            }
            for (countId in listOf("comment_count", "repost_count", "save_count")) {
                findInPage(page, countId)?.text?.let { comparator.append('\n').append(it) }
            }

            // Each lookup is a separate read, so a swipe that started meanwhile can mix two reels.
            if (findFullPage(viewer) == null) "" else comparator.toString()
        }
    }

    val instagramLite: ReelDetect = {
        val reel = screen.findByPath(
            "android.widget.FrameLayout[0]>androidx.recyclerview.widget.RecyclerView[0]>android.view.ViewGroup[0]>android.view.ViewGroup[0]"
        )
        when {
            reel == null || !isOnScreen(reel) || reel.height < screenHeight * 0.8 -> null
            eventFromIndex < 0 -> ""
            else -> "position:$eventFromIndex"
        }
    }

    /** YouTube Shorts and Snapchat Spotlight: a viewer that must be on screen, and a page whose text identifies the clip. */
    fun viewerPage(viewerId: String, pageId: String): ReelDetect = {
        when {
            !isOnScreen(findById(viewerId)) -> null
            else -> findById(pageId)?.let { subtreeText(it, 32, 20000) } ?: ""
        }
    }

    val facebook: ReelDetect = {
        val reel = screen.findByDesc("Reels tab details")
        when {
            !isOnScreen(reel) -> null
            else -> reel!!.parent()?.let { subtreeText(it, 16, 4000) } ?: ""
        }
    }

    fun tiktok(packageName: String): ReelDetect = {
        run {
            var viewer = findById("$packageName:id/view_pager_layout_wrapper")
                ?: findById("$packageName:id/view_pager")
                ?: findById("$packageName:id/feed_view_pager")
                ?: screen.findByClass("androidx.recyclerview.widget.RecyclerView")
                ?: screen.findByClass("androidx.viewpager2.widget.ViewPager2")
            if (!isOnScreen(viewer)) viewer = screen.root
            val view = viewer!!
            if (view.width < screenWidth * 0.7 || view.height < screenHeight * 0.6) return@run null

            // The comment sheet's editor sits low on screen; reels underneath aren't being watched.
            val commentEditor = screen.findByClass("android.widget.EditText")
            if (isOnScreen(commentEditor) && commentEditor!!.top > screenHeight * 0.6) return@run null

            var comparator = ""
            findById("$packageName:id/title")?.takeIf { isOnScreen(it) }?.let {
                comparator = subtreeText(it, 2, 1000)
            }
            findById("$packageName:id/desc")?.takeIf { isOnScreen(it) }?.let {
                comparator = comparator + "\n" + subtreeText(it, 4, 2000)
            }
            comparator.ifEmpty { subtreeText(view, 16, 4000) }
        }
    }
}
