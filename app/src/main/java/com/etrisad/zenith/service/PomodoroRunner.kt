package com.etrisad.zenith.service

import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.util.DateTimeUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** Moves a Pomodoro from focus to break to the next focus. The page and the monitor both call it, so it also works with the app closed. */
object PomodoroRunner {
    private const val MAX_PAUSE_MS = 30 * 60_000L
    private val mutex = Mutex()

    data class Progress(val session: Int, val breakEnd: Long, val sessionEnd: Long, val finishedSessions: List<Int>, val isOver: Boolean)

    /** The time the Pomodoro sees: it stands still during a pause. */
    fun clock(now: Long = System.currentTimeMillis()): Long =
        SharedMonitoringState.pomodoroPauseTimestamp.takeIf { SharedMonitoringState.isPomodoroPaused && it > 0L } ?: now

    @Volatile private var isPauseRestored = false

    /** A pause lives in memory; after a restart of the phone or of Zenith it comes back from the settings. Once, because later the memory knows better. */
    @Synchronized
    fun restorePause(preferences: UserPreferences) {
        if (isPauseRestored) return
        if (preferences.pomodoroEnabled && preferences.pomodoroPausedAt > 0L) {
            SharedMonitoringState.pomodoroPauseTimestamp = preferences.pomodoroPausedAt
            SharedMonitoringState.isPomodoroPaused = true
            SharedMonitoringState.isPomodoroBlockingActive = false
        }
        isPauseRestored = true
    }

    internal fun forgetPause() {
        isPauseRestored = false
    }

    suspend fun pause(repository: UserPreferencesRepository) {
        val now = System.currentTimeMillis()
        SharedMonitoringState.pomodoroPauseTimestamp = now
        SharedMonitoringState.isPomodoroPaused = true
        SharedMonitoringState.isPomodoroBlockingActive = false
        repository.setPomodoroPausedAt(now)
    }

    suspend fun resume(repository: UserPreferencesRepository) {
        // The new times first, and until everyone can read them: otherwise the clock jumps over the pause.
        repository.endPomodoroPause(System.currentTimeMillis())
        withTimeoutOrNull(2_000) { repository.userPreferencesFlow.first { it.pomodoroPausedAt == 0L } }
        SharedMonitoringState.isPomodoroPaused = false
        SharedMonitoringState.pomodoroPauseTimestamp = 0L
        SharedMonitoringState.isPomodoroBlockingActive = !SharedMonitoringState.isPomodoroRelaxedMode
    }

    /** In the break between two focus times the next focus still has its full length. In a break taken early it has less. */
    fun isResting(breakEnd: Long, sessionEnd: Long, focusMinutes: Int, now: Long): Boolean =
        breakEnd > now && sessionEnd - breakEnd >= focusMinutes * 60_000L

    /** When that break ends, or 0. */
    fun restUntil(breakEnd: Long, sessionEnd: Long, focusMinutes: Int, now: Long): Long = if (isResting(breakEnd, sessionEnd, focusMinutes, now)) breakEnd else 0L

    /** The counter already stands on the next session then. A break taken early is never a long one. */
    fun isLongBreak(session: Int, sessionsBeforeLongBreak: Int, isResting: Boolean): Boolean =
        isResting && (session - 1) % sessionsBeforeLongBreak.coerceAtLeast(1) == 0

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
        restorePause(app.userPreferencesRepository.userPreferencesFlow.first())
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

    /** Ends the break now. After the break between two focus times the next one starts with its full time, after one taken early the same focus goes on. */
    suspend fun skipBreak(app: ZenithApplication) = mutex.withLock {
        val now = clock()
        val preferences = app.userPreferencesRepository.userPreferencesFlow.first()
        if (preferences.pomodoroBreakEndTimestamp <= now) return@withLock
        app.userPreferencesRepository.setPomodoroProgress(
            preferences.pomodoroCurrentSessionNumber, breakEnd = 0L,
            sessionEnd = if (isResting(preferences.pomodoroBreakEndTimestamp, preferences.pomodoroSessionEndTimestamp, preferences.pomodoroSessionDurationMinutes, now)) {
                now + preferences.pomodoroSessionDurationMinutes * 60_000L
            } else preferences.pomodoroSessionEndTimestamp - (preferences.pomodoroBreakEndTimestamp - now)
        )
    }

    suspend fun stop(app: ZenithApplication) {
        app.userPreferencesRepository.setPomodoroEnabled(false)
        app.userPreferencesRepository.setPomodoroProgress(session = 1, breakEnd = 0L, sessionEnd = 0L)
        app.userPreferencesRepository.setPomodoroPausedAt(0L)
        SharedMonitoringState.run {
            isPomodoroActive = false
            isPomodoroBlockingActive = false
            isPomodoroRelaxedMode = false
            pomodoroSessionEndTimestamp = 0L
            isPomodoroBreakActive = false
            pomodoroRestUntil = 0L
            isPomodoroPaused = false
            pomodoroPauseTimestamp = 0L
        }
        PomodoroNotificationHelper.cancelNotification(app)
        ZenithNotificationListener.restoreNotifications(app, ZenithNotificationListener.POMODORO_ID)
    }
}
