package com.etrisad.zenith.service

import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.util.DateTimeUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Moves a Pomodoro from focus to break to the next focus. The page and the monitor both call it, so it also works with the app closed. */
object PomodoroRunner {
    private const val MAX_PAUSE_MS = 30 * 60_000L
    private val mutex = Mutex()

    data class Progress(val session: Int, val breakEnd: Long, val sessionEnd: Long, val finishedSessions: List<Int>, val isOver: Boolean)

    /** The time the Pomodoro sees: it stands still during a pause. */
    fun clock(now: Long = System.currentTimeMillis()): Long =
        SharedMonitoringState.pomodoroPauseTimestamp.takeIf { SharedMonitoringState.isPomodoroPaused && it > 0L } ?: now

    /** What changes at [now], or null while the current focus is still running. Catches up when the phone slept through a break. */
    fun progress(preferences: UserPreferences, now: Long): Progress? {
        var sessionEnd = preferences.pomodoroSessionEndTimestamp
        if (!preferences.pomodoroEnabled || sessionEnd <= 0L || sessionEnd > now) return null
        var session = preferences.pomodoroCurrentSessionNumber
        var breakEnd = 0L
        val finished = mutableListOf<Int>()
        while (sessionEnd <= now) {
            finished += session
            if (session >= preferences.pomodoroSessionCount) return Progress(session, 0L, 0L, finished, isOver = true)
            val isLongBreak = session % preferences.pomodoroSessionsBeforeLongBreak.coerceAtLeast(1) == 0
            val breakMinutes = if (isLongBreak) preferences.pomodoroLongBreakDurationMinutes else preferences.pomodoroBreakDurationMinutes
            breakEnd = sessionEnd + breakMinutes * 60_000L
            sessionEnd = breakEnd + preferences.pomodoroSessionDurationMinutes.coerceAtLeast(1) * 60_000L
            session++
        }
        return Progress(session, breakEnd, sessionEnd, finished, isOver = false)
    }

    suspend fun tick(app: ZenithApplication) = mutex.withLock {
        val now = System.currentTimeMillis()
        val pausedAt = SharedMonitoringState.pomodoroPauseTimestamp
        if (SharedMonitoringState.isPomodoroPaused && pausedAt > 0L && now - pausedAt > MAX_PAUSE_MS) {
            stop(app)
            return@withLock
        }
        val repository = app.userPreferencesRepository
        val preferences = repository.userPreferencesFlow.first()
        val next = progress(preferences, clock(now)) ?: return@withLock
        if (next.isOver) stop(app) else repository.setPomodoroProgress(next.session, next.breakEnd, next.sessionEnd)
        val date = DateTimeUtils.getDayStartDateString(now, preferences.dayStartHour, preferences.dayStartMinute)
        next.finishedSessions.forEach { session ->
            try {
                app.shieldRepository.recordPomodoroSession(date, preferences.pomodoroSessionDurationMinutes * 60_000L, session)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
        if (!next.isOver) PomodoroNotificationHelper.updateFromPreferences(app, repository.userPreferencesFlow.first())
    }

    /** Ends the break now and starts the next focus with its full time. */
    suspend fun skipBreak(app: ZenithApplication) = mutex.withLock {
        val now = clock()
        val preferences = app.userPreferencesRepository.userPreferencesFlow.first()
        if (preferences.pomodoroBreakEndTimestamp <= now) return@withLock
        app.userPreferencesRepository.setPomodoroProgress(
            preferences.pomodoroCurrentSessionNumber, breakEnd = 0L, sessionEnd = now + preferences.pomodoroSessionDurationMinutes * 60_000L
        )
    }

    suspend fun stop(app: ZenithApplication) {
        app.userPreferencesRepository.setPomodoroEnabled(false)
        app.userPreferencesRepository.setPomodoroProgress(session = 1, breakEnd = 0L, sessionEnd = 0L)
        SharedMonitoringState.run {
            isPomodoroActive = false
            isPomodoroBlockingActive = false
            isPomodoroRelaxedMode = false
            isPomodoroStrictLockMode = false
            pomodoroSessionEndTimestamp = 0L
            isPomodoroBreakActive = false
            isPomodoroPaused = false
            pomodoroPauseTimestamp = 0L
        }
        PomodoroNotificationHelper.cancelNotification(app)
        ZenithNotificationListener.restoreNotifications(app, ZenithNotificationListener.POMODORO_ID)
    }
}
