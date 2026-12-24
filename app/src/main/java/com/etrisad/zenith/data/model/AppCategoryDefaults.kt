package com.etrisad.zenith.data.model

object AppCategoryDefaults {

    private val exact: Map<String, AppCategory> = mapOf(
        "com.instagram.android" to AppCategory.SOCIAL,
        "com.facebook.katana" to AppCategory.SOCIAL,
        "com.facebook.orca" to AppCategory.SOCIAL,
        "com.twitter.android" to AppCategory.SOCIAL,
        "com.snapchat.android" to AppCategory.SOCIAL,
        "com.whatsapp" to AppCategory.SOCIAL,
        "com.whatsapp.w4b" to AppCategory.SOCIAL,
        "org.telegram.messenger" to AppCategory.SOCIAL,
        "org.telegram.messenger.web" to AppCategory.SOCIAL,
        "com.discord" to AppCategory.SOCIAL,
        "com.reddit.frontpage" to AppCategory.SOCIAL,
        "com.linkedin.android" to AppCategory.SOCIAL,
        "com.pinterest" to AppCategory.SOCIAL,
        "com.google.android.apps.messaging" to AppCategory.SOCIAL,
        "com.google.android.talk" to AppCategory.SOCIAL,
        "com.viber.voip" to AppCategory.SOCIAL,
        "jp.naver.line.android" to AppCategory.SOCIAL,
        "com.kakao.talk" to AppCategory.SOCIAL,
        "com.google.android.youtube" to AppCategory.LEISURE,
        "com.google.android.apps.youtube.music" to AppCategory.LEISURE,
        "com.netflix.mediaclient" to AppCategory.LEISURE,
        "com.spotify.music" to AppCategory.LEISURE,
        "com.twitch.android.app" to AppCategory.LEISURE,
        "com.disney.disneyplus" to AppCategory.LEISURE,
        "com.amazon.avod.thirdpartyclient" to AppCategory.LEISURE,
        "com.zhiliaoapp.musically" to AppCategory.LEISURE,
        "com.ss.android.ugc.trill" to AppCategory.LEISURE,
        "com.roblox.client" to AppCategory.LEISURE,
        "com.mojang.minecraftpe" to AppCategory.LEISURE,
        "com.tencent.ig" to AppCategory.LEISURE,
        "com.mobile.legends" to AppCategory.LEISURE,
        "com.garena.game.kgid" to AppCategory.LEISURE,
        "com.miHoYo.GenshinImpact" to AppCategory.LEISURE,
        "com.epicgames.fortnite" to AppCategory.LEISURE,
        "com.supercell.clashofclans" to AppCategory.LEISURE,
        "com.supercell.clashroyale" to AppCategory.LEISURE,
        "com.innersloth.spacemafia" to AppCategory.LEISURE,
        "com.king.candycrushsaga" to AppCategory.LEISURE,
        "com.google.android.apps.docs" to AppCategory.PRODUCTIVE,
        "com.google.android.apps.docs.editors.docs" to AppCategory.PRODUCTIVE,
        "com.google.android.apps.docs.editors.sheets" to AppCategory.PRODUCTIVE,
        "com.google.android.apps.docs.editors.slides" to AppCategory.PRODUCTIVE,
        "com.google.android.calendar" to AppCategory.PRODUCTIVE,
        "com.google.android.apps.classroom" to AppCategory.PRODUCTIVE,
        "com.google.android.keep" to AppCategory.PRODUCTIVE,
        "com.notion.id" to AppCategory.PRODUCTIVE,
        "com.slack" to AppCategory.PRODUCTIVE,
        "com.microsoft.teams" to AppCategory.PRODUCTIVE,
        "us.zoom.videomeetings" to AppCategory.PRODUCTIVE,
        "com.microsoft.office.officehubrow" to AppCategory.PRODUCTIVE,
        "com.microsoft.office.word" to AppCategory.PRODUCTIVE,
        "com.microsoft.office.excel" to AppCategory.PRODUCTIVE,
        "com.microsoft.office.powerpoint" to AppCategory.PRODUCTIVE,
        "com.github.android" to AppCategory.PRODUCTIVE,
        "com.openai.chatgpt" to AppCategory.PRODUCTIVE,
        "com.duolingo" to AppCategory.PRODUCTIVE,
        "com.coursera.android" to AppCategory.PRODUCTIVE,
        "com.udemy.android" to AppCategory.PRODUCTIVE,
        "com.ichi2.anki" to AppCategory.PRODUCTIVE,
        "com.todoist" to AppCategory.PRODUCTIVE,
        "com.trello" to AppCategory.PRODUCTIVE,
        "com.android.chrome" to AppCategory.UTILITIES,
        "com.chrome.beta" to AppCategory.UTILITIES,
        "org.mozilla.firefox" to AppCategory.UTILITIES,
        "com.brave.browser" to AppCategory.UTILITIES,
        "com.opera.browser" to AppCategory.UTILITIES,
        "com.microsoft.emmx" to AppCategory.UTILITIES,
        "com.sec.android.app.sbrowser" to AppCategory.UTILITIES,
        "com.android.camera" to AppCategory.UTILITIES,
        "com.google.android.GoogleCamera" to AppCategory.UTILITIES,
        "com.google.android.apps.photos" to AppCategory.UTILITIES,
        "com.google.android.deskclock" to AppCategory.UTILITIES,
        "com.google.android.calculator" to AppCategory.UTILITIES,
        "com.google.android.dialer" to AppCategory.UTILITIES,
        "com.google.android.apps.maps" to AppCategory.UTILITIES,
        "com.google.android.apps.walletnfcrel" to AppCategory.UTILITIES,
        "com.google.android.apps.nbu.files" to AppCategory.UTILITIES,
        "com.google.android.documentsui" to AppCategory.UTILITIES,
        "com.android.settings" to AppCategory.UTILITIES,
        "com.android.vending" to AppCategory.UTILITIES,
        "com.google.android.gm" to AppCategory.UTILITIES,
        "com.google.android.apps.tachyon" to AppCategory.UTILITIES
    )

