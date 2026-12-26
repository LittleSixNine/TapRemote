<p align="center"><img src="docs/images/tapremote.png" width="100" alt="TapRemote"></p>

<h1 align="center">TapRemote</h1>

<p align="center"><strong>Control Apple TV from your Android phone or Wear OS watch</strong></p>

<p align="center" dir="ltr">
  <a href="https://github.com/LittleSixNine/TapRemote/releases/latest/download/TapRemote.apk"><img src="docs/images/download/en-phone.png" width="204" alt="Download for phone · Android APK"></a>
  &nbsp;
  <a href="https://github.com/LittleSixNine/TapRemote/releases/latest/download/TapRemote-Wear.apk"><img src="docs/images/download/en-watch.png" width="204" alt="Download for watch · Wear OS APK"></a>
</p>

[简体中文](docs/readme/zh-Hans.md) · [繁體中文](docs/readme/zh-Hant.md) · **English** · [日本語](docs/readme/ja.md) · [한국어](docs/readme/ko.md) · [Deutsch](docs/readme/de.md) · [Français](docs/readme/fr.md) · [Español](docs/readme/es.md) · [Italiano](docs/readme/it.md) · [Português](docs/readme/pt.md) · [Русский](docs/readme/ru.md) · [العربية](docs/readme/ar.md) · [ไทย](docs/readme/th.md) · [Tiếng Việt](docs/readme/vi.md) · [Bahasa Indonesia](docs/readme/id.md)

## Playback on your phone

<p align="center">
  <a href="docs/images/en/playback-details.png"><img src="docs/images/en/playback-details.png" width="32%" alt="Playback details"></a>
  <a href="docs/images/en/ring-seek.gif"><picture><source media="(prefers-reduced-motion: reduce)" srcset="docs/images/en/ring-seek.png"><img src="docs/images/en/ring-seek.gif" width="32%" alt="Seek with the ring"></picture></a>
  <a href="docs/images/en/sleep-timer.png"><img src="docs/images/en/sleep-timer.png" width="32%" alt="Sleep timer"></a>
</p>

<p align="center"><sub>Demo with a fictional show. Pair via AirPlay for playback details. Artwork and seeking depend on the player.</sub></p>

- **Playback details** Tap the artwork or title to check progress, enter a time or bookmark a moment in this session.
- **Seek with the ring** Trace the outer ring clockwise and lift to jump from 17:12 to 17:30. Turn counterclockwise to rewind.
- **Sleep timer** Swipe up and tap Timer. The example puts Apple TV to sleep after 30 minutes. You can also choose to pause playback.

## Remote

<p align="center"><img src="docs/images/en/controller.png" width="600" alt="Touchpad on the left, directional ring on the right"></p>

<p align="center"><sub>Touchpad on the left, directional ring on the right</sub></p>

Swipe to browse and tap to select, or use the ring to navigate and press the center to confirm. Switch modes in the top right. TapRemote remembers your choice.

<details>
<summary>AirPlay pairing, gestures, timer permissions and customization</summary>

On the phone, when the timeline is adjustable, slide around the outer ring to preview a new position. Turn clockwise to go forward or counterclockwise to go back. Each turn moves 60 seconds by default. Lift to seek or slide into the center to cancel.

Customize the skip intervals below the touchpad. When the TV reports position and duration, drag the timeline above the controls to preview a time and release to seek. The player reports the actual position.

Swipe up to open the app drawer. Hold a shortcut to pin or reorder up to three actions. The defaults are Timer, Night and Touch lock. Hold the lock for one second to unlock. In Settings, choose how much playback information to show, rearrange the bottom buttons and adjust their size. Try the dial and button feedback locally. Set each turn to 30, 60 or 120 seconds and adjust how far to move before turning starts.

On first use, the timer offers a permissions check when settings need attention. Tap a row to request access or open system settings. Returning refreshes the status. Continue to skip, or revisit **Timer permissions** when setting a timer or viewing a countdown. Notifications and battery optimization changes are optional. Some phones require a manual check of auto-start settings.

The sleep timer sends sleep or pause to the selected Apple TV after 1–180 minutes. Tap the countdown to edit it. Enable exact alarms for accurate timing and notifications to add 15 minutes or cancel from the lock screen. Keep the phone on the same network. Changing TVs or restarting the phone cancels the timer. A delay beyond one minute cancels the action. Display power depends on the TV and HDMI-CEC.

