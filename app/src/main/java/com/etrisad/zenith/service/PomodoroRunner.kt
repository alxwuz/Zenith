package com.etrisad.zenith.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.PomodoroSessionEntity
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.receiver.PomodoroNotificationReceiver
import com.etrisad.zenith.util.DateTimeUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** The time the running Pomodoro counts with: it stands still while paused. */
internal fun UserPreferences.pomodoroNow(now: Long = System.currentTimeMillis()): Long =
    if (pomodoroPausedAt > 0L) pomodoroPausedAt else now

internal data class PomodoroStep(val session: Int, val breakEnd: Long, val sessionEnd: Long)

/** True when the break leading into [session] is the long one: it comes after every [every] finished sessions. */
private fun isLongBreakBefore(session: Int, every: Int): Boolean = (session - 1) % every.coerceAtLeast(1) == 0

/** A break between two sessions leads into a whole focus; one taken inside a focus (after a puzzle) ends sooner. */
private fun UserPreferences.isBreakBetweenSessions(): Boolean =
    pomodoroSessionEndTimestamp - pomodoroBreakEndTimestamp >= pomodoroSessionDurationMinutes * 60_000L

internal fun UserPreferences.isOnLongBreak(now: Long = pomodoroNow()): Boolean =
    pomodoroBreakEndTimestamp > now && isBreakBetweenSessions() &&
        isLongBreakBefore(pomodoroCurrentSessionNumber, pomodoroSessionsBeforeLongBreak)

/** The break and focus that follow the focus that just ended, or null when that was the last one. */
internal fun nextPomodoroStep(prefs: UserPreferences, now: Long): PomodoroStep? {
    val session = prefs.pomodoroCurrentSessionNumber + 1
    if (session > prefs.pomodoroSessionCount) return null
    val breakMinutes = if (isLongBreakBefore(session, prefs.pomodoroSessionsBeforeLongBreak)) {
        prefs.pomodoroLongBreakDurationMinutes
    } else prefs.pomodoroBreakDurationMinutes
    val breakEnd = now + breakMinutes * 60_000L
    return PomodoroStep(session, breakEnd, breakEnd + prefs.pomodoroSessionDurationMinutes * 60_000L)
}

/** Moves a Pomodoro run on, whether or not the app is open: an alarm calls [advance] when a focus or break ends. */
object PomodoroRunner {
    private const val MAX_PAUSE_MS = 30 * 60_000L
    private const val TOO_LATE_MS = 15 * 60_000L
    private val lock = Mutex()
    @Volatile private var scheduledFor = 0L

    suspend fun advance(context: Context) = lock.withLock {
        val repository = UserPreferencesRepository(context)
        val prefs = repository.userPreferencesFlow.first()
        val now = System.currentTimeMillis()
        val sessionEnd = prefs.pomodoroSessionEndTimestamp
        if (!prefs.pomodoroEnabled || sessionEnd == 0L) return@withLock
        if (prefs.pomodoroPausedAt > 0L) {
            if (now - prefs.pomodoroPausedAt > MAX_PAUSE_MS) finish(context, repository)
        } else if (sessionEnd <= now) {
            val day = DateTimeUtils.getDayStartDateString(sessionEnd, prefs.dayStartHour, prefs.dayStartMinute)
            ZenithDatabase.getDatabase(context).pomodoroSessionDao().insert(
                PomodoroSessionEntity(
                    date = day,
                    completedAt = sessionEnd,
                    focusMillis = prefs.pomodoroSessionDurationMinutes * 60_000L,
                    sessionNumber = prefs.pomodoroCurrentSessionNumber
                )
            )
            repository.recordPomodoroStreak(day)
            // Far too late means the phone was off: don't start a break nobody asked for.
            val step = if (now - sessionEnd > TOO_LATE_MS) null else nextPomodoroStep(prefs, now)
            if (step == null) finish(context, repository)
            else repository.setPomodoroStep(step.session, step.breakEnd, step.sessionEnd)
        }
        publish(context, repository)
    }

