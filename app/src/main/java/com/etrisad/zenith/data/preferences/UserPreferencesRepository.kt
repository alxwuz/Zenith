package com.etrisad.zenith.data.preferences

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.etrisad.zenith.data.model.AppCategory
import com.etrisad.zenith.admin.TamperPin
import com.etrisad.zenith.crash.SafeMode
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.etrisad.zenith.ui.theme.FontAxes
import com.etrisad.zenith.ui.theme.GSFlexSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.*

private class SafeAwarePreferencesDelegate(
    private val normalFileName: String,
    private val safeFileName: String
) {
    @Volatile
    private var normal: DataStore<Preferences>? = null

    @Volatile
    private var safe: DataStore<Preferences>? = null

    fun get(context: Context): DataStore<Preferences> {
        val useSafe = SafeMode.isEnabled(context)
        val cached = if (useSafe) safe else normal
        if (cached != null) return cached
        return synchronized(this) {
            val current = if (useSafe) safe else normal
            if (current != null) {
                current
            } else {
                val created = PreferenceDataStoreFactory.create(
                    scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
                    produceFile = {
                        context.applicationContext.preferencesDataStoreFile(
                            if (useSafe) safeFileName else normalFileName
                        )
                    }
                )
                if (useSafe) safe = created else normal = created
                created
            }
        }
    }
}

private val settingsStoreDelegate = SafeAwarePreferencesDelegate("settings", "settings_safe_mode")
private val runtimeStoreDelegate = SafeAwarePreferencesDelegate("runtime_state", "runtime_state_safe_mode")

val Context.dataStore: DataStore<Preferences> get() = settingsStoreDelegate.get(this)
val Context.runtimeDataStore: DataStore<Preferences> get() = runtimeStoreDelegate.get(this)

enum class ThemeConfig {
    FOLLOW_SYSTEM, LIGHT, DARK
}

enum class FontOption {
    SYSTEM, GOOGLE_SANS_FLEX, NUNITO
}

enum class GSFlexPreset {
    ZENITH, NEO, COMPACT, AIRY, CUSTOM
}

enum class PerformanceLevel(val labelRes: String, val descriptionRes: String) {
    MAX_RESPONSIVENESS("Max Responsiveness", "Maximum speed for gaming and time-sensitive moments."),
    RESPONSIVE("Responsive", "A snappier experience than the default profile."),
    BALANCED("Balanced", "Tuned for everyday use."),
    BATTERY_SAVER("Battery Saver", "Gentler on battery with reduced background checks."),
    MAX_BATTERY("Max Battery", "Maximum battery savings with minimal background activity."),
    CUSTOM("Custom", "Your personalized configuration.")
}

fun PerformanceLevel.isPreset() = this != PerformanceLevel.CUSTOM

data class PerformanceConfig(
    val a11yActiveDelay: Long = 120_000L,
    val a11yInactiveDelay: Long = 3_000L,
    val screenOffDelay: Long = 300_000L,
    val powerSaveDelay: Long = 300_000L,
    val usageStatsCacheMs: Long = 600_000L,
    val shieldDbWriteMs: Long = 300_000L,
    val shieldDbWriteNearMs: Long = 120_000L,
    val launcherCacheMs: Long = 3_600_000L,
    val goalReminderTick: Long = 2L,
    val dayChangeTick: Long = 2L,
    val monPowerSave: Long = 5000L,
    val monOverlayShowing: Long = 8000L,
    val monGoalNear: Long = 600L,
    val monGoalMid: Long = 1200L,
    val monGoalFar: Long = 1800L,
    val monShieldNear: Long = 600L,
    val monShieldMid: Long = 1500L,
    val monShieldFar: Long = 3000L,
    val monShieldVeryFar: Long = 5000L,
    val monDefault: Long = 1200L,
)

fun PerformanceLevel.toConfig(): PerformanceConfig = when (this) {
    PerformanceLevel.MAX_RESPONSIVENESS -> PerformanceConfig(
        a11yActiveDelay = 30_000L,
        a11yInactiveDelay = 1_000L,
        screenOffDelay = 60_000L,
        powerSaveDelay = 60_000L,
        usageStatsCacheMs = 10_000L,
        shieldDbWriteMs = 60_000L,
        shieldDbWriteNearMs = 30_000L,
        launcherCacheMs = 1_800_000L,
        goalReminderTick = 1L,
        dayChangeTick = 1L,
        monPowerSave = 2000L,
        monOverlayShowing = 3000L,
        monGoalNear = 300L,
        monGoalMid = 600L,
        monGoalFar = 600L,
        monShieldNear = 300L,
        monShieldMid = 800L,
        monShieldFar = 800L,
        monShieldVeryFar = 2500L,
        monDefault = 600L,
    )
    PerformanceLevel.RESPONSIVE -> PerformanceConfig(
        a11yActiveDelay = 60_000L,
        a11yInactiveDelay = 2_000L,
        screenOffDelay = 120_000L,
        powerSaveDelay = 120_000L,
        usageStatsCacheMs = 30_000L,
        shieldDbWriteMs = 120_000L,
        shieldDbWriteNearMs = 60_000L,
        launcherCacheMs = 3_600_000L,
        goalReminderTick = 1L,
        dayChangeTick = 1L,
        monPowerSave = 3000L,
        monOverlayShowing = 5000L,
        monGoalNear = 400L,
        monGoalMid = 800L,
        monGoalFar = 1200L,
        monShieldNear = 400L,
        monShieldMid = 1000L,
        monShieldFar = 2000L,
        monShieldVeryFar = 3000L,
        monDefault = 800L,
    )
    PerformanceLevel.BALANCED -> PerformanceConfig(
        a11yActiveDelay = 120_000L,
        a11yInactiveDelay = 5_000L,
        screenOffDelay = 600_000L,
        powerSaveDelay = 600_000L,
        usageStatsCacheMs = 900_000L,
        shieldDbWriteMs = 600_000L,
        shieldDbWriteNearMs = 300_000L,
        launcherCacheMs = 3_600_000L,
        goalReminderTick = 3L,
        dayChangeTick = 3L,
        monPowerSave = 7000L,
        monOverlayShowing = 10000L,
        monGoalNear = 1000L,
        monGoalMid = 2000L,
        monGoalFar = 3000L,
        monShieldNear = 1000L,
        monShieldMid = 2500L,
        monShieldFar = 5000L,
        monShieldVeryFar = 10000L,
        monDefault = 2000L,
    )
    PerformanceLevel.BATTERY_SAVER -> PerformanceConfig(
        a11yActiveDelay = 300_000L,
        a11yInactiveDelay = 15_000L,
        screenOffDelay = 900_000L,
        powerSaveDelay = 900_000L,
        usageStatsCacheMs = 1_800_000L,
        shieldDbWriteMs = 900_000L,
        shieldDbWriteNearMs = 450_000L,
        launcherCacheMs = 7_200_000L,
        goalReminderTick = 10L,
        dayChangeTick = 10L,
        monPowerSave = 15000L,
        monOverlayShowing = 15000L,
        monGoalNear = 2000L,
        monGoalMid = 5000L,
        monGoalFar = 10000L,
        monShieldNear = 2000L,
        monShieldMid = 5000L,
        monShieldFar = 10000L,
        monShieldVeryFar = 20000L,
        monDefault = 15000L,
    )
    PerformanceLevel.MAX_BATTERY -> PerformanceConfig(
        a11yActiveDelay = 900_000L,
        a11yInactiveDelay = 60_000L,
        screenOffDelay = 3_600_000L,
        powerSaveDelay = 3_600_000L,
        usageStatsCacheMs = 7_200_000L,
        shieldDbWriteMs = 3_600_000L,
        shieldDbWriteNearMs = 1_800_000L,
        launcherCacheMs = 28_800_000L,
        goalReminderTick = 30L,
        dayChangeTick = 30L,
        monPowerSave = 30000L,
        monOverlayShowing = 45000L,
        monGoalNear = 5000L,
        monGoalMid = 15000L,
        monGoalFar = 30000L,
        monShieldNear = 5000L,
        monShieldMid = 15000L,
        monShieldFar = 30000L,
        monShieldVeryFar = 60000L,
        monDefault = 30000L,
    )
    PerformanceLevel.CUSTOM -> PerformanceConfig()
}

enum class ForegroundNotificationStatusMode {
    DAILY_USAGE, ACTIVE_FOCUS, DEFAULT
}

enum class BlockingMode {
    WHITELIST, BLACKLIST
}

class UserPreferencesRepository(private val context: Context) {

    private object PreferencesKeys {
        val THEME_CONFIG = stringPreferencesKey("theme_config")
        val FONT_OPTION = stringPreferencesKey("font_option")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val ACCESSIBILITY_DISABLED = booleanPreferencesKey("accessibility_disabled")
        val ACCESSIBILITY_REQUIRED = booleanPreferencesKey("accessibility_required")
        val SCREEN_TIME_TARGET = intPreferencesKey("screen_time_target")
        val BLOCK_APPS_ON_TARGET_REACHED = booleanPreferencesKey("block_apps_on_target_reached")
        val EMERGENCY_RECHARGE_DURATION_MINUTES = intPreferencesKey("emergency_recharge_duration_minutes")
        val DELAY_APP_DURATION_SECONDS = intPreferencesKey("delay_app_duration_seconds")
        val WHITELISTED_PACKAGES = stringPreferencesKey("whitelisted_packages")
        val BLACKLISTED_PACKAGES = stringPreferencesKey("blacklisted_packages")
        val BLOCKING_MODE = stringPreferencesKey("blocking_mode")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val BACKUP_DIRECTORY_URI = stringPreferencesKey("backup_directory_uri")
        val BACKUP_INTERVAL_HOURS = intPreferencesKey("backup_interval_hours")
        val FLOATING_TAB_BAR_ENABLED = booleanPreferencesKey("floating_tab_bar_enabled")
        val SHARED_TRANSITIONS_ENABLED = booleanPreferencesKey("shared_transitions_enabled")
        val ANIMATION_DURATION_SCALE = floatPreferencesKey("animation_duration_scale")
        val HEADER_INFO_BUTTON_ENABLED = booleanPreferencesKey("header_info_button_enabled")
        val EXPRESSIVE_COLORS = booleanPreferencesKey("expressive_colors")
        val HERO_GRADIENT_BALLS_ENABLED = booleanPreferencesKey("hero_gradient_balls_enabled")
        val HERO_BALLS_IDLE_ANIMATION_ENABLED = booleanPreferencesKey("hero_balls_idle_animation_enabled")
        val HERO_AMBIENT_GLOW_SCALE = floatPreferencesKey("hero_ambient_glow_scale")
        val USAGE_STATS_SHOW_CATEGORIES = booleanPreferencesKey("usage_stats_show_categories")
        val TOTAL_USAGE_PILL_ENABLED = booleanPreferencesKey("total_usage_pill_enabled")
        val FOREGROUND_NOTIFICATION_STATUS_MODE = stringPreferencesKey("foreground_notification_status_mode")

