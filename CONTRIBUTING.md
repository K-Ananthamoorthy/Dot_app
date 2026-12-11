# Contributing to Dot

Thank you for helping improve Dot. Contributions are reviewed before they are merged or included in a public release.

## Ways to contribute

- fix a bug
- improve Android or accessibility behavior
- add support for another matching device
- improve widgets or dot-matrix artwork
- add tests
- correct or expand documentation

## Before you start

1. Search existing issues and pull requests to avoid duplicate work.
2. Open an issue for a large feature or behavior change.
3. Keep a pull request focused on one problem or feature.
4. Do not include private keys, credentials, personal data, or unrelated generated files.

## Fork and branch

```powershell
git clone https://github.com/<your-user-name>/Dot_app.git
cd Dot_app
git remote add upstream https://github.com/K-Ananthamoorthy/Dot_app.git
git fetch upstream
git switch -c feature/my-change upstream/main
```

Use a descriptive branch name, for example:

- `feature/add-device-support`
- `fix/widget-refresh`
- `docs/improve-installation`

## Local setup

Install Android Studio with an Android SDK for API 36, then open the repository. A physical Android 8.0+ device is recommended for Bluetooth, accessibility, volume-key, and gesture testing.

Build the debug variant:

```powershell
gradlew.bat assembleDebug
```

Run the app with:

- the device's Bluetooth permissions
- Accessibility enabled for Dot
- notification permission when testing the foreground service
- Bluetooth connected to a supported earbud or headphone

Do not assume hardware behavior is available on an emulator.

## Before opening a pull request

- run the smallest relevant build or test
- test hardware behavior on a real device when affected
- preserve the existing Material-free, dot-matrix interface style
- document newly requested permissions or public behavior
- keep Kotlin and XML formatted consistently with nearby code
- update the README or menu text when a user-facing feature changes

For the common full build:

```powershell
gradlew.bat assembleDebug
```

## Opening the pull request

Push your branch to your fork and open a pull request to `main`.

Include:

- a short summary of the change
- the issue it fixes, if any
- what you tested
- Android version and device model used
- screenshots or a video for interface changes

The maintainer may request changes or ask for additional testing. Approval does not guarantee immediate inclusion in a published app release.

## Reporting bugs

Open an issue and include:

- Dot version
- Android version
- phone and device model
- steps to reproduce
- expected and actual behavior
- relevant logs or screenshots, with private information removed
