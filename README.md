<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="128" height="128">
</p>

<h1 align="center">Zenith (alxwuz fork)</h1>

<p align="center">
  A calmer, bug-fixed fork of <a href="https://github.com/1372Slash/Zenith">Zenith</a>, the Material 3 digital wellbeing app by <a href="https://github.com/1372Slash">1372Slash</a>.
</p>

<p align="center">
  <img src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Android/android2.svg">&nbsp;&nbsp;
  <img src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Kotlin/kotlin2.svg">&nbsp;&nbsp;
  <img src="https://ziadoua.github.io/m3-Markdown-Badges/badges/LicenceGPLv3/licencegplv32.svg">
</p>

<p align="center">
  <a href="https://github.com/alxwuz/Zenith/releases">
    <img src="https://img.shields.io/github/v/release/alxwuz/Zenith?label=Download&style=for-the-badge&color=6750A4&logo=android&logoColor=white">
  </a>
</p>

## What this fork changes

- **Bug fixes from upstream's issue tracker:**
  - Limits can no longer be bypassed by reopening the app or swiping to recents ([#111](https://github.com/1372Slash/Zenith/issues/111)).
  - Fixes for widgets ([#113](https://github.com/1372Slash/Zenith/issues/113)), the eye-care break and streaks ([#119](https://github.com/1372Slash/Zenith/issues/119)), the website limit ([#121](https://github.com/1372Slash/Zenith/issues/121)), the bedtime switch ([#124](https://github.com/1372Slash/Zenith/issues/124)), battery drain ([#126](https://github.com/1372Slash/Zenith/issues/126)), the grace period ([#127](https://github.com/1372Slash/Zenith/issues/127)) and group schedules ([#128](https://github.com/1372Slash/Zenith/issues/128)).
  - Screen time no longer goes wrong the next day or counts lock-screen time ([#6](https://github.com/1372Slash/Zenith/issues/6), [#50](https://github.com/1372Slash/Zenith/issues/50), [#123](https://github.com/1372Slash/Zenith/issues/123)).
- **No gamification:** achievements, badges, XP, levels and the guided tour are removed. Your existing data and backups still work.
- **Harder Lockdown:** during its hours Lockdown can no longer be switched off, and a backup can no longer be restored to undo it.
- **No alarm clock:** the alarm feature is removed; use your phone's clock app. Alarms set in older versions stop ringing after you update.
- **Flatter design:** outlined tiles, plain icons and serif headings, with the original colours and Material You.
- **No raw text keys:** strings that showed up as code (e.g. `permission.grant`) are fixed, and a test keeps them that way.
- **Own releases:** APKs are signed with this fork's key, and the in-app update check follows this repo.

## Install

Download the latest APK from [Releases](https://github.com/alxwuz/Zenith/releases).

| | `Zenith-<version>.apk` (Full) | `Zenith-store-<version>.apk` (Store) |
| --- | --- | --- |
| In-app update check | Yes, from this repo | No |
| `INTERNET` permission | Yes | No (website icons won't load) |

**Coming from the official Zenith?** The signing keys differ, so the fork can't install over it:
1. In the official app, go to **Data Management** and make a **Manual Backup** to a file.
2. Turn off **Tamper Protection** if it's on.
3. Uninstall the official app, install the fork, then restore your backup.

Signing certificate SHA-256: `b8:5b:40:5c:24:30:32:bc:9f:01:29:46:5f:e9:b2:3f:9a:4f:45:9a:52:be:a8:55:98:83:a4:db:73:76:4d:ed`

## Screenshots

<div align="center">
  <table border="0" cellpadding="0" cellspacing="2" style="border-collapse: collapse;">
    <tr style="border: none;">
      <td width="32%" style="border: none; padding: 2px;"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png"></td>
      <td width="32%" style="border: none; padding: 2px;"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png"></td>
      <td width="32%" style="border: none; padding: 2px;"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png"></td>
    </tr>
    <tr style="border: none;">
      <td width="32%" style="border: none; padding: 2px;"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png"></td>
      <td width="32%" style="border: none; padding: 2px;"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5.png"></td>
    </tr>
  </table>
</div>

## Key Features

- **Shield Mode**: Protect specific apps with mindful pauses, usage frequency limits, and emergency use quotas.
- **Goal Pursuit**: Set and achieve target usage times for productive applications with full-screen lock overlays.
- **Delay App**: Configurable delay timer before reopening protected apps to break automatic habits.
- **Mindful Gateway**: Proactively interrupt all non-whitelisted apps with a mindful pause to prevent mindless scrolling.
- **Bedtime Mode**: Automate your digital detox with customizable schedules, Wind Down notifications, and automatic Do Not Disturb.
- **Focus Sessions / Smart Schedules**: Time-based app blocking with BLOCK and ALLOW modes, plus notification interception (BLOCK schedules).
- **Pomodoro**: Focus/break cycles with presets, pause/resume, session history and stats.
- **Lockdown**: Restrict adding/editing/deleting shields, goals and schedules during set hours and days.
- **Pause Point**: Mindful tasks before opening apps — waiting, breathing, walk, QR/NFC scan, number slide, switch, math, counting, typing, goal-app choice.
- **Heatmap & History**: Long-term weekly/monthly/yearly summaries, per-app breakdown, week detail with delta, unlimited swipe-back history.
- **Website Tracking & Shielding**: Track time spent on specific websites and apply shields to domains across 12+ browsers.
- **Eye Care**: 20-20-20 rule reminders with configurable work/rest durations.
- **Grace Period**: Time windows where all apps become unblocked.
- **Incentive Lock**: Progressively unlock shields as you complete goals through five tiers.
- **Session HUD**: A floating, customizable overlay (size & opacity) that shows remaining time for active sessions.
- **Early Kick**: Optional reminders or early ejection to help you transition out of apps before your limit expires.
- **Interactive Widgets**: Keep track of your app streaks and daily focus progress with Material 3 Expressive home screen widgets.
- **Streak System**: Track global, per-app, per-website, and bedtime streaks with recovery mechanisms.
- **Notification Insights**: Daily focus recaps, weekly trend comparisons, and milestone celebrations.
- **Backup & Restore**: Securely save your settings and schedules with automated periodic backups or manual exports.
- **Calm Design**: Material 3 with flat, outlined surfaces, serif headings, adaptive typography (GSFlex) and Material You colours.

## Privacy

Zenith has no analytics, advertising, crash-reporting, or telemetry SDKs. Website icons are loaded directly from the site you added. no third-party favicon service is used. The Store variant has no `INTERNET` permission at all, so it cannot make network requests. The Full variant only uses the network for the optional GitHub update check and for opening links in your browser.

## Building

1. Clone this repository and open it in a recent Android Studio.
2. Install Android SDK 36.
3. Build a flavor: `./gradlew assembleFullRelease` or `./gradlew assembleStoreRelease`. Build one at a time on low-memory machines.
4. Run the unit tests with `./gradlew testFullDebugUnitTest`.

### Releasing

Releases are automatic ([`ci.yml`](.github/workflows/ci.yml), [`release.yml`](.github/workflows/release.yml)):

1. Open a pull request. The unit tests and an emulator smoke test (opens the app, walks the main tabs, fails on crashes or raw text keys) run, and if they pass, the PR merges itself. Screenshots from the emulator are attached to the run as `app-screens`.
2. The merge publishes a signed release with both APKs.
   - **Version:** the patch number bumps automatically (1.7.2 → 1.7.3). To jump further, raise `appVersionName` in `app/build.gradle.kts`.
   - **Version code:** derived from the name (`major*10000 + minor*100 + patch`).
3. Release notes come from `release-notes/<version>.md` if present. Otherwise they're written from the merged pull requests. Either way the app shows them once after updating ("What's new").

Signing needs two repository secrets: `SIGNING_KEYSTORE_BASE64` (the keystore, base64-encoded) and `SIGNING_KEYSTORE_PASSWORD`.

## Required Permissions

To help you stay focused and break mindless habits, Zenith needs a few permissions.

### Required
Without these, Zenith won't be able to track your usage or help you stay mindful.

1. **Usage Stats (`PACKAGE_USAGE_STATS`)**: This lets Zenith see how much time you spend in your apps so it can help you stick to your limits.
2. **System Overlay (`SYSTEM_ALERT_WINDOW`)**: This allows Zenith to show a "Shield" or a timer over other apps when you've reached your limit or need a mindful pause.
   - **Note for Android Go users**: Some Android Go devices do not allow granting this permission through settings. Grant it from Settings > Apps > Zenith > Display over other apps (`Settings.ACTION_MANAGE_OVERLAY_PERMISSION`).
3. **App List (`QUERY_ALL_PACKAGES`)**: Zenith needs this to show you a list of your apps so you can choose which ones you want to track or block.
4. **Notifications (`POST_NOTIFICATIONS`)**: Used to send you goal reminders and keep you updated on your focus progress throughout the day.
5. **Do Not Disturb (`ACCESS_NOTIFICATION_POLICY`)**: This allows Bedtime Mode to automatically silence your phone so you can get a better night's sleep.
6. **Foreground Service (`FOREGROUND_SERVICE`)**: Required for the AppUsageMonitorService that continuously tracks your app usage.
7. **Full Screen Intent (`USE_FULL_SCREEN_INTENT`)**: Allows Zenith to show full-screen goal reminders over the lock screen.
8. **Wake Lock (`WAKE_LOCK`)**: Lets scheduled background work (daily resets, usage sync) finish while the screen is off.
9. **Boot Completed (`RECEIVE_BOOT_COMPLETED`)**: Restarts Zenith's monitoring services and re-schedules daily resets after your device reboots.

### Optional
These are optional, but they make Zenith much more reliable and powerful.

10. **Accessibility Service (`BIND_ACCESSIBILITY_SERVICE`)**: An optional service that helps Zenith catch when you open a restricted app instantly, making your "Shields" feel much more responsive.
11. **Notification Intercept (`BIND_NOTIFICATION_LISTENER_SERVICE`)**: This lets Zenith hide distracting notifications during your scheduled Focus sessions or Bedtime.
12. **Battery Optimization**: This tells Android not to close Zenith in the background, ensuring your focus time is always tracked accurately.
13. **Precise Timing (`SCHEDULE_EXACT_ALARM`)**: Makes sure your daily resets, bedtime schedules, and reminders happen exactly when they're supposed to.
14. **Storage Access (`READ_EXTERNAL_STORAGE`)**: Only used if you want to use the Backup & Restore feature to save or load your settings.
15. **Internet Access (`INTERNET`)**: Full variant only. Used to check this fork's GitHub releases for updates and to open links from the settings. Website icons are fetched directly from the website itself; Zenith does not use a third-party favicon service. The Store variant (`Zenith-store-*.apk`) removes this permission and hides the in-app update UI.
16. **Calendar Access (`READ_CALENDAR`)**: Enables the "Show Current Event" feature, which displays your current calendar event (title, description, and progress) during the app-opening delay in the intercept overlay.
17. **Camera (`CAMERA`)**: Only needed if you use QR Scan tasks in Pause Point, so you can scan one of your saved QR codes to continue. You can grant it from Settings > Features > Pause Point > QR Scan, or from the permission sheet under Optional Service.
18. **NFC (`NFC`)**: Only needed if you use NFC Scan tasks in Pause Point, so you can tap one of your registered NFC tags to continue. Turn on NFC in Android Settings, register tags from Settings > Features > Pause Point > NFC Scan, or check status from the permission sheet under Optional Service.

## Credits

- **[alxwuz](https://github.com/alxwuz)**: maintainer of this fork.
- **[1372Slash](https://github.com/1372Slash)**: original author of [Zenith](https://github.com/1372Slash/Zenith). If you like the app, consider [supporting them on Ko-fi](https://ko-fi.com/1372slash).
- **Claude (Anthropic)**: development assistant for the fork's fixes and redesign.
- **[Tomato](https://github.com/nsh07/Tomato)**: interface and promotional material inspiration (upstream).
- **[Curbox](https://github.com/curbox-app/curbox-android)**: short-video detection scripts, accessibility-node counting and website keyword matching adapted from Curbox (upstream).

## License

Licensed under the [GNU GPL v3.0](LICENSE), like the original Zenith. Original work © 1372Slash; fork changes © alxwuz.

### Bundled font licenses

- **Nunito** is licensed under the SIL Open Font License 1.1. See [licenses/Nunito-OFL.txt](licenses/Nunito-OFL.txt).
- **Google Sans Flex** is licensed under the SIL Open Font License 1.1. See [licenses/GoogleSansFlex-OFL.txt](licenses/GoogleSansFlex-OFL.txt).
