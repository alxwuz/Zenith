package com.etrisad.zenith.util

import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.i18n.AppStringsHolder
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.preferences.dataStore
import com.etrisad.zenith.data.preferences.runtimeDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object BackupUtils {
    private const val DATABASE_NAME = "zenith_database"
    private const val PREFS_FILE_NAME = "settings.preferences_pb"
    private const val RUNTIME_FILE_NAME = "runtime_state.preferences_pb" // best streaks, last sync
    private const val PROFILE_DIR = "profile"

    data class BackupMetadata(
        val hasDatabase: Boolean,
        val hasPreferences: Boolean,
        val fileSize: Long,
        val latestUsageDate: String? = null,
        val latestUsageMillis: Long? = null,
        val hasHourly: Boolean = false,
        val hasPiechart: Boolean = false,
        val historySnapshot: List<Pair<String, Long>> = emptyList(),
        val topAppsHistory: List<Triple<String, String, Long>> = emptyList(),
        val latestHourlyData: Map<Int, Long> = emptyMap(),
        val latestPiechartData: Map<String, Long> = emptyMap(),
        val latestShieldUsage: Long = 0L,
        val latestGoalUsage: Long = 0L,
        val latestOtherUsage: Long = 0L
    )

    fun restartApp(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        val componentName = intent?.component
        val mainIntent = Intent.makeRestartActivityTask(componentName)
        context.startActivity(mainIntent)
        Runtime.getRuntime().exit(0)
    }

    suspend fun backupDatabase(context: Context, targetUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        // VACUUM INTO writes one consistent snapshot, even while the services keep writing.
        val snapshot = File(context.cacheDir, "backup_snapshot.db")
        try {
            snapshot.delete()
            ZenithDatabase.getDatabase(context).openHelper.writableDatabase
                .execSQL("VACUUM INTO '${snapshot.path.replace("'", "''")}'")

            val out = context.contentResolver.openOutputStream(targetUri)
                ?: return@withContext Result.failure(IllegalStateException("Cannot open backup target"))
            out.use { outputStream ->
                ZipOutputStream(outputStream).use { zipOut ->
                    addToZip(zipOut, snapshot, DATABASE_NAME)
                    listOf(PREFS_FILE_NAME, RUNTIME_FILE_NAME).forEach { name ->
                        File(context.filesDir, "datastore/$name").takeIf { it.exists() }?.let { addToZip(zipOut, it, name) }
                    }
                    File(context.filesDir, PROFILE_DIR).listFiles()?.forEach { addToZip(zipOut, it, "$PROFILE_DIR/${it.name}") }
                }
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            snapshot.delete()
        }
    }

    /**
     * Checks the backup in a temp folder first and only then replaces live data, so a broken,
     * partial or newer-version backup fails instead of wiping the current database.
     */
    suspend fun restoreDatabase(context: Context, sourceUri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        val work = File(context.cacheDir, "restore_work").apply { deleteRecursively(); mkdirs() }
        try {
            val tempDb = File(work, "restore.db")
            // DataStore only opens files ending in .preferences_pb.
            val tempPrefs = File(work, "restore.preferences_pb")
            val tempRuntime = File(work, "restore_runtime.preferences_pb")
            val tempProfile = File(work, PROFILE_DIR).apply { mkdirs() }
            val resolver = context.contentResolver
            resolver.openInputStream(sourceUri)?.use { inputStream ->
                ZipInputStream(inputStream).use { zipIn ->
                    var entry: ZipEntry? = zipIn.nextEntry
                    while (entry != null) {
                        val target = when (entry.name) {
                            DATABASE_NAME -> tempDb
                            "$DATABASE_NAME-wal" -> File("${tempDb.path}-wal")
                            PREFS_FILE_NAME -> tempPrefs
                            RUNTIME_FILE_NAME -> tempRuntime
                            // Only the last part of the name, so an entry can't be written outside this folder.
                            else -> if (entry.name.startsWith("$PROFILE_DIR/") && !entry.isDirectory) File(tempProfile, File(entry.name).name)
                                else null // -shm is rebuilt by SQLite
                        }
                        target?.let { FileOutputStream(it).use { out -> zipIn.copyTo(out) } }
                        zipIn.closeEntry()
                        entry = zipIn.nextEntry
                    }
                }
            } ?: return@withContext Result.failure(IllegalStateException(AppStringsHolder.current.t(StringKey.DataManagement.backupNoFile)))

            // Older backups can be a bare SQLite file instead of a zip.
            if (!tempDb.exists() && !tempPrefs.exists()) {
                resolver.openInputStream(sourceUri)?.use { input ->
                    FileOutputStream(tempDb).use { input.copyTo(it) }
                }
            }
            if (!tempDb.exists() && !tempPrefs.exists()) {
                return@withContext Result.failure(IllegalArgumentException(AppStringsHolder.current.t(StringKey.DataManagement.backupEmpty)))
            }

            if (tempDb.exists()) {
                val currentVersion = ZenithDatabase.getDatabase(context).openHelper.readableDatabase.version
                checkBackupDatabase(tempDb, currentVersion)?.let { problem ->
                    return@withContext Result.failure(IllegalArgumentException(problem))
                }
            }

            // Settings first: they can be put back, a replaced database can't.
            val previousPrefs = if (tempPrefs.exists()) context.dataStore.data.first() else null
            val previousRuntime = if (tempRuntime.exists()) context.runtimeDataStore.data.first() else null
            try {
                if (previousPrefs != null) restorePreferences(context.dataStore, tempPrefs)
                if (previousRuntime != null) restorePreferences(context.runtimeDataStore, tempRuntime)
                if (tempDb.exists()) replaceDatabase(context, tempDb)
            } catch (e: Exception) {
                if (previousPrefs != null) context.dataStore.updateData { previousPrefs }
                if (previousRuntime != null) context.runtimeDataStore.updateData { previousRuntime }
                throw e
            }
            // The data is already restored; a picture that can't be copied must not report that as failed.
            tempProfile.copyRecursively(File(context.filesDir, PROFILE_DIR), overwrite = true, onError = { _, _ -> OnErrorAction.SKIP })

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            work.deleteRecursively()
        }
    }

    private fun replaceDatabase(context: Context, source: File) {
        val dbFile = context.getDatabasePath(DATABASE_NAME)
        dbFile.parentFile?.mkdirs()
        val staged = File("${dbFile.path}.restore")
        source.copyTo(staged, overwrite = true)
        ZenithDatabase.closeDatabase()
        File("${dbFile.path}-wal").delete()
        File("${dbFile.path}-shm").delete()
        if (!staged.renameTo(dbFile)) {
            staged.delete()
            error("Could not replace the database file")
        }
    }

    /** Returns why [file] can't be restored, or null when it is a healthy Zenith database this app can open. */
    internal fun checkBackupDatabase(file: File, currentVersion: Int): String? = try {
        android.database.sqlite.SQLiteDatabase.openDatabase(
            file.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE
        ).use { db ->
            val version = db.version
            val integrity = db.rawQuery("PRAGMA integrity_check", null).use {
                if (it.moveToFirst()) it.getString(0) else null
            }
            // Fold a WAL from older backups into the main file so it is restored as one file.
            db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
            when {
                version <= 0 -> AppStringsHolder.current.t(StringKey.DataManagement.backupNotZenith)
                version < ZenithDatabase.OLDEST_MIGRATABLE_VERSION -> AppStringsHolder.current.t(StringKey.DataManagement.backupTooOld)
                version > currentVersion ->
                    AppStringsHolder.current.t(StringKey.DataManagement.backupTooNew, version, currentVersion)
                integrity != "ok" -> AppStringsHolder.current.t(StringKey.DataManagement.backupDamaged, integrity)
                else -> null
            }
        }
    } catch (e: Exception) {
        AppStringsHolder.current.t(StringKey.DataManagement.backupUnreadable, e.message)
    }

    // Goes through the live DataStore: writing its file directly would be undone by its in-memory copy.
    private suspend fun restorePreferences(
        store: androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>,
        file: File
    ) {
        val scope = kotlinx.coroutines.CoroutineScope(Dispatchers.IO + kotlinx.coroutines.SupervisorJob())
        try {
            val restored = androidx.datastore.preferences.core.PreferenceDataStoreFactory
                .create(scope = scope, produceFile = { file })
                .data.first()
            store.updateData { restored.toMutablePreferences() }
        } finally {
            scope.cancel()
        }
    }

    suspend fun getBackupMetadata(context: Context, uri: Uri): BackupMetadata? = withContext(Dispatchers.IO) {
        try {
            var hasDb = false
            var hasPrefs = false
            val fileSize = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L

            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                ZipInputStream(inputStream).use { zipIn ->
                    try {
                        var entry = zipIn.nextEntry
                        while (entry != null) {
                            val entryName = entry.name.lowercase()
                            if (entryName.contains(DATABASE_NAME.lowercase())) hasDb = true
                            if (entryName.contains(PREFS_FILE_NAME.lowercase())) hasPrefs = true

                            zipIn.closeEntry()
                            entry = zipIn.nextEntry
                        }
                    } catch (e: Exception) {
                    }
                }
            }

            if (!hasDb && !hasPrefs) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val header = ByteArray(16)
                    if (input.read(header) >= 16) {
                        val headerString = String(header)
                        if (headerString.contains("SQLite format 3")) {
                            hasDb = true
                        }
                    }
                }
            }

            if (hasDb || hasPrefs) {
                var latestDate: String? = null
                var latestMillis: Long? = null
                var hasHourly = false
                var hasPiechart = false
                var historySnapshot = listOf<Pair<String, Long>>()
                var topAppsHistory = listOf<Triple<String, String, Long>>()
                var latestHourlyData = mapOf<Int, Long>()
                var latestPiechartData = mapOf<String, Long>()
                var shieldU = 0L
                var goalU = 0L
                var otherU = 0L

                if (hasDb) {
                    val tempDbFile = File(context.cacheDir, "temp_restore.db")
                    val tempWalFile = File(context.cacheDir, "temp_restore.db-wal")
                    val tempShmFile = File(context.cacheDir, "temp_restore.db-shm")
                    var db: android.database.sqlite.SQLiteDatabase? = null
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            ZipInputStream(input).use { zipIn ->
                                var entry = zipIn.nextEntry
                                while (entry != null) {
                                    when (entry.name) {
                                        DATABASE_NAME -> FileOutputStream(tempDbFile).use { zipIn.copyTo(it) }
                                        "$DATABASE_NAME-wal" -> FileOutputStream(tempWalFile).use { zipIn.copyTo(it) }
                                        "$DATABASE_NAME-shm" -> FileOutputStream(tempShmFile).use { zipIn.copyTo(it) }
                                    }
                                    zipIn.closeEntry()
                                    entry = zipIn.nextEntry
                                }
                            }

                            if (!tempDbFile.exists() || tempDbFile.length() == 0L) {
                                context.contentResolver.openInputStream(uri)?.use { rawInput ->
                                    FileOutputStream(tempDbFile).use { rawInput.copyTo(it) }
                                }
                            }
                        }

                        if (tempDbFile.exists() && tempDbFile.length() > 0) {
                            db = android.database.sqlite.SQLiteDatabase.openDatabase(
                                tempDbFile.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READONLY
                            )

                            val maxDate: String? = db.rawQuery("SELECT MAX(date) FROM daily_usage", null).use {
                                if (it.moveToFirst()) it.getString(0) else null
                            }
                            latestDate = maxDate

                            db.rawQuery(
                                "SELECT usageTimeMillis FROM daily_usage WHERE packageName = 'TOTAL' AND date = ?",
                                arrayOf(maxDate ?: "")
                            ).use { cursor ->
                                if (cursor.moveToFirst()) {
                                    latestMillis = cursor.getLong(0)
                                }
                            }

                            try {
                                db.rawQuery("SELECT 1 FROM hourly_usage LIMIT 1", null).use {
                                    hasHourly = it.moveToFirst()
                                }
                            } catch (_: Exception) {}

                            try {
                                db.rawQuery(
                                    "SELECT date, usageTimeMillis FROM daily_usage WHERE packageName = 'TOTAL' ORDER BY date DESC LIMIT 21",
                                    null
                                ).use { cursor ->
                                    val snapshot = mutableListOf<Pair<String, Long>>()
                                    while (cursor.moveToNext()) {
                                        snapshot.add(cursor.getString(0) to cursor.getLong(1))
                                    }
                                    historySnapshot = snapshot
                                }
                            } catch (_: Exception) {}

                            try {
                                db.rawQuery(
                                    "SELECT date, packageName, usageTimeMillis FROM daily_usage WHERE packageName != 'TOTAL' AND packageName NOT LIKE '%_TOTAL' ORDER BY date DESC, usageTimeMillis DESC",
                                    null
                                ).use { cursor ->
                                    val topAppsMap = mutableMapOf<String, Pair<String, Long>>()
                                    while (cursor.moveToNext()) {
                                        val date = cursor.getString(0)
                                        if (!topAppsMap.containsKey(date)) {
                                            topAppsMap[date] = cursor.getString(1) to cursor.getLong(2)
                                        }
                                    }
                                    topAppsHistory = topAppsMap.map { Triple(it.key, it.value.first, it.value.second) }
                                        .sortedByDescending { it.first }
                                        .take(21)
                                }
                            } catch (_: Exception) {}

                            if (hasHourly) {
                                try {
                                    val latestHourlyDate = db.rawQuery("SELECT MAX(date) FROM hourly_usage", null).use {
                                        if (it.moveToFirst()) it.getString(0) else maxDate
                                    }

                                    db.rawQuery(
                                        "SELECT hour, usageTimeMillis FROM hourly_usage WHERE date = ? AND packageName = 'TOTAL' GROUP BY hour",
                                        arrayOf(latestHourlyDate ?: "")
                                    ).use { cursor ->
                                        val hourly = mutableMapOf<Int, Long>()
                                        while (cursor.moveToNext()) {
                                            hourly[cursor.getInt(0)] = cursor.getLong(1)
                                        }
                                        latestHourlyData = hourly
                                    }
                                } catch (_: Exception) {}
                            }

                            try {
                                db.rawQuery(
                                    "SELECT packageName, usageTimeMillis FROM daily_usage WHERE date = ? AND packageName != 'TOTAL' AND packageName NOT LIKE '%_TOTAL' ORDER BY usageTimeMillis DESC LIMIT 5",
                                    arrayOf(maxDate ?: "")
                                ).use { cursor ->
                                    val pie = mutableMapOf<String, Long>()
                                    while (cursor.moveToNext()) {
                                        pie[cursor.getString(0)] = cursor.getLong(1)
                                    }
                                    latestPiechartData = pie
                                    hasPiechart = pie.isNotEmpty()
                                }
                            } catch (_: Exception) {}

                            try {
                                db.rawQuery(
                                    "SELECT packageName, usageTimeMillis FROM daily_usage WHERE date = ? AND packageName LIKE '%_TOTAL'",
                                    arrayOf(maxDate ?: "")
                                ).use { cursor ->
                                    while (cursor.moveToNext()) {
                                        val pkg = cursor.getString(0)
                                        val valU = cursor.getLong(1)
                                        when (pkg) {
                                            "SHIELD_TOTAL" -> shieldU = valU
                                            "GOAL_TOTAL" -> goalU = valU
                                            "OTHER_TOTAL" -> otherU = valU
                                        }
                                    }
                                }
                            } catch (_: Exception) {}
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        db?.close()
                        tempDbFile.delete()
                        tempWalFile.delete()
                        tempShmFile.delete()
                    }
                }

                BackupMetadata(
                    hasDatabase = hasDb,
                    hasPreferences = hasPrefs,
                    fileSize = fileSize,
                    latestUsageDate = latestDate,
                    latestUsageMillis = latestMillis,
                    hasHourly = hasHourly,
                    hasPiechart = hasPiechart,
                    historySnapshot = historySnapshot,
                    topAppsHistory = topAppsHistory,
                    latestHourlyData = latestHourlyData,
                    latestPiechartData = latestPiechartData,
                    latestShieldUsage = shieldU,
                    latestGoalUsage = goalU,
                    latestOtherUsage = otherU
                )
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun addToZip(zipOut: ZipOutputStream, file: File, entryName: String) {
        FileInputStream(file).use { input ->
            zipOut.putNextEntry(ZipEntry(entryName))
            input.copyTo(zipOut)
            zipOut.closeEntry()
        }
    }
}