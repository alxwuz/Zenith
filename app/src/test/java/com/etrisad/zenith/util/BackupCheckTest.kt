package com.etrisad.zenith.util

import android.database.sqlite.SQLiteDatabase
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class BackupCheckTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun database(version: Int): File {
        val file = File(tmp.root, "v$version.db")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL("CREATE TABLE t (x INTEGER)")
            db.version = version
        }
        return file
    }

    @Test
    fun acceptsAHealthyDatabaseAtOrBelowTheAppVersion() {
        assertNull(BackupUtils.checkBackupDatabase(database(38), currentVersion = 38))
        assertNull(BackupUtils.checkBackupDatabase(database(20), currentVersion = 38))
    }

    @Test
    fun rejectsANewerDatabaseInsteadOfWipingOnDowngrade() {
        assertTrue(BackupUtils.checkBackupDatabase(database(39), currentVersion = 38)!!.contains("newer"))
    }

    @Test
    fun rejectsDatabasesWithNoMigrationPath() {
        assertTrue(BackupUtils.checkBackupDatabase(database(2), currentVersion = 38)!!.contains("too old"))
        assertTrue(BackupUtils.checkBackupDatabase(database(0), currentVersion = 38)!!.contains("Not a Zenith"))
    }

    @Test
    fun rejectsAFileThatIsNotADatabase() {
        val junk = File(tmp.root, "junk.db").apply { writeText("not sqlite at all, just a cut-off download") }
        assertTrue(BackupUtils.checkBackupDatabase(junk, currentVersion = 38) != null)
    }
}