    suspend fun pause(context: Context) = lock.withLock {
        val repository = UserPreferencesRepository(context)
        val prefs = repository.userPreferencesFlow.first()
        val now = System.currentTimeMillis()
        if (!prefs.pomodoroEnabled || !prefs.pomodoroPauseable || prefs.pomodoroPausedAt > 0L || prefs.pomodoroSessionEndTimestamp <= now) return@withLock
        repository.setPomodoroPausedAt(now)
        publish(context, repository)
    }

    /** Continues with the time that was left when the run was paused. */
    suspend fun resume(context: Context) = lock.withLock {
        val repository = UserPreferencesRepository(context)
        val prefs = repository.userPreferencesFlow.first()
        if (prefs.pomodoroPausedAt == 0L) return@withLock
        val pause = System.currentTimeMillis() - prefs.pomodoroPausedAt
        repository.setPomodoroStep(
            session = prefs.pomodoroCurrentSessionNumber,
            breakEnd = if (prefs.pomodoroBreakEndTimestamp > 0L) prefs.pomodoroBreakEndTimestamp + pause else 0L,
            sessionEnd = prefs.pomodoroSessionEndTimestamp + pause
        )
        publish(context, repository)
    }

    /**
     * Ends the break now. A break between sessions leads into a whole focus; a break taken in the middle of a
     * focus (after a puzzle) goes back to that focus, which kept running.
     */
    suspend fun skipBreak(context: Context) = lock.withLock {
        val repository = UserPreferencesRepository(context)
        val prefs = repository.userPreferencesFlow.first()
        val now = System.currentTimeMillis()
        val clock = prefs.pomodoroNow(now)
        val breakEnd = prefs.pomodoroBreakEndTimestamp
        if (!prefs.pomodoroEnabled || breakEnd <= clock) return@withLock
        val focus = prefs.pomodoroSessionDurationMinutes * 60_000L
        val left = if (prefs.isBreakBetweenSessions()) focus else prefs.pomodoroSessionEndTimestamp - clock
        repository.setPomodoroStep(prefs.pomodoroCurrentSessionNumber, now, now + left)
        publish(context, repository)
    }

    suspend fun end(context: Context) = lock.withLock {
        val repository = UserPreferencesRepository(context)
        finish(context, repository)
        publish(context, repository)
    }

    private suspend fun finish(context: Context, repository: UserPreferencesRepository) {
        repository.setPomodoroEnabled(false)
        repository.setPomodoroStep(session = 1, breakEnd = 0L, sessionEnd = 0L)
        ZenithNotificationListener.restorePomodoroNotifications(context)
    }

    private suspend fun publish(context: Context, repository: UserPreferencesRepository) {
        val prefs = repository.userPreferencesFlow.first()
        ModeStatus.updatePomodoro(prefs)
        PomodoroNotificationHelper.updateFromPreferences(context, prefs)
        schedule(context, prefs)
    }

    /** When [advance] has something to do next, or 0. */
    internal fun nextAlarm(prefs: UserPreferences, now: Long): Long = when {
        !prefs.pomodoroEnabled || prefs.pomodoroSessionEndTimestamp == 0L -> 0L
        prefs.pomodoroPausedAt > 0L -> prefs.pomodoroPausedAt + MAX_PAUSE_MS + 1_000L
        prefs.pomodoroBreakEndTimestamp > now -> prefs.pomodoroBreakEndTimestamp
        else -> maxOf(prefs.pomodoroSessionEndTimestamp, now)
    }

    fun schedule(context: Context, prefs: UserPreferences) {
        val at = nextAlarm(prefs, System.currentTimeMillis())
        if (at == scheduledFor) return
        scheduledFor = at
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = PendingIntent.getBroadcast(
            context, 3,
            Intent(context, PomodoroNotificationReceiver::class.java).setAction(PomodoroNotificationHelper.ACTION_ADVANCE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        if (at == 0L) {
            alarms.cancel(intent)
        } else if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }
}
