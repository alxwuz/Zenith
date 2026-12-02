package com.etrisad.zenith.ui.onboarding

import com.etrisad.zenith.R
import com.etrisad.zenith.i18n.StringKey
import com.etrisad.zenith.ui.navigation.Screen
import com.etrisad.zenith.ui.screens.profile.ProfileTier

private const val FEATURES_ROUTE = "settings_category/Features"
private const val APPEARANCE_ROUTE = "settings_category/Appearance"
private const val DATA_ROUTE = "settings_category/Data Management"

val guideChapters: List<GuideChapter> = listOf(
    GuideChapter(
        id = "first_light",
        order = 1,
        titleKey = StringKey.Onboarding.chapterFirstLight,
        subtitleKey = StringKey.Onboarding.chapterFirstLightSub,
        badgeNameKey = StringKey.Onboarding.chapterFirstLightBadge,
        tier = ProfileTier.I,
        steps = listOf(
            GuideStep(
                id = "first_light.dashboard",
                chapterId = "first_light",
                titleKey = StringKey.Onboarding.stepDashboardTitle,
                bodyKey = StringKey.Onboarding.stepDashboardBody,
                route = Screen.Home.route,
                targetId = "home.dashboard.target",
                scrollKey = "usage_dashboard"
            ),
            GuideStep(
                id = "first_light.trends",
                chapterId = "first_light",
                titleKey = StringKey.Onboarding.stepTrendsTitle,
                bodyKey = StringKey.Onboarding.stepTrendsBody,
                route = Screen.Home.route,
                targetId = "home.trends",
                scrollKey = "usage_trends"
            ),
            GuideStep(
                id = "first_light.focus_list",
                chapterId = "first_light",
                titleKey = StringKey.Onboarding.stepFocusListTitle,
                bodyKey = StringKey.Onboarding.stepFocusListBody,
                route = Screen.Home.route,
                targetId = "home.focus_list",
                scrollKey = "focus_list"
            ),
            GuideStep(
                id = "first_light.quick_actions",
                chapterId = "first_light",
                titleKey = StringKey.Onboarding.stepQuickActionsTitle,
                bodyKey = StringKey.Onboarding.stepQuickActionsBody,
                route = Screen.Home.route,
                targetId = "home.quick_actions",
                scrollKey = "quick_actions"
            )
        ),
        closingMessageKey = StringKey.Onboarding.chapterFirstLightClose,
        closingAlsoKey = StringKey.Onboarding.chapterFirstLightAlso,
        nextChapterId = "the_shield"
    ),
    GuideChapter(
        id = "the_shield",
        order = 2,
        titleKey = StringKey.Onboarding.chapterShield,
        subtitleKey = StringKey.Onboarding.chapterShieldSub,
        badgeNameKey = StringKey.Onboarding.chapterShieldBadge,
        tier = ProfileTier.V,
        steps = listOf(
            GuideStep(
                id = "the_shield.tabs",
                chapterId = "the_shield",
                titleKey = StringKey.Onboarding.stepFocusTabsTitle,
                bodyKey = StringKey.Onboarding.stepFocusTabsBody,
                route = Screen.Focus.route,
                targetId = "focus.tabs"
            ),
            GuideStep(
                id = "the_shield.fab",
                chapterId = "the_shield",
                titleKey = StringKey.Onboarding.stepFabTitle,
                bodyKey = StringKey.Onboarding.stepFabBody,
                route = Screen.Focus.route,
                targetId = "focus.fab",
                interaction = StepInteraction.SHOW_ME,
                action = GuideAction.ExpandFocusFab
            ),
            GuideStep(
                id = "the_shield.add_shield",
                chapterId = "the_shield",
                titleKey = StringKey.Onboarding.stepAddShieldTitle,
                bodyKey = StringKey.Onboarding.stepAddShieldBody,
                route = Screen.Focus.route,
                targetId = "focus.fab.add_shield",
                action = GuideAction.ExpandFocusFab
            ),
            GuideStep(
                id = "the_shield.add_goal",
                chapterId = "the_shield",
                titleKey = StringKey.Onboarding.stepAddGoalTitle,
                bodyKey = StringKey.Onboarding.stepAddGoalBody,
                route = Screen.Focus.route,
                targetId = "focus.fab.add_goal",
                action = GuideAction.ExpandFocusFab
            ),
            GuideStep(
                id = "the_shield.add_schedule",
                chapterId = "the_shield",
                titleKey = StringKey.Onboarding.stepAddScheduleTitle,
                bodyKey = StringKey.Onboarding.stepAddScheduleBody,
                route = Screen.Focus.route,
                targetId = "focus.fab.add_schedule",
                action = GuideAction.ExpandFocusFab
            )
        ),
        closingMessageKey = StringKey.Onboarding.chapterShieldClose,
        closingAlsoKey = StringKey.Onboarding.chapterShieldAlso,
        nextChapterId = "the_pause"
    ),
    GuideChapter(
        id = "the_pause",
        order = 3,
        titleKey = StringKey.Onboarding.chapterPause,
        subtitleKey = StringKey.Onboarding.chapterPauseSub,
        badgeNameKey = StringKey.Onboarding.chapterPauseBadge,
        tier = ProfileTier.X,
        steps = listOf(
            GuideStep(
                id = "the_pause.mindful_gateway",
                chapterId = "the_pause",
                titleKey = StringKey.Onboarding.stepMindfulTitle,
                bodyKey = StringKey.Onboarding.stepMindfulBody,
                route = FEATURES_ROUTE,
                targetId = "features.mindful_gateway"
            ),
            GuideStep(
                id = "the_pause.pause_point",
                chapterId = "the_pause",
                titleKey = StringKey.Onboarding.stepPausePointTitle,
                bodyKey = StringKey.Onboarding.stepPausePointBody,
                route = FEATURES_ROUTE,
                targetId = "features.pause_point"
            ),
            GuideStep(
                id = "the_pause.reels_shield",
                chapterId = "the_pause",
                titleKey = StringKey.Onboarding.stepReelsTitle,
                bodyKey = StringKey.Onboarding.stepReelsBody,
                route = FEATURES_ROUTE,
                targetId = "features.reels_shield"
            ),
            GuideStep(
                id = "the_pause.early_kick",
                chapterId = "the_pause",
                titleKey = StringKey.Onboarding.stepEarlyKickTitle,
                bodyKey = StringKey.Onboarding.stepEarlyKickBody,
                route = FEATURES_ROUTE,
                targetId = "features.early_kick"
            ),
            GuideStep(
                id = "the_pause.eye_care",
                chapterId = "the_pause",
                titleKey = StringKey.Onboarding.stepEyeCareTitle,
                bodyKey = StringKey.Onboarding.stepEyeCareBody,
                route = FEATURES_ROUTE,
                targetId = "features.eye_care"
            )
        ),
        closingMessageKey = StringKey.Onboarding.chapterPauseClose,
        closingAlsoKey = StringKey.Onboarding.chapterPauseAlso,
        nextChapterId = "the_clock"
    ),
    GuideChapter(
        id = "the_clock",
        order = 4,
        titleKey = StringKey.Onboarding.chapterClock,
        subtitleKey = StringKey.Onboarding.chapterClockSub,
        badgeNameKey = StringKey.Onboarding.chapterClockBadge,
        tier = ProfileTier.L,
        steps = listOf(
            GuideStep(
                id = "the_clock.bedtime",
                chapterId = "the_clock",
                titleKey = StringKey.Onboarding.stepBedtimeTitle,
                bodyKey = StringKey.Onboarding.stepBedtimeBody,
                route = Screen.Bedtime.route,
                targetId = "bedtime.hero"
            ),
            GuideStep(
                id = "the_clock.pomodoro",
                chapterId = "the_clock",
                titleKey = StringKey.Onboarding.stepPomodoroTitle,
                bodyKey = StringKey.Onboarding.stepPomodoroBody,
                route = FEATURES_ROUTE,
                targetId = "features.pomodoro"
            ),
            GuideStep(
                id = "the_clock.grace",
                chapterId = "the_clock",
                titleKey = StringKey.Onboarding.stepGraceTitle,
                bodyKey = StringKey.Onboarding.stepGraceBody,
                route = FEATURES_ROUTE,
                targetId = "features.grace_period"
            ),
            GuideStep(
                id = "the_clock.lockdown",
                chapterId = "the_clock",
                titleKey = StringKey.Onboarding.stepLockdownTitle,
                bodyKey = StringKey.Onboarding.stepLockdownBody,
                route = FEATURES_ROUTE,
                targetId = "features.lockdown"
            ),
            GuideStep(
                id = "the_clock.alarm",
                chapterId = "the_clock",
                titleKey = StringKey.Onboarding.stepAlarmTitle,
                bodyKey = StringKey.Onboarding.stepAlarmBody,
                route = Screen.Alarm.route,
                targetId = "alarm.master_switch"
            )
        ),
        closingMessageKey = StringKey.Onboarding.chapterClockClose,
        closingAlsoKey = StringKey.Onboarding.chapterClockAlso,
        nextChapterId = "the_mirror"
    ),
    GuideChapter(
        id = "the_mirror",
        order = 5,
        titleKey = StringKey.Onboarding.chapterMirror,
        subtitleKey = StringKey.Onboarding.chapterMirrorSub,
        badgeNameKey = StringKey.Onboarding.chapterMirrorBadge,
        tier = ProfileTier.C,
        steps = listOf(
            GuideStep(
                id = "the_mirror.donut",
                chapterId = "the_mirror",
                titleKey = StringKey.Onboarding.stepDonutTitle,
                bodyKey = StringKey.Onboarding.stepDonutBody,
                route = Screen.UsageStats.route,
                targetId = "usage_stats.donut"
            ),
            GuideStep(
                id = "the_mirror.heatmap",
                chapterId = "the_mirror",
                titleKey = StringKey.Onboarding.stepHeatmapTitle,
                bodyKey = StringKey.Onboarding.stepHeatmapBody,
                route = Screen.UsageStats.route,
                targetId = "usage_stats.heatmap"
            ),
            GuideStep(
                id = "the_mirror.top_apps",
                chapterId = "the_mirror",
                titleKey = StringKey.Onboarding.stepTopAppsTitle,
                bodyKey = StringKey.Onboarding.stepTopAppsBody,
                route = Screen.Home.route,
                targetId = "home.top_apps",
                scrollKey = "top_apps"
            ),
            GuideStep(
                id = "the_mirror.websites",
                chapterId = "the_mirror",
                titleKey = StringKey.Onboarding.stepWebsitesTitle,
                bodyKey = StringKey.Onboarding.stepWebsitesBody,
                route = FEATURES_ROUTE,
                targetId = "features.website_tracking"
            )
        ),
        closingMessageKey = StringKey.Onboarding.chapterMirrorClose,
        closingAlsoKey = StringKey.Onboarding.chapterMirrorAlso,
        nextChapterId = "the_summit"
    ),
    GuideChapter(
        id = "the_summit",
        order = 6,
        titleKey = StringKey.Onboarding.chapterSummit,
        subtitleKey = StringKey.Onboarding.chapterSummitSub,
        badgeNameKey = StringKey.Onboarding.chapterSummitBadge,
        tier = ProfileTier.D,
        steps = listOf(
            GuideStep(
                id = "the_summit.identity",
                chapterId = "the_summit",
                titleKey = StringKey.Onboarding.stepIdentityTitle,
                bodyKey = StringKey.Onboarding.stepIdentityBody,
                route = Screen.Profile.route,
                targetId = "profile.identity"
            ),
            GuideStep(
                id = "the_summit.xp",
                chapterId = "the_summit",
                titleKey = StringKey.Onboarding.stepXpTitle,
                bodyKey = StringKey.Onboarding.stepXpBody,
                route = Screen.Profile.route,
                targetId = "profile.xp"
            ),
            GuideStep(
                id = "the_summit.achievements",
                chapterId = "the_summit",
                titleKey = StringKey.Onboarding.stepAchievementsTitle,
                bodyKey = StringKey.Onboarding.stepAchievementsBody,
                route = Screen.Profile.route,
                targetId = "profile.achievements"
            ),
            GuideStep(
                id = "the_summit.appearance",
                chapterId = "the_summit",
                titleKey = StringKey.Onboarding.stepAppearanceTitle,
                bodyKey = StringKey.Onboarding.stepAppearanceBody,
                route = APPEARANCE_ROUTE,
                targetId = "settings.appearance"
            ),
            GuideStep(
                id = "the_summit.data",
                chapterId = "the_summit",
                titleKey = StringKey.Onboarding.stepDataTitle,
                bodyKey = StringKey.Onboarding.stepDataBody,
                route = DATA_ROUTE,
                targetId = "settings.data"
            )
        ),
        closingMessageKey = StringKey.Onboarding.chapterSummitClose,
        closingAlsoKey = StringKey.Onboarding.chapterSummitAlso,
        nextChapterId = null
    )
)

fun guideChapterById(id: String?): GuideChapter? = guideChapters.find { it.id == id }

fun guideNextChapterId(id: String?): String? = guideChapterById(id)?.nextChapterId

fun parseGuideStep(pointer: String): Pair<String, Int>? {
    if (pointer.isBlank()) return null
    val chapter = pointer.substringBeforeLast(':', "")
    val index = pointer.substringAfterLast(':', "").toIntOrNull() ?: return null
    if (guideChapterById(chapter) == null) return null
    if (index < 0) return null
    return chapter to index
}
