package com.etrisad.zenith.data.local.database

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Upgrades the oldest exported schema to the current one, so a missing or broken migration fails here instead of wiping users' data. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class DatabaseMigrationTest {
    private val dbName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), ZenithDatabase::class.java)

    @Test
    fun migratesFrom12ToCurrentAndKeepsShields() {
        helper.createDatabase(dbName, 12).use { db ->
            db.execSQL(
                "INSERT INTO shields VALUES ('com.example.app', 'Example', 'SHIELD', 30, 0, 3, 1, 0, 0, " +
                    "1800000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 5, 0)"
            )
        }

        val current = helper.runMigrationsAndValidate(dbName, latestSchemaVersion(), true, *ZenithDatabase.ALL_MIGRATIONS)

        current.query("SELECT appName, timeLimitMinutes, currentStreak FROM shields WHERE packageName = 'com.example.app'").use {
            assertEquals(true, it.moveToFirst())
            assertEquals("Example", it.getString(0))
            assertEquals(30, it.getInt(1))
            assertEquals(5, it.getInt(2))
        }
    }

    private fun latestSchemaVersion(): Int =
        InstrumentationRegistry.getInstrumentation().context.assets
            .list(ZenithDatabase::class.java.canonicalName!!)!!
            .maxOf { it.removeSuffix(".json").toInt() }
}
