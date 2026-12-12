<div align="center">

<img src="dotapp.png" alt="Dot" width="240">

**One wheel for your earbuds and your phone.**

### [⬇ Download Dot.apk](https://github.com/K-Ananthamoorthy/Dot_app/releases/latest/download/Dot.apk)

Free and open source · Android 8.0 or newer · No internet permission

</div>

<div align="center">
<img src="screenshots/home.png" alt="Dot main screen" width="260">
<img src="screenshots/wheel.png" alt="The mode wheel" width="260">
<img src="screenshots/menu.png" alt="Menu and permissions" width="260">
</div>

## What is Dot?

Nothing and CMF earbuds have a dial on the case, and headphones have a roller. Dot lets you do more with it: scroll through reels, swipe through photos, switch on the torch, and see your battery at a glance.

I built it for myself and it turned out to be fun, so here it is.

> Dot is a hobby project. It is not made, approved or supported by Nothing or CMF.

## What you can do

| Mode | Turn the dial | Press three times |
| --- | --- | --- |
| **Music** (normal) | Volume | Previous track |
| **Scroll** | Next / previous, up and down | Open the wheel |
| **Swipe** | Next / previous, side to side | Open the wheel |

Press once to play or pause, and twice for the next track, in every mode. **Torch** is a switch on the wheel: it turns the light on or off and leaves your mode as it was.

Inside the wheel, turn the dial (or press twice or three times) to move, and press once to pick.

In Music mode, change mode in the app or with the Wheel button in the notification.

**Volume buttons (optional, off by default).** Turn them on in the menu, then hold volume up to open the wheel or pick, tap to move or scroll, and hold volume down to go back.

There is also a large and a square home screen widget, and a button to pause Dot whenever you want your phone to behave as usual.

## Which earbuds work?

| Device | Status |
| --- | --- |
| CMF Buds Pro 2 | Tested |
| Nothing Headphone (1) and (1) Pro, Nothing Headphone (a), CMF Headphone Pro | Recognised, not tested yet |

Dot has so far been tested on one Samsung phone with CMF Buds Pro 2. If you try it on anything else, please [tell me how it went](https://github.com/K-Ananthamoorthy/Dot_app/issues/new/choose), working or not.

## Install

1. On your phone, download **[Dot.apk](https://github.com/K-Ananthamoorthy/Dot_app/releases/latest/download/Dot.apk)**.
2. Open the file. If Android asks, allow your browser or file manager to install apps.
3. Android may warn you because the app is not from the Play Store. Only continue if you downloaded it from this page.
4. Open Dot and follow the **Allow** button at the bottom until it goes away.

**Accessibility switch greyed out?** Android does this to apps installed from a file. Open App info for Dot, tap the three dots and choose **Allow restricted settings**.

Some work phones block apps from outside the Play Store. Please respect your company's rules.

## What Dot asks for, and why

| Permission | Why |
| --- | --- |
| Accessibility | Draws the wheel, swipes for you and listens for the volume buttons. It cannot read what is on your screen. |
| Notification access | Lets your presses keep controlling your music player. Dot does not read your notifications. |
| Notifications | Shows the current mode, with Wheel and pause buttons. |
| Nearby devices | Finds your paired earbuds and reads their battery level. |

Dot has no internet permission, so it cannot send anything anywhere. You do not need to take my word for it: the [manifest](app/src/main/AndroidManifest.xml) and the code are all here.

## Good to know

- While Dot listens for your presses, it keeps a silent audio track running in the background.
- In Scroll and Swipe, Android's volume bar can flash briefly when you turn the dial.
- Battery levels depend on what your device reports.

## Help make it better

You do not have to write code. Testing Dot on your earbuds and reporting what happens is just as useful. See [CONTRIBUTING.md](CONTRIBUTING.md) to get started.

## Licence

The code is under the [MIT License](LICENSE).

**Product pictures © Nothing Technology.** The MIT License does not cover the product pictures in `app/src/main/res/drawable-nodpi/`, including where they appear in screenshots. They, and the names Nothing and CMF, belong to Nothing Technology and are used here only to show which device you have connected.