        val BEDTIME_ENABLED = booleanPreferencesKey("bedtime_enabled")
        val BEDTIME_START_TIME = stringPreferencesKey("bedtime_start_time")
        val BEDTIME_END_TIME = stringPreferencesKey("bedtime_end_time")
        val BEDTIME_DAYS = stringPreferencesKey("bedtime_days")
        val BEDTIME_DND_ENABLED = booleanPreferencesKey("bedtime_dnd_enabled")
        val BEDTIME_WIND_DOWN_ENABLED = booleanPreferencesKey("bedtime_wind_down_enabled")
        val BEDTIME_NOTIFICATION_ENABLED = booleanPreferencesKey("bedtime_notification_enabled")
        val BEDTIME_WHITELISTED_PACKAGES = stringPreferencesKey("bedtime_whitelisted_packages")
        val INFO_VISITED_ROUTES = stringPreferencesKey("info_visited_routes")
        val INTERCEPT_AUDIO_FOCUS_ENABLED = booleanPreferencesKey("intercept_audio_focus_enabled")
        val PREFER_SYSTEM_USAGE_HISTORY = booleanPreferencesKey("prefer_system_usage_history")
        val ONBOARDING_STATS_COMPLETED = booleanPreferencesKey("onboarding_stats_completed")
        val ONBOARDING_UPDATE_COMPLETED = booleanPreferencesKey("onboarding_update_completed")
        val SMART_REPAIR_ON_REFRESH = booleanPreferencesKey("smart_repair_on_refresh")
        val ALLOW_REPAIR_NON_UNAVAILABLE = booleanPreferencesKey("allow_repair_non_unavailable")
        val REELS_SHIELD_ENABLED = booleanPreferencesKey("reels_shield_enabled")
        val REELS_SHIELD_DAILY_LIMIT = intPreferencesKey("reels_shield_daily_limit")
        val REELS_SHIELD_PACKAGES = stringPreferencesKey("reels_shield_packages")
        val REELS_SHIELD_TODAY_DATE = stringPreferencesKey("reels_shield_today_date")
        val REELS_SHIELD_TODAY_COUNT = intPreferencesKey("reels_shield_today_count")
        val REELS_SHIELD_TODAY_BY_APP = stringPreferencesKey("reels_shield_today_by_app")
        val REELS_SHIELD_TOTAL_COUNT = longPreferencesKey("reels_shield_total_count")
        val REELS_SHIELD_HISTORY = stringPreferencesKey("reels_shield_history")
        val REELS_SHIELD_HISTORY_BY_APP = stringPreferencesKey("reels_shield_history_by_app")
        val REELS_SHIELD_APP_LIMITS = stringPreferencesKey("reels_shield_app_limits")
        val HOME_QUICK_ACTIONS = stringPreferencesKey("home_quick_actions")
        val REFRESH_ON_OPEN_USAGE_STATS = booleanPreferencesKey("refresh_on_open_usage_stats")
        val CHECK_UPDATE_ON_START = booleanPreferencesKey("check_update_on_start")
        val LAST_SEEN_VERSION_CODE = intPreferencesKey("last_seen_version_code")
        val BATTERY_STATS_RESET_ENABLED = booleanPreferencesKey("battery_stats_reset_enabled")
        val BANKING_WARNING_DISMISSED = booleanPreferencesKey("banking_warning_dismissed")
        val INTERCEPT_WARNING_DISMISSED = booleanPreferencesKey("intercept_warning_dismissed")
        val WEEKLY_INSIGHT_ENABLED = booleanPreferencesKey("weekly_insight_enabled")
        val USAGE_GLIMPSE_ENABLED = booleanPreferencesKey("usage_glimpse_enabled")
        val WEBSITE_AUTO_TRACKING = booleanPreferencesKey("website_auto_tracking")
        val WEBSITE_BLOCKER_ENABLED = booleanPreferencesKey("website_blocker_enabled")
        val WEBSITE_BLOCKER_BLOCK_ADULT = booleanPreferencesKey("website_blocker_block_adult")
        val WEBSITE_BLOCKER_KEYWORDS = stringPreferencesKey("website_blocker_keywords")
        val LAST_BANKING_APPS_COUNT = intPreferencesKey("last_banking_apps_count")
        val ACCESSIBILITY_ACTIVE_NOTIFICATION_ENABLED = booleanPreferencesKey("accessibility_active_notification_enabled")

        val OVERLAY_PALETTE_ID = stringPreferencesKey("overlay_palette_id")
        val OVERLAY_SHEET_OPACITY = floatPreferencesKey("overlay_sheet_opacity")
        val OVERLAY_FULL_SCREEN = booleanPreferencesKey("overlay_full_screen")
        val OVERLAY_CUSTOM_HUE = floatPreferencesKey("overlay_custom_hue")

        val PERFORMANCE_LEVEL = stringPreferencesKey("performance_level")
        val PERF_A11Y_ACTIVE_DELAY = longPreferencesKey("perf_a11y_active_delay")
        val PERF_A11Y_INACTIVE_DELAY = longPreferencesKey("perf_a11y_inactive_delay")
        val PERF_SCREEN_OFF_DELAY = longPreferencesKey("perf_screen_off_delay")
        val PERF_POWER_SAVE_DELAY = longPreferencesKey("perf_power_save_delay")
        val PERF_USAGE_STATS_CACHE = longPreferencesKey("perf_usage_stats_cache")
        val PERF_SHIELD_DB_WRITE = longPreferencesKey("perf_shield_db_write")
        val PERF_SHIELD_DB_WRITE_NEAR = longPreferencesKey("perf_shield_db_write_near")
        val PERF_LAUNCHER_CACHE = longPreferencesKey("perf_launcher_cache")
        val PERF_GOAL_REMINDER_TICK = longPreferencesKey("perf_goal_reminder_tick")
        val PERF_DAY_CHANGE_TICK = longPreferencesKey("perf_day_change_tick")
        val PERF_MON_POWER_SAVE = longPreferencesKey("perf_mon_power_save")
        val PERF_MON_OVERLAY_SHOWING = longPreferencesKey("perf_mon_overlay_showing")
        val PERF_MON_GOAL_NEAR = longPreferencesKey("perf_mon_goal_near")
        val PERF_MON_GOAL_MID = longPreferencesKey("perf_mon_goal_mid")
        val PERF_MON_GOAL_FAR = longPreferencesKey("perf_mon_goal_far")
        val PERF_MON_SHIELD_NEAR = longPreferencesKey("perf_mon_shield_near")
        val PERF_MON_SHIELD_MID = longPreferencesKey("perf_mon_shield_mid")
        val PERF_MON_SHIELD_FAR = longPreferencesKey("perf_mon_shield_far")
        val PERF_MON_SHIELD_VERY_FAR = longPreferencesKey("perf_mon_shield_very_far")
        val PERF_MON_DEFAULT = longPreferencesKey("perf_mon_default")

        val DAY_START_HOUR = intPreferencesKey("day_start_hour")
        val DAY_START_MINUTE = intPreferencesKey("day_start_minute")

        val GS_FLEX_PRESET = stringPreferencesKey("gs_flex_preset")
        val GS_D_WGHT = floatPreferencesKey("gs_d_wght")
        val GS_D_WDTH = floatPreferencesKey("gs_d_wdth")
        val GS_D_OPSZ = floatPreferencesKey("gs_d_opsz")
        val GS_D_GRAD = floatPreferencesKey("gs_d_grad")
        val GS_D_SLNT = floatPreferencesKey("gs_d_slnt")
        val GS_D_ROND = floatPreferencesKey("gs_d_rond")
        val GS_H_WGHT = floatPreferencesKey("gs_h_wght")
        val GS_H_WDTH = floatPreferencesKey("gs_h_wdth")
        val GS_H_OPSZ = floatPreferencesKey("gs_h_opsz")
        val GS_H_GRAD = floatPreferencesKey("gs_h_grad")
        val GS_H_SLNT = floatPreferencesKey("gs_h_slnt")
        val GS_H_ROND = floatPreferencesKey("gs_h_rond")
        val GS_B_WGHT = floatPreferencesKey("gs_b_wght")
        val GS_B_WDTH = floatPreferencesKey("gs_b_wdth")
        val GS_B_OPSZ = floatPreferencesKey("gs_b_opsz")
        val GS_B_GRAD = floatPreferencesKey("gs_b_grad")
        val GS_B_SLNT = floatPreferencesKey("gs_b_slnt")
        val GS_B_ROND = floatPreferencesKey("gs_b_rond")

        val DISABLE_TRACKING_AT_UNUSED_HOURS = booleanPreferencesKey("disable_tracking_at_unused_hours")
        val DISABLE_TRACKING_START_HOUR = intPreferencesKey("disable_tracking_start_hour")
        val DISABLE_TRACKING_END_HOUR = intPreferencesKey("disable_tracking_end_hour")
        val EXCLUDED_FROM_TRACKING_PACKAGES = stringPreferencesKey("excluded_from_tracking_packages")
        val PRIVATE_PACKAGES = stringPreferencesKey("private_packages")
        val APP_CATEGORIES = stringPreferencesKey("app_categories")
        val CUSTOM_CATEGORIES = stringPreferencesKey("custom_categories")
        val DEFAULT_CATEGORY_OVERRIDES = stringPreferencesKey("default_category_overrides")
        val ACCESSIBILITY_LIMITED_MODE = booleanPreferencesKey("accessibility_limited_mode")
        val NOTIFICATION_INTERCEPTION_ENABLED = booleanPreferencesKey("notification_interception_enabled")
        val NOTIFICATION_EXCLUDED_PACKAGES = stringPreferencesKey("notification_excluded_packages")
        val STORE_INTERCEPTED_NOTIFICATION_CONTENT = booleanPreferencesKey("store_intercepted_notification_content")


        val LOCKDOWN_ENABLED = booleanPreferencesKey("lockdown_enabled")
        val LOCKDOWN_START_TIME = stringPreferencesKey("lockdown_start_time")
        val LOCKDOWN_END_TIME = stringPreferencesKey("lockdown_end_time")
        val LOCKDOWN_DAYS = stringPreferencesKey("lockdown_days")

        val TAMPER_PROTECTION_ENABLED = booleanPreferencesKey("tamper_protection_enabled")
        val TAMPER_LOCK_TO_LOCKDOWN = booleanPreferencesKey("tamper_lock_to_lockdown")
        val TAMPER_PIN_SALT = stringPreferencesKey("tamper_pin_salt")
        val TAMPER_PIN_HASH = stringPreferencesKey("tamper_pin_hash")

        val POMODORO_ENABLED = booleanPreferencesKey("pomodoro_enabled")
        val POMODORO_ALLOWED_PACKAGES = stringPreferencesKey("pomodoro_allowed_packages")
        val POMODORO_BREAK_DURATION_MINUTES = intPreferencesKey("pomodoro_break_duration_minutes")
        val POMODORO_BLOCK_ALLOWED_APPS = booleanPreferencesKey("pomodoro_block_allowed_apps")
        val POMODORO_SESSION_DURATION_MINUTES = intPreferencesKey("pomodoro_session_duration_minutes")
        val POMODORO_MAX_ALLOWED_APPS = intPreferencesKey("pomodoro_max_allowed_apps")
        val POMODORO_PAUSEABLE = booleanPreferencesKey("pomodoro_pauseable")
        val POMODORO_LONG_BREAK_DURATION_MINUTES = intPreferencesKey("pomodoro_long_break_duration_minutes")
        val POMODORO_SESSION_COUNT = intPreferencesKey("pomodoro_session_count")
        val POMODORO_SESSIONS_BEFORE_LONG_BREAK = intPreferencesKey("pomodoro_sessions_before_long_break")
        val POMODORO_PRESETS = stringPreferencesKey("pomodoro_presets")
        val POMODORO_RELAXED_MODE = booleanPreferencesKey("pomodoro_relaxed_mode")
        val POMODORO_STRICT_LOCK_MODE = booleanPreferencesKey("pomodoro_strict_lock_mode")

        val PAUSE_POINT_ENABLED = booleanPreferencesKey("pause_point_enabled")
    }

    private object RuntimeKeys {
        val LAST_RESET_DATE = stringPreferencesKey("last_reset_date")
        val LAST_DAY_CHECK_DATE = stringPreferencesKey("last_streak_check_date")
        val LAST_BACKUP_TIMESTAMP = longPreferencesKey("last_backup_timestamp")
        val LAST_KNOWN_DAILY_USAGE = longPreferencesKey("last_known_daily_usage")
        val LAST_KNOWN_DAILY_USAGE_DATE = stringPreferencesKey("last_known_daily_usage_date")
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")
        val WHITELIST_INITIALIZED = booleanPreferencesKey("whitelist_initialized")
        val SHORTS_SCREEN_TIME_MS = longPreferencesKey("shorts_screen_time_ms")
        val LAST_CHARGE_TIMESTAMP = longPreferencesKey("last_charge_timestamp")
        val MANUAL_RESET_TIMESTAMPS = stringPreferencesKey("manual_reset_timestamps")
        val LAST_WEEKLY_RESET_DATE = longPreferencesKey("last_weekly_reset_date")
        val DISMISSED_UNINSTALLED_APPS = stringPreferencesKey("dismissed_uninstalled_apps")
        val POMODORO_SESSION_END_TIMESTAMP = longPreferencesKey("pomodoro_session_end_timestamp")
        val POMODORO_BREAK_END_TIMESTAMP = longPreferencesKey("pomodoro_break_end_timestamp")
        val POMODORO_NEXT_BREAK_ALLOWED_TIMESTAMP = longPreferencesKey("pomodoro_next_break_allowed_timestamp")
        val POMODORO_CURRENT_SESSION_NUMBER = intPreferencesKey("pomodoro_current_session_number")
    }

