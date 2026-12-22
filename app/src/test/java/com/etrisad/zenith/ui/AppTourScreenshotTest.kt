package com.etrisad.zenith.ui

import kotlinx.coroutines.flow.first
import com.etrisad.zenith.ui.components.overlay.WindDownOverlayContent
import com.etrisad.zenith.ui.components.overlay.ScheduleOverlayContent
import com.etrisad.zenith.ui.components.overlay.PomodoroPuzzleContent
import com.etrisad.zenith.ui.components.overlay.InterceptOverlayContent
import com.etrisad.zenith.ui.components.overlay.BedtimeOverlayContent
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.DailyUsageEntity
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.HourlyUsageEntity
import com.etrisad.zenith.data.local.entity.PomodoroSessionEntity
import com.etrisad.zenith.data.local.entity.ScheduleEntity
import com.etrisad.zenith.data.local.entity.ScheduleMode
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.screens.MainScreen
import com.etrisad.zenith.ui.theme.ZenithTheme
import com.etrisad.zenith.ui.viewmodel.FocusViewModel
import com.etrisad.zenith.ui.viewmodel.HomeViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * Opens every page of the real app with two months of made-up use and photographs it (build/screenshots/tour).
 * Opt-in: ./gradlew testFullDebugUnitTest -Pscreenshots --tests '*AppTour*'
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class AppTourScreenshotTest(private val dark: Boolean) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "dark={0}")
        fun modes() = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    @get:Rule
    val compose = createComposeRule()

    private val app = ApplicationProvider.getApplicationContext<ZenithApplication>()

    /** package, name, icon colour, usual minutes a day */
    private data class FakeApp(val pkg: String, val name: String, val color: Long, val minutes: Int)

    private val apps = listOf(
        FakeApp("com.google.android.youtube", "YouTube", 0xFFE53935, 74),
        FakeApp("com.instagram.android", "Instagram", 0xFFC2185B, 52),
        FakeApp("com.discord", "Discord", 0xFF5865F2, 38),
        FakeApp("com.android.chrome", "Chrome", 0xFF1E88E5, 26),
        FakeApp("com.spotify.music", "Spotify", 0xFF1DB954, 17),
        FakeApp("com.whatsapp", "WhatsApp", 0xFF43A047, 14),
        FakeApp("com.duolingo", "Duolingo", 0xFF7CB342, 11),
        FakeApp("com.google.android.apps.maps", "Maps", 0xFFFB8C00, 6),
    )

    private fun installApps() {
        val pm = shadowOf(app.packageManager)
        apps.forEach { a ->
            pm.installPackage(android.content.pm.PackageInfo().apply {
                packageName = a.pkg
                applicationInfo = ApplicationInfo().apply { packageName = a.pkg; name = a.name; nonLocalizedLabel = a.name; enabled = true }
            })
            val activity = ComponentName(a.pkg, "${a.pkg}.Main")
            pm.addActivityIfNotPresent(activity)
            pm.addIntentFilterForActivity(activity, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
            val icon = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888)
            Canvas(icon).apply {
                drawCircle(72f, 72f, 72f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = a.color.toInt() })
                drawText(a.name.take(1), 72f, 98f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = -1; textSize = 76f; textAlign = Paint.Align.CENTER; isFakeBoldText = true })
            }
            pm.setApplicationIcon(a.pkg, BitmapDrawable(app.resources, icon))
        }
    }

    private val windowSize get() = with(app.resources.configuration) { DpSize(screenWidthDp.dp, screenHeightDp.dp) }

    private fun seed() = runBlocking {
        // e.g. -Dtour.qualifiers=w891dp-h411dp-land-xxhdpi and -Dtour.font=1.5
        System.getProperty("tour.qualifiers")?.let { org.robolectric.RuntimeEnvironment.setQualifiers(it) }
        System.getProperty("tour.font")?.let { org.robolectric.RuntimeEnvironment.setFontScale(it.toFloat()) }
        androidx.work.testing.WorkManagerTestInitHelper.initializeTestWorkManager(app)
        installApps()
        com.etrisad.zenith.util.LauncherAppsRegistry.invalidate()
        com.etrisad.zenith.service.SharedMonitoringState.refreshLauncherCache(app)
        val ops = shadowOf(app.getSystemService(AppOpsManager::class.java))
        listOf(AppOpsManager.OPSTR_GET_USAGE_STATS).forEach { ops.setMode(it, android.os.Process.myUid(), app.packageName, AppOpsManager.MODE_ALLOWED) }
        org.robolectric.shadows.ShadowSettings.setCanDrawOverlays(true)
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(app.getSystemService(NotificationManager::class.java)).setNotificationPolicyAccessGranted(true)
        val prefs = app.userPreferencesRepository
        prefs.swapLastSeenVersionCode(com.etrisad.zenith.BuildConfig.VERSION_CODE)
        prefs.setOnboardingStatsCompleted(true); prefs.setOnboardingUpdateCompleted(true); prefs.setCheckUpdateOnStart(false)
        prefs.setDynamicColor(false)
        prefs.initializeDefaultWhitelist()
        prefs.setBedtimeEnabled(true); prefs.setBedtimeStartTime("22:30"); prefs.setBedtimeEndTime("07:00")
        prefs.setReelsShieldEnabled(true); prefs.setMindfulGatewayEnabled(true);
        prefs.setGracePeriodEnabled(true)

        val db = ZenithDatabase.getDatabase(app)
        val today = LocalDate.now()
        val random = java.util.Random(7)
        for (back in 1..62) {
            val date = today.minusDays(back.toLong())
            val mood = 0.65 + random.nextDouble() * 0.7 + (if (date.dayOfWeek.value >= 6) 0.35 else 0.0) - (if (back < 14) 0.18 else 0.0)
            val daily = apps.map { DailyUsageEntity(date = date.toString(), packageName = it.pkg, usageTimeMillis = (it.minutes * 60_000 * mood * (0.6 + random.nextDouble() * 0.8)).toLong()) }
            db.dailyUsageDao().insertAll(daily + DailyUsageEntity(date = date.toString(), packageName = "TOTAL", usageTimeMillis = daily.sumOf { it.usageTimeMillis }))
            val hourly = daily.flatMap { d ->
                val hours = (0..3).map { 8 + random.nextInt(15) }.distinct()
                hours.map { h -> HourlyUsageEntity(date = d.date, hour = h, packageName = d.packageName, usageTimeMillis = d.usageTimeMillis / hours.size) }
            }
            db.hourlyUsageDao().insertAll(hourly + hourly.groupBy { it.hour }.map { (h, rows) -> HourlyUsageEntity(date = date.toString(), hour = h, packageName = "TOTAL", usageTimeMillis = rows.sumOf { it.usageTimeMillis }) })
            if (back % 3 != 0) repeat(1 + random.nextInt(4)) { n -> db.pomodoroSessionDao().insert(PomodoroSessionEntity(date = date.toString(), focusMillis = 25 * 60_000L, sessionNumber = n + 1)) }
        }
        fun limit(i: Int, minutes: Int, type: FocusType = FocusType.SHIELD, streak: Int) = ShieldEntity(
            packageName = apps[i].pkg, appName = apps[i].name, type = type, timeLimitMinutes = minutes, currentStreak = streak, bestStreak = streak + 6, emergencyUseCount = 3,
        )
        listOf(limit(0, 60, streak = 4), limit(1, 45, streak = 12), limit(2, 30, streak = 2), limit(6, 15, FocusType.GOAL, 21)).forEach { db.shieldDao().insertShield(it) }
        db.scheduleDao().insertSchedule(ScheduleEntity(id = 1, name = "School", packageNames = listOf(apps[0].pkg, apps[1].pkg, apps[2].pkg), startTime = "08:30", endTime = "15:00", mode = ScheduleMode.BLOCK, activeDays = setOf(2, 3, 4, 5, 6)))

        // Today, as Android itself reports it.
        val usage = shadowOf(app.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager)
        val now = System.currentTimeMillis()
        var t = today.atTime(0, 5).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val span = (now - t) / (apps.size * 3)
        repeat(3) {
            apps.forEach { a ->
                val length = minOf(a.minutes * 60_000L * 2 / 9, span * 8 / 10)
                usage.addEvent(a.pkg, t, UsageEvents.Event.ACTIVITY_RESUMED)
                usage.addEvent(a.pkg, t + length, UsageEvents.Event.ACTIVITY_PAUSED)
                t += span
            }
        }
    }

    private val pages = listOf(
        "home" to Screen.Home.route, "focus" to Screen.Focus.route, "settings" to Screen.Settings.route,
        "usage" to Screen.UsageStats.route, "app" to Screen.AppDetail.createRoute("com.google.android.youtube", appName = "YouTube"),
        "bedtime" to Screen.Bedtime.route, "pomodoro" to Screen.Pomodoro.route, 
        "grace" to Screen.GracePeriod.route, "reels" to Screen.ReelsShield.route, 
        "categories" to Screen.AppCategories.route, "lockdown" to Screen.Lockdown.route, "tamper" to Screen.TamperProtection.route,
        
    ) + listOf("features", "general", "appearance", "privacy", "data management").map { "set-$it" to Screen.SettingsCategory.createRoute(it) }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun tour() {
        seed()
        val home = HomeViewModel(app, app.shieldRepository, app.userPreferencesRepository)
        val focus = FocusViewModel(app, app.shieldRepository, app.userPreferencesRepository)
        home.setActive(true); focus.setActive(true)
        lateinit var nav: NavHostController
        compose.mainClock.autoAdvance = false
        compose.setContent {
            nav = rememberNavController()
            ZenithTheme(darkTheme = dark, dynamicColor = false) {
                MainScreen(home, focus, app.shieldRepository, app.userPreferencesRepository, WindowSizeClass.calculateFromSize(windowSize), navController = nav)
            }
        }
        settle(60)
        val only = System.getProperty("tour.only")?.split(",")
        pages.filter { only == null || it.first in only }.forEach { (name, route) ->
            if (name != "home") compose.runOnUiThread { nav.navigate(route) { launchSingleTop = true } }
            settle(30)
            save(name)
            // The rest of a long page.
            for (part in 2..4) {
                val moved = scrollDown()
                if (!moved) break
                settle(6)
                save("$name-$part")
            }
            if (name != "home") compose.runOnUiThread { nav.popBackStack(Screen.Home.route, false) } else scrollDown(-20)
            settle(12)
        }
        // The sheets that open over the Focus page.
        val schedule = runBlocking { app.shieldRepository.allSchedules.first() }.first()
        val youtube = com.etrisad.zenith.ui.viewmodel.AppInfo(packageName = apps[0].pkg, appName = apps[0].name)
        val duolingo = com.etrisad.zenith.ui.viewmodel.AppInfo(packageName = apps[6].pkg, appName = apps[6].name)
        listOf<Pair<String, () -> Unit>>(
            "sheet-limit" to { focus.selectAppForFocus(youtube, FocusType.SHIELD) },
            "sheet-goal" to { focus.selectAppForFocus(duolingo, FocusType.GOAL) },
            "sheet-schedule" to { focus.editSchedule(schedule) },
            "sheet-picker" to { focus.openSchedulePicker() },
        ).filter { only == null || it.first in only }.forEach { (name, open) ->
            compose.runOnUiThread { nav.navigate(Screen.Focus.route) { launchSingleTop = true } }
            settle(12)
            compose.runOnUiThread { open() }
            settle(40)
            save(name)
            if (scrollDown()) { settle(6); save("$name-2") }
            compose.runOnUiThread { focus.closeSettingsSheet(); focus.closeScheduleSettings(); focus.closeSchedulePicker() }
            settle(30)
        }
    }

    /** Frame by frame: opening a page and coming back, and tapping an hour on Home. */
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun motion() {
        if (System.getProperty("tour.only")?.contains("motion") != true) return
        seed()
        val home = HomeViewModel(app, app.shieldRepository, app.userPreferencesRepository)
        val focus = FocusViewModel(app, app.shieldRepository, app.userPreferencesRepository)
        home.setActive(true); focus.setActive(true)
        lateinit var nav: NavHostController
        compose.mainClock.autoAdvance = false
        compose.setContent {
            nav = rememberNavController()
            ZenithTheme(darkTheme = dark, dynamicColor = false) {
                MainScreen(home, focus, app.shieldRepository, app.userPreferencesRepository, WindowSizeClass.calculateFromSize(windowSize), navController = nav)
            }
        }
        settle(60)
        fun frames(name: String) = repeat(16) { i -> compose.mainClock.advanceTimeBy(32); shadowOf(android.os.Looper.getMainLooper()).idle(); save("motion-$name-${10 + i}") }
        compose.runOnUiThread { nav.navigate(Screen.Bedtime.route) }; frames("open"); settle(20)
        compose.runOnUiThread { nav.popBackStack() }; frames("back"); settle(20)
        compose.runOnUiThread { nav.navigate(Screen.Focus.route) }; frames("tab")
    }

    /** Every block screen, over a plain app-coloured page. */
    @Test
    fun blockScreens() {
        seed()
        val only = System.getProperty("tour.only")?.split(",")
        val prefs = runBlocking { app.userPreferencesRepository.userPreferencesFlow.first() }
        val shields = runBlocking { app.shieldRepository.allShields.first() }
        val schedule = runBlocking { app.shieldRepository.allSchedules.first() }.first()
        val youtube = shields.first { it.appName == "YouTube" }
        val goal = shields.first { it.type == FocusType.GOAL }
        val minute = 60_000L
        val screens = listOf<Pair<String, @Composable () -> Unit>>(
            "limit" to { InterceptOverlayContent(youtube.packageName, "YouTube", youtube, 41 * minute, 158 * minute, onAllowUse = { _, _ -> }, onCloseApp = {}) },
            "limit-wait" to { InterceptOverlayContent(youtube.packageName, "YouTube", youtube, 41 * minute, 158 * minute, delayDurationSeconds = 9, onAllowUse = { _, _ -> }, onCloseApp = {}) },
            "limit-over" to { InterceptOverlayContent(youtube.packageName, "YouTube", youtube.copy(currentPeriodUses = 99, lastPeriodResetTimestamp = System.currentTimeMillis()), 61 * minute, 178 * minute, onAllowUse = { _, _ -> }, onCloseApp = {}) },
            "goal" to { InterceptOverlayContent(goal.packageName, goal.appName, goal, 8 * minute, 158 * minute, onAllowUse = { _, _ -> }, onCloseApp = {}) },
            "schedule" to { ScheduleOverlayContent(youtube.packageName, "YouTube", schedule, 158 * minute, onAllowUse = { _, _ -> }, onCloseApp = {}) },
            "bedtime" to { BedtimeOverlayContent(youtube.packageName, "YouTube", prefs, onCloseApp = {}) },
            "winddown" to { WindDownOverlayContent(youtube.packageName, "YouTube", sessionUsed = false, userPreferences = prefs, onAllowUse = {}, onCloseApp = {}) },
            "pomodoro" to { PomodoroPuzzleContent(prefs, packageName = youtube.packageName, appName = "YouTube", onComplete = {}, onCloseApp = {}) },
        ).filter { only == null || "block-${it.first}" in only }
        var shown by mutableStateOf<(@Composable () -> Unit)?>(null)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ZenithTheme(darkTheme = dark, dynamicColor = false) {
                Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFFB0453F))) { shown?.let { key(it) { it() } } }
            }
        }
        screens.forEach { (name, screen) ->
            compose.runOnUiThread { shown = screen }
            settle(30)
            save("block-$name")
        }
    }

    private fun settle(steps: Int) = repeat(steps) { Thread.sleep(20); shadowOf(android.os.Looper.getMainLooper()).idle(); compose.mainClock.advanceTimeBy(64) }

    private fun scrollDown(pages: Int = 1): Boolean {
        val scrollables = compose.onAllNodes(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange), useUnmergedTree = true)
            .fetchSemanticsNodes(atLeastOneRootRequired = false)
        val node = scrollables.maxByOrNull { it.size.height } ?: return false
        val range = node.config[androidx.compose.ui.semantics.SemanticsProperties.VerticalScrollAxisRange]
        if (pages > 0 && range.value() >= range.maxValue()) return false
        compose.runOnUiThread { node.config[androidx.compose.ui.semantics.SemanticsActions.ScrollBy].action?.invoke(0f, node.size.height * 0.8f * pages) }
        return true
    }

    private fun save(name: String) {
        val global = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null)
        val field = Class.forName("android.view.WindowManagerGlobal").getDeclaredField("mViews").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val views = (field.get(global) as List<android.view.View>).filter { it.isAttachedToWindow && it.width > 0 }
        val bitmap = Bitmap.createBitmap(views.first().width, views.first().height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        compose.runOnUiThread {
            views.forEach { v -> val at = IntArray(2).also(v::getLocationOnScreen); canvas.save(); canvas.translate(at[0].toFloat(), at[1].toFloat()); v.draw(canvas); canvas.restore() }
        }
        val dir = File(System.getProperty("screenshot.dir") ?: "build/screenshots", "tour").apply { mkdirs() }
        File(dir, "$name-${if (dark) "dark" else "light"}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
