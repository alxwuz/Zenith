package com.etrisad.zenith.ui

import com.etrisad.zenith.data.preferences.UserPreferences
import com.etrisad.zenith.ui.viewmodel.OldBedtime
import com.etrisad.zenith.ui.viewmodel.bedtimeMinutes
import com.etrisad.zenith.ui.viewmodel.bedtimeNight
import com.etrisad.zenith.ui.viewmodel.bedtimeOfNight
import com.etrisad.zenith.ui.viewmodel.closesNowLine
import com.etrisad.zenith.ui.viewmodel.decodeOldBedtimes
import com.etrisad.zenith.ui.viewmodel.encodeOldBedtimes
import com.etrisad.zenith.ui.viewmodel.withOldBedtime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BedtimeNightsTest {
    @Test
    fun aNewTimeLeavesTheNightsBeforeAlone() {
        var log = withOldBedtime(emptyList(), "2026-12-24", "22:00", "07:00")
        log = withOldBedtime(log, "2026-12-24", "13:00", "07:00") // a second change the same day
        assertEquals(listOf(OldBedtime("2026-12-24", "22:00", "07:00")), decodeOldBedtimes(encodeOldBedtimes(log)))
        assertEquals("22:00" to "07:00", bedtimeOfNight("2026-12-23", log, "13:00", "07:00"))
        assertEquals("13:00" to "07:00", bedtimeOfNight("2026-12-24", log, "13:00", "07:00"))
    }

    @Test
    fun aNightEndsTheNextMorning() {
        val day = Calendar.getInstance().apply { clear(); set(2026, Calendar.DECEMBER, 24, 14, 11) }
        val (start, end) = bedtimeNight(day, "14:30", "07:00")
        assertTrue("not started yet", start > day.timeInMillis)
        assertEquals(990 * 60_000L, end - start)
        assertEquals(990, bedtimeMinutes("14:30", "07:00"))
    }

    @Test
    fun warnsOnlyWhenTurningOnClosesAppsAtOnce() {
        val off = UserPreferences(bedtimeEnabled = false, bedtimeStartTime = "22:00", bedtimeEndTime = "07:00")
        assertEquals("Your apps would close right now, until 07:00.", closesNowLine(off, Calendar.THURSDAY, 23 * 60))
        assertNull(closesNowLine(off, Calendar.THURSDAY, 12 * 60))
    }
}
