package com.etrisad.zenith.receiver

import com.etrisad.zenith.data.local.database.logFailedWork
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.etrisad.zenith.service.PomodoroNotificationHelper
import com.etrisad.zenith.service.PomodoroRunner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PomodoroNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO + logFailedWork).launch {
            try {
                when (action) {
                    PomodoroNotificationHelper.ACTION_PAUSE -> PomodoroRunner.pause(appContext)
                    PomodoroNotificationHelper.ACTION_RESUME -> PomodoroRunner.resume(appContext)
                    PomodoroNotificationHelper.ACTION_STOP -> PomodoroRunner.end(appContext)
                    PomodoroNotificationHelper.ACTION_ADVANCE -> PomodoroRunner.advance(appContext)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
