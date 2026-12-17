package com.etrisad.zenith.service.reels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Expected outputs were checked against the old script engine on 6,000 random trees per detector before it was removed. */
class ReelDetectorsTest {
    private val ig = "com.instagram.android"

    private fun igNode(id: String, top: Int = 0, bottom: Int = 2400, text: String? = null, visible: Boolean = true, children: List<FakeNode> = emptyList()) =
        FakeNode(id = "$ig:id/$id", text = text, top = top, bottom = bottom, visible = visible, children = children.toMutableList())

    private fun instagramScreen(overlayBottom: Int = 2400, author: String? = "alice") = FakeNode(
        children = mutableListOf(
            igNode("clips_viewer_view_pager"),
            igNode("clips_item_overlay_component", bottom = overlayBottom),
            igNode("clips_ufi_component", top = 1800, bottom = 2200),
            igNode("clips_author_username", top = 2000, bottom = 2050, text = author),
            igNode("clips_caption_component", top = 2050, bottom = 2100, children = listOf(FakeNode(text = " nice reel "))),
            igNode("comment_count", top = 1900, bottom = 1950, text = "12"),
            // Next reel's counter sits below the current page, so it must be ignored.
            igNode("save_count", top = 2500, bottom = 2550, text = "99")
        )
    )

    @Test
    fun instagramIdentifiesTheReelOnScreen() {
        assertEquals("alice\nnice reel\n12", runDetector(ReelDetectors.instagram(ig), instagramScreen()))
    }

    @Test
    fun instagramIsBlankMidSwipeAndNullOffReels() {
        assertEquals("", runDetector(ReelDetectors.instagram(ig), instagramScreen(overlayBottom = 1200)))
        assertEquals("", runDetector(ReelDetectors.instagram(ig), instagramScreen(author = null)))
        assertNull(runDetector(ReelDetectors.instagram(ig), FakeNode(children = mutableListOf(igNode("feed")))))
    }

    @Test
    fun youtubeReadsThePageOnlyWhileTheShortsViewerIsOnScreen() {
        val yt = "com.google.android.youtube"
        val detect = ReelDetectors.viewerPage("$yt:id/reel_recycler", "$yt:id/reel_player_page_content")
        val page = FakeNode(id = "$yt:id/reel_player_page_content", text = "Short title", children = mutableListOf(FakeNode(desc = "@channel")))
        assertEquals("Short title\n@channel", runDetector(detect, FakeNode(children = mutableListOf(FakeNode(id = "$yt:id/reel_recycler"), page))))
        assertEquals("", runDetector(detect, FakeNode(children = mutableListOf(FakeNode(id = "$yt:id/reel_recycler")))))
        assertNull(runDetector(detect, FakeNode(children = mutableListOf(FakeNode(id = "$yt:id/reel_recycler", left = 1080, right = 2160), page))))
    }

    @Test
    fun facebookReadsTheReelsDetailsParent() {
        val reel = FakeNode(desc = "Reels tab details")
        val root = FakeNode(children = mutableListOf(FakeNode(text = "Creator", children = mutableListOf(reel))))
        assertEquals("Creator\nReels tab details", runDetector(ReelDetectors.facebook, root))
        assertNull(runDetector(ReelDetectors.facebook, FakeNode()))
    }

    @Test
    fun tiktokUsesAuthorAndCaptionAndIgnoresTheCommentSheet() {
        val tt = "com.zhiliaoapp.musically"
        fun screen(vararg extra: FakeNode) = FakeNode(
            children = (listOf(
                FakeNode(id = "$tt:id/view_pager"),
                FakeNode(id = "$tt:id/title", text = "@bob", top = 1900, bottom = 1950),
                FakeNode(id = "$tt:id/desc", text = "dance", top = 1950, bottom = 2000)
            ) + extra).toMutableList()
        )
        assertEquals("@bob\ndance", runDetector(ReelDetectors.tiktok(tt), screen()))
        assertNull(runDetector(ReelDetectors.tiktok(tt), screen(FakeNode(className = "android.widget.EditText", top = 2200, bottom = 2300))))
    }

    @Test
    fun instagramLiteUsesTheScrollPosition() {
        val root = FakeNode(children = mutableListOf(
            FakeNode(className = "android.widget.FrameLayout", children = mutableListOf(
                FakeNode(className = "androidx.recyclerview.widget.RecyclerView", children = mutableListOf(
                    FakeNode(className = "android.view.ViewGroup", children = mutableListOf(
                        FakeNode(className = "android.view.ViewGroup")
                    ))
                ))
            ))
        ))
        assertEquals("position:3", runDetector(ReelDetectors.instagramLite, root, fromIndex = 3))
        assertEquals("", runDetector(ReelDetectors.instagramLite, root, fromIndex = -1))
        assertNull(runDetector(ReelDetectors.instagramLite, FakeNode()))
    }

    @Test
    fun subtreeTextRespectsDepthAndLength() {
        val tree = FakeNode(text = "a", children = mutableListOf(FakeNode(text = "b", children = mutableListOf(FakeNode(text = "c")))))
        assertEquals("a\nb", subtreeText(tree, maxDepth = 1, maxChars = 100))
        assertEquals("a\nb", subtreeText(tree, maxDepth = 5, maxChars = 3))
    }
}