    private val repoScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO
    )

    val userPreferencesFlow: Flow<UserPreferences> = combine(
        context.dataStore.data.catch { exception -> if (exception is IOException) emit(emptyPreferences()) else throw exception },
        context.runtimeDataStore.data.catch { exception -> if (exception is IOException) emit(emptyPreferences()) else throw exception }
    ) { settings, runtime ->
        UserPreferences(
            themeConfig = ThemeConfig.valueOf(settings[PreferencesKeys.THEME_CONFIG] ?: ThemeConfig.FOLLOW_SYSTEM.name),
            fontOption = FontOption.valueOf(settings[PreferencesKeys.FONT_OPTION] ?: FontOption.GOOGLE_SANS_FLEX.name),
            dynamicColor = settings[PreferencesKeys.DYNAMIC_COLOR] ?: true,
            accessibilityDisabled = settings[PreferencesKeys.ACCESSIBILITY_DISABLED] ?: false,
            accessibilityRequired = settings[PreferencesKeys.ACCESSIBILITY_REQUIRED] ?: false,
            screenTimeTargetMinutes = settings[PreferencesKeys.SCREEN_TIME_TARGET] ?: 0,
            blockAppsOnTargetReached = settings[PreferencesKeys.BLOCK_APPS_ON_TARGET_REACHED] ?: false,
            emergencyRechargeDurationMinutes = settings[PreferencesKeys.EMERGENCY_RECHARGE_DURATION_MINUTES] ?: 60,
            delayAppDurationSeconds = settings[PreferencesKeys.DELAY_APP_DURATION_SECONDS] ?: 30,
            whitelistedPackages = settings[PreferencesKeys.WHITELISTED_PACKAGES]?.split(",")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet(),
            blacklistedPackages = settings[PreferencesKeys.BLACKLISTED_PACKAGES]?.split(",")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet(),
            blockingMode = settings[PreferencesKeys.BLOCKING_MODE]
                ?.let { runCatching { BlockingMode.valueOf(it) }.getOrNull() }
                ?: BlockingMode.WHITELIST,
            excludedFromTrackingPackages = settings[PreferencesKeys.EXCLUDED_FROM_TRACKING_PACKAGES]?.split(",")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet(),
            privatePackages = settings[PreferencesKeys.PRIVATE_PACKAGES]?.split(",")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet(),
            appCategories = parseAppCategories(settings[PreferencesKeys.APP_CATEGORIES]),
            customCategories = parseCustomCategories(settings[PreferencesKeys.CUSTOM_CATEGORIES]),
            defaultCategoryOverrides = parseDefaultCategoryOverrides(settings[PreferencesKeys.DEFAULT_CATEGORY_OVERRIDES]),
            accessibilityLimitedMode = settings[PreferencesKeys.ACCESSIBILITY_LIMITED_MODE] ?: false,
            notificationInterceptionEnabled = settings[PreferencesKeys.NOTIFICATION_INTERCEPTION_ENABLED] ?: true,
            notificationExcludedPackages = settings[PreferencesKeys.NOTIFICATION_EXCLUDED_PACKAGES]?.split(",")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet(),
            storeInterceptedNotificationContent = settings[PreferencesKeys.STORE_INTERCEPTED_NOTIFICATION_CONTENT] ?: true,
            lastResetDate = runtime[RuntimeKeys.LAST_RESET_DATE] ?: "",
            lastWeeklyResetDate = runtime[RuntimeKeys.LAST_WEEKLY_RESET_DATE] ?: 0L,
            lastDayCheckDate = runtime[RuntimeKeys.LAST_DAY_CHECK_DATE] ?: "",
            autoBackupEnabled = settings[PreferencesKeys.AUTO_BACKUP_ENABLED] ?: false,
            backupDirectoryUri = settings[PreferencesKeys.BACKUP_DIRECTORY_URI] ?: "",
            backupIntervalHours = settings[PreferencesKeys.BACKUP_INTERVAL_HOURS] ?: 3,
            lastBackupTimestamp = runtime[RuntimeKeys.LAST_BACKUP_TIMESTAMP] ?: 0L,
            floatingTabBarEnabled = settings[PreferencesKeys.FLOATING_TAB_BAR_ENABLED] ?: false,
            sharedTransitionsEnabled = settings[PreferencesKeys.SHARED_TRANSITIONS_ENABLED] ?: true,
            animationDurationScale = (settings[PreferencesKeys.ANIMATION_DURATION_SCALE] ?: 1.0f).coerceIn(0.5f, 2.0f),
            headerInfoButtonEnabled = settings[PreferencesKeys.HEADER_INFO_BUTTON_ENABLED] ?: true,
            expressiveColors = settings[PreferencesKeys.EXPRESSIVE_COLORS] ?: false,
            heroGradientBallsEnabled = settings[PreferencesKeys.HERO_GRADIENT_BALLS_ENABLED] ?: false,
            heroBallsIdleAnimationEnabled = settings[PreferencesKeys.HERO_BALLS_IDLE_ANIMATION_ENABLED] ?: true,
            heroAmbientGlowScale = settings[PreferencesKeys.HERO_AMBIENT_GLOW_SCALE] ?: 1.4f,
            usageStatsShowCategories = settings[PreferencesKeys.USAGE_STATS_SHOW_CATEGORIES] ?: false,
            totalUsagePillEnabled = settings[PreferencesKeys.TOTAL_USAGE_PILL_ENABLED] ?: false,
            foregroundNotificationStatusMode = settings[PreferencesKeys.FOREGROUND_NOTIFICATION_STATUS_MODE]
                ?.let { runCatching { ForegroundNotificationStatusMode.valueOf(it) }.getOrNull() }
                ?: ForegroundNotificationStatusMode.DEFAULT,
            lastKnownDailyUsage = runtime[RuntimeKeys.LAST_KNOWN_DAILY_USAGE] ?: 0L,
            lastKnownDailyUsageDate = runtime[RuntimeKeys.LAST_KNOWN_DAILY_USAGE_DATE] ?: "",
            bedtimeEnabled = settings[PreferencesKeys.BEDTIME_ENABLED] ?: false,
            bedtimeStartTime = settings[PreferencesKeys.BEDTIME_START_TIME] ?: "22:00",
            bedtimeEndTime = settings[PreferencesKeys.BEDTIME_END_TIME] ?: "07:00",
            bedtimeDays = settings[PreferencesKeys.BEDTIME_DAYS]?.split(",")?.filter { it.isNotEmpty() }?.map { it.toInt() }?.toSet() ?: setOf(1, 2, 3, 4, 5, 6, 7),
            bedtimeDndEnabled = settings[PreferencesKeys.BEDTIME_DND_ENABLED] ?: false,
            bedtimeWindDownEnabled = settings[PreferencesKeys.BEDTIME_WIND_DOWN_ENABLED] ?: false,
            bedtimeNotificationEnabled = settings[PreferencesKeys.BEDTIME_NOTIFICATION_ENABLED] ?: true,
            bedtimeWhitelistedPackages = settings[PreferencesKeys.BEDTIME_WHITELISTED_PACKAGES]?.split(",")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet(),
            infoVisitedRoutes = settings[PreferencesKeys.INFO_VISITED_ROUTES]
                ?.split(",")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet(),
            interceptAudioFocusEnabled = settings[PreferencesKeys.INTERCEPT_AUDIO_FOCUS_ENABLED] ?: true,
            lastSyncTimestamp = runtime[RuntimeKeys.LAST_SYNC_TIMESTAMP] ?: 0L,
            preferSystemUsageHistory = settings[PreferencesKeys.PREFER_SYSTEM_USAGE_HISTORY] ?: true,
            onboardingStatsCompleted = settings[PreferencesKeys.ONBOARDING_STATS_COMPLETED] ?: false,
            onboardingUpdateCompleted = settings[PreferencesKeys.ONBOARDING_UPDATE_COMPLETED] ?: false,
            whitelistInitialized = runtime[RuntimeKeys.WHITELIST_INITIALIZED] ?: false,
            smartRepairOnRefresh = settings[PreferencesKeys.SMART_REPAIR_ON_REFRESH] ?: false,
            allowRepairNonUnavailable = settings[PreferencesKeys.ALLOW_REPAIR_NON_UNAVAILABLE] ?: false,
            shortsScreenTimeMs = runtime[RuntimeKeys.SHORTS_SCREEN_TIME_MS] ?: 0L,
            reelsShieldEnabled = settings[PreferencesKeys.REELS_SHIELD_ENABLED] ?: false,
            reelsShieldDailyLimit = settings[PreferencesKeys.REELS_SHIELD_DAILY_LIMIT] ?: ReelsShieldDefaults.DAILY_LIMIT,
            reelsShieldPackages = settings[PreferencesKeys.REELS_SHIELD_PACKAGES]
                ?.split(",")
                ?.filter { it in ReelsShieldDefaults.SUPPORTED_PACKAGES }
                ?.toSet()
                ?: ReelsShieldDefaults.PACKAGES,
            reelsShieldTodayDate = settings[PreferencesKeys.REELS_SHIELD_TODAY_DATE] ?: "",
            reelsShieldTodayCount = settings[PreferencesKeys.REELS_SHIELD_TODAY_COUNT] ?: 0,
            reelsShieldTodayByApp = settings[PreferencesKeys.REELS_SHIELD_TODAY_BY_APP]?.let { parseCountMap(it) } ?: emptyMap(),
            reelsShieldTotalCount = settings[PreferencesKeys.REELS_SHIELD_TOTAL_COUNT] ?: 0L,
            reelsShieldHistory = settings[PreferencesKeys.REELS_SHIELD_HISTORY]?.let { parseCountMap(it) } ?: emptyMap(),
            reelsShieldHistoryByApp = settings[PreferencesKeys.REELS_SHIELD_HISTORY_BY_APP]
                ?.let { parseHistoryByAppMap(it) }
                ?: emptyMap(),
            reelsShieldAppLimits = settings[PreferencesKeys.REELS_SHIELD_APP_LIMITS]
                ?.let { parseCountMap(it) }
                ?.filterKeys { it in ReelsShieldDefaults.SUPPORTED_PACKAGES }
                ?.filterValues { it > 0 }
                ?: emptyMap(),
            homeQuickActions = settings[PreferencesKeys.HOME_QUICK_ACTIONS]
                ?.split(",")
                ?.filter { it in HomeQuickActionsDefaults.ALL_IDS }
                ?.distinct()
                ?.take(HomeQuickActionsDefaults.MAX)
                ?.takeIf { it.size >= HomeQuickActionsDefaults.MIN }
                ?: HomeQuickActionsDefaults.DEFAULT_ORDER,
            refreshOnOpenUsageStats = settings[PreferencesKeys.REFRESH_ON_OPEN_USAGE_STATS] ?: false,
            checkUpdateOnStart = settings[PreferencesKeys.CHECK_UPDATE_ON_START] ?: false,
            lastSeenVersionCode = settings[PreferencesKeys.LAST_SEEN_VERSION_CODE] ?: 0,
            batteryStatsResetEnabled = settings[PreferencesKeys.BATTERY_STATS_RESET_ENABLED] ?: false,
            bankingWarningDismissed = settings[PreferencesKeys.BANKING_WARNING_DISMISSED] ?: false,
            interceptWarningDismissed = settings[PreferencesKeys.INTERCEPT_WARNING_DISMISSED] ?: false,
            weeklyInsightEnabled = settings[PreferencesKeys.WEEKLY_INSIGHT_ENABLED] ?: true,
            dayStartHour = settings[PreferencesKeys.DAY_START_HOUR] ?: 0,
            dayStartMinute = settings[PreferencesKeys.DAY_START_MINUTE] ?: 0,
            usageGlimpseEnabled = settings[PreferencesKeys.USAGE_GLIMPSE_ENABLED] ?: false,
            websiteAutoTrackingEnabled = settings[PreferencesKeys.WEBSITE_AUTO_TRACKING] ?: false,
            websiteBlockerEnabled = settings[PreferencesKeys.WEBSITE_BLOCKER_ENABLED] ?: false,
            websiteBlockerBlockAdult = settings[PreferencesKeys.WEBSITE_BLOCKER_BLOCK_ADULT] ?: true,
            websiteBlockerKeywords = settings[PreferencesKeys.WEBSITE_BLOCKER_KEYWORDS]
                ?.let { parseKeywordList(it) }
                ?: emptyList(),
            lastBankingAppsCount = settings[PreferencesKeys.LAST_BANKING_APPS_COUNT] ?: -1,
            accessibilityActiveNotificationEnabled = settings[PreferencesKeys.ACCESSIBILITY_ACTIVE_NOTIFICATION_ENABLED] ?: true,
            performanceLevel = PerformanceLevel.valueOf(settings[PreferencesKeys.PERFORMANCE_LEVEL] ?: PerformanceLevel.BALANCED.name),
            performanceConfig = PerformanceConfig(
                a11yActiveDelay = settings[PreferencesKeys.PERF_A11Y_ACTIVE_DELAY] ?: PerformanceConfig().a11yActiveDelay,
                a11yInactiveDelay = settings[PreferencesKeys.PERF_A11Y_INACTIVE_DELAY] ?: PerformanceConfig().a11yInactiveDelay,
                screenOffDelay = settings[PreferencesKeys.PERF_SCREEN_OFF_DELAY] ?: PerformanceConfig().screenOffDelay,
                powerSaveDelay = settings[PreferencesKeys.PERF_POWER_SAVE_DELAY] ?: PerformanceConfig().powerSaveDelay,
                usageStatsCacheMs = settings[PreferencesKeys.PERF_USAGE_STATS_CACHE] ?: PerformanceConfig().usageStatsCacheMs,
                shieldDbWriteMs = settings[PreferencesKeys.PERF_SHIELD_DB_WRITE] ?: PerformanceConfig().shieldDbWriteMs,
                shieldDbWriteNearMs = settings[PreferencesKeys.PERF_SHIELD_DB_WRITE_NEAR] ?: PerformanceConfig().shieldDbWriteNearMs,
                launcherCacheMs = settings[PreferencesKeys.PERF_LAUNCHER_CACHE] ?: PerformanceConfig().launcherCacheMs,
                goalReminderTick = settings[PreferencesKeys.PERF_GOAL_REMINDER_TICK] ?: PerformanceConfig().goalReminderTick,
                dayChangeTick = settings[PreferencesKeys.PERF_DAY_CHANGE_TICK] ?: PerformanceConfig().dayChangeTick,
                monPowerSave = settings[PreferencesKeys.PERF_MON_POWER_SAVE] ?: PerformanceConfig().monPowerSave,
                monOverlayShowing = settings[PreferencesKeys.PERF_MON_OVERLAY_SHOWING] ?: PerformanceConfig().monOverlayShowing,
                monGoalNear = settings[PreferencesKeys.PERF_MON_GOAL_NEAR] ?: PerformanceConfig().monGoalNear,
                monGoalMid = settings[PreferencesKeys.PERF_MON_GOAL_MID] ?: PerformanceConfig().monGoalMid,
                monGoalFar = settings[PreferencesKeys.PERF_MON_GOAL_FAR] ?: PerformanceConfig().monGoalFar,
                monShieldNear = settings[PreferencesKeys.PERF_MON_SHIELD_NEAR] ?: PerformanceConfig().monShieldNear,
                monShieldMid = settings[PreferencesKeys.PERF_MON_SHIELD_MID] ?: PerformanceConfig().monShieldMid,
                monShieldFar = settings[PreferencesKeys.PERF_MON_SHIELD_FAR] ?: PerformanceConfig().monShieldFar,
                monShieldVeryFar = settings[PreferencesKeys.PERF_MON_SHIELD_VERY_FAR] ?: PerformanceConfig().monShieldVeryFar,
                monDefault = settings[PreferencesKeys.PERF_MON_DEFAULT] ?: PerformanceConfig().monDefault,
            ),
            lastChargeTimestamp = runtime[RuntimeKeys.LAST_CHARGE_TIMESTAMP] ?: 0L,
            manualResetTimestamps = runtime[RuntimeKeys.MANUAL_RESET_TIMESTAMPS]?.split(",")
                ?.filter { it.contains(":") }
                ?.associate { 
                    val parts = it.split(":")
                    parts[0] to (parts[1].toLongOrNull() ?: 0L)
                } ?: emptyMap(),
            gsFlexSettings = GSFlexSettings(
                preset = GSFlexPreset.valueOf(settings[PreferencesKeys.GS_FLEX_PRESET] ?: GSFlexPreset.ZENITH.name),
                display = FontAxes(
                    weight = settings[PreferencesKeys.GS_D_WGHT] ?: 400f,
                    width = settings[PreferencesKeys.GS_D_WDTH] ?: 100f,
                    opsz = settings[PreferencesKeys.GS_D_OPSZ] ?: 72f,
                    grade = settings[PreferencesKeys.GS_D_GRAD] ?: 0f,
                    slant = settings[PreferencesKeys.GS_D_SLNT] ?: 0f,
                    roundness = settings[PreferencesKeys.GS_D_ROND] ?: 0f
                ),
                headline = FontAxes(
                    weight = settings[PreferencesKeys.GS_H_WGHT] ?: 400f,
                    width = settings[PreferencesKeys.GS_H_WDTH] ?: 100f,
                    opsz = settings[PreferencesKeys.GS_H_OPSZ] ?: 32f,
                    grade = settings[PreferencesKeys.GS_H_GRAD] ?: 0f,
                    slant = settings[PreferencesKeys.GS_H_SLNT] ?: 0f,
                    roundness = settings[PreferencesKeys.GS_H_ROND] ?: 0f
                ),
                body = FontAxes(
                    weight = settings[PreferencesKeys.GS_B_WGHT] ?: 400f,
                    width = settings[PreferencesKeys.GS_B_WDTH] ?: 100f,
                    opsz = settings[PreferencesKeys.GS_B_OPSZ] ?: 16f,
                    grade = settings[PreferencesKeys.GS_B_GRAD] ?: 0f,
                    slant = settings[PreferencesKeys.GS_B_SLNT] ?: 0f,
                    roundness = settings[PreferencesKeys.GS_B_ROND] ?: 0f
                ),
            ),
            overlayPaletteId = settings[PreferencesKeys.OVERLAY_PALETTE_ID] ?: "dynamic",
            overlaySheetOpacity = settings[PreferencesKeys.OVERLAY_SHEET_OPACITY] ?: 1f,
            overlayFullScreen = settings[PreferencesKeys.OVERLAY_FULL_SCREEN] ?: false,
            overlayCustomHue = settings[PreferencesKeys.OVERLAY_CUSTOM_HUE] ?: 270f,
            disableTrackingAtUnusedHours = settings[PreferencesKeys.DISABLE_TRACKING_AT_UNUSED_HOURS] ?: false,
            disableTrackingStartHour = settings[PreferencesKeys.DISABLE_TRACKING_START_HOUR] ?: 2,
            disableTrackingEndHour = settings[PreferencesKeys.DISABLE_TRACKING_END_HOUR] ?: 4,
            lockdownEnabled = settings[PreferencesKeys.LOCKDOWN_ENABLED] ?: false,
            lockdownStartTime = settings[PreferencesKeys.LOCKDOWN_START_TIME] ?: "22:00",
            lockdownEndTime = settings[PreferencesKeys.LOCKDOWN_END_TIME] ?: "07:00",
            lockdownDays = settings[PreferencesKeys.LOCKDOWN_DAYS]?.split(",")?.filter { it.isNotEmpty() }?.map { it.toInt() }?.toSet() ?: setOf(1, 2, 3, 4, 5, 6, 7),
            tamperProtectionEnabled = settings[PreferencesKeys.TAMPER_PROTECTION_ENABLED] ?: false,
            tamperLockToLockdown = settings[PreferencesKeys.TAMPER_LOCK_TO_LOCKDOWN] ?: true,
            dismissedUninstalledApps = runtime[RuntimeKeys.DISMISSED_UNINSTALLED_APPS]
                ?.split(",")
                ?.filter { it.isNotEmpty() }
                ?.associate { entry ->
                    val parts = entry.split(":")
                    parts[0] to parts.getOrElse(1) { "" }
                } ?: emptyMap(),
            pomodoroEnabled = settings[PreferencesKeys.POMODORO_ENABLED] ?: false,
            pomodoroAllowedPackages = settings[PreferencesKeys.POMODORO_ALLOWED_PACKAGES]?.split(",")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet(),
            pomodoroBreakDurationMinutes = settings[PreferencesKeys.POMODORO_BREAK_DURATION_MINUTES] ?: 5,
            pomodoroBlockAllowedApps = settings[PreferencesKeys.POMODORO_BLOCK_ALLOWED_APPS] ?: true,
            pomodoroSessionDurationMinutes = settings[PreferencesKeys.POMODORO_SESSION_DURATION_MINUTES] ?: 25,
            pomodoroMaxAllowedApps = settings[PreferencesKeys.POMODORO_MAX_ALLOWED_APPS] ?: 7,
            pomodoroPauseable = settings[PreferencesKeys.POMODORO_PAUSEABLE] ?: true,
            pomodoroLongBreakDurationMinutes = settings[PreferencesKeys.POMODORO_LONG_BREAK_DURATION_MINUTES] ?: 15,
            pomodoroSessionCount = settings[PreferencesKeys.POMODORO_SESSION_COUNT] ?: 4,
            pomodoroSessionsBeforeLongBreak = settings[PreferencesKeys.POMODORO_SESSIONS_BEFORE_LONG_BREAK] ?: 4,
            pomodoroCurrentSessionNumber = runtime[RuntimeKeys.POMODORO_CURRENT_SESSION_NUMBER] ?: 1,
            pomodoroPresets = settings[PreferencesKeys.POMODORO_PRESETS] ?: "{}",
            pomodoroRelaxedMode = settings[PreferencesKeys.POMODORO_RELAXED_MODE] ?: false,
            pomodoroStrictLockMode = settings[PreferencesKeys.POMODORO_STRICT_LOCK_MODE] ?: false,
            pomodoroSessionEndTimestamp = runtime[RuntimeKeys.POMODORO_SESSION_END_TIMESTAMP] ?: 0L,
            pomodoroBreakEndTimestamp = runtime[RuntimeKeys.POMODORO_BREAK_END_TIMESTAMP] ?: 0L,
            pomodoroNextBreakAllowedTimestamp = runtime[RuntimeKeys.POMODORO_NEXT_BREAK_ALLOWED_TIMESTAMP] ?: 0L,
        )
    }
        .distinctUntilChanged()
        .shareIn(
            scope = repoScope,
            started = kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(15_000L),
            replay = 1
        )
    data class AppearancePrefs(
        val themeConfig: ThemeConfig = ThemeConfig.FOLLOW_SYSTEM,
        val dynamicColor: Boolean = true,
        val fontOption: FontOption = FontOption.GOOGLE_SANS_FLEX,
        val expressiveColors: Boolean = false,
        val heroGradientBallsEnabled: Boolean = false,
        val heroBallsIdleAnimationEnabled: Boolean = true,
        val heroAmbientGlowScale: Float = 1.4f,
        val gsFlexSettings: GSFlexSettings = GSFlexSettings()
    )

    val appearanceFlow: Flow<AppearancePrefs> = userPreferencesFlow.map {
        AppearancePrefs(
            themeConfig = it.themeConfig,
            dynamicColor = it.dynamicColor,
            fontOption = it.fontOption,
            expressiveColors = it.expressiveColors,
            heroGradientBallsEnabled = it.heroGradientBallsEnabled,
            heroBallsIdleAnimationEnabled = it.heroBallsIdleAnimationEnabled,
            heroAmbientGlowScale = it.heroAmbientGlowScale,
            gsFlexSettings = it.gsFlexSettings
        )
    }.distinctUntilChanged()

    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val stringListAdapter: com.squareup.moshi.JsonAdapter<List<String>> by lazy {
        moshi.adapter(com.squareup.moshi.Types.newParameterizedType(List::class.java, String::class.java))
    }

    fun parseStringList(json: String?): List<String> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            stringListAdapter.fromJson(json) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeStringList(values: List<String>): String {
        return try {
            stringListAdapter.toJson(values)
        } catch (_: Exception) {
            "[]"
        }
    }

    suspend fun addInfoVisitedRoute(route: String) {
        if (route.isBlank()) return
        context.dataStore.edit { preferences ->
            val current = preferences[PreferencesKeys.INFO_VISITED_ROUTES]
                ?.split(",")?.filter { it.isNotEmpty() }?.toMutableSet() ?: mutableSetOf()
            if (current.add(route)) {
                preferences[PreferencesKeys.INFO_VISITED_ROUTES] = current.joinToString(",")
            }
        }
    }

    suspend fun setThemeConfig(themeConfig: ThemeConfig) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.THEME_CONFIG] = themeConfig.name }
    }

    suspend fun setFontOption(fontOption: FontOption) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.FONT_OPTION] = fontOption.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setAccessibilityDisabled(disabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.ACCESSIBILITY_DISABLED] = disabled }
    }

    suspend fun setAccessibilityRequired(required: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.ACCESSIBILITY_REQUIRED] = required }
    }

    suspend fun setScreenTimeTarget(minutes: Int) {
        val currentTarget = context.dataStore.data.first()[PreferencesKeys.SCREEN_TIME_TARGET] ?: 0
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.SCREEN_TIME_TARGET] = minutes
        }
        if (minutes > currentTarget && currentTarget > 0) {
            context.runtimeDataStore.edit { preferences ->
            }
        }
    }

    suspend fun setBlockAppsOnTargetReached(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.BLOCK_APPS_ON_TARGET_REACHED] = enabled
        }
    }

    suspend fun setEmergencyRechargeDuration(minutes: Int) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.EMERGENCY_RECHARGE_DURATION_MINUTES] = minutes }
    }

    suspend fun setDelayAppDuration(seconds: Int) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.DELAY_APP_DURATION_SECONDS] = seconds }
    }

    suspend fun setWhitelistedPackages(packages: Set<String>) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.WHITELISTED_PACKAGES] = packages.joinToString(",") }
    }

    suspend fun setBlacklistedPackages(packages: Set<String>) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BLACKLISTED_PACKAGES] = packages.joinToString(",") }
    }

    suspend fun setBlockingMode(mode: BlockingMode) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BLOCKING_MODE] = mode.name }
    }

    suspend fun setAppExclusions(privatePackages: Set<String>, usageOnlyPackages: Set<String>) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.PRIVATE_PACKAGES] = privatePackages.joinToString(",")
            preferences[PreferencesKeys.EXCLUDED_FROM_TRACKING_PACKAGES] = usageOnlyPackages.joinToString(",")
        }
    }

    suspend fun setAppCategories(categories: Map<String, String>) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.APP_CATEGORIES] = categories
                .filterValues { it != AppCategory.UNCATEGORIZED.id }
                .entries
                .sortedBy { it.key }
                .joinToString(";") { "${it.key}=${it.value}" }
        }
    }

    suspend fun setAppCategory(packageName: String, category: AppCategory) {
        val current = userPreferencesFlow.first().appCategories
        val updated = if (category == AppCategory.UNCATEGORIZED) {
            current - packageName
        } else {
            current + (packageName to category.id)
        }
        setAppCategories(updated)
    }

    suspend fun addCustomCategory(label: String, description: String = "Your custom category", iconKey: String, colorArgb: Int): AppCategory {
        val category = AppCategory(
            id = "custom_${System.currentTimeMillis()}",
            label = label.trim(),
            description = description.trim().ifEmpty { "Your custom category" },
            iconKey = iconKey,
            colorArgb = colorArgb,
            isCustom = true
        )
        context.dataStore.edit { preferences ->
            val current = parseCustomCategories(preferences[PreferencesKeys.CUSTOM_CATEGORIES])
            preferences[PreferencesKeys.CUSTOM_CATEGORIES] = encodeCustomCategories(current + category)
        }
        return category
    }

    suspend fun updateCustomCategory(categoryId: String, label: String, description: String, iconKey: String, colorArgb: Int) {
        context.dataStore.edit { preferences ->
            val current = parseCustomCategories(preferences[PreferencesKeys.CUSTOM_CATEGORIES])
            val updated = current.map {
                if (it.id == categoryId) {
                    it.copy(label = label, description = description, iconKey = iconKey, colorArgb = colorArgb)
                } else {
                    it
                }
            }
            preferences[PreferencesKeys.CUSTOM_CATEGORIES] = encodeCustomCategories(updated)
        }
    }

    suspend fun updateDefaultCategory(categoryId: String, label: String, description: String, iconKey: String, colorArgb: Int) {
        val base = AppCategory.assignable.firstOrNull { it.id == categoryId } ?: return
        context.dataStore.edit { preferences ->
            val current = parseDefaultCategoryOverrides(preferences[PreferencesKeys.DEFAULT_CATEGORY_OVERRIDES])
            val updated = base.copy(
                label = label.trim().ifEmpty { base.label },
                description = description.trim(),
                iconKey = iconKey,
                colorArgb = colorArgb
            )
            preferences[PreferencesKeys.DEFAULT_CATEGORY_OVERRIDES] =
                encodeDefaultCategoryOverrides(current + (categoryId to updated))
        }
    }

    suspend fun resetDefaultCategory(categoryId: String) {
        context.dataStore.edit { preferences ->
            val current = parseDefaultCategoryOverrides(preferences[PreferencesKeys.DEFAULT_CATEGORY_OVERRIDES])
            if (current.containsKey(categoryId)) {
                preferences[PreferencesKeys.DEFAULT_CATEGORY_OVERRIDES] =
                    encodeDefaultCategoryOverrides(current - categoryId)
            }
        }
    }

    suspend fun deleteCustomCategory(categoryId: String) {
        context.dataStore.edit { preferences ->
            val current = parseCustomCategories(preferences[PreferencesKeys.CUSTOM_CATEGORIES])
            val updated = current.filterNot { it.id == categoryId }
            preferences[PreferencesKeys.CUSTOM_CATEGORIES] = encodeCustomCategories(updated)
        }
        val assignments = userPreferencesFlow.first().appCategories
        val cleaned = assignments.filterValues { it != categoryId }
        if (cleaned.size != assignments.size) {
            setAppCategories(cleaned)
        }
    }

    suspend fun setAccessibilityLimitedMode(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.ACCESSIBILITY_LIMITED_MODE] = enabled }
    }

    suspend fun setNotificationInterceptionEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.NOTIFICATION_INTERCEPTION_ENABLED] = enabled }
    }

    suspend fun setNotificationExcludedPackages(packages: Set<String>) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.NOTIFICATION_EXCLUDED_PACKAGES] = packages.joinToString(",") }
    }

    suspend fun setStoreInterceptedNotificationContent(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.STORE_INTERCEPTED_NOTIFICATION_CONTENT] = enabled }
    }

    suspend fun setDayStartTime(hour: Int, minute: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.DAY_START_HOUR] = hour
            preferences[PreferencesKeys.DAY_START_MINUTE] = minute
        }
    }

    suspend fun setUsageGlimpseEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.USAGE_GLIMPSE_ENABLED] = enabled }
    }

    suspend fun setWebsiteAutoTrackingEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.WEBSITE_AUTO_TRACKING] = enabled }
    }

    suspend fun setWebsiteBlockerEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.WEBSITE_BLOCKER_ENABLED] = enabled }
    }

    suspend fun setWebsiteBlockerBlockAdult(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.WEBSITE_BLOCKER_BLOCK_ADULT] = enabled }
    }

    suspend fun setWebsiteBlockerKeywords(keywords: List<String>) {
        val cleaned = keywords
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.WEBSITE_BLOCKER_KEYWORDS] = cleaned.joinToString("\n")
        }
    }

    suspend fun setDismissedUninstalledApp(packageName: String, date: String) {
        context.runtimeDataStore.edit { preferences ->
            val current = preferences[RuntimeKeys.DISMISSED_UNINSTALLED_APPS] ?: ""
            val entries = current.split(",").filter { it.isNotEmpty() }.toMutableList()
            entries.removeAll { it.startsWith("$packageName:") }
            entries.add("$packageName:$date")
            preferences[RuntimeKeys.DISMISSED_UNINSTALLED_APPS] = entries.joinToString(",")
        }
    }

    suspend fun initializeDefaultWhitelist() {
        val initialized = context.runtimeDataStore.data.first()[RuntimeKeys.WHITELIST_INITIALIZED] ?: false
        val existing = context.dataStore.data.first()[PreferencesKeys.WHITELISTED_PACKAGES]
            ?.split(",")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()
        if (!initialized && existing.isEmpty()) {
            withContext(Dispatchers.IO) {
                val pm = context.packageManager
                val installedApps = try {
                    pm.getInstalledApplications(0)
                } catch (e: Exception) {
                    emptyList()
                }

                val systemApps = installedApps.filter {
                    val isSystemFlag = (it.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
                    val hasLauncher = pm.getLaunchIntentForPackage(it.packageName) != null
                    val pkg = it.packageName

                    val isCoreComponent = pkg == "android" ||
                            pkg.startsWith("com.android.settings") ||
                            pkg.startsWith("com.android.systemui") ||
                            pkg.startsWith("com.android.shell") ||
                            pkg.startsWith("com.android.phone") ||
                            pkg.startsWith("com.android.angle") ||
                            pkg.startsWith("com.android.providers") ||
                            pkg.startsWith("com.google.android.angle") ||
                            pkg.startsWith("com.google.android.setupwizard") ||
                            pkg.contains("restore") ||
                            pkg.contains("overlay") ||
                            pkg.contains("documentsui")

                    isSystemFlag && (!hasLauncher || isCoreComponent)
                }.map { it.packageName }.toSet()

                if (systemApps.isNotEmpty()) {
                    setWhitelistedPackages(systemApps)
                }

                context.runtimeDataStore.edit { preferences ->
                    preferences[RuntimeKeys.WHITELIST_INITIALIZED] = true
                }
            }
        }
    }

    suspend fun setLastResetDate(date: String) {
        context.runtimeDataStore.edit { preferences -> preferences[RuntimeKeys.LAST_RESET_DATE] = date }
    }

    suspend fun setLastWeeklyResetDate(timestamp: Long) {
        context.runtimeDataStore.edit { preferences -> preferences[RuntimeKeys.LAST_WEEKLY_RESET_DATE] = timestamp }
    }

    suspend fun setLastDayCheckDate(date: String) {
        context.runtimeDataStore.edit { preferences -> preferences[RuntimeKeys.LAST_DAY_CHECK_DATE] = date }
    }

    

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun setBackupDirectoryUri(uri: String) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BACKUP_DIRECTORY_URI] = uri }
    }

    suspend fun setBackupIntervalHours(hours: Int) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BACKUP_INTERVAL_HOURS] = hours }
    }

    suspend fun setLastBackupTimestamp(timestamp: Long) {
        context.runtimeDataStore.edit { preferences -> preferences[RuntimeKeys.LAST_BACKUP_TIMESTAMP] = timestamp }
    }

    suspend fun setFloatingTabBarEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.FLOATING_TAB_BAR_ENABLED] = enabled }
    }

    suspend fun setSharedTransitionsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.SHARED_TRANSITIONS_ENABLED] = enabled }
    }

    suspend fun setAnimationDurationScale(scale: Float) {
        val clamped = scale.coerceIn(0.5f, 2.0f)
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.ANIMATION_DURATION_SCALE] = clamped }
    }

    suspend fun setHeaderInfoButtonEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.HEADER_INFO_BUTTON_ENABLED] = enabled }
    }

    suspend fun setExpressiveColors(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.EXPRESSIVE_COLORS] = enabled }
    }

    suspend fun setHeroGradientBallsEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.HERO_GRADIENT_BALLS_ENABLED] = enabled }
    }

    suspend fun setHeroBallsIdleAnimationEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.HERO_BALLS_IDLE_ANIMATION_ENABLED] = enabled }
    }

    suspend fun setHeroAmbientGlowScale(scale: Float) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.HERO_AMBIENT_GLOW_SCALE] = scale }
    }

    suspend fun setUsageStatsShowCategories(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.USAGE_STATS_SHOW_CATEGORIES] = enabled }
    }

    suspend fun setOverlayPaletteId(paletteId: String) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.OVERLAY_PALETTE_ID] = paletteId }
    }

    suspend fun setOverlaySheetOpacity(opacity: Float) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.OVERLAY_SHEET_OPACITY] = opacity }
    }

    suspend fun setOverlayFullScreen(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.OVERLAY_FULL_SCREEN] = enabled }
    }

    suspend fun setOverlayCustomHue(hue: Float) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.OVERLAY_CUSTOM_HUE] = hue }
    }

    suspend fun setTotalUsagePillEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.TOTAL_USAGE_PILL_ENABLED] = enabled }
    }

    private var lastSavedDailyUsage: Pair<Long, String>? = null

    suspend fun setForegroundNotificationStatusMode(mode: ForegroundNotificationStatusMode) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.FOREGROUND_NOTIFICATION_STATUS_MODE] = mode.name }
    }

    suspend fun setLastKnownDailyUsage(usage: Long, date: String) {
        if (lastSavedDailyUsage == Pair(usage, date)) return
        context.runtimeDataStore.edit { preferences -> preferences[RuntimeKeys.LAST_KNOWN_DAILY_USAGE] = usage; preferences[RuntimeKeys.LAST_KNOWN_DAILY_USAGE_DATE] = date }
        lastSavedDailyUsage = Pair(usage, date)
    }

    suspend fun setBedtimeEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BEDTIME_ENABLED] = enabled }
    }

    suspend fun setBedtimeStartTime(time: String) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BEDTIME_START_TIME] = time }
    }

    suspend fun setBedtimeEndTime(time: String) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BEDTIME_END_TIME] = time }
    }

    suspend fun setBedtimeDays(days: Set<Int>) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BEDTIME_DAYS] = days.joinToString(",") }
    }

    suspend fun setBedtimeDndEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BEDTIME_DND_ENABLED] = enabled }
    }

    suspend fun setBedtimeWindDownEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BEDTIME_WIND_DOWN_ENABLED] = enabled }
    }

    suspend fun setBedtimeNotificationEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BEDTIME_NOTIFICATION_ENABLED] = enabled }
    }

    suspend fun setBedtimeWhitelistedPackages(packages: Set<String>) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BEDTIME_WHITELISTED_PACKAGES] = packages.joinToString(",") }
    }


    suspend fun setInterceptAudioFocusEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.INTERCEPT_AUDIO_FOCUS_ENABLED] = enabled }
    }

    private var lastSavedSyncTimestamp = 0L

    suspend fun setLastSyncTimestamp(timestamp: Long) {
        if (lastSavedSyncTimestamp == timestamp) return
        context.runtimeDataStore.edit { preferences -> preferences[RuntimeKeys.LAST_SYNC_TIMESTAMP] = timestamp }
        lastSavedSyncTimestamp = timestamp
    }

    suspend fun setPreferSystemUsageHistory(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.PREFER_SYSTEM_USAGE_HISTORY] = enabled }
    }

    suspend fun setOnboardingStatsCompleted(completed: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.ONBOARDING_STATS_COMPLETED] = completed }
    }

    suspend fun setOnboardingUpdateCompleted(completed: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.ONBOARDING_UPDATE_COMPLETED] = completed }
    }

    suspend fun setSmartRepairOnRefresh(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.SMART_REPAIR_ON_REFRESH] = enabled }
    }

    suspend fun setAllowRepairNonUnavailable(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.ALLOW_REPAIR_NON_UNAVAILABLE] = enabled }
    }

    suspend fun setShortsScreenTimeMs(ms: Long) {
        context.runtimeDataStore.edit { preferences -> preferences[RuntimeKeys.SHORTS_SCREEN_TIME_MS] = ms }
    }

    suspend fun setReelsShieldEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.REELS_SHIELD_ENABLED] = enabled }
    }

    suspend fun setReelsShieldDailyLimit(limit: Int) {
        val safeLimit = limit.coerceIn(0, MAX_REELS_SHIELD_DAILY_LIMIT)
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.REELS_SHIELD_DAILY_LIMIT] = safeLimit
            val limits = preferences[PreferencesKeys.REELS_SHIELD_APP_LIMITS]
                ?.let { parseCountMap(it) }
                .orEmpty()
                .filterKeys { it in ReelsShieldDefaults.SUPPORTED_PACKAGES }
            if (limits.isNotEmpty() && safeLimit > 0) {
                val tightened = limits
                    .mapValues { (_, value) -> value.coerceIn(1, safeLimit) }
                    .filterValues { it < safeLimit }
                if (tightened.isEmpty()) {
                    preferences.remove(PreferencesKeys.REELS_SHIELD_APP_LIMITS)
                } else {
                    preferences[PreferencesKeys.REELS_SHIELD_APP_LIMITS] = encodeCountMap(tightened)
                }
            }
        }
    }

    suspend fun setReelsShieldPackages(packages: Set<String>) {
        val supported = packages.filterTo(LinkedHashSet()) { it in ReelsShieldDefaults.SUPPORTED_PACKAGES }
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.REELS_SHIELD_PACKAGES] = supported.joinToString(",")
        }
    }
    suspend fun setReelsShieldAppLimit(packageName: String, limit: Int) {
        if (packageName !in ReelsShieldDefaults.SUPPORTED_PACKAGES) return
        context.dataStore.edit { preferences ->
            val pool = (preferences[PreferencesKeys.REELS_SHIELD_DAILY_LIMIT]
                ?: ReelsShieldDefaults.DAILY_LIMIT)
                .coerceIn(1, MAX_REELS_SHIELD_DAILY_LIMIT)
            val limits = preferences[PreferencesKeys.REELS_SHIELD_APP_LIMITS]
                ?.let { parseCountMap(it) }
                .orEmpty()
                .filterKeys { it in ReelsShieldDefaults.SUPPORTED_PACKAGES }
            val safeLimit = limit.coerceIn(1, pool)
            val updated = if (safeLimit >= pool) {
                limits - packageName
            } else {
                limits + (packageName to safeLimit)
            }
            if (updated.isEmpty()) {
                preferences.remove(PreferencesKeys.REELS_SHIELD_APP_LIMITS)
            } else {
                preferences[PreferencesKeys.REELS_SHIELD_APP_LIMITS] = encodeCountMap(updated)
            }
        }
    }

    suspend fun setHomeQuickActions(actions: List<String>) {
        val sanitized = actions.filter { it in HomeQuickActionsDefaults.ALL_IDS }
            .distinct()
            .take(HomeQuickActionsDefaults.MAX)
        if (sanitized.isEmpty()) return
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.HOME_QUICK_ACTIONS] = sanitized.joinToString(",")
        }
    }
    suspend fun setReelsShieldCounters(
        todayDate: String,
        todayCount: Int,
        todayByApp: Map<String, Int>,
        totalCount: Long,
        history: Map<String, Int>,
        historyByApp: Map<String, Map<String, Int>> = emptyMap()
    ) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.REELS_SHIELD_TODAY_DATE] = todayDate
            preferences[PreferencesKeys.REELS_SHIELD_TODAY_COUNT] = todayCount.coerceAtLeast(0)
            preferences[PreferencesKeys.REELS_SHIELD_TODAY_BY_APP] = todayByApp.entries.joinToString(",") { "${it.key}:${it.value}" }
            preferences[PreferencesKeys.REELS_SHIELD_TOTAL_COUNT] = totalCount.coerceAtLeast(0L)
            preferences[PreferencesKeys.REELS_SHIELD_HISTORY] = history.entries.joinToString(",") { "${it.key}:${it.value}" }
            preferences[PreferencesKeys.REELS_SHIELD_HISTORY_BY_APP] = encodeHistoryByAppMap(historyByApp)
        }
    }

    suspend fun setRefreshOnOpenUsageStats(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.REFRESH_ON_OPEN_USAGE_STATS] = enabled }
    }

    suspend fun setLastSeenVersionCode(versionCode: Int) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.LAST_SEEN_VERSION_CODE] = versionCode
        }
    }

    suspend fun setCheckUpdateOnStart(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.CHECK_UPDATE_ON_START] = enabled }
    }

    suspend fun setBatteryStatsResetEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BATTERY_STATS_RESET_ENABLED] = enabled }
    }

    suspend fun setBankingWarningDismissed(dismissed: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.BANKING_WARNING_DISMISSED] = dismissed }
    }

    suspend fun setInterceptWarningDismissed(dismissed: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.INTERCEPT_WARNING_DISMISSED] = dismissed }
    }

    suspend fun setLastBankingAppsCount(count: Int) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.LAST_BANKING_APPS_COUNT] = count }
    }

    suspend fun setAccessibilityActiveNotificationEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.ACCESSIBILITY_ACTIVE_NOTIFICATION_ENABLED] = enabled }
    }

    suspend fun setWeeklyInsightEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.WEEKLY_INSIGHT_ENABLED] = enabled }
    }

    suspend fun setPerformanceLevel(level: PerformanceLevel) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.PERFORMANCE_LEVEL] = level.name
        }
    }

    suspend fun applyPerformanceSettings(config: PerformanceConfig) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.PERF_A11Y_ACTIVE_DELAY] = config.a11yActiveDelay
            prefs[PreferencesKeys.PERF_A11Y_INACTIVE_DELAY] = config.a11yInactiveDelay
            prefs[PreferencesKeys.PERF_SCREEN_OFF_DELAY] = config.screenOffDelay
            prefs[PreferencesKeys.PERF_POWER_SAVE_DELAY] = config.powerSaveDelay
            prefs[PreferencesKeys.PERF_USAGE_STATS_CACHE] = config.usageStatsCacheMs
            prefs[PreferencesKeys.PERF_SHIELD_DB_WRITE] = config.shieldDbWriteMs
            prefs[PreferencesKeys.PERF_SHIELD_DB_WRITE_NEAR] = config.shieldDbWriteNearMs
            prefs[PreferencesKeys.PERF_LAUNCHER_CACHE] = config.launcherCacheMs
            prefs[PreferencesKeys.PERF_MON_POWER_SAVE] = config.monPowerSave
            prefs[PreferencesKeys.PERF_MON_OVERLAY_SHOWING] = config.monOverlayShowing
            prefs[PreferencesKeys.PERF_MON_GOAL_NEAR] = config.monGoalNear
            prefs[PreferencesKeys.PERF_MON_GOAL_MID] = config.monGoalMid
            prefs[PreferencesKeys.PERF_MON_GOAL_FAR] = config.monGoalFar
            prefs[PreferencesKeys.PERF_MON_SHIELD_NEAR] = config.monShieldNear
            prefs[PreferencesKeys.PERF_MON_SHIELD_MID] = config.monShieldMid
            prefs[PreferencesKeys.PERF_MON_SHIELD_FAR] = config.monShieldFar
            prefs[PreferencesKeys.PERF_MON_SHIELD_VERY_FAR] = config.monShieldVeryFar
            prefs[PreferencesKeys.PERF_MON_DEFAULT] = config.monDefault
        }
    }

    suspend fun setPerfMonPowerSave(delay: Long) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.PERF_MON_POWER_SAVE] = delay }
    }
    suspend fun setPerfMonOverlayShowing(delay: Long) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.PERF_MON_OVERLAY_SHOWING] = delay }
    }
    suspend fun setPerfMonGoalNear(delay: Long) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.PERF_MON_GOAL_NEAR] = delay }
    }
    suspend fun setPerfMonGoalMid(delay: Long) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.PERF_MON_GOAL_MID] = delay }
    }
    suspend fun setPerfMonGoalFar(delay: Long) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.PERF_MON_GOAL_FAR] = delay }
    }
    suspend fun setPerfMonShieldNear(delay: Long) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.PERF_MON_SHIELD_NEAR] = delay }
    }
    suspend fun setPerfMonShieldMid(delay: Long) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.PERF_MON_SHIELD_MID] = delay }
    }
    suspend fun setPerfMonShieldFar(delay: Long) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.PERF_MON_SHIELD_FAR] = delay }
    }
    suspend fun setPerfMonShieldVeryFar(delay: Long) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.PERF_MON_SHIELD_VERY_FAR] = delay }
    }
    suspend fun setPerfMonDefault(delay: Long) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.PERF_MON_DEFAULT] = delay }
    }
    suspend fun resetPerfMonDelays() {
        context.dataStore.edit { preferences ->
            preferences.remove(PreferencesKeys.PERF_MON_POWER_SAVE)
            preferences.remove(PreferencesKeys.PERF_MON_OVERLAY_SHOWING)
            preferences.remove(PreferencesKeys.PERF_MON_GOAL_NEAR)
            preferences.remove(PreferencesKeys.PERF_MON_GOAL_MID)
            preferences.remove(PreferencesKeys.PERF_MON_GOAL_FAR)
            preferences.remove(PreferencesKeys.PERF_MON_SHIELD_NEAR)
            preferences.remove(PreferencesKeys.PERF_MON_SHIELD_MID)
            preferences.remove(PreferencesKeys.PERF_MON_SHIELD_FAR)
            preferences.remove(PreferencesKeys.PERF_MON_SHIELD_VERY_FAR)
            preferences.remove(PreferencesKeys.PERF_MON_DEFAULT)
        }
    }

    suspend fun updateLastChargeTimestamp(timestamp: Long) {
        context.runtimeDataStore.edit { preferences -> preferences[RuntimeKeys.LAST_CHARGE_TIMESTAMP] = timestamp }
    }

    suspend fun resetAppStats(packageName: String) {
        context.runtimeDataStore.edit { preferences ->
            val currentMap = preferences[RuntimeKeys.MANUAL_RESET_TIMESTAMPS]?.split(",")
                ?.filter { it.contains(":") }
                ?.associate { 
                    val parts = it.split(":")
                    parts[0] to parts[1]
                }                ?.toMutableMap() ?: hashMapOf()
            
            currentMap[packageName] = System.currentTimeMillis().toString()
            preferences[RuntimeKeys.MANUAL_RESET_TIMESTAMPS] = currentMap.entries.joinToString(",") { "${it.key}:${it.value}" }
        }
    }

    suspend fun setGSFlexSettings(settings: GSFlexSettings) {
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.GS_FLEX_PRESET] = settings.preset.name
            preferences[PreferencesKeys.GS_D_WGHT] = settings.display.weight
            preferences[PreferencesKeys.GS_D_WDTH] = settings.display.width
            preferences[PreferencesKeys.GS_D_OPSZ] = settings.display.opsz
            preferences[PreferencesKeys.GS_D_GRAD] = settings.display.grade
            preferences[PreferencesKeys.GS_D_SLNT] = settings.display.slant
            preferences[PreferencesKeys.GS_D_ROND] = settings.display.roundness
            preferences[PreferencesKeys.GS_H_WGHT] = settings.headline.weight
            preferences[PreferencesKeys.GS_H_WDTH] = settings.headline.width
            preferences[PreferencesKeys.GS_H_OPSZ] = settings.headline.opsz
            preferences[PreferencesKeys.GS_H_GRAD] = settings.headline.grade
            preferences[PreferencesKeys.GS_H_SLNT] = settings.headline.slant
            preferences[PreferencesKeys.GS_H_ROND] = settings.headline.roundness
            preferences[PreferencesKeys.GS_B_WGHT] = settings.body.weight
            preferences[PreferencesKeys.GS_B_WDTH] = settings.body.width
            preferences[PreferencesKeys.GS_B_OPSZ] = settings.body.opsz
            preferences[PreferencesKeys.GS_B_GRAD] = settings.body.grade
            preferences[PreferencesKeys.GS_B_SLNT] = settings.body.slant
            preferences[PreferencesKeys.GS_B_ROND] = settings.body.roundness
        }
    }

    suspend fun setLockdownEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.LOCKDOWN_ENABLED] = enabled }
    }

    suspend fun setLockdownStartTime(time: String) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.LOCKDOWN_START_TIME] = time }
    }

    suspend fun setLockdownEndTime(time: String) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.LOCKDOWN_END_TIME] = time }
    }

    suspend fun setLockdownDays(days: Set<Int>) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.LOCKDOWN_DAYS] = days.joinToString(",") }
    }

    suspend fun setTamperProtectionEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.TAMPER_PROTECTION_ENABLED] = enabled }
    }

    suspend fun setTamperLockToLockdown(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.TAMPER_LOCK_TO_LOCKDOWN] = enabled }
    }

    suspend fun setTamperPin(pin: String) {
        val salt = TamperPin.newSaltHex()
        val hash = TamperPin.hash(pin, salt)
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.TAMPER_PIN_SALT] = salt
            preferences[PreferencesKeys.TAMPER_PIN_HASH] = hash
        }
    }

    suspend fun hasTamperPin(): Boolean =
        context.dataStore.data.first()[PreferencesKeys.TAMPER_PIN_HASH]?.isNotEmpty() == true

    suspend fun verifyTamperPin(pin: String): Boolean {
        val stored = context.dataStore.data.first()
        val salt = stored[PreferencesKeys.TAMPER_PIN_SALT] ?: return false
        val expected = stored[PreferencesKeys.TAMPER_PIN_HASH] ?: return false
        return TamperPin.matches(pin, salt, expected)
    }

    suspend fun setPomodoroEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_ENABLED] = enabled }
    }

    suspend fun setPomodoroAllowedPackages(packages: Set<String>) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_ALLOWED_PACKAGES] = packages.joinToString(",") }
    }

    suspend fun setPomodoroBreakDurationMinutes(minutes: Int) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_BREAK_DURATION_MINUTES] = minutes }
    }

    suspend fun setPomodoroBlockAllowedApps(block: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_BLOCK_ALLOWED_APPS] = block }
    }

    suspend fun setPomodoroSessionDurationMinutes(minutes: Int) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_SESSION_DURATION_MINUTES] = minutes }
    }

    suspend fun setPomodoroSessionEndTimestamp(timestamp: Long) {
        context.runtimeDataStore.edit { preferences -> preferences[RuntimeKeys.POMODORO_SESSION_END_TIMESTAMP] = timestamp }
    }

    suspend fun setPomodoroBreakEndTimestamp(timestamp: Long) {
        context.runtimeDataStore.edit { preferences -> preferences[RuntimeKeys.POMODORO_BREAK_END_TIMESTAMP] = timestamp }
    }

    suspend fun setPomodoroNextBreakAllowedTimestamp(timestamp: Long) {
        context.runtimeDataStore.edit { preferences -> preferences[RuntimeKeys.POMODORO_NEXT_BREAK_ALLOWED_TIMESTAMP] = timestamp }
    }

    suspend fun setPomodoroMaxAllowedApps(max: Int) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_MAX_ALLOWED_APPS] = max }
    }

    suspend fun setPomodoroPauseable(pauseable: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_PAUSEABLE] = pauseable }
    }

    suspend fun setPomodoroLongBreakDurationMinutes(minutes: Int) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_LONG_BREAK_DURATION_MINUTES] = minutes }
    }

    suspend fun setPomodoroSessionCount(count: Int) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_SESSION_COUNT] = count }
    }

    suspend fun setPomodoroSessionsBeforeLongBreak(count: Int) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_SESSIONS_BEFORE_LONG_BREAK] = count }
    }

    suspend fun setPomodoroCurrentSessionNumber(session: Int) {
        context.runtimeDataStore.edit { preferences -> preferences[RuntimeKeys.POMODORO_CURRENT_SESSION_NUMBER] = session }
    }

    suspend fun setPomodoroPresets(presetsJson: String) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_PRESETS] = presetsJson }
    }

    suspend fun setPomodoroRelaxedMode(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_RELAXED_MODE] = enabled }
    }

    suspend fun setPomodoroStrictLockMode(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.POMODORO_STRICT_LOCK_MODE] = enabled }
    }

    suspend fun setDisableTrackingAtUnusedHours(enabled: Boolean) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.DISABLE_TRACKING_AT_UNUSED_HOURS] = enabled }
    }

    suspend fun setDisableTrackingStartHour(hour: Int) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.DISABLE_TRACKING_START_HOUR] = hour }
    }

    suspend fun setDisableTrackingEndHour(hour: Int) {
        context.dataStore.edit { preferences -> preferences[PreferencesKeys.DISABLE_TRACKING_END_HOUR] = hour }
    }


}
const val MAX_REELS_SHIELD_DAILY_LIMIT = 200

