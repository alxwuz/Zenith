package com.etrisad.zenith.service

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.etrisad.zenith.data.local.database.ZenithDatabase
import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class UsageTotalsTest {
    @After
    fun tearDown() {
        SharedMonitoringState.lastKnownPackageUsage.clear()
        ZenithDatabase.closeDatabase()
    }

    /** Goal reminders add the earlier days themselves, so a week's total here would count the week twice. */
    @Test
    fun todayOnlyIgnoresTheWeekTotalOfAWeeklyGoal() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = ZenithDatabase.getDatabase(context)
        val repository = ShieldRepository(
            db.shieldDao(), db.scheduleDao(), db.dailyUsageDao(), db.hourlyUsageDao(), db.websiteUsageDao(), db, UserPreferencesRepository(context)
        )
        val totals = UsageTotals(context, repository)
        totals.today("com.read") // the first call of a day clears the caches
        SharedMonitoringState.lastKnownPackageUsage["com.read"] = 7_200_000L

        assertEquals(7_200_000L, totals.today("com.read"))
        assertEquals(0L, totals.todayOnly("com.read"))
    }
}
