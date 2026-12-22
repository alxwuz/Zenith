package com.etrisad.zenith.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.ui.viewmodel.ShieldOperationsManager
import com.etrisad.zenith.ui.viewmodel.StatsRange
import com.etrisad.zenith.ui.viewmodel.dates
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class SaveFocusTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val db = ZenithDatabase.getDatabase(context)
    private val repository = ShieldRepository(
        db.shieldDao(), db.scheduleDao(), db.dailyUsageDao(), db.hourlyUsageDao(), db.websiteUsageDao(), db, UserPreferencesRepository(context)
    )

    @After
    fun tearDown() = ZenithDatabase.closeDatabase()

    private fun save(pkg: String, limit: Int, emergency: Int = 3, type: FocusType = FocusType.SHIELD) = runBlocking {
        val done = CompletableDeferred<Unit>()
        ShieldOperationsManager(context, repository).saveFocus(
            packageName = pkg, appName = "App", timeLimitMinutes = limit, maxEmergencyUses = emergency,
            isRemindersEnabled = true, isStrictModeEnabled = false, isAutoQuitEnabled = false,
            maxUsesPerPeriod = 5, refreshPeriodMinutes = 60, goalReminderPeriodMinutes = 0, isDelayAppEnabled = false,
            type = type, scope = this, onComplete = { done.complete(Unit) }
        )
        done.await()
        repository.getShieldByPackageName(pkg)!!
    }

    @Test
    fun savingALimitAgainKeepsOnlyWhatStillFits() = runBlocking {
        assertEquals(3, save("app", 30).emergencyUseCount)
        repository.updateShield(repository.getShieldByPackageName("app")!!.copy(currentStreak = 4, remainingTimeMillis = 1_000L))

        val stricter = save("app", 20, emergency = 1)
        assertEquals(1, stricter.emergencyUseCount)
        assertEquals(4, stricter.currentStreak)
        assertEquals(20 * 60_000L, stricter.remainingTimeMillis)

        assertEquals(0, save("app", 60).currentStreak)
        assertEquals(0, save("app", 60, type = FocusType.GOAL).maxEmergencyUses)
        assertEquals(3, save("app", 60).emergencyUseCount)
    }

    @Test
    fun aWebsiteLimitIsSavedAsAWebsite() {
        val site = save("zenith-web:reddit.com", 30)
        assertTrue(site.isWebsite)
        assertEquals("reddit.com", site.url)
    }

    @Test
    fun statsPeriodsCoverWholeMonthsAndYears() {
        val today = LocalDate.of(2026, 3, 31)
        assertEquals(LocalDate.of(2026, 2, 1) to LocalDate.of(2026, 2, 28), StatsRange.MONTHLY.dates(1, today))
        assertEquals(LocalDate.of(2025, 1, 1) to LocalDate.of(2025, 12, 31), StatsRange.YEARLY.dates(1, today))
    }
}
