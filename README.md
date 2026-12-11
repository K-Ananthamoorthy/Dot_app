# Dot

<div align="center">

<img src="dotapp.png" alt="Dot" width="240">

**One wheel. One page. Your earbuds and everyday controls, together.**

[Download Dot](https://github.com/K-Ananthamoorthy/Dot_app/releases/latest) ·
[Report a bug](https://github.com/K-Ananthamoorthy/Dot_app/issues/new) ·
[Request a feature](https://github.com/K-Ananthamoorthy/Dot_app/issues/new)

![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-native-7F52FF?logo=kotlin&logoColor=white)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

</div>

Dot is a fast, focused Android companion for selected Nothing and CMF audio devices. It combines live earbud information, compact widgets, music controls, scrolling, swipes, and the camera torch behind a single dot-matrix interface.

> [!NOTE]
> Dot is a community project and is not affiliated with, endorsed by, or supported by Nothing or CMF.

## Features

- **Live earbud status** - view left, right, and case battery information when supported
- **Four app control modes** - Music, Scroll, Swipe, and Torch
- **Earbud dial support** - use pinches or dial/roller input to control Dot
- **Volume-key controls** - optionally turn the phone's volume keys into a Dot control dial
- **Compact Android widgets** - wide and square widgets keep essential information visible
- **Hands-free wheel** - turn or press the dial to move through tools and select actions
- **Dot-matrix interface** - custom-drawn, animated typography and controls
- **Pause and resume** - temporarily stop Dot from intercepting key, pinch, or gesture input

## Compatible audio

Dot includes a picture and Bluetooth battery-link mapping for these named devices:

- Nothing Ear / Ear (2024) and supported Earbuds variants
- CMF Headphone 1
- CMF Headphone A
- CMF Headphone Pro

Device names are matched automatically, so the exact Bluetooth name may vary by firmware or region. Battery details depend on what the paired device reports; Dot only requests and displays battery information.

## Installation

### Recommended

1. Open the [latest release](https://github.com/K-Ananthamoorthy/Dot_app/releases/latest).
2. Download `Dot-1.1.apk` (or the latest APK listed there).
3. Allow installation from your browser or file manager if Android asks.
4. Install Dot and open it.

### Build from source

Requirements:

- Android Studio or an Android SDK compatible with API 36
- JDK 17 or newer
- Android device or emulator running Android 8.0 (API 26) or newer

```powershell
git clone https://github.com/K-Ananthamoorthy/Dot_app.git
cd Dot_app
gradlew.bat assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Permissions

Dot requests only the permissions needed for its features:

| Permission | Purpose |
| --- | --- |
| Accessibility | Reads hardware key events and dispatches scroll/swipe gestures |
| Bluetooth | Finds paired earbuds and reads the battery serial channel |
| Notifications | Shows persistent controls and background status |
| Camera | Controls the flash torch in Torch mode |
| Foreground service | Keeps earbud and media controls available in the background |

The accessibility service is used for hardware controls and gestures. Dot does not retrieve or upload your screen content.

## Controls

| Input | Action |
| --- | --- |
| One earbud pinch | Use the selected tool or music control |
| Three earbud pinches | Open the tool wheel, except in Music mode |
| Volume up/down | Move through the wheel or scroll, when key controls are enabled |
| Hold volume up | Open the wheel or select the highlighted tool |
| Hold volume down | Close the wheel or return to Music |
| Tap DOT | Open the main menu |

Controls can be enabled or paused from Dot's in-app menu.

## Project structure

```text
app/src/main/java/dev/fun/dot/
├── MainActivity.kt       # Main interface and in-app setup
├── DotService.kt         # Accessibility, volume keys, gestures, and wheel
├── BudsService.kt        # Foreground earbud and media service
├── BudsLink.kt           # Bluetooth battery protocol
├── Products.kt           # Device names and matching artwork
├── Dots.kt               # Dot-matrix typography and meters
├── Drawer.kt / Popup.kt  # Menu and permission surfaces
├── Overlays.kt           # Tool wheel and animations
└── DotWidget.kt          # Android home-screen widgets
```

## Contributing

Contributions are welcome. Contributors should create a feature branch in their fork and open a pull request against `main`; reviewed work can then be published to the app and new releases.

Before contributing, read [CONTRIBUTING.md](CONTRIBUTING.md). Useful contributions include:

- bug fixes and reliability improvements
- support for additional devices or firmware variants
- widget and accessibility improvements
- tests and documentation
- UI polish that preserves the existing dot-matrix style

Please do not commit signing keys, `local.properties`, generated build output, credentials, or private device information.

## Building and release

```powershell
gradlew.bat assembleDebug
gradlew.bat assembleRelease
```

The release build is currently signed with the Android debug key for local and update-compatible builds. A production release should use a separately managed release keystore and credentials that are never committed to the repository.

## License

Dot is licensed under the [MIT License](LICENSE).
