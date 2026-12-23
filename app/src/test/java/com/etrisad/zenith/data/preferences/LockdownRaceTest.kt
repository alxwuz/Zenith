package com.etrisad.zenith.data.preferences

import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.ZenithApplication
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Lockdown check once read old settings while others were being saved, and let itself be switched off. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LockdownRaceTest {
    @Test
    fun lockdownHoldsWhileOtherSettingsAreBeingSaved() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<ZenithApplication>()
        val settings = app.userPreferencesRepository
        val noise = launch(Dispatchers.IO) {
            var round = 0
            while (isActive) settings.setAodBrightness((round++ % 100) / 100f)
        }
        var opened = 0
        repeat(150) {
            app.dataStore.edit { it.clear() }
            settings.setLockdownStartTime("00:00")
            settings.setLockdownEndTime("23:59")
            settings.setLockdownEnabled(true)
            settings.setLockdownEnabled(false)
            settings.setLockdownDays(emptySet())
            if (!settings.refusedByLockdown()) opened++
        }
        noise.cancel()
        app.dataStore.edit { it.clear() }
        assertEquals(0, opened)
    }
}
