package com.etrisad.zenith.service

import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** YouTube was on a break, and a Short went on in its small floating window. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class FloatingVideoTest {
    private val service = Robolectric.buildService(ZenithService::class.java).get()
    private val asked = mutableListOf<String>()
    private val opened = mutableListOf<String>()
    private val closed = mutableSetOf("com.video")
    private val floating = FloatingVideo(service, isClosed = { it in closed }, openApp = { opened += it })

    @Suppress("DEPRECATION")
    private fun window(app: String, isFloating: Boolean): AccessibilityWindowInfo {
        val root = AccessibilityNodeInfo.obtain().apply { packageName = app; addAction(AccessibilityNodeInfo.ACTION_DISMISS) }
        shadowOf(root).setOnPerformActionListener { action, _ -> (action == AccessibilityNodeInfo.ACTION_DISMISS).also { if (it) asked += app } }
        return AccessibilityWindowInfo.obtain().also {
            shadowOf(it).setType(AccessibilityWindowInfo.TYPE_APPLICATION)
            shadowOf(it).setPictureInPicture(isFloating)
            shadowOf(it).setRoot(root)
        }
    }

    private fun shows(vararg windows: AccessibilityWindowInfo) = shadowOf(service).setWindows(windows.toList())

    @Test
    fun aClosedAppsWindowGoes() {
        shows(window("com.phone.home", false), window("com.video", true))
        assertEquals("com.video", floating.closeBlocked(now = 100_000L))
        assertEquals(listOf("com.video"), asked)
        shows(window("com.phone.home", false))
        assertNull(floating.closeBlocked(now = 102_000L))
        assertEquals(emptyList<String>(), opened)
    }

    @Test
    fun otherWindowsStay() {
        shows(window("com.video", false), window("com.maps", true))
        assertNull(floating.closeBlocked(now = 100_000L))
        closed.clear()
        shows(window("com.video", true))
        assertNull("it has minutes left", floating.closeBlocked(now = 100_000L))
        assertEquals(emptyList<String>(), asked)
    }

    @Test
    fun aStubbornWindowIsOpenedOnceForItsBlockScreen() {
        shows(window("com.video", true))
        for (second in 100L..150L step 2) floating.closeBlocked(now = second * 1_000L)
        assertEquals(listOf("com.video"), opened)
    }
}
