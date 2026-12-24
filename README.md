# Friction Tap Launcher

[![Build](https://github.com/arambha21/Friction-Tap-Launcher/actions/workflows/android.yml/badge.svg)](https://github.com/arambha21/Friction-Tap-Launcher/actions/workflows/android.yml)
[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-black.svg)](LICENSE)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-black.svg)

A minimal Android launcher that makes distracting apps slow and awkward to reach.

**Website:** [arambha21.github.io/Friction-Tap-Launcher](https://arambha21.github.io/Friction-Tap-Launcher/) · **Download:** [latest APK](https://github.com/arambha21/Friction-Tap-Launcher/releases/latest)

Friction Tap Launcher is a free, open-source minimalist launcher for digital wellbeing and reducing screen time. Instead of an app blocker, it puts a configurable tap-to-unlock challenge, a typed reason, automatic post-open app freezing, and an escalating repeat-open wait in front of distracting apps.

Most digital wellbeing tools block apps and get switched off. Friction Tap Launcher takes a different approach: everything still works, but the habitual path to a time sink gets longer, plainer and more deliberate, while the apps you actually need stay one tap away.

## Screenshots

| Home | Menu | Gate | Settings |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/1-home.png" width="200" alt="Home screen with clock, hard reminders and three quick-access apps"> | <img src="docs/screenshots/2-menu.png" width="200" alt="Shuffled text-only app menu with exact-name search"> | <img src="docs/screenshots/3-gate.png" width="200" alt="Gate asking why you are opening a distraction app before unlocking"> | <img src="docs/screenshots/4-settings.png" width="200" alt="Settings for home apps, tap-to-unlock, auto-freeze sliders and the distraction list"> |
| Clock, reminders and only the apps you need | Shuffled, text only, full-name search | Tap-to-unlock, reason, and auto-freeze gate *(upstream preview)* | Sliders for taps, auto-freeze & repeat wait *(upstream preview)* |

## Features

**Home screen**
- Clock, date and a count of distraction apps opened today
- Hard reminders in a distressed type: *GRIND. NO EXCUSES. / PUT THE FOOD DOWN. / CHUG WATER. NOW. / GET UP. WALK.*
- Up to 5 apps of your choice, one tap away (your dialer, SMS app and WhatsApp by default)
- Swipe up for the menu, swipe down for notifications

**Menu**
- Every other app in a plain text grid, reshuffled on every visit so muscle memory never forms
- Search is configurable: **Smart** (default) finds normal apps by part of their name but shows distractions only when you type their full name; **Exact** needs every full name; **Free** matches anything. Results show grayscale icons, and apps with the same name are all listed
- Distraction apps carry a small dot; long press any app to mark it

**The gate**
- Opening a distraction requires completing a configurable tap challenge (**0 to 500 taps**, default **100**) with no countdown on first open
- Leaving the gate resets your tap progress
- You must write why you are opening it, at least three words
- **3 emergency opens per day** bypass taps, reason, and freeze when you truly need quick access
- Opening a distraction **automatically freezes** that app afterwards (**0 to 60 min** slider, default **5 min**)
- **Extended use wait**: each repeat open of the same app today adds extra freeze time (**0 to 30 min** per repeat, default **5 min**, capped at 4 hours)
- The big button is *Never mind*; *Open anyway* stays small

**Appearance**
- Light, Dark or System theme (System follows your phone). Both stay black and white

**Friction against yourself**
- Lowering required taps, shortening auto-freeze time, shortening the repeat-open extra wait, turning off the question, loosening search, showing icons, removing a distraction or pinning one to home all require typing *I choose distraction over focus*

**Privacy**
- No internet permission, no analytics, no accounts
- The only permission is `EXPAND_STATUS_BAR`, used for the swipe-down gesture
- Settings and a daily counter are stored on the device and excluded from backups; your typed reasons are never saved

## Install

1. Download the latest `friction-*.apk` from [Releases](https://github.com/arambha21/Friction-Tap-Launcher/releases/latest) on your phone *(signed releases publish automatically once signing secrets are configured; debug-signed CI APKs are also available under [Actions artifacts](https://github.com/arambha21/Friction-Tap-Launcher/actions/workflows/android.yml))*.
2. Allow your browser to install unknown apps when prompted, then install.
3. Press the home button and choose **Friction Tap Launcher** as the default home app, or go to *Settings > Apps > Default apps > Home app*.

New releases install over the old one and keep your settings.

## Building

Requirements: JDK 17 and the Android SDK (Android Studio Ladybug or newer works out of the box).

```sh
git clone https://github.com/arambha21/Friction-Tap-Launcher.git
cd Friction-Tap-Launcher
./gradlew testDebugUnitTest assembleRelease
```

Local builds are signed with your Android debug key. Android rejects updates signed with a different key, so uninstall the official build before installing your own.

## Architecture

Single module, layered by package, with dependencies pointing inward:

```
domain/   Pure Kotlin: models, rules, repository interfaces, use cases. Unit tested.
data/     Android implementations: LauncherApps, DataStore, system services.
di/       Hilt modules binding data implementations to domain interfaces.
ui/       Jetpack Compose screens, each with a ViewModel exposing StateFlow UI state.
```

- Kotlin, Jetpack Compose, Material 3
- MVVM with unidirectional data flow
- Hilt for dependency injection
- Preferences DataStore for settings and usage
- Navigation Compose with type-safe routes
- `LauncherApps` with a package change callback for the app list

Rules that decide behavior (what counts as lowering friction, exact name matching, the home screen limit) live in `domain/` as plain Kotlin and are covered by tests in `app/src/test`.

## Releases and signing

Every push to `main` runs tests and lint, then publishes a signed APK as a GitHub release. The release key lives only in repository secrets:

| Secret | Value |
| --- | --- |
| `SIGNING_KEYSTORE_BASE64` | `base64 -w0 release.jks` |
| `SIGNING_STORE_PASSWORD` | Keystore password |
| `SIGNING_KEY_ALIAS` | Key alias |
| `SIGNING_KEY_PASSWORD` | Key password |

Without these secrets (for example, on pull requests from forks) CI still builds and tests with the debug key and skips publishing.

## Limits

A launcher cannot block apps opened from notifications, the recents screen or another launcher, and you can always switch launchers in system settings. Friction Tap Launcher raises the cost of the habitual path; it does not lock the phone.

## Website

The project page is live at [arambha21.github.io/Friction-Tap-Launcher](https://arambha21.github.io/Friction-Tap-Launcher/). It is plain HTML in [`docs/`](docs/) served by GitHub Pages from the `main` branch. It reuses the screenshots in `docs/screenshots/`; `docs/assets/` holds smaller WebP copies and the 1200x630 social preview image.

## Contributing

Ideas, bug reports and pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first. Security issues: see [SECURITY.md](SECURITY.md).

## License

**Friction Tap Launcher** — Copyright 2026 [artistgeek21](https://github.com/arambha21)

Original work (*Friction*, [divyangdodiya/friction-launcher](https://github.com/divyangdodiya/friction-launcher)) — Copyright 2026 Divyang Dodiya.

Licensed under the [Apache License, Version 2.0](LICENSE). See [NOTICE](NOTICE) for attribution details.

The reminder font, [Rubik Distressed](https://fonts.google.com/specimen/Rubik+Distressed), is licensed under the SIL Open Font License 1.1; see [licenses/](licenses/).
