package com.etrisad.zenith.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.ui.components.FeatureInfoRegistry
import com.etrisad.zenith.ui.components.InfoButton
import com.etrisad.zenith.ui.components.PermissionBottomSheet
import com.etrisad.zenith.ui.components.ZenithButton
import com.etrisad.zenith.ui.components.ZenithHeader
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.components.ZenithButtonSize
import com.etrisad.zenith.ui.components.verticalScrollWithIndicator
import com.etrisad.zenith.ui.screens.settings.PreferenceCategory
import com.etrisad.zenith.ui.screens.settings.SettingsActionItem
import com.etrisad.zenith.ui.screens.settings.SettingsToggle
import com.etrisad.zenith.ui.theme.ZenithTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders real composables with the app theme to PNGs (build/screenshots) for a visual check.
 * Opt-in: ./gradlew testFullDebugUnitTest -Pscreenshots --tests '*ScreenshotTest'
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
class ThemeScreenshotTest(private val dark: Boolean) {

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "dark={0}")
        fun modes() = listOf(arrayOf<Any>(false), arrayOf<Any>(true))
    }

    @get:Rule
    val compose = createComposeRule()

    private val suffix get() = if (dark) "dark" else "light"

    /** Software-draws every attached window (activity + popups/sheets) onto one bitmap. */
    private fun renderWindows(): Bitmap {
        val field = Class.forName("android.view.WindowManagerGlobal").getDeclaredField("mViews").apply { isAccessible = true }
        val global = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null)
        @Suppress("UNCHECKED_CAST")
        val views = (field.get(global) as List<android.view.View>).filter { it.isAttachedToWindow && it.width > 0 }
        val base = views.first()
        val bitmap = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        views.forEach { view ->
            val loc = IntArray(2).also { view.getLocationOnScreen(it) }
            canvas.save(); canvas.translate(loc[0].toFloat(), loc[1].toFloat()); view.draw(canvas); canvas.restore()
        }
        return bitmap
    }

    private fun save(name: String, bitmap: Bitmap) {
        val dir = File(System.getProperty("screenshot.dir") ?: "build/screenshots").apply { mkdirs() }
        File(dir, "$name-$suffix.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun permissionSheet() {
        val repo = UserPreferencesRepository(ApplicationProvider.getApplicationContext())
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ZenithTheme(darkTheme = dark) {
                PermissionBottomSheet(preferencesRepository = repo, onDismissRequest = {}, onAllPermissionsGranted = {})
            }
        }
        // Infinite animations never go idle, so step the clock instead of waiting.
        compose.mainClock.advanceTimeBy(3_000)
        save("permission-sheet", renderWindows())
    }

    @Test
    fun infoBubbleInHeader() = infoBubble("Screen info", FeatureInfoRegistry.infoFor(Screen.Home.route)!!.summary, "info-bubble")

    @Test
    fun infoBubbleInRow() = infoBubble("Row info", "A bubble in the middle of a row.", "info-bubble-row")

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    private fun infoBubble(button: String, text: String, file: String) {
        val info = FeatureInfoRegistry.infoFor(Screen.Home.route)!!
        compose.setContent {
            ZenithTheme(darkTheme = dark) {
                Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    ZenithHeader(
                        currentRoute = Screen.Home.route,
                        scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(),
                        onBack = {},
                        info = info,
                        infoNextToAction = true
                    )
                    // Same place as on the tabs, where the profile button sits on the right.
                    Row(Modifier.fillMaxWidth().padding(end = 60.dp), horizontalArrangement = Arrangement.End) {
                        InfoButton("Permissions", "A bubble in the middle of a row.", contentDescription = "Row info")
                    }
                    Text("Daily Screen Time", Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        compose.onNodeWithText(text).assertDoesNotExist()
        compose.onNodeWithContentDescription(button).performClick()
        compose.onNodeWithText(text).assertIsDisplayed()
        save(file, renderWindows())
    }

    @Test
    fun toggleCardAndRing() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ZenithTheme(darkTheme = dark) {
                androidx.compose.material3.Surface(Modifier.fillMaxSize()) { Column(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
                    listOf(true, false).forEach { on ->
                        com.etrisad.zenith.ui.screens.settings.FeatureToggleCard(
                            icon = Icons.Outlined.Bedtime, title = "Bedtime", enabledText = "Active based on schedule", enabled = on, onToggle = {}
                        )
                        com.etrisad.zenith.ui.components.ScheduleRing(
                            window = com.etrisad.zenith.util.TimeWindow(22 * 60, 7 * 60),
                            currentTime = java.time.LocalTime.of(if (on) 23 else 20, 30),
                            activeIcon = Icons.Outlined.Bedtime, endsInLabel = "Bedtime ends in"
                        )
                    }
                    com.etrisad.zenith.ui.screens.home.TimeProfileItem(com.etrisad.zenith.i18n.StringKey.Text.earlyBird, 0, 1) {}
                } }
            }
        }
        compose.mainClock.advanceTimeBy(3_000)
        compose.onNodeWithText("7h 30m").assertExists()
        compose.onNodeWithText("1h 30m").assertExists()
        save("toggle-card-and-ring", renderWindows())
    }

    @Test
    fun exclusionsPicker() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        listOf("Mail", "Chat", "Maps").forEach { name ->
            org.robolectric.Shadows.shadowOf(app.packageManager).installPackage(android.content.pm.PackageInfo().apply {
                packageName = "app.${name.lowercase()}"
                applicationInfo = android.content.pm.ApplicationInfo().apply { packageName = "app.${name.lowercase()}"; this.name = name; nonLocalizedLabel = name }
            })
        }
        var saved: Pair<Set<String>, Set<String>>? = null
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ZenithTheme(darkTheme = dark) {
                com.etrisad.zenith.ui.screens.settings.AppExclusionsBottomSheet(setOf("app.mail"), setOf("app.chat"), {}, { p, h -> saved = p to h })
            }
        }
        repeat(20) { Thread.sleep(50); compose.mainClock.advanceTimeBy(200) } // the list loads on another thread
        compose.onNodeWithText("Hidden (1)").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithText("Mail").performClick() // moves from Private to Hidden
        compose.mainClock.advanceTimeBy(1_000)
        save("exclusions-picker", renderWindows())
        compose.onNodeWithContentDescription("Save app exclusions").performClick()
        repeat(20) { Thread.sleep(20); compose.mainClock.advanceTimeBy(200) }
        org.junit.Assert.assertEquals(emptySet<String>() to setOf("app.chat", "app.mail"), saved)
    }

    @Test
    fun settingsSample() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ZenithTheme(darkTheme = dark) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Good evening", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                    PreferenceCategory(title = "General")
                    SettingsActionItem(
                        title = "Permissions", summary = "All required permissions granted", onClick = {},
                        icon = Icons.Outlined.Security,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
                    )
                    SettingsActionItem(
                        title = "Daily target", summary = "2 hours of screen time", onClick = {},
                        icon = Icons.Outlined.Timer, shape = RoundedCornerShape(8.dp)
                    )
                    SettingsToggle(
                        title = "Bedtime", description = "Wind down from 22:30", checked = true, onCheckedChange = {},
                        icon = Icons.Outlined.Bedtime,
                        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 24.dp, bottomEnd = 24.dp)
                    )
                    ZenithButton(
                        onClick = {}, text = "Start focus", icon = Icons.Outlined.PlayArrow,
                        size = ZenithButtonSize.Large, fillMaxWidth = true,
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                    )
                }
            }
        }
        // Infinite animations never go idle, so step the clock instead of waiting.
        compose.mainClock.advanceTimeBy(3_000)
        save("settings-sample", renderWindows())
    }

    @Test
    fun aboutCredits() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ZenithTheme(darkTheme = dark) {
                Column(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PreferenceCategory(title = "Credits")
                    com.etrisad.zenith.ui.screens.settings.DeveloperCard(
                        name = "Forked by alxwuz", role = "Maintainer of this fork", icon = Icons.Outlined.Person,
                        links = listOf(Icons.Outlined.Code to "https://github.com"), shape = RoundedCornerShape(24.dp, 24.dp, 8.dp, 8.dp)
                    )
                    com.etrisad.zenith.ui.screens.settings.DeveloperCard(
                        name = "Created by 1372Slash", role = "Original author", icon = Icons.Outlined.Person,
                        links = listOf(Icons.Outlined.Code to "https://github.com", Icons.Outlined.Language to "https://github.com", Icons.Outlined.Chat to "https://github.com"),
                        shape = RoundedCornerShape(8.dp)
                    )
                    com.etrisad.zenith.ui.screens.settings.DeveloperCard(
                        name = "Claude (Anthropic)", role = "Development assistant", icon = Icons.Outlined.AutoAwesome,
                        links = listOf(Icons.Outlined.Language to "https://github.com"), shape = RoundedCornerShape(8.dp, 8.dp, 24.dp, 24.dp)
                    )
                }
            }
        }
        compose.mainClock.advanceTimeBy(3_000)
        save("about-credits", renderWindows())
    }

    @Test
    fun bedtimeStreak() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ZenithTheme(darkTheme = dark) {
                Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp)) {
                    com.etrisad.zenith.ui.screens.bedtime.BedtimeStreakCard(
                        currentStreak = 4, bestStreak = 12,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(24.dp)
                    )
                }
            }
        }
        compose.mainClock.advanceTimeBy(3_000)
        save("bedtime-streak", renderWindows())
    }

    /** The lock-screen Pomodoro timer: focus on the light run, a long break on the dark run. */
    @Test
    fun pomodoroAod() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            ZenithTheme(darkTheme = true) {
                androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black)) {
                    com.etrisad.zenith.service.PomodoroAodFace(
                        now = 1_766_311_500_000L,
                        remainingMs = if (dark) 9 * 60_000L + 12_000L else 17 * 60_000L + 43_000L,
                        totalMs = if (dark) 15 * 60_000L else 25 * 60_000L,
                        phase = if (dark) com.etrisad.zenith.service.AodPhase.LONG_BREAK else com.etrisad.zenith.service.AodPhase.FOCUS,
                        session = if (dark) 4 else 2,
                        sessions = 4,
                    )
                }
            }
        }
        compose.mainClock.advanceTimeBy(3_000)
        save("pomodoro-aod", renderWindows())
    }

    /** A long settings list, scrolled a little, captured while the scroll indicator flashes. */
    @Test
    fun scrollIndicator() {
        compose.mainClock.autoAdvance = false
        val scroll = androidx.compose.foundation.ScrollState(600)
        compose.setContent {
            ZenithTheme(darkTheme = dark) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        // Padding before the scroll: the case where the thumb used to sit on the content.
                        .padding(horizontal = 16.dp)
                        .verticalScrollWithIndicator(scroll),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(16) { i ->
                        SettingsToggle(
                            title = "Setting ${i + 1}", description = "Something you can switch", checked = i % 3 == 0,
                            onCheckedChange = {}, icon = Icons.Outlined.Timer, shape = RoundedCornerShape(16.dp)
                        )
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(700)
        save("scroll-indicator", renderWindows())
    }
    /** The week chart with the trend tiles above it: axis labels must clear the first bar. */
    @Test
    fun historyChart() {
        compose.mainClock.autoAdvance = false
        val day = 86_400_000L
        val today = System.currentTimeMillis() / day * day
        val hours = listOf(5.2f, 5.5f, 7.1f, 4.9f, 6.0f, 5.8f, 0.9f)
        val history = hours.mapIndexed { i, h ->
            com.etrisad.zenith.ui.viewmodel.DailyUsage(date = today - (6 - i) * day, totalTime = (h * 3_600_000).toLong(), hasDatabaseRecord = true, isLive = i == 6)
        }
        val format: (Long) -> String = { ms -> "${ms / 3_600_000}h ${ms / 60_000 % 60}m" }
        compose.setContent {
            ZenithTheme(darkTheme = dark) {
                Column(
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    com.etrisad.zenith.ui.screens.home.UsageTrendsRow(yesterdayScreenTime = 20_220_000L, percentageChange = 0.4f, formatDuration = format)
                    com.etrisad.zenith.ui.components.UsageHistoryCard(history = history, targetMillis = 0L, formatDuration = format)
                }
            }
        }
        compose.mainClock.advanceTimeBy(3_000)
        save("history-chart", renderWindows())
    }

    /** Settings rows and the trend tiles at twice the system text size. */
    @Test
    fun largeText() {
        compose.mainClock.autoAdvance = false
        compose.setContent {
            val density = androidx.compose.ui.platform.LocalDensity.current
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(density.density, fontScale = 2f)
            ) {
                ZenithTheme(darkTheme = dark) {
                    Column(
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        PreferenceCategory(title = "General")
                        SettingsActionItem(
                            title = "Emergency Recharge Time", summary = "1 charge every 1 hour", onClick = {},
                            icon = Icons.Outlined.Security, shape = RoundedCornerShape(24.dp, 24.dp, 8.dp, 8.dp)
                        )
                        SettingsToggle(
                            title = "Bedtime", description = "Wind down from 22:30", checked = true, onCheckedChange = {},
                            icon = Icons.Outlined.Bedtime, shape = RoundedCornerShape(8.dp, 8.dp, 24.dp, 24.dp)
                        )
                        com.etrisad.zenith.ui.screens.home.UsageTrendsRow(yesterdayScreenTime = 20_220_000L, percentageChange = 12f, formatDuration = { "5h 37m" })
                    }
                }
            }
        }
        compose.mainClock.advanceTimeBy(3_000)
        save("large-text", renderWindows())
    }
}
