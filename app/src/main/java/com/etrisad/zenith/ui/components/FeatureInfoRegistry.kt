package com.etrisad.zenith.ui.components

import com.etrisad.zenith.ui.navigation.Screen

object FeatureInfoRegistry {

    fun infoFor(route: String?, category: String? = null): FeatureInfo? = when {
        route == Screen.Home.route -> home
        route == Screen.Focus.route -> focus
        route == Screen.Settings.route -> settings
        route?.startsWith("usage_stats") == true -> usageStats
        route?.startsWith("bedtime") == true -> bedtime
        route?.startsWith("app_categories") == true -> appCategories
        route?.startsWith("app_detail") == true -> appDetail
        route?.startsWith("lockdown") == true -> lockdown
        route?.startsWith("tamper_protection") == true -> tamperProtection
        route?.startsWith("pomodoro") == true -> pomodoro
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
        summary = "Your phone day as the path of the sun.",
        sections = listOf(
            FeatureInfoSections.whatYoullSee(
                "The sun stands at the time it is now. Every blue ray is one hour, and a longer ray means more phone time.",
                "Your total for today, compared with yesterday at the same time.",
                "The limits that run out first, and the apps you used most."
            ),
            FeatureInfoSections.tips(
                "Tap the line below the sun to set a daily target.",
                "Pull down to refresh.",
                "After installing, Zenith needs about 3 days before the comparisons are useful."
            )
        )
    )

    private val focus = FeatureInfo(
        title = "Focus",
        summary = "Everything that closes apps for you.",
        sections = listOf(
            FeatureInfoSections.whatYoullSee(
                "Limits: how much time each app has left. The bar shows what is used.",
                "Schedules: the bar is the whole day, blue is when apps are closed, and the yellow line is now.",
                "Pomodoro, Bedtime and Stats at the top."
            ),
            FeatureInfoSections.tips(
                "Tap a limit for its details. Swipe left to change it, or right to delete it.",
                "Tap a schedule to change it.",
                "Long-press to pick several, then pause or delete them together."
            )
        )
    )

