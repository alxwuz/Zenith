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
  <strong>Zenith</strong> shows how much you use your phone and closes apps when their time is up. You set the limits. It is free, open source, and has no ads.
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

### Closing apps

- **Limits**: A daily or weekly time for each app, how often it may be opened, and a few emergency uses.
- **Daily target**: One time for your whole phone. If you like, Zenith closes your apps when it is reached.
- **Schedules**: Close the apps you pick at set hours and hold back their notifications, or allow only the apps you pick.
- **Bedtime**: Closes apps at night, with a reminder 30 minutes before and automatic Do Not Disturb.
- **Pomodoro**: Focus and break times with presets, pause, history and stats.
- **Blocking Mode**: Zenith may close all apps except the ones you pick, or only the ones you pick.
- **Media pause**: The app behind a block screen goes silent and pauses.

### Keeping your rules

- **A short wait**: Before a rule gets weaker, you wait a moment. Making it stricter is always quick.
- **Lockdown**: No changes to limits and schedules during the hours and days you set.
- **Tamper Protection**: An extra Android step before Zenith can be uninstalled, with a PIN to turn it off.

### Seeing your time

- **Home**: A sun that sinks into the sea as you use your phone, and a bar for the time every app has left.
- **Stats**: Days, weeks, months and years, a heatmap, and a page for each app and category.
- **Weekly Insight**: A weekly notification that compares your focus trends.
- **Widgets**: Total screen time, time left until your daily target, and phone-free time.
- **Always-on screen**: Your day or your Pomodoro on a black screen while the phone is locked.
- **Backup & Restore**: Save your settings and history by hand or automatically.

## Install

You need Android 11 or newer.

1. Download `Zenith-<version>.apk` from [GitHub Releases](https://github.com/alxwuz/Zenith/releases/latest).
2. Open it on your phone. Android may ask you to allow installs from your browser or file app.
3. Open Zenith and grant the permissions it asks for.

Zenith can check for new versions itself: **Settings > About > Check for Update**.

## Privacy

Zenith has no analytics, advertising, crash-reporting, or telemetry SDKs. Your usage data stays on your phone.

- The app only uses the internet to check GitHub for updates and load the update notes.
- If Android's own cloud backup is on, it can save your Zenith settings. Usage history and notification logs are never included.
- Backup files you make contain your full usage history, so keep them private.
- You can build a Store variant without the `INTERNET` permission. See [Full and Store](#full-and-store).

## Permissions

### Needed

| Permission | What it is for |
| --- | --- |
| **Usage Stats** (`PACKAGE_USAGE_STATS`) | See which app is open, and for how long. |
| **System Overlay** (`SYSTEM_ALERT_WINDOW`) | Show the block screen over other apps. |
| **Notifications** (`POST_NOTIFICATIONS`) | Tell you about your limits, Pomodoro and Bedtime. |

Some Android Go phones have no setting for System Overlay. There you may need a computer with ADB:

```
adb shell appops set com.etrisad.zenith SYSTEM_ALERT_WINDOW allow
```

### Optional

| Permission | What it is for |
| --- | --- |
| **Accessibility Service** | Notice an opened app at once, so the block screen comes faster. |
| **Notification access** | Hold back notifications during a Pomodoro or a schedule. |
| **Do Not Disturb** (`ACCESS_NOTIFICATION_POLICY`) | Let Bedtime silence your phone. |
| **Battery Optimization** | Keep Android from stopping Zenith in the background. |
| **Exact Alarms** (`SCHEDULE_EXACT_ALARM`) | Start a new day on the minute. |
| **Full-screen notifications** (`USE_FULL_SCREEN_INTENT`) | Show the always-on screen while the phone is locked. |
| **Device admin** | Only for Tamper Protection. |

### Granted by Android on install

- `QUERY_ALL_PACKAGES`: show your list of apps.
- `FOREGROUND_SERVICE`: keep tracking while you use other apps.
- `RECEIVE_BOOT_COMPLETED`: start again after a restart.
- `INTERNET`: check for updates. The Store variant does not have it.

## Build It Yourself

You need JDK 21, the Android SDK 36.1, and an Android Studio version that supports Android Gradle Plugin 9.4.

```
git clone https://github.com/alxwuz/Zenith.git
cd Zenith
bash ./gradlew assembleFullDebug
```

The APK is in `app/build/outputs/apk/full/debug/`. A real phone is best for testing the permissions.

Run the unit tests with `bash ./gradlew testFullDebugUnitTest`.

`assembleFullRelease` and `assembleStoreRelease` make release builds. They are not signed, so sign them before you install them.

### Full and Store

Both have the same app ID (`com.etrisad.zenith`) and the same blocking features.

| | Full | Store |
| --- | --- | --- |
| Get it at | GitHub Releases | Build it yourself |
| `INTERNET` permission | Yes | No |
| Update check and update notes in the app | Yes | No |
| Links to GitHub | Yes | Yes, they open in your browser |

## Contributing

Contributions of all kinds are welcome, whether you report bugs, suggest ideas, or submit code!

### Bug Reports & Feature Requests

- Found a bug? Open an issue on [GitHub Issues](https://github.com/alxwuz/Zenith/issues) with your Android version, device model, and steps to reproduce.
- Have an idea for a new feature or UX improvement? Check existing issues first, then open a feature request describing your use case.

### Code Contributions

1. Fork the repository and create a new branch from `master`.
2. Keep changes focused and consistent with Zenith's look and existing code style.
3. Put user-facing strings in `app/src/main/res/values/strings.xml`.
4. Run the unit tests, try your change on a phone or emulator, and open a Pull Request.

### Other Ways to Help

- Star this repository and share Zenith with others who might find it useful.
- Help answer questions or verify bug reports in [GitHub Issues](https://github.com/alxwuz/Zenith/issues).

## Special Thanks

- **[Zenith by 1372Slash](https://github.com/1372Slash/Zenith)** - The original app this fork is built on.
- **[Tomato](https://github.com/nsh07/Tomato)** - Interface and promotional material inspiration.
- **[Curbox](https://github.com/curbox-app/curbox-android)** - Short-video detection, accessibility-node counting and website matching in earlier versions were adapted from Curbox. Credit to the Curbox contributors.
- **[Mochy Music](https://github.com/realidkroo/Mochy-Music)** - Inspiration for the Recap feature in earlier versions.

## License

This project is created for learning and self-development purposes.
[GNU GPL v3.0](LICENSE)