    private val productiveKeywords = listOf(
        "notion", "docs", "sheets", "slides", "calendar", "classroom", "keep notes",
        "slack", "teams", "zoom", "office", "word", "excel", "powerpoint", "gpt",
        "duolingo", "coursera", "udemy", "learn", "course", "study", "todo", "task",
        "github", "gitlab", "trello", "jira", "figma", "anki", "quizlet", "canvas"
    )

    private val socialKeywords = listOf(
        "instagram", "facebook", "messenger", "whatsapp", "telegram", "twitter",
        "discord", "snapchat", "reddit", "linkedin", "pinterest", "social",
        "messaging", "chat", "forum", "community"
    )

    private val leisureKeywords = listOf(
        "youtube", "netflix", "spotify", "twitch", "disney", "prime video",
        "hulu", "music", "video", "player", "stream", "game", "games", "gaming",
        "tiktok", "musically", "comic", "manga", "anime", "movie", "tv",
        "candy crush", "roblox", "minecraft", "pubg", "fortnite"
    )

    private val utilityKeywords = listOf(
        "bank", "banking", "wallet", "bca", "mandiri", "bri", "bni", "gopay",
        "ovo", "dana", "camera", "gallery", "calculator", "clock", "alarm",
        "maps", "files", "settings", "browser", "store", "launcher", "dialer",
        "phone", "keyboard", "weather", "scanner", "vpn"
    )

    fun forPackage(packageName: String, appName: String? = null): AppCategory? {
        exact[packageName]?.let { return it }
        val pkg = packageName.lowercase()
        val haystack = "$pkg ${appName.orEmpty().lowercase()}"
        return when {
            utilityKeywords.any { haystack.contains(it) } -> AppCategory.UTILITIES
            productiveKeywords.any { haystack.contains(it) } -> AppCategory.PRODUCTIVE
            socialKeywords.any { haystack.contains(it) } -> AppCategory.SOCIAL
            leisureKeywords.any { haystack.contains(it) } -> AppCategory.LEISURE
            else -> null
        }
    }

}
