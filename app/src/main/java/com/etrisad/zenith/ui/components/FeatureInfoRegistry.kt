package com.etrisad.zenith.ui.components

import com.etrisad.zenith.ui.navigation.Screen

object FeatureInfoRegistry {

    fun infoFor(route: String?, category: String? = null): FeatureInfo? = when {
        route == Screen.Home.route -> home
        route == Screen.Focus.route -> focus
        route == Screen.Settings.route -> settings
        route == Screen.UsageStats.route -> usageStats
        route == Screen.Bedtime.route -> bedtime
        route == Screen.Alarm.route -> alarm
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
        route == Screen.Achievements.route -> achievements
        route == Screen.Level.route -> level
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

    private val home = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.home),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.yourDailyDashboardFor),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Shows today's screen time against your daily target with a live progress bar and current streak.",
                "Compares today with yesterday and highlights your weekly trend.",
                "Surfaces your active Goals and Shields so you always know what is protecting your attention."
            ),
            FeatureInfoSections.whatYoullSee(
                "Animated usage dashboard with a wavy progress bar, streak flame badge, and Yesterday/Trend cards.",
                "Usage history calendar (tap a bar to inspect a specific day) and an expandable Top Used Apps list.",
                "Quick Actions row (Bedtime, Alarm, Stats, Pomodoro) and Apps/Websites tabs with active Goals & Shields."
            ),
            FeatureInfoSections.tips(
                "Tap the dashboard to change your daily target, presets like 2h/4h/6h are available.",
                "Pull down anywhere to refresh your stats.",
                "New installs need about 3 days of data before history and trends become reliable."
            )
        )
    )

    private val focus = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.focus),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.theCentralHubFor),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Shields block or gate chosen apps and websites whenever you try to open them.",
                "Goals let apps run freely but reward staying under a usage limit with streaks and incentives.",
                "Schedules activate shields automatically at set days and times."
            ),
            FeatureInfoSections.whatYoullSee(
                "Apps/Websites tabs listing Active Goals, Active Shields, and Schedules with sortable headers.",
                "An expanding + button to add a Shield, Goal, or Schedule.",
                "A red banner when editing is restricted by Lockdown hours."
            ),
            FeatureInfoSections.tips(
                "Long-press any item to enter multi-selection mode, then long-press again to toggle more items.",
                "Deleting requires completing the 3-lever confirmation puzzle on purpose, friction helps you reconsider.",
                "Website shielding needs the Accessibility Service enabled."
            )
        )
    )

    private val settings = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.settings),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.globalPreferencesAndThe),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Controls global behavior: screen-time target, emergency recharge, delay-app duration, day start time, and permissions.",
                "Routes into categorized settings: Features, Appearance, Performance, Data Management, and Developer.",
                "Handles app updates and changelog access."
            ),
            FeatureInfoSections.whatYoullSee(
                "A featured carousel surfacing updates and shortcuts.",
                "General settings blocks plus one card per category.",
                "An About section with developer-mode toggle and update options."
            ),
            FeatureInfoSections.tips(
                "Updates are checked automatically on open if enabled; otherwise use the manual check button.",
                "Bypass Restrictions and Private & Hidden Apps are managed via sheets inside General Settings.",
                "Enable developer mode in About to unlock extra categories and tools."
            )
        )
    )

    private val redirectShield = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.redirectShield),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.bounceYouBackTo),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Opening any shielded app while a trigger app is in the foreground sends you straight back home.",
                "Whitelisted apps stay exempt, so they can still open shielded apps without being redirected."
            ),
            FeatureInfoSections.whatYoullSee(
                "A master toggle, an accessibility warning when the service is off, and three dedicated app lists.",
                "Shielded Apps, Whitelisted Apps, and Trigger Apps each open a full-screen multi-app selector with search, select all, and per-app checkboxes."
            ),
            FeatureInfoSections.tips(
                "Pick a few trigger apps you actually work inside, and the shield arms every time you open one.",
                "Whitelist the launcher or a trusted app if you still need to reach a shielded app on purpose.",
                "Zenith's accessibility service must stay enabled for app switches to be detected."
            )
        )
    )

    private val usageStats = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.usageStats),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.deepDiveAnalyticsOf),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Breaks usage down into Shield / Goal / Other categories and shows where your hours actually go.",
                "Detects patterns like peak hours, efficiency score, sessions, and a time profile (e.g. Night Owl)."
            ),
            FeatureInfoSections.whatYoullSee(
                "A donut chart per category, hourly bar chart (bedtime hours tinted), and weekly trend calendar.",
                "Per-hour drill-down lists ('Apps used at HH:00') with Usage/Recent sorting.",
                "Highlight and About You sections with heatmap, snapshot stamps, and weekly stats."
            ),
            FeatureInfoSections.tips(
                "Tap a donut segment to highlight that category across the charts.",
                "Tap any hour bar to expand its app breakdown; tap the Time Profile card to jump to your peak hour.",
                "Pull down to refresh, with Smart Repair enabled it also recalculates inconsistent records."
            )
        )
    )

    private val bedtime = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.bedtime),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.aNightlyModeThat),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Blocks non-allowed apps during your bedtime window and counts a streak for every night you respect it.",
                "Optional companions: wind-down notification before bed, Do Not Disturb, and pre-bed restrictions."
            ),
            FeatureInfoSections.whatYoullSee(
                "A large breathing countdown ring showing when bedtime ends or starts, plus weekday picker.",
                "Current/best streak cards, a Bedtime Activity hourly chart, and History/Efficiency cards.",
                "Settings cards for allowed apps, wind-down notification, DND, and restrictions."
            ),
            FeatureInfoSections.tips(
                "Turning bedtime OFF mid-window intentionally requires the hardest confirmation (10 levers in 10 seconds).",
                "Add trusted apps (e.g. music, phone) to Allowed Apps so they skip the bedtime block, their Shields and Goals still apply.",
                "Tap an activity bar to see exactly which apps were used at that hour."
            )
        )
    )

    private val alarm = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.alarm),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.aFullAlarmClock),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Fires alarms with rich wake-up enforcement: pause-point dismiss missions, spoken phrases, gradual volume, and snooze limits.",
                "Can auto-open selected 'wake up' apps when dismissed so you start your morning routine."
            ),
            FeatureInfoSections.whatYoullSee(
                "Alarm cards grouped by day with name, oversized time, live countdown chip, and repeat/vibrate icons.",
                "A sort control (Time / Name / Closest), a + button to add alarms, and a detailed edit sheet.",
                "Today-active alarms highlight with primary-container color."
            ),
            FeatureInfoSections.tips(
                "Swipe an alarm row left/right for edit and delete actions.",
                "Long-press to enter selection mode for bulk deletion (3-lever puzzle).",
                "Changing an alarm's time or days re-enables it automatically; the master switch in the header gates all alarms."
            )
        )
    )

    private val gracePeriod = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.gracePeriod),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.aScheduledDailyWindow),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "During the window, shields, schedules, and bedtime will not block any app.",
                "Outside the window, all protections return automatically, no manual re-enabling needed.",
                "Optional Weekly Edit Lock (off by default): when enabled, changing the window or days is limited to one change per week, and each change starts a 7-day lock on these settings only. Your app blocking is never affected."
            ),
            FeatureInfoSections.whatYoullSee(
                "A toggle card, a pulsing countdown ring ('Grace period ends in…' / 'Starts in…'), and time pickers.",
                "A weekday selector so the window only applies on chosen days.",
                "A Weekly Edit Lock card (off by default) with a countdown note while it is active, and a confirmation dialog before each change that starts the lock."
            ),
            FeatureInfoSections.tips(
                "Plan a realistic window (max 2 hours) and repeat days, then double-check the confirmation dialog. With the edit lock enabled, even unselecting a single day counts as the weekly change.",
                "Wrap-around times are supported, so windows can span midnight.",
                "Enable Weekly Edit Lock once your window is settled to protect it from impulsive edits; turning the lock back off requires the 10-lever confirmation.",
                "Disabling the window mid-session requires the 10-lever confirmation but does not consume the weekly change; only window and days edits do.",
                "Combine with Lockdown if you want editing protected while grace period is off."
            )
        )
    )

    private val eyeCare = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.eyeCare),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.appliesThe2020),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Tracks continuous usage and forces a brief rest break so your eyes can recover.",
                "Both the work length and rest length are tunable."
            ),
            FeatureInfoSections.whatYoullSee(
                "A toggle card, a Work Time slider (1–60 min), and a Rest Time slider (5–60 sec).",
                "While active, a full-screen rest overlay appears when work time expires."
            ),
            FeatureInfoSections.tips(
                "Classic guidance is ~20 minutes of work followed by ~20 seconds looking away, both sliders let you adapt it.",
                "Sliders commit on release, so drag freely until the value feels right.",
                "The break overlay is intentionally unskippable, that's the point."
            )
        )
    )

    private val reelsShield = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.reelsShield),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.oneSharedDailyLimit),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Counts short videos watched across tracked apps, with every short-video feed sharing the same daily limit.",
                "Fully supported apps offer precise detection, whereas partial support apps may occasionally miss or over-count swipes on secondary screens like comment sections or post details.",
                "Untested apps are tracked normally, but their detection logic has not been specifically fine-tuned.",
                "Shares a single daily limit across all tracked apps while maintaining a per-app breakdown of today's videos.",
                "Allows setting individual app limits below the shared limit, enforcing whichever limit is stricter.",
                "Presses back automatically when opening or scrolling short videos once the shared limit or an app limit is reached."
            ),
            FeatureInfoSections.whatYoullSee(
                "A visual progress ring showing remaining videos, alongside stat cards for today's usage, active apps, total lifetime count, and shield status.",
                "Text inputs for setting limits, including the shared daily limit and individual app caps in a per-app usage list.",
                "A tracked-app selector and a 14-day history chart showing daily usage broken down by app."
            ),
            FeatureInfoSections.tips(
                "Zenith's accessibility service must be active, as scroll detection requires full accessibility mode.",
                "Detection algorithms only track short-video feeds, never home feeds, comments, or post descriptions.",
                "Lowering the shared limit on busy days automatically tightens per-app caps. The floating overlay displays your remaining limit and current session count."
            )
        )
    )

    private val appDetail = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.appDetail),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.everythingAboutASingle),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Shows today's usage against this app's limit/goal, yesterday comparison, trend, and streak.",
                "Lets you manage the app's Shield or Goal directly, including pausing it temporarily."
            ),
            FeatureInfoSections.whatYoullSee(
                "Header with the app icon (dimmed when blocked), streak badge, and SHIELD/GOAL type chip.",
                "'Today's Usage' hero card, Yesterday/Trend stat cards, a 21-day history chart, and an hourly chart.",
                "Battery usage, Peak Usage Hour, and Pause/Delete actions when a focus is active."
            ),
            FeatureInfoSections.tips(
                "Use the pencil icon in the top bar to open this app's shield/goal settings sheet.",
                "Pausing asks for a duration via the lever sheet; deleting requires the 3-lever puzzle.",
                "Pull down to refresh the stats."
            )
        )
    )

    private val lockdown = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.lockdown),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.scheduleHoursDuringWhich),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "During lockdown hours you cannot add, edit, or delete shields, goals, or schedules.",
                "Disabling lockdown mid-session deliberately requires the hardest confirmation."
            ),
            FeatureInfoSections.whatYoullSee(
                "A toggle card and a large countdown ring ('Lockdown starts in…' / red 'ends in…' while active).",
                "Start/end time pickers, weekday selector, and a Disable Lockdown button."
            ),
            FeatureInfoSections.tips(
                "Set lockdown for your most impulsive hours (e.g. late night).",
                "Turning it on is easy on purpose; disabling takes 10 levers within 10 seconds, and time/days cannot be changed while active.",
                "Combine with Grace Period so breaks stay planned, not improvised."
            )
        )
    )

    private val tamperProtection = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.tamperProtection),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.antiUninstallZenithBecomes),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Registers Zenith as a device administrator so Android requires an extra deactivation step before the app can be uninstalled.",
                "Requires a user-set 4-8 digit PIN to turn protection off or change it.",
                "Optionally blocks turning protection off during Lockdown hours."
            ),
            FeatureInfoSections.whatYoullSee(
                "A status card showing whether protection is active or whether administrator rights were revoked outside the app.",
                "A device administrator activation prompt when enabling, and a PIN sheet for every sensitive change."
            ),
            FeatureInfoSections.tips(
                "Set the PIN before you need it, it is the only way to turn protection off inside Zenith.",
                "If Android no longer lists Zenith as an administrator, use Re-activate to restore protection.",
                "A factory reset or deactivating the administrator in system settings cannot be blocked; Zenith warns you if it happens."
            )
        )
    )

    private val pomodoro = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.pomodoro),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.aFocusTimerThat),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Runs repeating focus/break cycles with configurable lengths, session counts, and long-break cadence.",
                "Optionally blocks distracting apps for the whole session, enforced behind a puzzle.",
                "Relaxed Mode skips Pomodoro blocking so only your regular Zenith shields apply, and pays up to 5% less XP.",
                "Completing a focus session earns XP based on its length.",
                "Daily Pomodoro streaks add bonus XP: +1% per streak day, capped at +30% on day 30."
            ),
            FeatureInfoSections.whatYoullSee(
                "A big wavy circular countdown that changes color between session, break, and paused states.",
                "A Pomodoro Streak card with your current/best streak and the XP multiplier for your next session.",
                "Configuration cards for durations, sessions, App Protection toggles, and the Allowed Apps picker.",
                "Named presets you can save, load, and delete (e.g. 'Work', 'Study')."
            ),
            FeatureInfoSections.tips(
                "Emptying the allowed-apps selection means every non-system app is blocked during sessions.",
                "Ending a session early requires the 10-lever confirmation, commit before you start.",
                "Pause keeps app blocking on but lets notifications through; break has a 30 min cooldown.",
                "Turn on Relaxed Mode when you only want the timer and XP, not an extra app lockdown.",
                "Keep your Pomodoro streak alive to grow the XP boost toward its 1.30x cap at 30 days."
            )
        )
    )

    private val pausePoint = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.pausePoint),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.requiresCompletingASmall),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "When an interception fires, a random enabled task must be completed before continuing.",
                "You choose which task types may appear from the toggles below."
            ),
            FeatureInfoSections.whatYoullSee(
                "Task type cards with individual switches (waiting, breathing, walk, QR/NFC scan, number slide, switch, math, counting, typing, goal-app choice).",
                "For QR/NFC scan: how many codes/tags are saved and a shortcut to the QR/NFC setup screens.",
                "The header switch quickly enables/disables the whole feature."
            ),
            FeatureInfoSections.tips(
                "Enable multiple task types so the challenge stays unpredictable.",
                "If you enable QR/NFC scanning, register codes/tags first, otherwise the task cannot be satisfied.",
                "Fewer enabled types = faster unblock, more types = stronger friction."
            )
        )
    )

    private val profile = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.profile),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.yourIdentityLifetimeTop),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Shows your banner, photo, name, and bio (tap the edit icons to change them).",
                "Top 3 lifetime apps come from an incremental snapshot so the full history is never re-summed on every open."
            ),
            FeatureInfoSections.whatYoullSee(
                "Activity heatmap, screen time streak, and an XP level that rewards staying under shield limits and hitting goal targets.",
                "Explorer badges for trying Zenith features and tiered accumulation badges (star, moon, sun, comet, crown, diamond, trophy).",
                "A Share button that renders your profile to an image you can send anywhere."
            ),
            FeatureInfoSections.tips(
                "XP is awarded once per day: shields pay for unused headroom, goals pay for reaching or passing the target.",
                "Achievement tiers use custom roman numerals, collect higher tiers by growing streaks and saved time."
            )
        )
    )

    private val achievements = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.achievements),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.everyBadgeInOne),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Lists all achievements grouped by Explorer and Accumulation with live progress.",
                "Tapping a badge opens its detail: tier ladder (before, current, next) and unlock dates."
            ),
            FeatureInfoSections.whatYoullSee(
                "Grouped rows with progress bars and numeric targets.",
                "Custom roman tier icons from star up to trophy."
            ),
            FeatureInfoSections.tips(
                "New unlocks also pop up as a springy banner on the Profile screen."
            )
        )
    )

    private val recap = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.recap),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.yourMonthInFocus),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Builds a personalized Focus Capsule card for the current month or earlier periods from recorded usage data.",
                "Unlocks once the period has at least 7 tracked days and 3 apps.",
                "Play the recap story directly from the card to experience an immersive animated wrapped presentation of your screen time, app highlights, and habits.",
                "Everything is derived on read, so data repairs, restored backups, or deleted apps are instantly reflected."
            ),
            FeatureInfoSections.whatYoullSee(
                "A personalized Focus Capsule card with your equipped profile shape, custom banner, and period label, accompanied by tabbed summary cards (Time, Apps, Categories, Habits).",
                "An archive of earlier periods to explore past recaps and insights.",
                "Share or copy a text summary of the period from the hub, and manage monthly recap notifications in features."
            )
        )
    )

    private val level = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.level),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.yourXpLevelLevel),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Tracks total XP and shows progress to the next level, each level needs more XP than the last.",
                "Level milestones unlock titles, avatar borders, profile shapes, and background shapes you can equip from the card rows.",
                "Shields earn XP for staying under the limit: less usage means more XP, and going over the limit gives 0.",
                "Goals earn XP for reaching the target, plus a bonus for going over it.",
                "Completed Pomodoro focus sessions earn XP based on focus time, Relaxed Mode pays slightly less.",
                "Finishing onboarding guide steps also grants a one-time XP bonus."
            ),
            FeatureInfoSections.whatYoullSee(
                "Titles from Initiate up to Infinite, avatar rings growing from 1 solid color to a 5-color gradient, and both profile and background shape tracks.",
                "The 5th ring of each color group is animated: Rose shines, Lagoon, Candy, Spring, and Eternity spin.",
                "Unlocked rewards turn primary-colored; locked ones stay neutral until their level is reached.",
                "Daily XP cards paged by day with date pills, saved screen time per day, the change versus the previous day, and an expandable XP Breakdown showing which shields, goals, and focus sessions earned the XP."
            ),
            FeatureInfoSections.tips(
                "Tap an unlocked reward to equip it, tap again to unequip.",
                "Swipe the Daily XP cards or tap a date pill to move between days, then expand XP Breakdown to see where that day's XP came from.",
                "Daily XP keeps the last 30 recorded days, older entries are trimmed automatically.",
                "Your equipped title also appears on the shared profile card."
            )
        )
    )

    private val pausePointType = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.pausePointTask),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.tuneExactlyHowEach),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Sliders and switches let you set the size/duration of each task type independently.",
                "Values you choose here are what the Pause Point overlay will actually use."
            ),
            FeatureInfoSections.whatYoullSee(
                "A header card describing the task type.",
                "Per-type controls, e.g. wait duration, breathing rounds, steps, grid size, math range, counting target, or the typing-text pool.",
                "QR Scan and NFC Scan register their codes and tags right here on this screen."
            ),
            FeatureInfoSections.tips(
                "Changes save instantly and apply to the next generated pause task.",
                "If you enable QR scanning, register codes first, otherwise the task cannot be satisfied. Same for NFC tags.",
                "Choose App uses your goal apps automatically.",
                "Defaults match the original values, so untouched tasks behave exactly as before."
            )
        )
    )

    private val overlayAppearance = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.overlayAppearance),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.customizeHowBlockingAnd),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Controls the color theme, transparency, and layout of the bottom-sheet overlays shown when something is blocked."
            ),
            FeatureInfoSections.whatYoullSee(
                "A live Preview card rendering the actual overlay for 'Example App'.",
                "Color Theme swatches (including Dynamic and Custom), an Opacity slider, and a Full-Screen toggle."
            ),
            FeatureInfoSections.tips(
                "Watch the preview while dragging the opacity slider to find a level that's visible but not blinding.",
                "Custom unlocks a hue slider for a fully personal palette.",
                "Full-screen makes the sheet fill the display, useful if small sheets tempt you to peek around them."
            )
        )
    )

    private val gsFlexCustomizer = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.gsFlexDesigner),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.liveTuneZenithS),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Adjusts font axes (weight, width, etc.) per text style and previews the result instantly."
            ),
            FeatureInfoSections.whatYoullSee(
                "A preview card with wordmark, headline, and body samples.",
                "Preset chips (Zenith / Neo / Impact / Airy) and a custom switch unlocking fine-grained axis sliders."
            ),
            FeatureInfoSections.tips(
                "Start from a preset, then flip 'Use Custom Variable' to fine-tune individual axes.",
                "Use copy/save to keep configurations you like before experimenting further."
            )
        )
    )

    private val featuresCategory = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.features),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.toggleZenithSBehavioral),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Interface Overlays: total usage pill, session HUD, usage glimpse, and current calendar event.",
                "Entry Control: Mindful Gateway pauses before opening apps; Incentive Lock unlocks shields progressively as goals complete.",
                "Triggers: pause media on overlay, Early Kick before limit, battery reset tracking; plus website auto-tracking."
            ),
            FeatureInfoSections.whatYoullSee(
                "Grouped sections of switches and sub-settings, with links to Grace Period, Eye Care, Pomodoro, Lockdown, and Pause Point."
            ),
            FeatureInfoSections.tips(
                "Incentive Lock gives bonus uses at 25%/50% goal completion; disabling it starts a 1-hour countdown you can still cancel.",
                "Early Kick ejects you from an app 5 minutes before its limit, great as a warning system."
            )
        )
    )

    private val appearanceCategory = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.appearance),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.makeZenithYoursTheme),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Chooses light/dark theme, app font (including the GS Flex customizer), Dynamic Color on Android 12+, and the expressive color set.",
                "Layout options such as the floating tab bar and overlay appearance live here too."
            ),
            FeatureInfoSections.whatYoullSee(
                "Theme/font selectors, toggles for Dynamic Color and Expressive Colors, and layout switches."
            ),
            FeatureInfoSections.tips(
                "Dynamic Color follows your wallpaper; Expressive Colors adds livelier accents on top.",
                "Open Overlay Appearance from here to style the blocking sheets themselves."
            )
        )
    )

    private val performanceCategory = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.performance),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.balanceResponsivenessVsBattery),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Performance Profile sets how aggressively Zenith detects app opens (higher = snappier, more battery).",
                "Unused Hours pauses monitoring overnight; Instant Detection uses the Accessibility Service for immediate checks.",
                "Custom Tuning exposes polling-delay sliders per context."
            ),
            FeatureInfoSections.whatYoullSee(
                "Selectable profile circles, unused-hours time pickers, and threshold sliders with reset buttons."
            ),
            FeatureInfoSections.tips(
                "Changes here must be applied via the floating Apply Settings button before leaving, Back is intercepted until then.",
                "If detection feels slow, raise the profile first before touching custom sliders.",
                "Enabling Instant Detection improves accuracy but asks for the accessibility service."
            )
        )
    )

    private val privacyCategory = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.privacyData),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.decideWhatZenithMay),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Private & Hidden Apps is one sheet with two levels: Private apps are fully ignored and purged; Hidden apps remain monitored but are excluded from stats.",
                "Limited Accessibility Mode restricts the service to app-switch events only, disabling browser URL tracking and content/text inspection.",
                "Notification privacy controls exempt apps from interception and can avoid storing message titles/body text."
            ),
            FeatureInfoSections.whatYoullSee(
                "A unified Private & Hidden Apps picker with Private and Hidden tabs, both available from General Settings and Privacy.",
                "An Accessibility Mode toggle, Notification Interception controls, excluded notification apps, and a content-storage toggle.",
                "A notification privacy explainer plus a cloud/local backup summary."
            ),
            FeatureInfoSections.tips(
                "Prefer Private for banking, authenticator, health, or messaging apps; use Hidden when you only want to hide screen time without disabling monitoring.",
                "Bypass Restrictions only skip schedules, shields, and goals; those apps are still tracked. Use Private & Hidden Apps when you want an app ignored or hidden from stats.",
                "Blocking Mode can flip the list: Whitelist exempts the apps you allow, while Blacklist leaves everything allowed except the apps you pick to block.",
                "Turn off Store Notification Contents if you want interception without keeping message text.",
                "Android Auto Backup excludes the usage/notification database, but local backups you create from Data Management include it, so store them privately."
            )
        )
    )

    private val dataManagementCategory = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.dataManagement),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.backUpAndRestore),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Auto Backup saves periodic snapshots (3–24h interval) to a folder you choose.",
                "Manual Backup exports on demand; Restore brings everything back and restarts the app."
            ),
            FeatureInfoSections.whatYoullSee(
                "Backup & Restore card with last-backup time, interval chips, and action buttons.",
                "Sync & Maintenance options like Sync on Entry."
            ),
            FeatureInfoSections.tips(
                "Pick a cloud-synced folder (e.g. Drive) as the auto-backup location for off-device safety.",
                "Restore shows a metadata confirmation sheet first, verify the date before proceeding."
            )
        )
    )

    private val developerCategory = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.developer),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.powerToolsDatabaseEditor),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Edits raw records (streaks, global stats), inspects the database, and runs Smart Repair.",
                "Re-runs onboarding flows and provides functional test surfaces (overlays, TTS, fonts)."
            ),
            FeatureInfoSections.whatYoullSee(
                "Database Editor, Database Records viewer, System Usage Fetch, Data Repairment entries.",
                "Live DB and Overlay log viewers plus various test launchers."
            ),
            FeatureInfoSections.tips(
                "Prefer Smart Repair over manual edits unless you know exactly what you're changing.",
                "Log viewers are invaluable when reporting bugs, attach their output."
            )
        )
    )

    private val databaseDebug = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.databaseRecords),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.rawViewOfEvery),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Lists all daily usage records so you can inspect exactly what the tracker has collected."
            ),
            FeatureInfoSections.whatYoullSee(
                "The record list (with an analysing loader) and a Manage Carryover FAB for reviewing/deleting hourly carryover entries grouped by hour."
            ),
            FeatureInfoSections.tips(
                "Use this read-only inspector to sanity-check numbers seen on charts.",
                "Delete carryover entries only if you understand they affect recalculated history."
            )
        )
    )

    private val dataRepairment = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.dataRepairment),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.detectsAndFixesMissing),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Scans history for gaps or wrong values and walks you through repairing selected days.",
                "Shows a success state when everything already looks good."
            ),
            FeatureInfoSections.whatYoullSee(
                "Either an 'All data looks good!' message or a list of repairable days.",
                "An Advanced Repair Mode switch revealing today and days that already have records."
            ),
            FeatureInfoSections.tips(
                "Run this after reinstalling the app or changing system clock settings.",
                "Advanced mode can overwrite existing records, use it only when values look clearly wrong."
            )
        )
    )

    private val systemUsageDebug = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.systemUsageFetch),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.diagnosticGroundTruthPulled),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Fetches usage events directly from the OS to compare against Zenith's own database."
            ),
            FeatureInfoSections.whatYoullSee(
                "A 'System Usage (21 Days)' chart with explanatory text about the calculation method."
            ),
            FeatureInfoSections.tips(
                "Read-only by design, nothing here modifies your data.",
                "Use it to verify whether a mismatch comes from Android itself or from Zenith's storage."
            )
        )
    )

    private val fontTest = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.m3ExpressiveEditor),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.variableFontPlaygroundFor),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Renders sample text and specimens at display size so typography changes can be evaluated quickly."
            ),
            FeatureInfoSections.whatYoullSee(
                "Tabs for Custom text, Scale specimens, and Presets, plus sliders for global font axes."
            ),
            FeatureInfoSections.tips(
                "Type anything in Custom to stress-test glyphs at large sizes.",
                "Presets are a fast way to A/B different axis combinations."
            )
        )
    )

    private val languageSettings = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.language),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.chooseTheAppLanguage),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Switches the app between English (the built-in language) and every language installed on this device.",
                "Shows the completion percentage of each language against the strings in the current app version.",
                "Opens the translation workspace where contributors fill in missing strings."
            ),
            FeatureInfoSections.whatYoullSee(
                "A Language picker sheet listing English and installed languages with their percentages.",
                "An entry point to the translation workspace where missing strings and new languages are handled.",
                "A note about how much of the interface is already translated."
            ),
            FeatureInfoSections.tips(
                "A language below 100% after an app update simply needs the new strings filled in; existing translations are kept.",
                "Translations are stored on this device only, so back them up before reinstalling the app."
            )
        )
    )

    private val translationLanguages = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.translations),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.yourContributedLanguagesTheir),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Lists every language stored on this device with its completion percentage for the current string catalog.",
                "Requires the language details (name, locale, translator) before strings can be edited.",
                "Provides restore, export, compile, and delete actions per language."
            ),
            FeatureInfoSections.whatYoullSee(
                "Cards with a wavy progress bar, translated/total counts, and the translator name.",
                "An Add a language sheet where installed languages resume from their percentage and new ones start at 0%.",
                "A menu with Edit details, Restore from file, Export JSON, Compile submission TXT, and Delete."
            ),
            FeatureInfoSections.tips(
                "Compile the submission TXT once a language hits 100% and attach it to a Zenith issue.",
                "Export JSON is the editable source; the bundle file backs up every language at once."
            )
        )
    )

    private val translationStrings = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.strings),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.everyStringOfOne),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Shows the catalog total, translated count, and percentage for the selected language.",
                "Groups strings into collapsible cards per screen, with a wavy progress ring per group.",
                "Filters by missing, translated, or invalid placeholders and searches keys, English, or translations."
            ),
            FeatureInfoSections.whatYoullSee(
                "A circular wavy overall progress with the language name and counts.",
                "Screen groups with icons that expand to rounded rows; tapping a row opens the editor sheet.",
                "Zen mode and Fill next empty shortcuts for working through the remaining strings."
            ),
            FeatureInfoSections.tips(
                "Zen mode serves random unfinished strings and moves to the next one after each save.",
                "Opening a language from the picker jumps straight to the first screen that still needs work."
            )
        )
    )

    private val appCategories = FeatureInfo(
        title = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.appCategories),
        summary = com.etrisad.zenith.i18n.AppStringsHolder.current.t(com.etrisad.zenith.i18n.StringKey.General.organizeYourInstalledApps),
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Categorizes apps and websites into built-in categories (Social, Productivity, Games, Entertainment, etc.) or custom user categories.",
                "Tracks categorized vs uncategorized completion percentage with a wavy progress indicator and app/website counters.",
                "Provides category filters and bulk or individual categorization options."
            ),
            FeatureInfoSections.whatYoullSee(
                "A circular wavy progress header showing your total categorization percentage and mini pills for apps, websites, and custom categories.",
                "A search bar to quickly find apps and websites.",
                "Grouped lists of your custom categories, websites, and installed apps with their assigned category chips and suggested badges."
            ),
            FeatureInfoSections.tips(
                "Tap any app or website row to open the category picker and assign it to a new category.",
                "Create custom categories using the Floating Action Button (FAB) at the bottom right.",
                "Suggested categories are automatically detected to help you categorize common apps instantly."
            )
        )
    )
}
