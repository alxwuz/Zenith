package com.etrisad.zenith.ui.components

import com.etrisad.zenith.ui.navigation.Screen

object FeatureInfoRegistry {

    fun infoFor(route: String?, category: String? = null): FeatureInfo? = when {
        route == Screen.Home.route -> home
        route == Screen.Focus.route -> focus
        route == Screen.Settings.route -> settings
        route?.startsWith("usage_stats") == true -> usageStats
        route?.startsWith("bedtime") == true -> bedtime
        route?.startsWith("grace_period") == true -> gracePeriod
        route?.startsWith("reels_shield") == true -> reelsShield
        route?.startsWith("app_categories") == true -> appCategories
        route?.startsWith("app_detail") == true -> appDetail
        route?.startsWith("lockdown") == true -> lockdown
        route?.startsWith("tamper_protection") == true -> tamperProtection
        route?.startsWith("pomodoro") == true -> pomodoro
        route?.startsWith("pause_point?") == true || route == "pause_point" -> pausePoint
        route?.startsWith("pause_point_type") == true -> pausePointType
        route?.startsWith("overlay_appearance") == true -> overlayAppearance
        route?.startsWith("gs_flex_customizer") == true -> gsFlexCustomizer
        route?.startsWith("settings_category") == true -> when (category?.lowercase()) {
            "features" -> featuresCategory
            "appearance" -> appearanceCategory
            "performance" -> performanceCategory
            "privacy" -> privacyCategory
            "data management" -> dataManagementCategory
            else -> null
        }
        else -> null
    }

    private val home = FeatureInfo(
        title = "Home",
        summary = "Your daily dashboard for screen time, streaks, and quick access to everything Zenith offers.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Shows today's screen time against your daily target with a live progress bar and current streak.",
                "Compares today with yesterday and highlights your weekly trend.",
                "Surfaces your active Goals and Shields so you always know what is protecting your attention."
            ),
            FeatureInfoSections.whatYoullSee(
                "Animated usage dashboard with a wavy progress bar, streak flame badge, and Yesterday/Trend cards.",
                "Usage history calendar (tap a bar to inspect a specific day) and an expandable Top Used Apps list.",
                "Quick Actions row (Bedtime, Stats, Pomodoro) and Apps/Websites tabs with active Goals & Shields."
            ),
            FeatureInfoSections.tips(
                "Tap the dashboard to change your daily target, presets like 2h/4h/6h are available.",
                "Pull down anywhere to refresh your stats.",
                "New installs need about 3 days of data before history and trends become reliable."
            )
        )
    )

    private val focus = FeatureInfo(
        title = "Focus",
        summary = "The central hub for building distraction controls: app & website Shields, usage Goals, and blocking Schedules.",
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
        title = "Settings",
        summary = "Global preferences and the entry point to every category of Zenith's configuration.",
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

    private val usageStats = FeatureInfo(
        title = "Usage Stats",
        summary = "Deep-dive analytics of your screen time by day, hour, app, website, and focus category, plus personal insights.",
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
        title = "Bedtime",
        summary = "A nightly mode that keeps you off distracting apps during sleep hours, gamified with streaks.",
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

    private val gracePeriod = FeatureInfo(
        title = "Grace Period",
        summary = "A scheduled daily window (up to 2 hours) in which every Zenith restriction is lifted, making blocking sustainable instead of absolute.",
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

    private val reelsShield = FeatureInfo(
        title = "Reels Shield",
        summary = "One shared daily limit for short videos, optional per-app limits, and an automatic back-press when a limit is reached. Apps are categorized as fully supported, partial support, or untested based on detection accuracy.",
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
        title = "App Detail",
        summary = "Everything about a single app: its usage, streak, limits, and the shield or goal attached to it.",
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
        title = "Lockdown",
        summary = "Schedule hours during which Focus-screen editing is completely blocked, protecting your controls from your future self.",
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
        title = "Tamper Protection",
        summary = "Anti-uninstall: Zenith becomes a device administrator, so Android asks for an extra step before it can be uninstalled.",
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
        title = "Pomodoro",
        summary = "A focus timer that breaks work into sessions separated by short breaks, with optional app lockdown and XP rewards.",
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
        title = "Pause Point",
        summary = "Requires completing a small task before a block overlay lets you through, a speed bump against mindless unblocking.",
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

    private val pausePointType = FeatureInfo(
        title = "Pause Point Task",
        summary = "Tune exactly how each Pause Point task behaves so the difficulty matches your intent.",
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
        title = "Overlay Appearance",
        summary = "Customize how blocking and interception overlays look, with a live preview of the real thing.",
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
        title = "GS Flex Designer",
        summary = "Live-tune Zenith's variable Google Sans Flex typography, style by style.",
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
        title = "Features",
        summary = "Toggle Zenith's behavioral modules: interface overlays, notifications, entry control, triggers, and tracking.",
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
        title = "Appearance",
        summary = "Make Zenith yours: theme, fonts, dynamic color, expressive colors, and navigation layout.",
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
        title = "Performance",
        summary = "Balance responsiveness vs battery: preset profiles, overnight monitoring pauses, and detection tuning.",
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
        title = "Privacy & Data",
        summary = "Decide what Zenith may observe, store, and include in backups, with sensitive apps excluded before processing.",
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
        title = "Data Management",
        summary = "Back up and restore your entire Zenith setup so nothing is lost between devices or reinstalls.",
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

    private val appCategories = FeatureInfo(
        title = "App Categories",
        summary = "Organize your installed apps and websites into functional categories for clearer insights and streamlined blocking.",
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
