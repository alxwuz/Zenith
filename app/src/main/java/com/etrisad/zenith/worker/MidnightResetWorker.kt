package com.etrisad.zenith.worker

import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.AppUsageMonitorService
import com.etrisad.zenith.service.needsMonitor
import com.etrisad.zenith.service.UsageSyncManager
import com.etrisad.zenith.ui.widget.PhoneFreeTimeWidget
import com.etrisad.zenith.ui.widget.RemainingTargetWidget
import com.etrisad.zenith.ui.widget.TotalScreenTimeWidget
import com.etrisad.zenith.util.MidnightResetScheduler
import com.etrisad.zenith.util.ScreenUsageHelper
import kotlinx.coroutines.flow.first

class MidnightResetWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (com.etrisad.zenith.crash.SafeMode.isEnabled(applicationContext)) return Result.success()
        ScreenUsageHelper.clearCache()
        UsageSyncManager.invalidateSyncCache()

        val app = applicationContext as? ZenithApplication
        val prefsRepo = app?.userPreferencesRepository ?: UserPreferencesRepository(applicationContext)
        val prefs = prefsRepo.userPreferencesFlow.first()

        if (app != null) {
            try {
                app.shieldRepository.resetDailyRemainingTimes()
                UsageSyncManager(applicationContext, app.shieldRepository, prefsRepo).syncUsageData(force = true)
            } catch (_: Exception) {
            }
        }

        val needsService = app == null || needsMonitor(prefs, app.shieldRepository)
        if (needsService) {
            AppUsageMonitorService.startMonitorService(
                applicationContext,
                ACTION_MIDNIGHT_RESET_SERVICE
            )
        }
        MidnightResetScheduler.scheduleMidnightResetTask(
            applicationContext,
            prefs.dayStartHour,
            prefs.dayStartMinute
        )

        TotalScreenTimeWidget().updateAll(applicationContext)
        RemainingTargetWidget().updateAll(applicationContext)
        PhoneFreeTimeWidget().updateAll(applicationContext)

        return Result.success()
    }

    companion object {
        const val ACTION_MIDNIGHT_RESET_SERVICE = "com.etrisad.zenith.action.MIDNIGHT_RESET_SERVICE"
    }
}