object ReelsShieldDefaults {
    const val DAILY_LIMIT = 30

    val PACKAGES: Set<String> = setOf(
        "com.instagram.android",
        "com.instagram.lite",
        "com.facebook.katana",
        "com.facebook.lite",
        "com.google.android.youtube",
        "app.revanced.android.youtube",
        "app.morphe.android.youtube",
        "com.snapchat.android",
        "com.zhiliaoapp.musically",
        "com.zhiliaoapp.musically.go",
        "com.ss.android.ugc.trill",
        "com.ss.android.ugc.aweme"
    )

    val PRIORITY_PACKAGES: Set<String> = setOf(
        "com.instagram.android",
        "com.facebook.katana",
        "com.facebook.lite"
    )

    val FULLY_SUPPORTED_PACKAGES: Set<String> = setOf(
        "com.instagram.android",
        "com.google.android.youtube",
        "com.zhiliaoapp.musically",
        "com.zhiliaoapp.musically.go",
        "com.ss.android.ugc.trill",
        "com.ss.android.ugc.aweme"
    )

    val PARTIAL_PACKAGES: Set<String> = setOf(
        "com.instagram.lite",
        "app.revanced.android.youtube",
        "app.morphe.android.youtube",
        "com.facebook.lite"
    )

    val UNTESTED_PACKAGES: Set<String> = setOf(
        "com.facebook.katana",
        "com.snapchat.android"
    )

