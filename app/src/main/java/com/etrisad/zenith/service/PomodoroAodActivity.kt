package com.etrisad.zenith.service

import android.annotation.SuppressLint
import androidx.compose.ui.unit.IntOffset
import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import com.etrisad.zenith.ui.components.windowHeight
import com.etrisad.zenith.ui.theme.ZenithTheme
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.animateDpAsState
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
 * screen that is off, so this keeps it on (at the phone's own brightness) instead, like an AOD.
 */
class PomodoroAodActivity : ComponentActivity() {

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
        val prefsFlow = repository.userPreferencesFlow
        setContent {
            val prefs by prefsFlow.collectAsState(initial = UserPreferences())
            ZenithTheme(
                darkTheme = true,
                dynamicColor = prefs.dynamicColor,
                fontOption = prefs.fontOption,
                expressiveColors = prefs.expressiveColors,
                gsFlexSettings = prefs.gsFlexSettings
            ) {
                AodContent(
                    prefs = prefs,
                    onDismiss = ::finish,
                    applyBrightness = { level ->
                        window.attributes = window.attributes.apply {
                            screenBrightness = if (level < 0f) WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE else level
                        }
                    },
                    saveBrightness = { level -> lifecycleScope.launch { repository.setPomodoroAodBrightness(level) } },
                    phoneBrightness = {
                        // Some phones use a bigger scale than 0..255 (e.g. 0..2047); the framework says which.
                        val res = android.content.res.Resources.getSystem()
                        @SuppressLint("DiscouragedApi") // there is no public way to ask for this one
                        val id = res.getIdentifier("config_screenBrightnessSettingMaximum", "integer", "android")
                        val max = (if (id != 0) res.getInteger(id) else 255).coerceAtLeast(1)
                        (Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, max / 2) / max.toFloat()).coerceIn(0.05f, 1f)
                    },
                )
            }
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

        /** True while the AOD covers the screen: the app "in front" under it is stale, so nothing gets blocked. */
        val isInFront: Boolean get() = isShowing && current?.get()?.lifecycle?.currentState?.isAtLeast(Lifecycle.State.STARTED) == true

        /** True until it is closed, also while it waits behind the lock screen. */
        private val isShowing: Boolean get() = current?.get()?.let { !it.isFinishing && !it.isDestroyed } == true

        /** Opened from the Pomodoro screen's button: Zenith is in front, so nothing can block it. */
        fun open(context: Context) {
            context.startActivity(Intent(context, PomodoroAodActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        /**
         * Called on screen-off (main thread). Power pressed while the AOD shows means "really off":
         * close it. Otherwise open it if a Pomodoro runs and the user turned the AOD on.
         */
        fun onScreenOff(context: Context, prefs: UserPreferences?) {
            if (isShowing) {
                current?.get()?.finish()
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
private fun AodContent(
    prefs: UserPreferences,
    onDismiss: () -> Unit,
    applyBrightness: (Float) -> Unit,
    saveBrightness: (Float) -> Unit,
    phoneBrightness: () -> Float,
) {
    // Below 0 = the phone's own brightness, until the user drags.
    var brightness by remember { mutableFloatStateOf(-1f) }
    var adjusted by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var showLevel by remember { mutableStateOf(false) }
    var showHint by remember { mutableStateOf(true) }
    LaunchedEffect(prefs.pomodoroAodBrightness) { if (!adjusted) brightness = prefs.pomodoroAodBrightness }
    LaunchedEffect(brightness) { applyBrightness(brightness) }
    LaunchedEffect(Unit) { delay(4_000); showHint = false }
    LaunchedEffect(dragging) { if (!dragging) { delay(900); showLevel = false } }

    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L - System.currentTimeMillis() % 1_000L)
            now = System.currentTimeMillis()
        }
    }
    val timerNow = prefs.pomodoroNow(now)
    val loaded = prefs.pomodoroSessionEndTimestamp > 0L
    val active = prefs.pomodoroEnabled && prefs.pomodoroSessionEndTimestamp > timerNow
    LaunchedEffect(loaded, active) { if (loaded && !active) onDismiss() }

    val session = prefs.pomodoroCurrentSessionNumber
    val isBreak = prefs.pomodoroBreakEndTimestamp > timerNow
    val isLongBreak = prefs.isOnLongBreak(timerNow)
    val phase = when {
        prefs.pomodoroPausedAt > 0L -> AodPhase.PAUSED
        isLongBreak -> AodPhase.LONG_BREAK
        isBreak -> AodPhase.BREAK
        else -> AodPhase.FOCUS
    }
    val totalMinutes = when {
        isLongBreak -> prefs.pomodoroLongBreakDurationMinutes
        isBreak -> prefs.pomodoroBreakDurationMinutes
        else -> prefs.pomodoroSessionDurationMinutes
    }
    // Glide up or down a little every minute so nothing burns into an OLED panel. Vertical only, so it stays centred.
    val drift by animateDpAsState(((now / 60_000L * 53) % 41 - 20).toInt().dp, tween(4_000, easing = EaseInOutSine), label = "aodDrift")
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = {
                        if (brightness < 0f) brightness = phoneBrightness()
                        adjusted = true
                        dragging = true
                        showLevel = true
                        showHint = false
                    },
                    onDragEnd = { dragging = false; saveBrightness(brightness) },
                    onDragCancel = { dragging = false; saveBrightness(brightness) },
                ) { change, dy ->
                    change.consume()
                    // A full-height swipe covers about 1.5x the range.
                    brightness = (brightness - dy / size.height * 1.5f).coerceIn(0.02f, 1f)
                }
            }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
    ) {
        if (loaded) {
            PomodoroAodFace(
                now = now,
                remainingMs = PomodoroNotificationHelper.remainingMillis(prefs, timerNow),
                totalMs = totalMinutes * 60_000L,
                phase = phase,
                session = session,
                sessions = prefs.pomodoroSessionCount,
                modifier = Modifier.offset { IntOffset(0, drift.roundToPx()) },
            )
        }
        AnimatedVisibility(
            visible = showLevel,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 40.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.12f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.LightMode, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("${(brightness.coerceAtLeast(0f) * 100).roundToInt()}%", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        }
        AnimatedVisibility(
            visible = showHint && loaded && windowHeight() >= 480.dp,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 40.dp),
        ) {
            Text(
                AppStringsHolder.current.t(StringKey.Pomodoro.aodBrightnessHint),
                color = Color.White.copy(alpha = 0.5f),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

internal enum class AodPhase { FOCUS, BREAK, LONG_BREAK, PAUSED }

/**
 * The AOD itself, stateless so it can be rendered in a screenshot test. The sun rises when the focus starts,
 * stands at its zenith halfway and sets when the time is up; a break has a moon instead.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PomodoroAodFace(
    now: Long,
    remainingMs: Long,
    totalMs: Long,
    phase: AodPhase,
    session: Int,
    sessions: Int,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val strings = AppStringsHolder.current
    val accent = when (phase) {
        AodPhase.BREAK, AodPhase.LONG_BREAK -> scheme.tertiary
        AodPhase.PAUSED -> scheme.secondary
        AodPhase.FOCUS -> scheme.primary
    }
    val elapsed = if (totalMs > 0L) 1f - (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f) else 1f
    val pausedAlpha = if (phase == AodPhase.PAUSED) {
        val pulse by rememberInfiniteTransition(label = "aodPause").animateFloat(
            initialValue = 0.35f, targetValue = 0.9f,
            animationSpec = infiniteRepeatable(tween(1_600, easing = EaseInOutSine), RepeatMode.Reverse),
            label = "aodPauseAlpha",
        )
        pulse
    } else 1f
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val timeFormat = android.text.format.DateFormat.getTimeFormat(LocalContext.current)
    val datePattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM")
    val seconds = (remainingMs + 999L) / 1_000L
    val label = strings.t(
        when (phase) {
            AodPhase.FOCUS -> StringKey.Pomodoro.focus
            AodPhase.BREAK -> StringKey.Pomodoro.breakLabel
            AodPhase.LONG_BREAK -> StringKey.Pomodoro.aodLongBreak
            AodPhase.PAUSED -> StringKey.Pomodoro.aodPaused
        }
    )
    val quiet = Color(0xFFB0B0B0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(vertical = if (windowHeight() < 480.dp) 20.dp else 112.dp), // a phone lying on its side has no room to spare
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = timeFormat.format(Date(now)),
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
            color = Color(0xFFE6E6E6),
        )
        Text(
            text = java.text.SimpleDateFormat(datePattern, locale).format(Date(now)),
            style = MaterialTheme.typography.bodyLarge,
            color = quiet,
        )

        Spacer(Modifier.weight(1f))

        // A half circle on its horizon, with the countdown standing on the line.
        Box(modifier = Modifier.size(ArcRadius * 2 + SunSize, ArcRadius + SunSize / 2)) {
            val angle = Math.PI * (1 + elapsed)
            val sunX = kotlin.math.cos(angle).toFloat()
            val sunY = kotlin.math.sin(angle).toFloat()
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = ArcRadius.toPx()
                val middle = Offset(size.width / 2f, size.height)
                val sun = middle + Offset(sunX, sunY) * radius
                fun arc(from: Float, to: Float, color: Color, width: Dp) {
                    if (to > from) drawArc(
                        color, 180f + from, to - from, useCenter = false,
                        topLeft = middle - Offset(radius, radius), size = Size(radius * 2, radius * 2),
                        style = Stroke(width.toPx(), cap = StrokeCap.Round),
                    )
                }
                // The way behind the sun is faint, the way still to go is lit; both stop short of the sun itself.
                val gap = 10f
                arc(0f, elapsed * 180f - gap, Color.White.copy(alpha = 0.16f), 2.dp)
                arc(elapsed * 180f + gap, 180f, accent.copy(alpha = 0.85f), 4.dp)
                val glow = 56.dp.toPx()
                drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.28f), Color.Transparent), sun, glow), glow, sun)
                drawLine(
                    Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.3f), Color.Transparent), startX = -24.dp.toPx(), endX = size.width + 24.dp.toPx()),
                    Offset(-24.dp.toPx(), size.height), Offset(size.width + 24.dp.toPx(), size.height), 1.dp.toPx(),
                )
            }
            val sunModifier = Modifier
                .align(Alignment.BottomCenter)
                .offset { IntOffset((sunX * ArcRadius.toPx()).roundToInt(), (sunY * ArcRadius.toPx() + SunSize.toPx() / 2).roundToInt()) }
                .size(SunSize)
            if (phase == AodPhase.BREAK || phase == AodPhase.LONG_BREAK) {
                Icon(Icons.Filled.Bedtime, contentDescription = null, tint = accent, modifier = sunModifier)
            } else {
                Box(sunModifier.background(accent, MaterialShapes.Sunny.toShape()))
            }
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(text = label, style = MaterialTheme.typography.titleMedium, color = accent)
                // Sized in dp: at this size a bigger system font would only push the digits out of the arc.
                val digits = with(LocalDensity.current) { (if (seconds >= 6_000L) 66.dp else 84.dp).toSp() }
                Text(
                    text = String.format(Locale.US, "%02d:%02d", seconds / 60, seconds % 60),
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = digits,
                        lineHeight = digits * 1.15f,
                        fontWeight = FontWeight.Normal,
                        fontFeatureSettings = "tnum",
                    ),
                    color = Color(0xFFF5F5F5).copy(alpha = pausedAlpha),
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        val sessionText = strings.t(StringKey.Pomodoro.aodSession, session, sessions)
        Text(
            // A paused timer has no end time yet.
            text = if (phase == AodPhase.PAUSED) sessionText else strings.t(StringKey.Pomodoro.aodEndsAt, timeFormat.format(Date(now + remainingMs))),
            style = MaterialTheme.typography.bodyLarge,
            color = quiet,
        )

        Spacer(Modifier.height(20.dp))

        Row(
            modifier = Modifier.clearAndSetSemantics { contentDescription = sessionText },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            repeat(sessions.coerceIn(1, 12)) { index ->
                Box(
                    modifier = Modifier
                        .size(width = if (index == session - 1) 28.dp else 8.dp, height = 8.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                index == session - 1 -> accent
                                index < session - 1 -> accent.copy(alpha = 0.55f)
                                else -> Color.White.copy(alpha = 0.2f)
                            }
                        )
                )
            }
        }

        Spacer(Modifier.weight(1f))
    }
}

private val ArcRadius = 156.dp
private val SunSize = 36.dp
