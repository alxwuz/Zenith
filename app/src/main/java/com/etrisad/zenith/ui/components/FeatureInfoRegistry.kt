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
        route == Screen.EyeCare.route -> eyeCare
        route == Screen.ReelsShield.route -> reelsShield
        route == Screen.RedirectShield.route -> redirectShield
        route == Screen.AppCategories.route -> appCategories
        route?.startsWith("app_detail") == true -> appDetail
        route == Screen.Lockdown.route -> lockdown
        route == Screen.TamperProtection.route -> tamperProtection
        route == Screen.Pomodoro.route -> pomodoro
        route == Screen.PausePoint.route -> pausePoint
        route == Screen.Profile.route -> profile
        route == Screen.Recap.route -> recap
        route?.startsWith("pause_point_type") == true -> pausePointType
        route == Screen.OverlayAppearance.route -> overlayAppearance
        route == Screen.GSFlexCustomizer.route -> gsFlexCustomizer
        route == Screen.DatabaseDebug.route -> databaseDebug
        route == Screen.DataRepairment.route -> dataRepairment
        route == Screen.SystemUsageDebug.route -> systemUsageDebug
        route == Screen.FontTest.route -> fontTest
        route == Screen.LanguageSettings.route -> languageSettings
        route == Screen.TranslationLanguages.route -> translationLanguages
        route?.startsWith("translation_strings") == true -> translationStrings
        route?.startsWith("settings_category") == true -> when (category?.lowercase()) {
            "features" -> featuresCategory
            "appearance" -> appearanceCategory
            "performance" -> performanceCategory
            "privacy" -> privacyCategory
            "data management" -> dataManagementCategory
            "developer" -> developerCategory
            else -> null
        }
        else -> null
    }

    // get(), not a stored value: these must follow a language change.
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

    private val redirectShield get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.redirectShield),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.bounceYouBackTo)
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

    private val eyeCare get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.eyeCare),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.appliesThe2020)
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

    private val pausePoint get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.pausePoint),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.requiresCompletingASmall)
    )

    private val profile get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.profile),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.yourIdentityLifetimeTop)
    )

    private val recap get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.recap),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.yourMonthInFocus)
    )

    private val pausePointType get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.pausePointTask),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.tuneExactlyHowEach)
    )

    private val overlayAppearance get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.overlayAppearance),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.customizeHowBlockingAnd)
    )

    private val gsFlexCustomizer get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.gsFlexDesigner),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.liveTuneZenithS)
    )

    private val featuresCategory get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.features),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.toggleZenithSBehavioral)
    )

    private val appearanceCategory get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.appearance),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.makeZenithYoursTheme)
    )

    private val performanceCategory get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.performance),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.balanceResponsivenessVsBattery)
    )

    private val privacyCategory get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.privacyData),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.decideWhatZenithMay)
    )

    private val dataManagementCategory get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.dataManagement),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.backUpAndRestore)
    )

    private val developerCategory get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.developer),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.powerToolsDatabaseEditor)
    )

    private val databaseDebug get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.databaseRecords),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.rawViewOfEvery)
    )

    private val dataRepairment get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.dataRepairment),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.detectsAndFixesMissing)
    )

    private val systemUsageDebug get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.systemUsageFetch),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.diagnosticGroundTruthPulled)
    )

    private val fontTest get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.m3ExpressiveEditor),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.variableFontPlaygroundFor)
    )

    private val languageSettings get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.language),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.chooseTheAppLanguage)
    )

    private val translationLanguages get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.translations),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.yourContributedLanguagesTheir)
    )

    private val translationStrings get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.strings),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.everyStringOfOne)
    )

    private val appCategories get() = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.appCategories),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.organizeYourInstalledApps)
    )
}
