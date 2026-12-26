<p align="center">
  <img src="fastlane/metadata/android/en-US/images/icon.png" width="128" height="128">
</p>

<h1 align="center">Zenith - A Material Design 3 Expressive Digital Wellbeing App</h1>

<p align="center">
  <a href="docs/zenith.mp4"><img src="docs/zenith.webp" alt="Zenith in 23 seconds: a closed app floats on the sea until its time comes back" width="100%"></a>
</p>

<p align="center"><a href="docs/zenith.mp4">Watch it with sound</a></p>

<p align="center">
  <img src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Android/android2.svg">&nbsp;&nbsp;
  <img src="https://ziadoua.github.io/m3-Markdown-Badges/badges/AndroidStudio/androidstudio2.svg">&nbsp;&nbsp;
  <img src="https://ziadoua.github.io/m3-Markdown-Badges/badges/Kotlin/kotlin2.svg">&nbsp;&nbsp;
  <img src="https://ziadoua.github.io/m3-Markdown-Badges/badges/LicenceGPLv3/licencegplv32.svg">
</p>

<p align="center">
  <strong>Zenith</strong> is a smart digital wellbeing assistant for Android, built with <strong>Material Design 3 Expressive</strong>. It uses proactive interventions and real-time monitoring to help you break addictive scrolling habits through a fluid, motion-rich experience.
</p>

<p align="center">
  <a href="https://github.com/alxwuz/Zenith/releases">
    <img src="https://img.shields.io/github/v/release/alxwuz/Zenith?label=Download%20Zenith&style=for-the-badge&color=141414&logo=android&logoColor=white">
  </a>
</p>

<p align="center">Forked by <a href="https://github.com/alxwuz">alxwuz</a>. Based on <a href="https://github.com/1372Slash/Zenith">Zenith by 1372Slash</a>.</p>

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
      <td width="32%" style="border: none; padding: 2px;"><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/6.png"></td>
    </tr>
  </table>
</div>

## Key Features

- **Limits**: A daily or weekly time for each app, how often it may be opened, and a few emergency uses.
- **Shared limits**: One time a day for several apps together, like all social apps.
- **A pause before opening**: 5 seconds of waiting, and 10 when you open the app again soon after.
- **Bedtime Mode**: Automate your digital detox with customizable schedules, Wind Down notifications, and automatic Do Not Disturb.
- **Focus Sessions / Smart Schedules**: Time-based app blocking with BLOCK and ALLOW modes, plus notification interception (BLOCK schedules).
- **Pomodoro**: Focus/break cycles with presets, pause/resume, session history and stats.
- **Lockdown**: Restrict adding/editing/deleting shields and schedules during set hours and days.
- **Always-on screen**: Your day or your Pomodoro on a black screen while the phone is locked.
- **Media pause**: The app behind a block screen goes silent and pauses.
- **Heatmap & History**: Long-term weekly/monthly/yearly summaries, per-app breakdown, week detail with delta, unlimited swipe-back history.
- **Blocked Apps List**: Switch from "block everything but these" to "block only these".
- **Widgets**: Total screen time, time left until your daily target, and phone-free time on your home screen.
- **Weekly Insight**: A weekly notification that compares your focus trends.
- **Backup & Restore**: Securely save your settings and schedules with automated periodic backups or manual exports.
- **Its own look**: A sun that sinks into the sea as you use your phone, a bar for the time every app has left, frosted glass, light and dark, and your phone's own font.

## Privacy

Zenith has no analytics, advertising, crash-reporting, or telemetry SDKs. The Store variant has no `INTERNET` permission at all, so it cannot make network requests. The Full variant only uses the network for the optional GitHub update check and for opening links in your browser.

## Installation Guide

1. Clone this repository.
2. Open it in Android Studio Ladybug (2024.2.1) or a newer version.
3. Ensure Android SDK 33+ is installed.
4. Build and run on a physical device (recommended for proper permission handling).
5. Pick a flavor: `fullRelease` (`Zenith-full-<version>.apk`) or `storeRelease` (`Zenith-store-<version>.apk`).

## Download Variants: Full vs Store

Same app ID (`com.etrisad.zenith`), same features. Only distribution and update flow differ.

| | Full | Store |
| --- | --- | --- |
| File | `Zenith-full-<version>.apk` | `Zenith-store-<version>.apk` |
| Get it at | GitHub Releases | Build it yourself |
| `INTERNET` permission | Yes (`app/src/main/AndroidManifest.xml`) | Removed (`app/src/store/AndroidManifest.xml` uses `tools:node="remove"`) |
| `BuildConfig.SHOW_UPDATES` | `true` (`app/build.gradle.kts`) | `false` |
| In-app update check (GitHub API via `GitHubUpdateManager`) | Yes: Settings > About > Check for Update, Check update on start, Update Notes, update banner/onboarding | No: all of those are hidden, update via the store instead |
| External links (View Repository, GitHub profile) | Yes | Yes (opened via browser intent, no `INTERNET` needed) |

