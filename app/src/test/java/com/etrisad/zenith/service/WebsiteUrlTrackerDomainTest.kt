package com.etrisad.zenith.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class WebsiteUrlTrackerDomainTest {
    private val service = object : AccessibilityService() {
        override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
        override fun onInterrupt() = Unit
    }

    @Test
    fun subdomainCountsTowardTheLimitedSiteUnlessItIsBlocked() {
        val before = SharedMonitoringState.allShieldsCache
        try {
            SharedMonitoringState.allShieldsCache = mapOf(
                "zenith-web:reddit.com" to ShieldEntity(
                    packageName = "zenith-web:reddit.com", appName = "Reddit", type = FocusType.SHIELD, timeLimitMinutes = 10
                )
            )
            val tracker = WebsiteUrlTracker(service) { it == "bad.reddit.com" }
            assertEquals("reddit.com", tracker.extractUrlDomain("https://old.reddit.com/r/x"))
            assertEquals("reddit.com", tracker.extractUrlDomain("m.reddit.com/r/x"))
            assertEquals("bad.reddit.com", tracker.extractUrlDomain("bad.reddit.com"))
            assertEquals("example.com", tracker.extractUrlDomain("example.com"))
        } finally {
            SharedMonitoringState.allShieldsCache = before
        }
    }
}