With optional AirPlay pairing, tap the title, artwork or elapsed time to open playback details. The player determines what is available. If seeking is enabled, slide upward while dragging for finer control, turn the dial and confirm, or enter a time. Bookmarks last for this playback session. For a confirmed jump of at least 30 seconds, Undo is available for six seconds when the item can be identified. Check capabilities under Settings → Playback. Try the button and dial feedback under Controls without sending commands.

</details>

## Screenshots

<p align="center"><img src="docs/images/en/app-order.png" width="30%" alt="Sort and hide apps">
<img src="docs/images/en/ir-editor.png" width="30%" alt="Custom infrared buttons">
<img src="docs/images/watch.png" width="30%" alt="Wear OS remote"></p>

<p align="center"><sub>Sort and hide apps · Custom infrared buttons · Wear OS remote</sub></p>

- **Apps** Swipe up from the bottom of the pad and tap an icon to launch an app. [Arrange apps manually or by usage](docs/AppSorting.md). Hidden apps stay hidden in both modes.
- **Text input** Type or search for titles on Apple TV with your phone keyboard.
- **Shortcuts** Control playback from the lock screen or notifications. Open the remote from Quick Settings.
- **Infrared volume** If Apple TV cannot change the volume, use a phone with an IR emitter to control your TV or speakers directly. [Import custom IR codes](docs/Infrared.md).
- **Switch TVs** Tap the name at the top. Each Apple TV keeps its own app order, hidden apps and IR binding.
- **Watch** Pair and control Apple TV independently on Wear OS. Turn the crown to adjust volume.

## Home screen widgets

<p align="center"><img src="docs/images/en/widgets.gif" width="380" alt="Animated preview · 4×2, 4×3, 4×1"></p>

<details>
<summary>FAQ</summary>

**Does the remote reconnect when I return?** It reuses a working connection. Buttons pause during reconnection. A spinner appears beside the TV name after one second and a wake prompt after five. Tap to retry if it fails.

**Can't find your TV or connect after changing routers?** Wake Apple TV and check guest Wi-Fi, client isolation and VPN settings. Scan again in the device list. If pairing has expired, hold the device name, forget it and pair again.

**Navigation works but volume doesn't?** On Apple TV, check Settings → Remotes and Devices → Volume Control. On an IR phone, open Settings → Volume → Use phone IR for volume, select a brand, test and bind it. The red light above the volume buttons indicates transmission.

**How do I reorder apps?** Under TV apps → App order choose default or usage order. Drag to edit the default order. Hiding applies to both.

**How do I change languages?** Both devices follow the system by default. Use Settings → Language on the phone, or the TV picker or remote menu on the watch.

Simplified Chinese, Traditional Chinese, English, Japanese, Korean, German, French, Spanish, Italian, Portuguese, Russian, Arabic, Thai, Vietnamese and Indonesian. Other system languages fall back to English.

</details>

## Network and privacy

No account is required. TapRemote connects over your local network. Pairing credentials are encrypted on this device. Launch counts and IR settings also stay local.

Store icons is on by default on phones. Requests send app IDs and the store region to Apple. Turn it off under Settings → TV apps to keep using only built-in icons. [Privacy](PRIVACY.md)

## Build locally

**Requirements** · Bash, JDK 21, Android SDK Platform 35, Build Tools 35.0.0, Python 3, curl, tar, shasum

Set `JAVA_HOME`, `ANDROID_HOME` and run these commands from the project root.

```bash
bash prepare.sh
bash build.sh
```

The first script downloads and verifies dependencies against [dependencies.lock](dependencies.lock). The second runs controller and local loopback tests and builds two debug-signed APKs. Both use `com.tapremote.android`. A different signature prevents installation over the official build. For custom signing, set `TAPREMOTE_SIGNER` to the absolute path of an executable that takes the aligned APK path followed by the signed output path.

| Device | Output |
| --- | --- |
| Android phone (Android 8.0+) | `build/TapRemote.apk` |
| Wear OS (API 28+) | `build/TapRemote-Wear.apk` |

For tests without app images, run `bash prepare.sh --test` → `bash build.sh test`. Override the default `.cache` with `REMOTE_CACHE`. For other SDK layouts, set `ANDROID_JAR`, `BUILD_TOOLS`.

## Project and license

TapRemote is an independent third-party client with no affiliation to Apple. The code is licensed under [GNU GPL v3](LICENSE) (`GPL-3.0-only`). See [third-party notices](THIRD_PARTY.md) for licenses and usage terms for external code and assets.

[Privacy](PRIVACY.md) · [Contribute](.github/CONTRIBUTING.md) · [Report a security issue](.github/SECURITY.md)
