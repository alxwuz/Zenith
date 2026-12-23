package com.etrisad.zenith.util

import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.database.ZenithDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File

/** The extra package gives this test its own class loader: the settings and database stay open between tests, with the paths of the first one. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], instrumentedPackages = ["backup.test"])
class BackupRestoreTest {
    private val app = ApplicationProvider.getApplicationContext<ZenithApplication>()
    private val settings = app.userPreferencesRepository

    /** The restored settings were overwritten by the old ones a moment later. */
    @Test
    fun aRestoredBackupBringsBackSettingsAndLimits() = runBlocking {
        settings.setPomodoroSessionDurationMinutes(42)
        settings.setBackupDirectoryUri("old-folder")
        app.shieldRepository.insertShield(ShieldEntity("com.chat", "Chat", timeLimitMinutes = 30))
        val zip = File(app.cacheDir, "backup.zip")
        val file = Uri.parse("content://backups/backup.zip")
        shadowOf(app.contentResolver).registerOutputStream(file, zip.outputStream())
        assertTrue(BackupUtils.backupDatabase(app, file).isSuccess)

        settings.setPomodoroSessionDurationMinutes(25)
        settings.setBackupDirectoryUri("folder-of-this-phone")
        app.shieldRepository.deleteShield(ShieldEntity("com.chat", "Chat", timeLimitMinutes = 30))

        shadowOf(app.contentResolver).registerInputStream(file, zip.inputStream())
        val result = BackupUtils.restoreDatabase(app, file)
        assertTrue(result.exceptionOrNull().toString(), result.isSuccess)
        settings.setCheckUpdateOnStart(false)
        val now = settings.userPreferencesFlow.first()
        assertEquals(42, now.pomodoroSessionDurationMinutes)
        assertEquals("folder-of-this-phone", now.backupDirectoryUri)
        assertEquals(30, ZenithDatabase.getDatabase(app).shieldDao().getShieldByPackageName("com.chat")?.timeLimitMinutes)
    }

    @Test
    fun aBackupThatCannotBeWrittenIsNotCalledASuccess() = runBlocking {
        assertFalse(BackupUtils.backupDatabase(app, Uri.parse("content://nowhere/backup.zip")).isSuccess)
    }
}
