package com.etrisad.zenith.service.reels

import android.view.accessibility.AccessibilityEvent

data class ReelAppData(
    val detect: ReelDetect,
    val eventType: Int,
    val pagerClassName: String? = null,
    val deduplicateComparators: Boolean = true,
    val initialComparator: String? = null,
    val comparisonResultCleanser: (String) -> String = { it }
)

object ReelAppConfig {
    const val INSTAGRAM_PACKAGE = "com.instagram.android"
    const val INSTAGRAM_LITE_PACKAGE = "com.instagram.lite"

    private fun instagramData(packageName: String) = ReelAppData(
        detect = ReelDetectors.instagram(packageName),
        eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED or
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
        pagerClassName = "androidx.viewpager.widget.ViewPager"
    )

    val reelData: Map<String, ReelAppData> = buildMap {
        put(INSTAGRAM_PACKAGE, instagramData(INSTAGRAM_PACKAGE))
        put("com.myinsta.android", instagramData("com.myinsta.android"))

        put(
            "com.instagram.lite.positional",
            ReelAppData(
                detect = ReelDetectors.instagramLite,
                eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                deduplicateComparators = false,
                initialComparator = "position:0"
            )
        )

        put(
            "com.google.android.youtube",
            ReelAppData(
                detect = ReelDetectors.viewerPage("com.google.android.youtube:id/reel_recycler", "com.google.android.youtube:id/reel_player_page_content"),
                comparisonResultCleanser = ::cleanYouTubeComparator,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            )
        )
        put(
            "app.revanced.android.youtube",
            ReelAppData(
                detect = ReelDetectors.viewerPage("app.revanced.android.youtube:id/reel_recycler", "app.revanced.android.youtube:id/reel_player_page_content"),
                comparisonResultCleanser = ::cleanYouTubeComparator,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            )
        )
        put(
            "app.morphe.android.youtube",
            ReelAppData(
                detect = ReelDetectors.viewerPage("app.morphe.android.youtube:id/reel_recycler", "app.morphe.android.youtube:id/reel_player_page_content"),
                comparisonResultCleanser = ::cleanYouTubeComparator,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            )
        )

        put(
            "com.facebook.katana",
            ReelAppData(
                detect = ReelDetectors.facebook,
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            )
        )

        put(
            "com.snapchat.android",
            ReelAppData(
                detect = ReelDetectors.viewerPage("com.snapchat.android:id/spotlight_container", "com.snapchat.android:id/opera_viewer"),
                eventType = AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            )
        )

        val tiktokPackages = listOf(
            "com.zhiliaoapp.musically",
            "com.zhiliaoapp.musically.go",
            "com.ss.android.ugc.trill",
            "com.ss.android.ugc.aweme"
        )
        for (pkg in tiktokPackages) {
            put(
                pkg,
                ReelAppData(
                    detect = ReelDetectors.tiktok(pkg),
                    eventType = AccessibilityEvent.TYPE_VIEW_SCROLLED or
                        AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                        AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                        AccessibilityEvent.TYPE_VIEW_FOCUSED
                )
            )
        }
    }

    fun dataFor(packageName: String): ReelAppData? = when (packageName) {
        INSTAGRAM_LITE_PACKAGE -> reelData["com.instagram.lite.positional"]
        else -> reelData[packageName]
    }

    private fun cleanYouTubeComparator(value: String): String {
        val compact = value.replace("\n", "")
        if (compact.contains("PostPostPostlike") || compact.length <= 15) return ""
        return compact.replace("Video Progress", "")
            .replace("Tap to watch live", "")
            .replace("Go to channel", "")
            .replace("soundVideo ProgressSearchMoreHomeHomeShortsShortsCreateSubscriptions", "")
            .replace("soundSearchMoreHomeHomeShortsShortsCreateSubscriptions", "")
    }
}