    val SUPPORTED_PACKAGES: Set<String> = PACKAGES

    fun isFullySupported(pkg: String): Boolean = pkg in FULLY_SUPPORTED_PACKAGES

    fun isPartial(pkg: String): Boolean = pkg in PARTIAL_PACKAGES

    fun isUntested(pkg: String): Boolean = !isFullySupported(pkg) && !isPartial(pkg)

    val SHORT_VIDEO_ONLY_PACKAGES: Set<String> = setOf(
        "com.zhiliaoapp.musically",
        "com.zhiliaoapp.musically.go",
        "com.ss.android.ugc.trill",
        "com.ss.android.ugc.aweme"
    )

    fun fallbackLabel(pkg: String): String = when (pkg) {
        "com.instagram.android" -> "Instagram"
        "com.instagram.lite" -> "Instagram Lite"
        "com.google.android.youtube" -> "YouTube"
        "app.revanced.android.youtube", "app.morphe.android.youtube" -> "YouTube"
        "com.facebook.katana", "com.facebook.lite" -> "Facebook"
        "com.snapchat.android" -> "Snapchat"
        "com.zhiliaoapp.musically", "com.zhiliaoapp.musically.go",
        "com.ss.android.ugc.trill", "com.ss.android.ugc.aweme" -> "TikTok"
        else -> pkg.substringAfterLast('.')
    }
}

