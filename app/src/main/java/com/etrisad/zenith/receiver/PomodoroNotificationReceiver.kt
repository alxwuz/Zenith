package com.etrisad.zenith.receiver

import com.etrisad.zenith.service.PomodoroRunner
import com.etrisad.zenith.data.local.database.logFailedWork
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.service.PomodoroNotificationHelper
import com.etrisad.zenith.service.SharedMonitoringState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PomodoroNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO + logFailedWork).launch {
            try {
                val prefsRepo = UserPreferencesRepository(appContext)
                PomodoroRunner.restorePause(prefsRepo.userPreferencesFlow.first())
                when (action) {
                    PomodoroNotificationHelper.ACTION_PAUSE -> {
                        val prefs = prefsRepo.userPreferencesFlow.first()
                        val now = System.currentTimeMillis()
                        if (prefs.pomodoroEnabled &&
                            prefs.pomodoroSessionEndTimestamp > now &&
                            prefs.pomodoroPauseable &&
                            !SharedMonitoringState.isPomodoroPaused
                        ) PomodoroRunner.pause(prefsRepo)
                    }
                    PomodoroNotificationHelper.ACTION_RESUME -> {
                        if (SharedMonitoringState.isPomodoroPaused) PomodoroRunner.resume(prefsRepo)
                    }
                }

                val prefs = prefsRepo.userPreferencesFlow.first()
                PomodoroNotificationHelper.updateFromPreferences(appContext, prefs)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
