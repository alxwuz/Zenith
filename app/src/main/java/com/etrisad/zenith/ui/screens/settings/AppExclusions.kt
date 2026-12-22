package com.etrisad.zenith.ui.screens.settings

import com.etrisad.zenith.data.preferences.UserPreferencesRepository
import com.etrisad.zenith.data.repository.ShieldRepository
import com.etrisad.zenith.service.SharedMonitoringState
import com.etrisad.zenith.util.ScreenUsageHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
internal fun applyAppExclusions(
    privateApps: Set<String>,
    usageOnlyApps: Set<String>,
    context: android.content.Context,
    preferencesRepository: UserPreferencesRepository,
    shieldRepository: ShieldRepository,
    scope: CoroutineScope
) {
    val normalizedUsageOnly = usageOnlyApps - privateApps
    val newlyPrivate = privateApps - SharedMonitoringState.privatePackages

    SharedMonitoringState.privatePackages = privateApps
    SharedMonitoringState.excludedFromTrackingPackages = normalizedUsageOnly
    SharedMonitoringState.updateRestrictedPackages()
    ScreenUsageHelper.clearCache()

    scope.launch {
        preferencesRepository.setAppExclusions(privateApps, normalizedUsageOnly)
        if (newlyPrivate.isNotEmpty()) {
            com.etrisad.zenith.ui.viewmodel.trySave(context) { shieldRepository.purgePrivateAppData(newlyPrivate) }
        }
    }
}

internal fun appExclusionSummary(
    privateApps: Set<String>,
    usageOnlyApps: Set<String>
): String {
    val privateCount = privateApps.size
    val usageOnlyCount = (usageOnlyApps - privateApps).size
    return when {
        privateCount == 0 && usageOnlyCount == 0 -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.AppExclusions.allAppsTrackedNormally)
        usageOnlyCount == 0 -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.AppExclusions.privateAppsFullyIgnored, privateCount, if (privateCount == 1) "app" else "apps")
        privateCount == 0 -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.AppExclusions.appsHiddenStillMonitored, usageOnlyCount, if (usageOnlyCount == 1) "app" else "apps")
        else -> com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.AppExclusions.privateHidden, privateCount, usageOnlyCount)
    }
}
