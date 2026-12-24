package com.etrisad.zenith.service

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.etrisad.zenith.R
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.components.AodFace
import com.etrisad.zenith.ui.components.AodPomodoro
import com.etrisad.zenith.ui.components.AodState
import com.etrisad.zenith.ui.theme.ZenithTheme
import com.etrisad.zenith.util.ScreenUsageHelper
import com.etrisad.zenith.util.UsagePackageFilter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.lang.ref.WeakReference
import kotlin.math.roundToInt

/**
 * The always-on screen. An app can't draw on a screen that is off, so this keeps it on: black, with a few bright lines.
 * In a pocket or face down the screen goes really off. Power closes it, a tap goes to the lock screen, a swipe changes the brightness.
 */
class AodActivity : ComponentActivity() {
    private var pocketLock: PowerManager.WakeLock? = null
    private val wasOpenedByHand get() = intent.getBooleanExtra(EXTRA_BY_HAND, false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        current = WeakReference(this)
        getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        val repository = (application as ZenithApplication).userPreferencesRepository
        val openedByHand = wasOpenedByHand
        setContent {
            val preferences by repository.userPreferencesFlow.collectAsState(initial = null)
            ZenithTheme(darkTheme = true) {
                preferences?.let { loaded ->
                    AodContent(
                        preferences = loaded,
                        openedByHand = openedByHand,
                        onClose = ::finish,
                        applyBrightness = { level ->
                            window.attributes = window.attributes.apply {
                                screenBrightness = if (level < 0f) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else level
                            }
                        },
                        saveBrightness = { level -> lifecycleScope.launch { repository.setAodBrightness(level) } },
                        phoneBrightness = ::phoneBrightness
                    )
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        val power = getSystemService(PowerManager::class.java)
        if (pocketLock == null && power.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            @SuppressLint("WakelockTimeout") // given back in onStop
            pocketLock = power.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "zenith:aod").apply {
                setReferenceCounted(false)
                try { acquire() } catch (_: Exception) {}
            }
        }
    }

    /** Left after unlocking: done. The lock screen can also stop it for a moment, which doesn't count. */
    override fun onStop() {
        super.onStop()
        try { pocketLock?.release() } catch (_: Exception) {}
        pocketLock = null
        val isUnlocked = !getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if (isUnlocked && getSystemService(PowerManager::class.java).isInteractive) finish()
    }

    /** Some phones count to more than 255; the system says how far. */
    private fun phoneBrightness(): Float {
        val system = android.content.res.Resources.getSystem()
        @SuppressLint("DiscouragedApi") // there is no public way to ask for this one
        val id = system.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
        val max = (if (id != 0) system.getInteger(id) else 255).coerceAtLeast(1)
        return (Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, max / 2) / max.toFloat()).coerceIn(0.05f, 1f)
    }

    companion object {
        private const val CHANNEL_ID = "zenith_always_on"
        private const val NOTIFICATION_ID = 8811
        private const val EXTRA_BY_HAND = "by_hand"
        private const val LOCK_WAIT_MS = 8_000L
        private var current: WeakReference<AodActivity>? = null
        private const val NEVER = -1_000_000L
        private var openedAt = NEVER
        private var opening: Job? = null
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        /** True while it covers the screen, or is just about to: the app under it is not in use, so nothing gets blocked. */
        val isInFront: Boolean
            get() = SystemClock.elapsedRealtime() - openedAt in 0L..1_500L ||
                current?.get()?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == true

        private val isOpen: Boolean get() = current?.get()?.let { !it.isFinishing && !it.isDestroyed } == true

        fun openByHand(context: Context) {
            context.startActivity(Intent(context, AodActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(EXTRA_BY_HAND, true))
        }

        fun onScreenOn() {
            // The user was faster than the lock: leave them alone.
            if (!isOpen && SystemClock.elapsedRealtime() - openedAt > 1_500L) opening?.cancel()
        }

        /** Power pressed while it shows means "really off". Otherwise it comes up as soon as the phone has locked. */
        fun onScreenOff(context: Context) {
            opening?.cancel()
            if (isOpen) {
                val page = current?.get()
                page?.finish()
                // Opened from a button on a phone in use: power only locks the phone, so it comes back on the lock screen.
                if (page?.wasOpenedByHand != true) return
                current = null
            }
            val preferences = SharedMonitoringState.currentPreferences ?: return
            if (!mayShow(context, preferences)) return
            val app = context.applicationContext
            val awake = app.getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zenith:aod-open")
            awake.acquire(LOCK_WAIT_MS + 2_000L)
            opening = scope.launch {
                try {
                    // Lighting the screen up before the lock would leave the phone open for everybody.
                    val keyguard = app.getSystemService(KeyguardManager::class.java)
                    val until = SystemClock.elapsedRealtime() + LOCK_WAIT_MS
                    delay(250)
                    while (keyguard.isDeviceSecure && !keyguard.isKeyguardLocked) {
                        if (SystemClock.elapsedRealtime() > until) return@launch
                        delay(250)
                    }
                    openLocked(app)
                    delay(1_000)
                } finally {
                    if (awake.isHeld) awake.release()
                }
            }
        }

        fun mayShow(context: Context, preferences: UserPreferences): Boolean {
            val battery = battery(context)
            return AodRules.mayShow(
                mode = preferences.aodMode,
                isPomodoro = SharedMonitoringState.isPomodoroActive,
                isBedtime = SharedMonitoringState.isBedtimeActive,
                batteryPercent = battery.first ?: 100,
                isCharging = battery.second,
                isPowerSave = context.getSystemService(PowerManager::class.java).isPowerSaveMode
            )
        }

        fun battery(context: Context): Pair<Int?, Boolean> {
            val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null to false
            val level = status.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = status.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            return (if (level >= 0) level * 100 / scale else null) to (status.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0)
        }

        private fun openLocked(context: Context) {
            openedAt = SystemClock.elapsedRealtime()
            val intent = Intent(context, AodActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            try {
                context.startActivity(intent)
            } catch (_: Exception) {
            }
            // Many phones quietly refuse to open a page from the background. A full-screen notification,
            // like an alarm uses, gets through; the page takes it away once it is there.
            try {
                val manager = context.getSystemService(NotificationManager::class.java) ?: return
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, "Always-on screen", NotificationManager.IMPORTANCE_HIGH)
                        .apply { setSound(null, null); enableVibration(false); setShowBadge(false) }
                )
                val page = PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                manager.notify(
                    NOTIFICATION_ID,
                    NotificationCompat.Builder(context, CHANNEL_ID)
                        .setSmallIcon(R.drawable.ic_snooze)
                        .setContentTitle("Always-on screen")
                        .setCategory(NotificationCompat.CATEGORY_ALARM)
                        .setPriority(NotificationCompat.PRIORITY_HIGH)
                        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                        .setFullScreenIntent(page, true)
                        .setContentIntent(page)
                        .setSilent(true)
                        .setTimeoutAfter(10_000L)
                        .build()
                )
            } catch (_: Exception) {
            }
        }
    }
}

/** What the always-on screen says about a running Pomodoro, or null without one. */
internal fun aodPomodoro(preferences: UserPreferences, now: Long): AodPomodoro? {
    if (!preferences.pomodoroEnabled || preferences.pomodoroSessionEndTimestamp <= 0L) return null
    val isBreak = preferences.pomodoroBreakEndTimestamp > now
    val isLongBreak = PomodoroRunner.isLongBreak(
        preferences.pomodoroCurrentSessionNumber, preferences.pomodoroSessionsBeforeLongBreak,
        PomodoroRunner.isResting(preferences.pomodoroBreakEndTimestamp, preferences.pomodoroSessionEndTimestamp, preferences.pomodoroSessionDurationMinutes, now)
    )
    val minutes = when {
        isLongBreak -> preferences.pomodoroLongBreakDurationMinutes
        isBreak -> preferences.pomodoroBreakDurationMinutes
        else -> preferences.pomodoroSessionDurationMinutes
    }
    return AodPomodoro(
        remainingMillis = ((if (isBreak) preferences.pomodoroBreakEndTimestamp else preferences.pomodoroSessionEndTimestamp) - now).coerceAtLeast(0L),
        totalMillis = minutes * 60_000L,
        isBreak = isBreak,
        isLongBreak = isLongBreak,
        isPaused = SharedMonitoringState.isPomodoroPaused,
        session = preferences.pomodoroCurrentSessionNumber,
        sessions = preferences.pomodoroSessionCount
    )
}

private suspend fun usageToday(context: Context, preferences: UserPreferences): Pair<Long, List<Long>>? = withContext(Dispatchers.IO) {
    try {
        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val snapshot = UsagePackageFilter.getSnapshot(context)
        val excluded = UsagePackageFilter.buildExcludedPackages(context, preferences.excludedFromTrackingPackages, preferences.privatePackages, snapshot)
        fun counts(name: String) = UsagePackageFilter.isTrackableUserApp(context, name, excluded, snapshot)
        val usage = ScreenUsageHelper.fetchDetailedUsageToday(manager, includeHourly = true, preferences.dayStartHour, preferences.dayStartMinute)
        val hours = List(24) { index ->
            usage.hourlyUsageMap[(preferences.dayStartHour + index) % 24].orEmpty().filterKeys(::counts).values.sum().coerceAtMost(3_600_000L)
        }
        usage.appUsageMap.filterKeys(::counts).values.sum() to hours
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

@Composable
private fun AodContent(
    preferences: UserPreferences,
    openedByHand: Boolean,
    onClose: () -> Unit,
    applyBrightness: (Float) -> Unit,
    saveBrightness: (Float) -> Unit,
    phoneBrightness: () -> Float
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val pomodoro = aodPomodoro(preferences, PomodoroRunner.clock(now))
    val isCounting = pomodoro != null && !pomodoro.isPaused
    LaunchedEffect(isCounting) {
        // Every second for a countdown, else once a minute: waking up less saves battery.
        val step = if (isCounting) 1_000L else 60_000L
        while (true) {
            now = System.currentTimeMillis()
            delay(step - System.currentTimeMillis() % step)
        }
    }
    val minute = now / 60_000L
    var battery by remember { mutableStateOf(AodActivity.battery(context)) }
    var usage by remember { mutableStateOf<Pair<Long, List<Long>>?>(null) }
    // Moves on to the break or the next focus at once, without waiting for the monitor.
    val isStepOver = pomodoro?.remainingMillis == 0L
    LaunchedEffect(isStepOver) { if (isStepOver) PomodoroRunner.tick(context.applicationContext as ZenithApplication) }
    LaunchedEffect(minute, pomodoro == null) {
        battery = AodActivity.battery(context)
        if (!openedByHand && !AodActivity.mayShow(context, preferences)) onClose()
    }
    // Nobody uses the phone while this shows, so the numbers change only with the hour.
    LaunchedEffect(minute / 60) { usage = usageToday(context, preferences) }

    val schedules by remember { (context.applicationContext as ZenithApplication).shieldRepository.allSchedules }.collectAsState(initial = emptyList())
    val next = remember(schedules, preferences, minute) {
        val clock = java.util.Calendar.getInstance()
        val today = clock.get(java.util.Calendar.DAY_OF_WEEK)
        nextBlock(schedules, preferences, today, clock.get(java.util.Calendar.HOUR_OF_DAY) * 60 + clock.get(java.util.Calendar.MINUTE))?.takeIf { it.daysAhead == 0 }?.line(today)
    }

    // Below 0 is the phone's own brightness, until the user swipes.
    var brightness by remember { mutableFloatStateOf(preferences.aodBrightness) }
    var isSwiping by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>("Swipe up or down for brightness") }
    LaunchedEffect(brightness) { applyBrightness(brightness) }
    LaunchedEffect(isSwiping) { if (!isSwiping) { delay(if (note?.endsWith("%") == true) 900L else 4_000L); note = null } }

    // Glides a little every minute so nothing burns into the screen. Only up and down, so it stays centred.
    val drift by animateDpAsState((minute * 53 % 33 - 16).toInt().dp, tween(4_000, easing = EaseInOutSine), label = "drift")

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { if (brightness < 0f) brightness = phoneBrightness(); isSwiping = true },
                    onDragEnd = { isSwiping = false; saveBrightness(brightness) },
                    onDragCancel = { isSwiping = false; saveBrightness(brightness) }
                ) { change, amount ->
                    change.consume()
                    brightness = (brightness - amount / size.height * 1.5f).coerceIn(0.02f, 1f)
                    note = "${(brightness * 100).roundToInt()} %"
                }
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close", onClick = onClose)
    ) {
        AodFace(
            AodState(
                now = now, dayStartHour = preferences.dayStartHour, hours = usage?.second ?: List(24) { 0L }, totalToday = usage?.first,
                target = preferences.screenTimeTargetMinutes * 60_000L, next = next,
                batteryPercent = battery.first, isCharging = battery.second, pomodoro = pomodoro
            ),
            Modifier.offset { IntOffset(0, drift.roundToPx()) }
        )
        AnimatedVisibility(note != null, Modifier.align(Alignment.TopCenter).padding(top = 56.dp), enter = fadeIn(), exit = fadeOut()) {
            var shown by remember { mutableStateOf(note.orEmpty()) }
            note?.let { shown = it }
            Text(shown, color = Color(0xFFB9C4DA), fontSize = 15.sp)
        }
    }
}