object HomeQuickActionsDefaults {
    const val MIN = 1
    const val MAX = 4

    val DEFAULT_ORDER: List<String> = listOf("pomodoro", "stats", "bedtime")

    val ALL_IDS: List<String> = DEFAULT_ORDER + listOf(
        "reels_shield",
        "focus",
        "settings",
        "lockdown",
    )
}

private fun parseKeywordList(raw: String): List<String> =
    raw.split('\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

private fun parseCountMap(raw: String): Map<String, Int> {
    if (raw.isEmpty()) return emptyMap()
    return raw.split(",").mapNotNull { entry ->
        val separator = entry.lastIndexOf(':')
        if (separator <= 0) null
        else entry.substring(0, separator) to (entry.substring(separator + 1).toIntOrNull() ?: 0)
    }.toMap()
}

private fun encodeCountMap(map: Map<String, Int>): String =
    map.entries.joinToString(",") { "${it.key}:${it.value}" }

private fun parseHistoryByAppMap(raw: String): Map<String, Map<String, Int>> {
    if (raw.isEmpty()) return emptyMap()
    return raw.split(",").mapNotNull { entry ->
        val separator = entry.indexOf('|')
        if (separator <= 0) return@mapNotNull null
        val date = entry.substring(0, separator)
        val apps = parseCountMap(entry.substring(separator + 1).replace(';', ','))
        if (apps.isEmpty()) null else date to apps
    }.toMap()
}

private fun encodeHistoryByAppMap(map: Map<String, Map<String, Int>>): String =
    map.entries.joinToString(",") { (date, apps) ->
        "$date|" + apps.entries.joinToString(";") { "${it.key}:${it.value}" }
    }

private fun parseAppCategories(raw: String?): Map<String, String> {
    if (raw.isNullOrBlank()) return emptyMap()
    return raw.split(";")
        .mapNotNull { entry ->
            val separator = entry.lastIndexOf('=')
            if (separator <= 0 || separator == entry.lastIndex) return@mapNotNull null
            val packageName = entry.substring(0, separator)
            val categoryId = entry.substring(separator + 1)
            if (categoryId.isBlank() || categoryId == AppCategory.UNCATEGORIZED.id) null
            else packageName to categoryId
        }
        .toMap()
}

private fun parseCustomCategories(raw: String?): List<AppCategory> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.split(";").mapNotNull { entry ->
        val parts = entry.split("|")
        if (parts.size < 4) return@mapNotNull null
        val id = parts[0]
        val label = runCatching {
            java.net.URLDecoder.decode(parts[1], "UTF-8")
        }.getOrDefault(parts[1])
        val iconKey = parts[2]
        val colorArgb = parts[3].toLongOrNull()?.toInt()
        val description = if (parts.size >= 5) {
            runCatching {
                java.net.URLDecoder.decode(parts[4], "UTF-8")
            }.getOrDefault(parts[4])
        } else {
            "Your custom category"
        }
        if (id.isBlank() || label.isBlank() || colorArgb == null) null
        else AppCategory(
            id = id,
            label = label,
            description = description.ifEmpty { "Your custom category" },
            iconKey = iconKey,
            colorArgb = colorArgb,
            isCustom = true
        )
    }
}

