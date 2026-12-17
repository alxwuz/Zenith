package com.etrisad.zenith.data.preferences

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.data.model.AlarmItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class AlarmStorageTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val key = stringPreferencesKey("alarms_json")

    @Test
    fun unreadableAlarmsAreNotOverwrittenByAnEdit() = runTest {
        val unreadable = """[{"id": 1, "hour": "seven"}]"""
        context.dataStore.edit { it[key] = unreadable }

        UserPreferencesRepository(context).addAlarm(AlarmItem(id = 2))

        assertEquals(unreadable, context.dataStore.data.first()[key])
    }

    @Test
    fun readableAlarmsAreEdited() = runTest {
        val repo = UserPreferencesRepository(context)
        context.dataStore.edit { it[key] = "[]" }

        repo.addAlarm(AlarmItem(id = 1, hour = 6))
        repo.addAlarm(AlarmItem(id = 2, hour = 7))
        repo.updateAlarm(AlarmItem(id = 1, hour = 8))
        repo.deleteAlarm(2)

        assertEquals(listOf(1L to 8), repo.parseAlarms(context.dataStore.data.first()[key]!!).map { it.id to it.hour })
    }
}
