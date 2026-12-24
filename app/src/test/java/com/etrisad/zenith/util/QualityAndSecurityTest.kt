package com.etrisad.zenith.util

import com.etrisad.zenith.data.manager.GitHubUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

class QualityAndSecurityTest {

    @Test
    fun copyBoundedAllowsDataWithinLimit() {
        val payload = ByteArray(1024) { (it % 127).toByte() }
        val out = ByteArrayOutputStream()
        val copied = BackupUtils.copyBounded(ByteArrayInputStream(payload), out, maxBytes = 1024L)
        assertEquals(1024L, copied)
        assertEquals(1024, out.size())
    }

    @Test
    fun copyBoundedRejectsZipBombExceedingLimit() {
        val payload = ByteArray(2048) { 1 }
        val out = ByteArrayOutputStream()
        try {
            BackupUtils.copyBounded(ByteArrayInputStream(payload), out, maxBytes = 1024L)
            fail("Expected IOException when stream exceeds maxBytes")
        } catch (expected: IOException) {
            assertTrue(expected.message?.contains("maximum allowed") == true)
        }
    }

    @Test
    fun semVerComparisonHandlesPreReleasesAndPrefixes() {
        assertTrue(GitHubUpdateManager.compareVersions("1.7.0", "1.6.6") > 0)
        assertTrue(GitHubUpdateManager.compareVersions("v1.7.0-beta1", "1.6.6") > 0)
        assertTrue(GitHubUpdateManager.compareVersions("1.7.0", "1.7.0-beta1") > 0)
        assertTrue(GitHubUpdateManager.compareVersions("1.7.0-rc1", "1.7.0-beta1") > 0)
        assertEquals(0, GitHubUpdateManager.compareVersions("v1.6.6", "1.6.6"))
        assertTrue(GitHubUpdateManager.compareVersions("1.6.5", "1.6.6") < 0)
    }

    @Test
    fun releasesFromBeforeTheRestartAreIgnored() {
        fun release(tag: String, date: String?) = com.etrisad.zenith.data.remote.model.GitHubRelease(tag, tag, "", "", date, emptyList())
        assertFalse("1.9.9 is older than 1.0.0 now", release("v1.9.9", "2026-12-22T17:41:31Z").isSinceRestart)
        assertFalse(release("v1.9.9", null).isSinceRestart)
        assertTrue(release("v1.0.0", "2026-12-23T00:00:01Z").isSinceRestart)
        assertTrue("1.0.0 must install over 1.9.9", com.etrisad.zenith.BuildConfig.VERSION_CODE > 10_909)
    }
}
