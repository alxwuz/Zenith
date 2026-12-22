package com.etrisad.zenith.service

import android.app.Application
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.preferences.dataStore
import com.etrisad.zenith.data.preferences.runtimeDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PomodoroRunnerTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val prefs = UserPreferencesRepository(context)
    private val minute = 60_000L

    private suspend fun state() = prefs.userPreferencesFlow.first()
    private suspend fun savedSessions() = ZenithDatabase.getDatabase(context).pomodoroSessionDao().getBetween("2000-01-01", "2100-01-01").first().size

    @Before
    fun setUp(): Unit = runBlocking {
        context.dataStore.edit { it.clear() }
        context.runtimeDataStore.edit { it.clear() }
    }

    @After
    fun tearDown() = ZenithDatabase.closeDatabase()

    @Test
    fun theLongBreakComesAfterTheChosenNumberOfSessions() {
        val base = UserPreferences(pomodoroSessionCount = 8, pomodoroSessionsBeforeLongBreak = 4, pomodoroBreakDurationMinutes = 5, pomodoroLongBreakDurationMinutes = 15)
        fun breakAfter(session: Int) = nextPomodoroStep(base.copy(pomodoroCurrentSessionNumber = session), 0L)?.let { it.breakEnd / minute }
        assertEquals(listOf(5L, 5L, 5L, 15L, 5L, 5L, 5L, null), (1..8).map(::breakAfter))
    }

    @Test
    fun aBreakInsideAFocusIsNeverTheLongOne() {
        val run = UserPreferences(pomodoroSessionsBeforeLongBreak = 4, pomodoroSessionDurationMinutes = 25)
        fun isLong(session: Int, focusLeftAfterBreak: Long) = run.copy(
            pomodoroCurrentSessionNumber = session, pomodoroBreakEndTimestamp = 5 * minute, pomodoroSessionEndTimestamp = (5 + focusLeftAfterBreak) * minute
        ).isOnLongBreak(now = minute)
        assertTrue(isLong(session = 5, focusLeftAfterBreak = 25))
        assertFalse(isLong(session = 4, focusLeftAfterBreak = 25))
        assertFalse(isLong(session = 1, focusLeftAfterBreak = 10))
        assertFalse(isLong(session = 5, focusLeftAfterBreak = 10))
    }

    @Test
    fun aFinishedFocusIsSavedOnceAndTheBreakStartsWithoutTheApp() = runBlocking {
        prefs.setPomodoroStep(session = 1, breakEnd = 0L, sessionEnd = System.currentTimeMillis() - 1_000L)
        prefs.setPomodoroEnabled(true)

        PomodoroRunner.advance(context)
        PomodoroRunner.advance(context) // the open app and the alarm can both call it

        assertEquals(1, savedSessions())
        assertEquals(2, state().pomodoroCurrentSessionNumber)
        assertTrue(state().pomodoroBreakEndTimestamp > System.currentTimeMillis())
        assertTrue(SharedMonitoringState.isPomodoroBreakActive)

        // Skipping the break starts session 2 itself, not the break after it.
        PomodoroRunner.skipBreak(context)
        assertEquals(2, state().pomodoroCurrentSessionNumber)
        assertFalse(SharedMonitoringState.isPomodoroBreakActive)
        assertTrue(state().pomodoroSessionEndTimestamp > System.currentTimeMillis())
    }

    @Test
    fun aRunThatEndedWhileThePhoneWasOffStops() = runBlocking {
        prefs.setPomodoroStep(session = 1, breakEnd = 0L, sessionEnd = System.currentTimeMillis() - 60 * minute)
        prefs.setPomodoroEnabled(true)

        PomodoroRunner.advance(context)

        assertEquals(1, savedSessions())
        assertFalse(state().pomodoroEnabled)
        assertNull(nextPomodoroStep(state().copy(pomodoroCurrentSessionNumber = 4, pomodoroSessionCount = 4), 0L))
        assertEquals(0L, PomodoroRunner.nextAlarm(state(), System.currentTimeMillis()))
    }

    @Test
    fun aPauseLongerThanTheTimeLeftKeepsTheRun() = runBlocking {
        val start = System.currentTimeMillis()
        prefs.setPomodoroPauseable(true)
        prefs.setPomodoroStep(session = 2, breakEnd = 0L, sessionEnd = start + 5 * minute)
        prefs.setPomodoroEnabled(true)
        prefs.setPomodoroPausedAt(start - 20 * minute) // 25 minutes were left when it was paused

        PomodoroRunner.advance(context)
        assertTrue(SharedMonitoringState.isPomodoroActive)
        assertTrue(SharedMonitoringState.isPomodoroPaused)

        PomodoroRunner.resume(context)
        assertFalse(SharedMonitoringState.isPomodoroPaused)
        assertEquals(2, state().pomodoroCurrentSessionNumber)
        assertEquals(25.0, (state().pomodoroSessionEndTimestamp - System.currentTimeMillis()) / minute.toDouble(), 0.5)
    }

    @Test
    fun skippingABreakAlwaysLeadsToTheFocus() = runBlocking {
        val now = System.currentTimeMillis()
        val focus = state().pomodoroSessionDurationMinutes * minute
        prefs.setPomodoroEnabled(true)
        fun minutesLeft(end: Long) = (end - System.currentTimeMillis()) / minute.toDouble()

        // The break before the last focus: the focus still has to be done.
        prefs.setPomodoroStep(state().pomodoroSessionCount, breakEnd = now + 5 * minute, sessionEnd = now + 5 * minute + focus)
        PomodoroRunner.skipBreak(context)
        assertTrue(state().pomodoroEnabled)
        assertEquals(focus / minute.toDouble(), minutesLeft(state().pomodoroSessionEndTimestamp), 0.5)

        // A break taken in the middle of a focus: the rest of that focus, not a whole new one.
        prefs.setPomodoroStep(1, breakEnd = now + 5 * minute, sessionEnd = now + 10 * minute)
        PomodoroRunner.skipBreak(context)
        assertEquals(10.0, minutesLeft(state().pomodoroSessionEndTimestamp), 0.5)
    }
}
