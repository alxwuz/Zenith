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
    fun setUp() = runBlocking {
        context.dataStore.edit { it.clear() }
        context.runtimeDataStore.edit { it.clear() }
        SharedMonitoringState.isPomodoroPaused = false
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
}