private fun parseDefaultCategoryOverrides(raw: String?): Map<String, AppCategory> {
    if (raw.isNullOrBlank()) return emptyMap()
    val builtIns = AppCategory.assignable.associateBy { it.id }
    return raw.split(";").mapNotNull { entry ->
        val parts = entry.split("|")
        if (parts.size < 4) return@mapNotNull null
        val base = builtIns[parts[0]] ?: return@mapNotNull null
        val label = runCatching {
            java.net.URLDecoder.decode(parts[1], "UTF-8")
        }.getOrDefault(parts[1])
        val iconKey = parts[2]
        val colorArgb = parts[3].toLongOrNull()?.toInt() ?: return@mapNotNull null
        val description = if (parts.size >= 5) {
            runCatching {
                java.net.URLDecoder.decode(parts[4], "UTF-8")
            }.getOrDefault(parts[4])
        } else {
            base.description
        }
        if (label.isBlank()) null
        else base.id to base.copy(
            label = label,
            description = description.ifBlank { base.description },
            iconKey = iconKey,
            colorArgb = colorArgb
        )
    }.toMap()
}

private fun encodeDefaultCategoryOverrides(categories: Map<String, AppCategory>): String =
    categories.values.sortedBy { it.id }.joinToString(";") { category ->
        val label = java.net.URLEncoder.encode(category.label, "UTF-8")
        val description = java.net.URLEncoder.encode(category.description, "UTF-8")
        "${category.id}|$label|${category.iconKey}|${category.colorArgb ?: 0}|$description"
    }

