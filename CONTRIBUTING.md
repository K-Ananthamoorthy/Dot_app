# Contributing to Dot

Thanks for being here. Dot is a small hobby project, so keep it relaxed: small changes are welcome, and so are questions.

## Ways to help

- **Test it** on your earbuds or phone and [report what happens](https://github.com/K-Ananthamoorthy/Dot_app/issues/new/choose).
- **Fix a bug.**
- **Add a device** (see below).
- **Improve the words** in the app or these pages.

For a big change, please open an issue first so we can agree on it before you spend time.

## Build it

You need JDK 17 or newer and the Android SDK with API 36. Android Studio gives you both.

1. Fork this repository on GitHub and clone your fork.
2. Open the folder in Android Studio, or set `ANDROID_HOME` to your SDK.
3. Build:

```powershell
.\gradlew.bat assembleDebug
```

On macOS or Linux use `./gradlew assembleDebug`. The APK appears in `app/build/outputs/apk/debug/`.

Use a real phone. Earbuds, accessibility, volume buttons and swipes cannot be tested properly on an emulator.

If you already have the released Dot installed, uninstall it before installing your own build. Android will not update an app signed with a different key.

## Where things are

All code is in `app/src/main/java/dev/fun/dot/`.

| File | What it does |
| --- | --- |
| `MainActivity.kt` | The main screen and setup |
| `DotService.kt` | Volume buttons, dial turns, swipes, the wheel |
| `BudsService.kt` | Presses, notification, background work |
| `BudsLink.kt` | Battery readings over Bluetooth |
| `Products.kt` | Which devices are recognised, and their pictures |
| `Overlays.kt` | The wheel |
| `Dots.kt`, `Art.kt` | Dot-matrix lettering and artwork |
| `Drawer.kt`, `Popup.kt` | Menu and pop-ups |
| `DotWidget.kt` | Home screen widgets |

## Add a device

1. Add pictures to `app/src/main/res/drawable-nodpi/`. Use only pictures you have the right to share.
2. Add a `Product` in `Products.kt`. Its key is the Bluetooth name in lower case without spaces or brackets. A longer key must come before any shorter key inside it.
3. Test on the real device and say which one in your pull request.

## Keep it Dot

- Quiet and minimal: black, white, one red dot. No cards or clutter.
- Plain words that a first-time user understands.
- No internet permission, ads or tracking.
- Ask for a new permission only if a feature cannot work without it, and explain why.

## Send your change

1. Work on a branch, such as `fix/widget-refresh`.
2. Keep one pull request to one thing.
3. Say what you changed, what you tested, and on which phone and earbuds. Add a screenshot if the look changed.

Never commit signing keys, `keystore.properties`, `local.properties` or anything personal.

By contributing, you agree that your work is shared under the [MIT License](LICENSE).

## For the maintainer: making a release

1. In `app/build.gradle.kts`, raise `versionCode` by one and set `versionName`.
2. Sign with the release key, not the debug key. Create it once, keep a backup, and never commit it. Then add `keystore.properties` in the project root:

```properties
storeFile=dot-release.jks
storePassword=...
keyAlias=dot
keyPassword=...
```

3. Build `dist/Dot.apk`:

```powershell
.\gradlew.bat dotApk
```

4. Create a GitHub release and attach `Dot.apk`. Keep that exact name, because the download link in the README points to it.
