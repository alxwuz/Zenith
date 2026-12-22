package com.etrisad.zenith.service.earlykick

import com.etrisad.zenith.data.local.entity.FocusType
import com.etrisad.zenith.data.local.entity.ShieldEntity
import com.etrisad.zenith.data.local.entity.isActiveToday
import com.etrisad.zenith.data.website.WebsiteRepository
import com.etrisad.zenith.service.SharedMonitoringState
import java.util.concurrent.ConcurrentHashMap

/** Remembers which limits already sent the user home today; both monitoring services use it at the same time. */
class EarlyKickManager {
    private val kickedApps: MutableSet<String> = ConcurrentHashMap.newKeySet()
    @Volatile private var lastResetDay = -1L

    /** The app or site whose limit has five minutes or less left and that was not kicked yet today; marks it as kicked. */
    fun targetToKick(
        currentApp: String,
        websiteDomain: String?,
        shields: Map<String, ShieldEntity>,
        isPaused: (ShieldEntity) -> Boolean,
        usageOf: (String) -> Long,
    ): String? {
        checkDayChange()
        val website = websiteDomain?.let { WebsiteRepository.findMatchingWebsitePackage("zenith-web:$it", shields.keys) }
        return listOfNotNull(currentApp, website).firstOrNull { pkg ->
            val shield = shields[pkg]
            // A limit of five minutes or less would send the user home the moment they open the app.
            shield != null && shield.type == FocusType.SHIELD && shield.timeLimitMinutes > WARNING_MINUTES &&
                !isPaused(shield) && shield.isActiveToday() &&
                shield.timeLimitMinutes * 60_000L - usageOf(pkg) in 1..WARNING_MINUTES * 60_000L &&
                kickedApps.add(pkg)
        }
    }

    fun wasKicked(packageName: String): Boolean {
        checkDayChange()
        return packageName in kickedApps
    }

    fun markKicked(packageName: String) {
        checkDayChange()
        kickedApps.add(packageName)
    }

    private fun checkDayChange() {
        val today = SharedMonitoringState.getStartOfDay()
        if (lastResetDay != today) {
            kickedApps.clear()
            lastResetDay = today
        }
    }

    private companion object {
        const val WARNING_MINUTES = 5
    }
}
