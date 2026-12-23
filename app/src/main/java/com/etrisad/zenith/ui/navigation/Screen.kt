package com.etrisad.zenith.ui.navigation

import com.etrisad.zenith.ui.icons.MaterialSymbol
import com.etrisad.zenith.ui.icons.ZenithIcons

sealed class Screen(
    val route: String,
    val title: String,
    val icon: MaterialSymbol
) {
    object Home : Screen("home", "Home", ZenithIcons.Home)
    object Focus : Screen("focus", "Focus", ZenithIcons.Shield)
    object Settings : Screen("settings", "Settings", ZenithIcons.Settings)
    object UsageStats :
        Screen("usage_stats?origin={origin}", "Usage Stats", ZenithIcons.List) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "usage_stats"
            else "usage_stats?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object Bedtime : Screen("bedtime?origin={origin}", "Bedtime", ZenithIcons.Bedtime) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "bedtime"
            else "bedtime?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object GracePeriod : Screen("grace_period?origin={origin}", "Grace Period", ZenithIcons.FreeBreakfast) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "grace_period"
            else "grace_period?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object ReelsShield : Screen("reels_shield?origin={origin}", "Reels Shield", ZenithIcons.Shield) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "reels_shield"
            else "reels_shield?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object AppCategories : Screen("app_categories?origin={origin}", "App Categories", ZenithIcons.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "app_categories"
            else "app_categories?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object CategoryDetail : Screen("category_detail/{category}?origin={origin}", "Category", ZenithIcons.Settings) {
        fun createRoute(category: String, sharedOrigin: String? = null): String {
            return if (sharedOrigin.isNullOrBlank()) {
                "category_detail/$category"
            } else {
                "category_detail/$category?origin=${android.net.Uri.encode(sharedOrigin)}"
            }
        }
    }

    object AppDetail : Screen(
        "app_detail/{packageName}?origin={origin}&appName={appName}&streak={streak}",
        "App Detail",
        ZenithIcons.Home
    ) {
        fun createRoute(
            packageName: String,
            sharedOrigin: String? = null,
            appName: String? = null,
            streak: Int = 0
        ): String {
            val query = buildList {
                if (!sharedOrigin.isNullOrBlank()) {
                    add("origin=${android.net.Uri.encode(sharedOrigin)}")
                }
                if (!appName.isNullOrBlank()) {
                    add("appName=${android.net.Uri.encode(appName)}")
                }
                if (streak > 0) {
                    add("streak=$streak")
                }
            }
            return if (query.isEmpty()) {
                "app_detail/$packageName"
            } else {
                "app_detail/$packageName?${query.joinToString("&")}"
            }
        }
    }

    object GSFlexCustomizer : Screen("gs_flex_customizer?origin={origin}", "GS Flex Customizer", ZenithIcons.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "gs_flex_customizer"
            else "gs_flex_customizer?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object OverlayAppearance : Screen("overlay_appearance?origin={origin}", "Overlay Appearance", ZenithIcons.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "overlay_appearance"
            else "overlay_appearance?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object SettingsCategory : Screen("settings_category/{category}", "Settings", ZenithIcons.Settings) {
        fun createRoute(category: String) = "settings_category/$category"
    }

    object Lockdown : Screen("lockdown?origin={origin}", "Lockdown", ZenithIcons.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "lockdown"
            else "lockdown?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object TamperProtection :
        Screen("tamper_protection?origin={origin}", "Tamper Protection", ZenithIcons.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "tamper_protection"
            else "tamper_protection?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object Pomodoro :
        Screen("pomodoro?origin={origin}", "Pomodoro", ZenithIcons.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "pomodoro"
            else "pomodoro?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object PausePoint :
        Screen("pause_point?origin={origin}", "Pause Point", ZenithIcons.Settings) {
        fun createRoute(sharedOrigin: String? = null): String =
            if (sharedOrigin.isNullOrBlank()) "pause_point"
            else "pause_point?origin=${android.net.Uri.encode(sharedOrigin)}"
    }

    object PausePointTypeSettings :
        Screen("pause_point_type/{type}", "Pause Point", ZenithIcons.Settings) {
        fun createRoute(type: String) = "pause_point_type/$type"
    }

}

val navItems = listOf(
    Screen.Home,
    Screen.Focus,
    Screen.Settings
)
