package com.etrisad.zenith.data.preferences

import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.ZenithApplication
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.ui.screens.settings.applyAppExclusions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    /** Making an app private deletes its limit. That went through although the settings said no. */
    @Test
    fun noAppBecomesPrivateDuringLockdown(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<ZenithApplication>()
        val settings = app.userPreferencesRepository
        app.dataStore.edit { it.clear() }
        app.shieldRepository.insertShield(ShieldEntity("com.chat", "Chat", timeLimitMinutes = 30))
        settings.setLockdownStartTime("00:00")
        settings.setLockdownEndTime("23:59")
        settings.setLockdownEnabled(true)

        coroutineScope { applyAppExclusions(setOf("com.chat"), emptySet(), settings, app.shieldRepository, this) }
        assertEquals(emptySet<String>(), SharedMonitoringState.privatePackages)
        assertNotNull(app.shieldRepository.getShieldByPackageName("com.chat"))

        app.dataStore.edit { it.clear() }
        coroutineScope { applyAppExclusions(setOf("com.chat"), emptySet(), settings, app.shieldRepository, this) }
        assertEquals("outside Lockdown it works", setOf("com.chat"), SharedMonitoringState.privatePackages)
        assertNull(app.shieldRepository.getShieldByPackageName("com.chat"))
        SharedMonitoringState.privatePackages = emptySet()
        app.dataStore.edit { it.clear() }
        Unit
    }
}