In short: use Full if you download from GitHub and want self-update; use Store if you want a fully offline build.

## Required Permissions

To help you stay focused and break mindless habits, Zenith needs a few permissions.

### Required
Without these, Zenith won't be able to track your usage or help you stay mindful.

1. **Usage Stats (`PACKAGE_USAGE_STATS`)**: This lets Zenith see how much time you spend in your apps so it can help you stick to your limits.
2. **System Overlay (`SYSTEM_ALERT_WINDOW`)**: This allows Zenith to show a "Shield" over other apps when you've reached your limit or need a mindful pause.
   - **Note for Android Go users**: Some Android Go devices do not allow granting this permission through settings. Grant it from Settings > Apps > Zenith > Display over other apps (`Settings.ACTION_MANAGE_OVERLAY_PERMISSION`).
3. **App List (`QUERY_ALL_PACKAGES`)**: Zenith needs this to show you a list of your apps so you can choose which ones you want to track or block.
4. **Notifications (`POST_NOTIFICATIONS`)**: Used to keep you updated on your focus progress throughout the day.
5. **Do Not Disturb (`ACCESS_NOTIFICATION_POLICY`)**: This allows Bedtime Mode to automatically silence your phone so you can get a better night's sleep.
6. **Foreground Service (`FOREGROUND_SERVICE`)**: Required for the AppUsageMonitorService that continuously tracks your app usage.
7. **Boot Completed (`RECEIVE_BOOT_COMPLETED`)**: Restarts Zenith's monitoring services after your device reboots.

### Optional
These are optional, but they make Zenith much more reliable and powerful.

8. **Accessibility Service (`BIND_ACCESSIBILITY_SERVICE`)**: An optional service that helps Zenith catch when you open a restricted app instantly, making your "Shields" feel much more responsive.
9. **Notification Intercept (`BIND_NOTIFICATION_LISTENER_SERVICE`)**: This lets Zenith hide distracting notifications during your scheduled Focus sessions or Bedtime.
10. **Battery Optimization**: This tells Android not to close Zenith in the background, ensuring your focus time is always tracked accurately.
11. **Precise Timing (`SCHEDULE_EXACT_ALARM`)**: Makes sure your daily resets, bedtime schedules, and reminders happen exactly when they're supposed to.
12. **Storage Access (`READ_EXTERNAL_STORAGE`)**: Only used if you want to use the Backup & Restore feature to save or load your settings.
13. **Internet Access (`INTERNET`)**: Full variant only. Used to check for app updates via GitHub API and to let you visit our GitHub page from the settings. The Store variant (`Zenith-store-*.apk`) removes this permission and hides the in-app update UI — updates come from the store instead.

## Contributing

Contributions of all kinds are welcome, whether you report bugs, suggest ideas, or submit code!

### Bug Reports & Feature Requests

- Found a bug? Open an issue on [GitHub Issues](https://github.com/alxwuz/Zenith/issues) with your Android version, device model, and steps to reproduce.
- Have an idea for a new feature or UX improvement? Check existing issues first, then open a feature request describing your use case.

### Code Contributions

1. Fork the repository and create a new branch from `master`.
2. Keep changes focused and consistent with Zenith's Material Design 3 Expressive UI and existing code style.
3. Put user-facing strings in `app/src/main/res/values/strings.xml`.
4. Test your changes on a device/emulator and open a Pull Request.

### Other Ways to Help

- Star this repository and share Zenith with others who might find it useful.
- Help answer questions or verify bug reports in [GitHub Issues](https://github.com/alxwuz/Zenith/issues).

## Special Thanks

- **[Zenith by 1372Slash](https://github.com/1372Slash/Zenith)** - The original app this fork is built on.
- **[Tomato](https://github.com/nsh07/Tomato)** - Interface and promotional material inspiration.
- **[Curbox](https://github.com/curbox-app/curbox-android)** - Short-video detection scripts, accessibility-node counting, and website keyword matching adapted from Curbox. Credit to the Curbox contributors.
- **[Mochy Music](https://github.com/realidkroo/Mochy-Music)** - Inspiration for the Recap feature, including several recap screens, animations, and the export method.

## License

This project is created for learning and self-development purposes.
[GNU GPL v3.0](LICENSE)

