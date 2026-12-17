package com.etrisad.zenith.service.reels

/** In-memory node tree for testing reel detectors without a device. */
class FakeNode(
    override val id: String? = null,
    override val className: String? = "android.view.View",
    override val text: String? = null,
    override val desc: String? = null,
    override val left: Int = 0,
    override val top: Int = 0,
    override val right: Int = 1080,
    override val bottom: Int = 2400,
    override val visible: Boolean = true,
    val children: MutableList<FakeNode> = mutableListOf()
) : ReelNode {
    var parentNode: FakeNode? = null

    init {
        children.forEach { it.parentNode = this }
    }

    override val childCount: Int get() = children.size
    override fun child(index: Int): ReelNode? = children.getOrNull(index)
    override fun parent(): ReelNode? = parentNode

    fun walk(): Sequence<FakeNode> = sequence {
        yield(this@FakeNode)
        children.forEach { yieldAll(it.walk()) }
    }
}

class FakeScreen(override val root: FakeNode) : ReelScreen {
    override fun findAllById(id: String): List<ReelNode> = root.walk().filter { it.id == id }.toList()
    override fun findByClass(className: String): ReelNode? = root.walk().firstOrNull { it.className == className }
    override fun findByDesc(desc: String): ReelNode? = root.walk().firstOrNull { it.desc == desc }

    // Same rule as ReelNodeFinder.walkPath: each segment picks the index-th child of that class.
    override fun findByPath(path: String): ReelNode? {
        var current: FakeNode = root
        for (segment in path.split(">")) {
            val cls = segment.substringBefore('[')
            val index = segment.substringAfter('[').removeSuffix("]").toInt()
            current = current.children.filter { it.className == cls }.getOrNull(index) ?: return null
        }
        return current
    }
}

fun runDetector(detect: ReelDetect, root: FakeNode, fromIndex: Int = 0, width: Int = 1080, height: Int = 2400): String? =
    ReelContext(FakeScreen(root), width, height, fromIndex).detect()
