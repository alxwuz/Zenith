package com.etrisad.zenith

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks the main tabs on an emulator and fails on a crash or on raw translation keys
 * (like "permission.grant") showing up as text. Screenshots go to /sdcard/zenith-screens.
 */
@RunWith(AndroidJUnit4::class)
class SmokeTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val pkg = "com.etrisad.zenith"
    private var scenario: ActivityScenario<MainActivity>? = null
    private val rawKey = Regex("^[a-z][a-z0-9_]*(\\.[a-zA-Z0-9_]+)+$")
    private val problems = mutableListOf<String>()

    private fun shell(cmd: String) {
        instrumentation.uiAutomation.executeShellCommand(cmd).use { fd ->
            java.io.FileInputStream(fd.fileDescriptor).readBytes() // wait for the command to finish
        }
    }

    @Before
    fun setUp() {
        shell("pm grant $pkg android.permission.POST_NOTIFICATIONS")
        shell("appops set $pkg GET_USAGE_STATS allow")
        shell("appops set $pkg SYSTEM_ALERT_WINDOW allow")
        shell("mkdir -p /sdcard/zenith-screens")
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun visibleTexts(): List<String> =
        compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { it.config.getOrNull(SemanticsProperties.Text).orEmpty() }
            .map { it.text }

    /** Records raw keys for this screen and saves a screenshot; failures are reported together at the end. */
    private fun check(screen: String) {
        Thread.sleep(1500) // let transitions settle
        val texts = visibleTexts()
        texts.filter { rawKey.matches(it) }.forEach { problems += "$screen shows raw key: $it" }
        shell("screencap -p /sdcard/zenith-screens/$screen.png")
        println("SmokeTest[$screen] ${texts.size} texts: ${texts.take(40)}")
    }

    private fun openTab(route: String) {
        compose.onNodeWithTag("nav_$route").assertIsDisplayed().performClick()
    }

    @Test
    fun mainScreensOpenWithoutRawKeys() {
        // First run may show a permission/onboarding sheet; check it, then back out of it.
        Thread.sleep(3000)
        check("start")
        repeat(3) {
            if (compose.onAllNodes(hasText("Close for now")).fetchSemanticsNodes().isNotEmpty()) {
                compose.onNodeWithText("Close for now").performClick()
                Thread.sleep(1500)
            }
        }
        try {
            compose.waitUntil(20_000) { compose.onAllNodes(hasTestTag("nav_home")).fetchSemanticsNodes().isNotEmpty() }
        } catch (e: Throwable) {
            check("stuck") // screenshot and texts of what is actually on screen
            throw AssertionError("Tab bar never appeared. ${problems.joinToString()}", e)
        }
        check("home")
        openTab("focus"); check("focus")
        openTab("settings"); check("settings")
        openTab("home"); check("home-again")
        if (problems.isNotEmpty()) throw AssertionError(problems.joinToString("\n"))
    }
}
