package com.etrisad.zenith.worker

import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.etrisad.zenith.R
import com.etrisad.zenith.util.BackupUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class DatabaseBackupWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        if (com.etrisad.zenith.crash.SafeMode.isEnabled(applicationContext)) return@withContext Result.success()
        val directoryUriString = inputData.getString("directory_uri") ?: return@withContext Result.failure()
        val directoryUri = Uri.parse(directoryUriString)
        
        try {
            val formatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")
            val timestamp = LocalDateTime.now().format(formatter)
            val backupFolder = DocumentFile.fromTreeUri(applicationContext, directoryUri)
            
            if (backupFolder == null || !backupFolder.exists() || !backupFolder.canWrite()) {
                sendNotification(AppStringsHolder.current.t(StringKey.Text.backupFailed), AppStringsHolder.current.t(StringKey.Text.backupLocationIsNotAccessible))
                return@withContext Result.failure()
            }

            val fileName = "AutoBackup_$timestamp.zip"
            val targetFile = backupFolder.createFile("application/zip", fileName)
            if (targetFile == null) {
                sendNotification(AppStringsHolder.current.t(StringKey.Text.backupFailed), AppStringsHolder.current.t(StringKey.Text.couldNotCreateTheBackupFile))
                return@withContext Result.failure()
            }

            val result = BackupUtils.backupDatabase(applicationContext, targetFile.uri)

            if (result.isSuccess) {
                val app = applicationContext as com.etrisad.zenith.ZenithApplication
                app.userPreferencesRepository.setLastBackupTimestamp(System.currentTimeMillis())

                cleanupOldBackups(backupFolder)
                sendNotification(AppStringsHolder.current.t(StringKey.Text.backupSuccessful), AppStringsHolder.current.t(StringKey.Text.yourDataHasBeenAutomaticallyBacked, fileName))
                Result.success()
            } else {
                targetFile.delete()
                sendNotification(AppStringsHolder.current.t(StringKey.Text.backupFailed), AppStringsHolder.current.t(StringKey.Text.yourDataCouldNotBeSaved))
                Result.failure()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            sendNotification(AppStringsHolder.current.t(StringKey.Text.backupFailed), AppStringsHolder.current.t(StringKey.Text.anErrorOccurredDuringAutomaticBackup))
            Result.retry()
        }
    }

    private fun sendNotification(title: String, message: String) {
        val channelId = "zenith_backup_channel"
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (notificationManager.getNotificationChannel(channelId) == null) {
                val channel = NotificationChannel(
                    channelId,
                    AppStringsHolder.current.t(StringKey.Text.databaseBackups),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.notificationsAutoDbBackups)
                }
                notificationManager.createNotificationChannel(channel)
            }
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setContentTitle(title)
            .setContentText(message)
            .setSmallIcon(R.drawable.ic_database_upload)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setGroup("zenith_system")
            .build()

        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    private fun cleanupOldBackups(rootFolder: DocumentFile) {
        val backups = rootFolder.listFiles()
            .filter { it.isFile && it.name?.startsWith("AutoBackup_") == true && it.name?.endsWith(".zip") == true }
            .sortedByDescending { it.name }

        if (backups.size > 10) {
            for (i in 10 until backups.size) {
                backups[i].delete()
            }
        }
    }

    companion object {
        private const val NOTIFICATION_ID = 1005 // 1001-1004 belong to NotificationInsightsWorker
    }
}
