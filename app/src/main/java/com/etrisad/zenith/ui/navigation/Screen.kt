package com.etrisad.zenith.ui.navigation

import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.AppStringsHolder
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.FreeBreakfast
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.FreeBreakfast
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    object Home : Screen("home", Icons.Filled.Home, Icons.Outlined.Home)
    object Focus : Screen("focus", Icons.Filled.Shield, Icons.Outlined.Shield)
    object Settings : Screen("settings", Icons.Filled.Settings, Icons.Outlined.Settings)
    object UsageStats :
        Screen("usage_stats", Icons.AutoMirrored.Filled.List, Icons.AutoMirrored.Outlined.List)

    object Bedtime : Screen("bedtime", Icons.Filled.Bedtime, Icons.Outlined.Bedtime)


    object GracePeriod : Screen("grace_period", Icons.Filled.FreeBreakfast, Icons.Outlined.FreeBreakfast)

    object EyeCare : Screen("eye_care", Icons.Filled.Settings, Icons.Outlined.RemoveRedEye)

    object ReelsShield : Screen("reels_shield", Icons.Filled.Shield, Icons.Outlined.Shield)

    object RedirectShield : Screen("redirect_shield", Icons.Filled.Shield, Icons.Outlined.Shield)

    object AppCategories : Screen("app_categories", Icons.Filled.Settings, Icons.Outlined.Settings)

    object CategoryDetail : Screen("category_detail/{category}", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(category: String) = "category_detail/$category"
    }



    object AppDetail : Screen(
        "app_detail/{packageName}?origin={origin}&appName={appName}&streak={streak}",
        Icons.Filled.Home,
        Icons.Outlined.Home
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

    object DatabaseDebug : Screen("database_debug", Icons.Filled.Settings, Icons.Outlined.Settings)

    object DataRepairment : Screen("data_repairment", Icons.Filled.Settings, Icons.Outlined.Settings)

    object FontTest : Screen("font_test", Icons.Filled.Settings, Icons.Outlined.Settings)

    object GSFlexCustomizer : Screen("gs_flex_customizer", Icons.Filled.Settings, Icons.Outlined.Settings)

    object SystemUsageDebug : Screen("system_usage_debug", Icons.Filled.Settings, Icons.Outlined.Settings)

    object OverlayAppearance : Screen("overlay_appearance", Icons.Filled.Settings, Icons.Outlined.Settings)

    object SettingsCategory : Screen("settings_category/{category}", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(category: String) = "settings_category/$category"
    }

    object LanguageSettings :
        Screen("language_settings", Icons.Filled.Translate, Icons.Outlined.Translate)

    object TranslationLanguages :
        Screen("translation_languages", Icons.Filled.Translate, Icons.Outlined.Translate)

    object TranslationStrings :
        Screen("translation_strings/{locale}", Icons.Filled.Translate, Icons.Outlined.Translate) {
        fun createRoute(locale: String) = "translation_strings/${android.net.Uri.encode(locale)}"
    }

    object Lockdown : Screen("lockdown", Icons.Filled.Settings, Icons.Outlined.Settings)

    object TamperProtection :
        Screen("tamper_protection", Icons.Filled.Settings, Icons.Outlined.Settings)

    object Pomodoro :
        Screen("pomodoro", Icons.Filled.Settings, Icons.Outlined.Settings)

    object PausePoint :
        Screen("pause_point", Icons.Filled.Settings, Icons.Outlined.Settings)

    object PausePointTypeSettings :
        Screen("pause_point_type/{type}", Icons.Filled.Settings, Icons.Outlined.Settings) {
        fun createRoute(type: String) = "pause_point_type/$type"
    }

    object Profile :
        Screen("profile", Icons.Filled.Person, Icons.Outlined.PersonOutline)

    object Recap :
        Screen("recap", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome)
}

/** Name under a tab in the bottom bar. */
fun Screen.tabLabel(): String = AppStringsHolder.current.t(
    when (this) {
        Screen.Home -> StringKey.General.home
        Screen.Focus -> StringKey.General.focus
        else -> StringKey.General.settings
    }
)

val navItems = listOf(
    Screen.Home,
    Screen.Focus,
    Screen.Settings
)

/** True for every screen that opens on top of the three tabs. */
fun isDeepRoute(route: String?): Boolean = route != null && navItems.none { it.route == route }
