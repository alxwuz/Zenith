package com.etrisad.zenith.service

import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.etrisad.zenith.R
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.i18n.AppStringsHolder
import com.etrisad.zenith.i18n.StringKey
import kotlinx.coroutines.delay
import java.lang.ref.WeakReference
import java.util.Date
import java.util.Locale

/**
 * A dim, black timer shown over the lock screen while a Pomodoro runs. Apps can't draw on a
 * screen that is off, so this keeps it on at minimum brightness instead, like an AOD.
 */
class PomodoroAodActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = WeakReference(this)
        getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply { screenBrightness = 0.02f }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val prefsFlow = (application as ZenithApplication).userPreferencesRepository.userPreferencesFlow
        setContent {
            val prefs by prefsFlow.collectAsState(initial = UserPreferences())
            AodContent(prefs, onDismiss = ::finish)
        }
    }

    // Left after unlocking (swiped home, opened an app): done. Screen-off is handled by onScreenOff,
    // and lock-screen transitions can stop it briefly, so those don't count.
    override fun onStop() {
        super.onStop()
        val unlocked = !(getSystemService(KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked
        if (unlocked && (getSystemService(POWER_SERVICE) as PowerManager).isInteractive) finish()
    }

    companion object {
        private const val CHANNEL_ID = "zenith_pomodoro_aod"
        private const val NOTIFICATION_ID = 8811
        private var current: WeakReference<PomodoroAodActivity>? = null

        /** Opened from the Pomodoro screen's button: Zenith is in front, so nothing can block it. */
        fun open(context: Context) {
            context.startActivity(Intent(context, PomodoroAodActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        /**
         * Called on screen-off (main thread). Power pressed while the AOD shows means "really off":
         * close it. Otherwise open it if a Pomodoro runs and the user turned the AOD on.
         */
        fun onScreenOff(context: Context, prefs: UserPreferences?) {
            val open = current?.get()?.takeUnless { it.isFinishing || it.isDestroyed }
            if (open != null) {
                open.finish()
                return
            }
            if (prefs?.pomodoroAod != true || !SharedMonitoringState.isPomodoroActive) return
            val intent = Intent(context, PomodoroAodActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
            }
            // Many phones silently block opening screens from the background; a full-screen
            // notification is how alarms get through. The activity cancels it once it opens.
            try {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                    manager.createNotificationChannel(
                        NotificationChannel(CHANNEL_ID, AppStringsHolder.current.t(StringKey.Pomodoro.aod), NotificationManager.IMPORTANCE_HIGH)
                            .apply { setSound(null, null); enableVibration(false); setShowBadge(false) }
                    )
                }
                val pending = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                manager.notify(
                    NOTIFICATION_ID,
                    NotificationCompat.Builder(context, CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_snooze)
                        .setContentTitle(AppStringsHolder.current.t(StringKey.Pomodoro.aod))
                        .setCategory(NotificationCompat.CATEGORY_ALARM)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                        .setFullScreenIntent(pending, true)
                        .setContentIntent(pending)
                        .setSilent(true)
                        .setTimeoutAfter(10_000L)
                        .build()
                )
            } catch (_: Exception) {
            }
        }
    }
}

@Composable
private fun AodContent(prefs: UserPreferences, onDismiss: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L - System.currentTimeMillis() % 1_000L)
            now = System.currentTimeMillis()
        }
    }
    val loaded = prefs.pomodoroSessionEndTimestamp > 0L
    val active = prefs.pomodoroEnabled && prefs.pomodoroSessionEndTimestamp > now
    LaunchedEffect(loaded, active) { if (loaded && !active) onDismiss() }

    val strings = AppStringsHolder.current
    val label = when {
        SharedMonitoringState.isPomodoroPaused -> strings.t(StringKey.Pomodoro.aodPaused)
        prefs.pomodoroBreakEndTimestamp > now -> strings.t(StringKey.Pomodoro.breakLabel)
        else -> strings.t(StringKey.Pomodoro.focus)
    }
    val seconds = PomodoroNotificationHelper.remainingMillis(prefs, now) / 1_000L
    // Move a little every minute so the text doesn't burn into an OLED panel.
    val minute = now / 60_000L
    val dx = ((minute * 37) % 41 - 20).toInt().dp
    val dy = ((minute * 53) % 81 - 40).toInt().dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.offset(dx, dy),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = android.text.format.DateFormat.getTimeFormat(androidx.compose.ui.platform.LocalContext.current).format(Date(now)),
                color = Color(0xFF8A8A8A),
                fontSize = 20.sp,
            )
            Text(
                text = String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60),
                color = Color(0xFFB0B0B0),
                fontSize = 72.sp,
                fontWeight = FontWeight.Light,
            )
            Text(text = label, color = Color(0xFF8A8A8A), fontSize = 18.sp)
        }
    }
}