private fun encodeCustomCategories(categories: List<AppCategory>): String =
    categories.joinToString(";") { category ->
        val label = java.net.URLEncoder.encode(category.label, "UTF-8")
        val description = java.net.URLEncoder.encode(category.description, "UTF-8")
        "${category.id}|$label|${category.iconKey}|${category.colorArgb ?: 0}|$description"
    }

data class UserPreferences(
    val themeConfig: ThemeConfig = ThemeConfig.FOLLOW_SYSTEM,
    val fontOption: FontOption = FontOption.GOOGLE_SANS_FLEX,
    val dynamicColor: Boolean = true,
    val accessibilityDisabled: Boolean = false,
    val accessibilityRequired: Boolean = false,
    val screenTimeTargetMinutes: Int = 0,
    val blockAppsOnTargetReached: Boolean = false,
    val emergencyRechargeDurationMinutes: Int = 60,
    val delayAppDurationSeconds: Int = 30,
    val whitelistedPackages: Set<String> = emptySet(),
    val blacklistedPackages: Set<String> = emptySet(),
    val blockingMode: BlockingMode = BlockingMode.WHITELIST,
    val excludedFromTrackingPackages: Set<String> = emptySet(),
    val privatePackages: Set<String> = emptySet(),
    val appCategories: Map<String, String> = emptyMap(),
    val customCategories: List<AppCategory> = emptyList(),
    val defaultCategoryOverrides: Map<String, AppCategory> = emptyMap(),
    val accessibilityLimitedMode: Boolean = false,
    val notificationInterceptionEnabled: Boolean = true,
    val notificationExcludedPackages: Set<String> = emptySet(),
    val storeInterceptedNotificationContent: Boolean = true,
    val lastResetDate: String = "",
    val lastWeeklyResetDate: Long = 0L,
    val lastDayCheckDate: String = "",
    val autoBackupEnabled: Boolean = false,
    val backupDirectoryUri: String = "",
    val backupIntervalHours: Int = 3,
    val lastBackupTimestamp: Long = 0L,
    val floatingTabBarEnabled: Boolean = false,
    val sharedTransitionsEnabled: Boolean = true,
    val animationDurationScale: Float = 1.0f,
    val headerInfoButtonEnabled: Boolean = true,
    val expressiveColors: Boolean = false,
    val heroGradientBallsEnabled: Boolean = false,
    val heroBallsIdleAnimationEnabled: Boolean = true,
    val heroAmbientGlowScale: Float = 1.4f,
    val usageStatsShowCategories: Boolean = false,
    val totalUsagePillEnabled: Boolean = false,
    val foregroundNotificationStatusMode: ForegroundNotificationStatusMode = ForegroundNotificationStatusMode.DEFAULT,
    val lastKnownDailyUsage: Long = 0L,
    val lastKnownDailyUsageDate: String = "",
    val bedtimeEnabled: Boolean = false,
    val bedtimeStartTime: String = "22:00",
    val bedtimeEndTime: String = "07:00",
    val bedtimeDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val bedtimeDndEnabled: Boolean = false,
    val bedtimeWindDownEnabled: Boolean = false,
    val bedtimeNotificationEnabled: Boolean = true,
    val bedtimeWhitelistedPackages: Set<String> = emptySet(),
    val infoVisitedRoutes: Set<String> = emptySet(),
    val interceptAudioFocusEnabled: Boolean = true,
    val lastSyncTimestamp: Long = 0L,
    val preferSystemUsageHistory: Boolean = true,
    val onboardingStatsCompleted: Boolean = false,
    val onboardingUpdateCompleted: Boolean = false,
    val whitelistInitialized: Boolean = false,
    val smartRepairOnRefresh: Boolean = false,
    val allowRepairNonUnavailable: Boolean = false,
    val shortsScreenTimeMs: Long = 0L,
    val reelsShieldEnabled: Boolean = false,
    val reelsShieldDailyLimit: Int = ReelsShieldDefaults.DAILY_LIMIT,
    val reelsShieldPackages: Set<String> = ReelsShieldDefaults.PACKAGES,
    val reelsShieldTodayDate: String = "",
    val reelsShieldTodayCount: Int = 0,
    val reelsShieldTodayByApp: Map<String, Int> = emptyMap(),
    val reelsShieldTotalCount: Long = 0L,
    val reelsShieldHistory: Map<String, Int> = emptyMap(),
    val reelsShieldHistoryByApp: Map<String, Map<String, Int>> = emptyMap(),
    val reelsShieldAppLimits: Map<String, Int> = emptyMap(),
    val homeQuickActions: List<String> = HomeQuickActionsDefaults.DEFAULT_ORDER,
    val refreshOnOpenUsageStats: Boolean = false,
    val checkUpdateOnStart: Boolean = false,
    val lastSeenVersionCode: Int = 0,
    val batteryStatsResetEnabled: Boolean = false,
    val weeklyInsightEnabled: Boolean = true,
    val performanceLevel: PerformanceLevel = PerformanceLevel.BALANCED,
    val performanceConfig: PerformanceConfig = PerformanceConfig(),
    val lastChargeTimestamp: Long = 0L,
    val manualResetTimestamps: Map<String, Long> = emptyMap(),
    val gsFlexSettings: GSFlexSettings = GSFlexSettings(),
    val lockdownEnabled: Boolean = false,
    val lockdownStartTime: String = "22:00",
    val lockdownEndTime: String = "07:00",
    val lockdownDays: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val tamperProtectionEnabled: Boolean = false,
    val tamperLockToLockdown: Boolean = true,
    val dismissedUninstalledApps: Map<String, String> = emptyMap(),
    val pomodoroEnabled: Boolean = false,
    val pomodoroAllowedPackages: Set<String> = emptySet(),
    val pomodoroBreakDurationMinutes: Int = 5,
    val pomodoroBlockAllowedApps: Boolean = true,
    val pomodoroSessionDurationMinutes: Int = 25,
    val pomodoroMaxAllowedApps: Int = 7,
    val pomodoroPauseable: Boolean = true,
    val pomodoroLongBreakDurationMinutes: Int = 15,
    val pomodoroSessionCount: Int = 4,
    val pomodoroSessionsBeforeLongBreak: Int = 4,
    val pomodoroCurrentSessionNumber: Int = 1,
    val pomodoroPresets: String = "{}",
    val pomodoroRelaxedMode: Boolean = false,
    val pomodoroStrictLockMode: Boolean = false,
    val pomodoroSessionEndTimestamp: Long = 0L,
    val pomodoroBreakEndTimestamp: Long = 0L,
    val pomodoroNextBreakAllowedTimestamp: Long = 0L,
    val bankingWarningDismissed: Boolean = false,
    val interceptWarningDismissed: Boolean = false,
    val dayStartHour: Int = 0,
    val dayStartMinute: Int = 0,
    val usageGlimpseEnabled: Boolean = false,
    val websiteAutoTrackingEnabled: Boolean = false,
    val websiteBlockerEnabled: Boolean = false,
    val websiteBlockerBlockAdult: Boolean = true,
    val websiteBlockerKeywords: List<String> = emptyList(),
    val lastBankingAppsCount: Int = -1,
    val accessibilityActiveNotificationEnabled: Boolean = true,
    val overlayPaletteId: String = "dynamic",
    val overlaySheetOpacity: Float = 1f,
    val overlayFullScreen: Boolean = false,
    val overlayCustomHue: Float = 270f,
    val disableTrackingAtUnusedHours: Boolean = false,
    val disableTrackingStartHour: Int = 2,
    val disableTrackingEndHour: Int = 4,
) {
    fun isInLockdown(): Boolean {
        if (!lockdownEnabled) return false
        val cal = Calendar.getInstance()
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startParts = lockdownStartTime.split(":")
        val endParts = lockdownEndTime.split(":")
        val startMinutes = try { startParts[0].toInt() * 60 + startParts[1].toInt() } catch (_: Exception) { 22 * 60 }
        val endMinutes = try { endParts[0].toInt() * 60 + endParts[1].toInt() } catch (_: Exception) { 7 * 60 }
        return if (endMinutes > startMinutes) {
            if (dayOfWeek !in lockdownDays) return false
            nowMinutes in startMinutes until endMinutes
        } else {
            if (nowMinutes >= startMinutes) {
                dayOfWeek in lockdownDays
            } else if (nowMinutes < endMinutes) {
                val yesterday = cal.clone() as Calendar
                yesterday.add(Calendar.DATE, -1)
                yesterday.get(Calendar.DAY_OF_WEEK) in lockdownDays
            } else {
                false
            }
        }
    }

    fun buildPerformanceConfig(): PerformanceConfig {
        if (performanceLevel.isPreset()) return performanceLevel.toConfig()
        return performanceConfig
    }
}

fun PerformanceConfig.detectPreset(): PerformanceLevel {
    PerformanceLevel.entries.forEach { level ->
        if (level.isPreset()) {
            val preset = level.toConfig()
            if (a11yActiveDelay == preset.a11yActiveDelay &&
                a11yInactiveDelay == preset.a11yInactiveDelay &&
                screenOffDelay == preset.screenOffDelay &&
                powerSaveDelay == preset.powerSaveDelay &&
                usageStatsCacheMs == preset.usageStatsCacheMs &&
                shieldDbWriteMs == preset.shieldDbWriteMs &&
                shieldDbWriteNearMs == preset.shieldDbWriteNearMs &&
                launcherCacheMs == preset.launcherCacheMs &&
                monPowerSave == preset.monPowerSave &&
                monOverlayShowing == preset.monOverlayShowing &&
                monGoalNear == preset.monGoalNear &&
                monGoalMid == preset.monGoalMid &&
                monGoalFar == preset.monGoalFar &&
                monShieldNear == preset.monShieldNear &&
                monShieldMid == preset.monShieldMid &&
                monShieldFar == preset.monShieldFar &&
                monShieldVeryFar == preset.monShieldVeryFar &&
                monDefault == preset.monDefault) return level
        }
    }
    return PerformanceLevel.CUSTOM
}

/** Limits for apps that are only on the "blocked apps" list. */
object BlockListDefaults {
    const val MAX_USES_PER_PERIOD = 5
    const val REFRESH_PERIOD_MINUTES = 60
    const val MAX_EMERGENCY_USES = 3
}
