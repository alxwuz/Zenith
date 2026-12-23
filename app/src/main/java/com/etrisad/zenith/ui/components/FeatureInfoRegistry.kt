package com.etrisad.zenith.ui.components

import com.etrisad.zenith.ui.navigation.Screen

object FeatureInfoRegistry {

    fun infoFor(route: String?, category: String? = null): FeatureInfo? = when {
        route == Screen.Home.route -> home
        route == Screen.Focus.route -> focus
        route == Screen.Settings.route -> settings
        route?.startsWith("usage_stats") == true -> usageStats
        route?.startsWith("bedtime") == true -> bedtime
        route?.startsWith("app_categories") == true -> appCategories
        route?.startsWith("app_detail") == true -> appDetail
        route?.startsWith("lockdown") == true -> lockdown
        route?.startsWith("tamper_protection") == true -> tamperProtection
        route?.startsWith("pomodoro") == true -> pomodoro
        route?.startsWith("settings_category") == true -> when (category?.lowercase()) {
            "features" -> featuresCategory
            "appearance" -> appearanceCategory
            "detection" -> detectionCategory
            "privacy" -> privacyCategory
            "data management" -> dataManagementCategory
            else -> null
        }
        route?.startsWith("category_detail") == true -> categoryDetail
        else -> null
    }

    private val home = FeatureInfo(
        "Home",
        "The sun sinks as you use your phone. Every ray is one hour.",
        "The water in a glass is the time a limit has left.",
        "Tap the line below the sun to set a daily target."
    )

    private val focus = FeatureInfo(
        "Focus",
        "Limits give an app a time per day. Schedules close apps at fixed hours.",
        "The water is the time that is left. Tap an app to change its limit.",
        "Long-press to pick several."
    )

    private val settings = FeatureInfo(
        "Settings",
        "Your daily target, permissions and which apps are never blocked.",
        "The pages below hold everything else."
    )

    private val usageStats = FeatureInfo(
        "Usage Stats",
        "Tap a bar at the top to see that day.",
        "Tap an hour to see its apps."
    )

    private val bedtime = FeatureInfo(
        "Bedtime",
        "Closes your apps at night. Allowed Apps stay open, but their limits still count.",
        "Turning it off or making it weaker takes a short wait, longer at night."
    )

    private val appDetail = FeatureInfo(
        "App Detail",
        "The day of this app: every ray is one hour.",
        "Change its limit with the pencil. Pause or remove it at the bottom."
    )

    private val lockdown = FeatureInfo(
        "Lockdown",
        "In these hours you can’t change limits or schedules.",
        "It can’t be turned off in these hours."
    )

    private val tamperProtection = FeatureInfo(
        "Tamper Protection",
        "Makes Zenith harder to uninstall. You need your PIN to turn it off.",
        "Remember the PIN. There is no other way inside Zenith."
    )

    private val pomodoro = FeatureInfo(
        "Pomodoro",
        "Focus, then a short break. Apps are closed while you focus, except your allowed ones.",
        "With Relaxed Mode it is only a timer.",
        "Ending early takes a short wait."
    )

    private val featuresCategory = FeatureInfo(
        "Features",
        "Extras you can switch on or off, like the always-on screen or pausing media."
    )

    private val appearanceCategory = FeatureInfo(
        "Appearance",
        "Light or dark, and how the pages and block screens look."
    )

    private val detectionCategory = FeatureInfo(
        "Detection",
        "With the accessibility service, Zenith notices an app at once. Without it, it is slower.",
        "Unused Hours saves battery at night."
    )

    private val privacyCategory = FeatureInfo(
        "Privacy & Data",
        "Private apps are ignored completely. Hidden apps still count, but don’t show in your stats.",
        "You can also choose if notification texts are kept."
    )

    private val dataManagementCategory = FeatureInfo(
        "Data Management",
        "Save everything to a file, or let Zenith do it by itself.",
        "Restoring replaces what is here now."
    )

    private val appCategories = FeatureInfo(
        "App Categories",
        "Sort your apps into groups. Tap an app to pick its group.",
        "You can make your own with the button at the bottom."
    )

    private val categoryDetail = FeatureInfo(
        "Category",
        "How long you used these apps together.",
        "Pick another day at the top."
    )
}
