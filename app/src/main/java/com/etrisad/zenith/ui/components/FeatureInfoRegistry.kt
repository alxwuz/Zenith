package com.etrisad.zenith.ui.components

import com.etrisad.zenith.ui.navigation.Screen

/** What the info bubble says about a screen: its name and one sentence. */
data class FeatureInfo(val title: String, val summary: String)

object FeatureInfoRegistry {

    fun infoFor(route: String?, category: String? = null): FeatureInfo? = when {
        route == Screen.Home.route -> home
        route == Screen.Focus.route -> focus
        route == Screen.Settings.route -> settings
        route == Screen.UsageStats.route -> usageStats
        route == Screen.Bedtime.route -> bedtime
        route == Screen.GracePeriod.route -> gracePeriod
        route == Screen.ReelsShield.route -> reelsShield
        route == Screen.AppCategories.route -> appCategories
        route?.startsWith("app_detail") == true -> appDetail
        route == Screen.Lockdown.route -> lockdown
        route == Screen.TamperProtection.route -> tamperProtection
        route == Screen.Pomodoro.route -> pomodoro
        route?.startsWith("settings_category") == true -> when (category?.lowercase()) {
            "features" -> featuresCategory
            "appearance" -> appearanceCategory
            "privacy" -> privacyCategory
            "data management" -> dataManagementCategory
            else -> null
        }
        else -> null
    }

    private val home get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.home),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.yourDailyDashboardFor)
    )

    private val focus get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.focus),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.theCentralHubFor)
    )

    private val settings get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.settings),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.globalPreferencesAndThe)
    )

    private val usageStats get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.usageStats),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.deepDiveAnalyticsOf)
    )

    private val bedtime get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.bedtime),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.aNightlyModeThat)
    )

    private val gracePeriod get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.gracePeriod),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.aScheduledDailyWindow)
    )

    private val reelsShield get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.reelsShield),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.oneSharedDailyLimit)
    )

    private val appDetail get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.appDetail),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.everythingAboutASingle)
    )

    private val lockdown get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.lockdown),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.scheduleHoursDuringWhich)
    )

    private val tamperProtection get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.tamperProtection),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.antiUninstallZenithBecomes)
    )

    private val pomodoro get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.pomodoro),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.aFocusTimerThat)
    )

    private val featuresCategory get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.features),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.toggleZenithSBehavioral)
    )

    private val appearanceCategory get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.appearance),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.makeZenithYoursTheme)
    )

    private val privacyCategory get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.privacyData),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.decideWhatZenithMay)
    )

    private val dataManagementCategory get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.dataManagement),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.backUpAndRestore)
    )

    private val appCategories get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.appCategories),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.organizeYourInstalledApps)
    )
}