    private val settings = FeatureInfo(
        title = "Settings",
        summary = "Global preferences and the entry point to every category of Zenith's configuration.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Controls global behavior: screen-time target, emergency recharge, delay-app duration, day start time, and permissions.",
                "Routes into categorized settings: Features, Appearance, Performance, Privacy, and Data Management.",
                "Handles app updates and changelog access."
            ),
            FeatureInfoSections.whatYoullSee(
                "A featured carousel surfacing updates and shortcuts.",
                "General settings blocks plus one card per category.",
                "An About section with update options."
            ),
            FeatureInfoSections.tips(
                "Updates are checked automatically on open if enabled; otherwise use the manual check button.",
                "Bypass Restrictions and Private & Hidden Apps are managed via sheets inside General Settings."
            )
        )
    )

    private val usageStats = FeatureInfo(
        title = "Usage Stats",
        summary = "Deep-dive analytics of your screen time by day, hour, app, and focus category, plus personal insights.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Breaks usage down into Limit / Other categories and shows where your hours actually go.",
                "Detects patterns like peak hours, sessions, and a time profile (e.g. Night Owl)."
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
        summary = "A nightly mode that keeps you off distracting apps during sleep hours.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Blocks non-allowed apps during your bedtime window.",
                "Optional companions: wind-down notification before bed, Do Not Disturb, and pre-bed restrictions."
            ),
            FeatureInfoSections.whatYoullSee(
                "A large breathing countdown ring showing when bedtime ends or starts, plus weekday picker.",
                "A Bedtime Activity hourly chart, and History/Efficiency cards.",
                "Settings cards for allowed apps, wind-down notification, DND, and restrictions."
            ),
            FeatureInfoSections.tips(
                "Turning bedtime OFF mid-window intentionally requires the hardest confirmation (10 levers in 10 seconds).",
                "Add trusted apps (e.g. music, phone) to Allowed Apps so they skip the bedtime block, their Limits still apply.",
                "Tap an activity bar to see exactly which apps were used at that hour."
            )
        )
    )

    private val appDetail = FeatureInfo(
        title = "App Detail",
        summary = "Everything about a single app: its usage, limits, and the limit attached to it.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Shows today's usage against this app's limit, yesterday comparison, and trend.",
                "Lets you manage the app's Limit directly, including pausing it temporarily."
            ),
            FeatureInfoSections.whatYoullSee(
                "Header with the app icon (dimmed when blocked) and LIMIT chip.",
                "'Today's Usage' hero card, Yesterday/Trend stat cards, a 21-day history chart, and an hourly chart.",
                "Battery usage, Peak Usage Hour, and Pause/Delete actions when a focus is active."
            ),
            FeatureInfoSections.tips(
                "Use the pencil icon in the top bar to open this app's limit settings sheet.",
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
                "During lockdown hours you cannot add, edit, or delete limits or schedules.",
                "Disabling lockdown mid-session deliberately requires the hardest confirmation."
            ),
            FeatureInfoSections.whatYoullSee(
                "A toggle card and a large countdown ring ('Lockdown starts in…' / red 'ends in…' while active).",
                "Start/end time pickers, weekday selector, and a Disable Lockdown button."
            ),
            FeatureInfoSections.tips(
                "Set lockdown for your most impulsive hours (e.g. late night).",
                "Turning it on is easy on purpose; disabling takes 10 levers within 10 seconds, and time/days cannot be changed while active."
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
        summary = "A focus timer that breaks work into sessions separated by short breaks, with optional app lockdown.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Runs repeating focus/break cycles with configurable lengths, session counts, and long-break cadence.",
                "Optionally blocks distracting apps for the whole session, enforced behind a puzzle.",
                "Relaxed Mode skips Pomodoro blocking so only your regular Zenith limits apply.",
            ),
            FeatureInfoSections.whatYoullSee(
                "A big wavy circular countdown that changes color between session, break, and paused states.",
                "Configuration cards for durations, sessions, App Protection toggles, and the Allowed Apps picker.",
                "Named presets you can save, load, and delete (e.g. 'Work', 'Study')."
            ),
            FeatureInfoSections.tips(
                "Emptying the allowed-apps selection means every non-system app is blocked during sessions.",
                "Ending a session early requires the 10-lever confirmation, commit before you start.",
                "Pause keeps app blocking on but lets notifications through; break has a 30 min cooldown.",
                "Turn on Relaxed Mode when you only want the timer, not an extra app lockdown."
            )
        )
    )

    private val featuresCategory = FeatureInfo(
        title = "Features",
        summary = "Toggle Zenith's behavioral modules: interface overlays, notifications, entry control, triggers, and tracking.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Interface Overlays: total usage pill and usage glimpse.",
                "Entry Control: Pomodoro and Lockdown.",
                "Triggers: pause media on overlay, battery reset tracking."
            ),
            FeatureInfoSections.whatYoullSee(
                "Grouped sections of switches and sub-settings, with links to Pomodoro and Lockdown."
            ),
                    )
    )

    private val appearanceCategory = FeatureInfo(
        title = "Appearance",
        summary = "Make Zenith yours: theme, dynamic color, expressive colors, and navigation layout.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Chooses light/dark theme, Dynamic Color on Android 12+, and the expressive color set.",
                "Layout options such as the floating tab bar and overlay appearance live here too."
            ),
            FeatureInfoSections.whatYoullSee(
                "A theme selector, toggles for Dynamic Color and Expressive Colors, and layout switches."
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
                "Limited Accessibility Mode restricts the service to app-switch events only, without reading any screen content.",
                "Notification privacy controls exempt apps from interception and can avoid storing message titles/body text."
            ),
            FeatureInfoSections.whatYoullSee(
                "A unified Private & Hidden Apps picker with Private and Hidden tabs, both available from General Settings and Privacy.",
                "An Accessibility Mode toggle, Notification Interception controls, excluded notification apps, and a content-storage toggle.",
                "A notification privacy explainer plus a cloud/local backup summary."
            ),
            FeatureInfoSections.tips(
                "Prefer Private for banking, authenticator, health, or messaging apps; use Hidden when you only want to hide screen time without disabling monitoring.",
                "Bypass Restrictions only skip schedules and limits; those apps are still tracked. Use Private & Hidden Apps when you want an app ignored or hidden from stats.",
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
        summary = "Organize your installed apps into functional categories for clearer insights and streamlined blocking.",
        sections = listOf(
            FeatureInfoSections.whatItDoes(
                "Categorizes apps into built-in categories (Social, Productivity, Games, Entertainment, etc.) or custom user categories.",
                "Tracks categorized vs uncategorized completion percentage with a wavy progress indicator and app counters.",
                "Provides category filters and bulk or individual categorization options."
            ),
            FeatureInfoSections.whatYoullSee(
                "A circular wavy progress header showing your total categorization percentage and mini pills for apps and custom categories.",
                "A search bar to quickly find apps.",
                "Grouped lists of your custom categories and installed apps with their assigned category chips and suggested badges."
            ),
            FeatureInfoSections.tips(
                "Tap any app row to open the category picker and assign it to a new category.",
                "Create custom categories using the Floating Action Button (FAB) at the bottom right.",
                "Suggested categories are automatically detected to help you categorize common apps instantly."
            )
        )
    )
}
