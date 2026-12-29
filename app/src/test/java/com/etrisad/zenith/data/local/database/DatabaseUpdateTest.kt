package com.etrisad.zenith.data.local.database

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.ZenithApplication
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Updating the app must keep what was saved. The extra package gives this test its own class loader, so the database is its own too. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], instrumentedPackages = ["update.test"])
class DatabaseUpdateTest {
    @Test
    fun aLimitOfTheLastVersionIsStillThere() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<ZenithApplication>()
        ZenithDatabase.closeDatabase()
        val file = app.getDatabasePath("zenith_database")
        listOf("", "-wal", "-shm").forEach { File(file.path + it).delete() }
        file.parentFile?.mkdirs()
        val schema = JSONObject(File("schemas/com.etrisad.zenith.data.local.database.ZenithDatabase/38.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            val tables = schema.getJSONArray("entities")
            repeat(tables.length()) { index ->
                val table = tables.getJSONObject(index)
                fun sql(from: JSONObject) = from.getString("createSql").replace("\${TABLE_NAME}", table.getString("tableName"))
                old.execSQL(sql(table))
                table.optJSONArray("indices")?.let { indices -> repeat(indices.length()) { old.execSQL(sql(indices.getJSONObject(it))) } }
            }
            val setup = schema.getJSONArray("setupQueries")
            repeat(setup.length()) { old.execSQL(setup.getString(it)) }
            val columns = tables.getJSONObject(0).getJSONArray("fields").let { fields -> List(fields.length()) { fields.getJSONObject(it) } }
                .filter { it.optBoolean("notNull") }
            val known = mapOf("packageName" to "'com.old'", "appName" to "'Old'", "type" to "'SHIELD'", "timeLimitMinutes" to "45", "limitPeriod" to "'WEEKLY'", "activeDays" to "'2,3'")
            old.execSQL("INSERT INTO shields (${columns.joinToString { it.getString("columnName") }}) VALUES (${columns.joinToString { known[it.getString("columnName")] ?: "0" }})")
            old.version = 38
        }

        val limit = ZenithDatabase.getDatabase(app).shieldDao().getShieldByPackageName("com.old")
        assertEquals(45, limit?.timeLimitMinutes)
        assertEquals(setOf(2, 3), limit?.activeDays)
        assertEquals("the times from before", setOf(2, 5, 15), limit?.openMinutes)
        ZenithDatabase.getDatabase(app).shieldDao().insertShield(limit!!.copy(openMinutes = setOf(3, 10, 20)))
        assertEquals(listOf(3, 10, 20), ZenithDatabase.getDatabase(app).shieldDao().getShieldByPackageName("com.old")?.openMinutes?.toList())
        ZenithDatabase.closeDatabase()
    }
}
