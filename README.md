<div align="center">

<img alt="Spectra, every shade of control" src="docs/readme/v2/banner.webp" width="100%">

<br/><br/>

<p align="center">
  <a href="https://github.com/shreyagarwal72/Spectra/releases"><img alt="Download APK" src="docs/readme/v2/b-download.webp" width="180"></a>
  <a href="https://spectra-tweaker.pages.dev/tour.html"><img alt="Take the tour" src="docs/readme/v2/b-website.webp" width="180"></a>
  <a href="https://rookieenough.github.io/Orion-Data/app/?id=spectra"><img alt="Get it on Orion Store" src="docs/readme/v2/b-orion.webp" width="180"></a>
  <a href="https://github.com/shreyagarwal72/Spectra"><img alt="View on GitHub" src="docs/readme/v2/b-github.webp" width="180"></a>
  <br>
  <a href="https://t.me/championworkspace"><img alt="Telegram group" src="docs/readme/v2/b-group.webp" width="180"></a>
  <a href="https://t.me/unknown_labs"><img alt="Telegram channel" src="docs/readme/v2/b-channel.webp" width="180"></a>
  <a href="https://github.com/shreyagarwal72/Spectra/issues"><img alt="Report a bug" src="docs/readme/v2/b-issue.webp" width="180"></a>
  <a href="https://buymeacoffee.com/hereyourchampion"><img alt="Buy me a coffee" src="docs/readme/v2/b-coffee.webp" width="180"></a>
</p>

<p align="center">
  <img src="docs/readme/m3-badges/android.svg" alt="Android 12+" height="30">
  <a href="https://kotlinlang.org/"><img src="docs/readme/m3-badges/kotlin.svg" alt="Kotlin and Jetpack Compose" height="30"></a>
  <a href="LICENSE"><img src="docs/readme/m3-badges/licencegplv3.svg" alt="GPL-3.0-or-later licence" height="30"></a>
  <br>
  <a href="https://m3.material.io/"><img src="docs/readme/m3-badges/m3e.svg" alt="Material 3 Expressive" height="30"></a>
  <a href="https://shizuku.rikka.app/"><img src="docs/readme/m3-badges/shizuku.svg" alt="Shizuku ready" height="30"></a>
  <a href="#about"><img src="docs/readme/m3-badges/root.svg" alt="Root supported" height="30"></a>
  <br>
  <a href="https://rookieenough.github.io/Orion-Data/app/?id=spectra"><img src="docs/readme/m3-badges/orion.svg" alt="Get Spectra on Orion Store" height="30"></a>
  <a href="https://t.me/championworkspace"><img src="docs/readme/m3-badges/telegram.svg" alt="Telegram group" height="30"></a>
  <a href="https://github.com/shreyagarwal72/Spectra/issues"><img src="docs/readme/m3-badges/issues.svg" alt="Report a bug" height="30"></a>
  <a href="https://github.com/shreyagarwal72/Spectra/pulls"><img src="docs/readme/m3-badges/prs.svg" alt="Pull requests welcome" height="30"></a>
</p>

<img alt="" src="docs/readme/v2/divider.webp" width="100%">

</div>

## Quick Facts

<div align="center">

<table>
<tr>
  <td align="center" width="150"><b>App Name</b><br/><sub>Spectra</sub></td>
  <td align="center" width="200"><b>Package ID</b><br/><sub><code>com.spectra.tweaker</code></sub></td>
  <td align="center" width="150"><b>Design System</b><br/><sub>Material 3 Expressive</sub></td>
  <td align="center" width="150"><b>Min / Target SDK</b><br/><sub>Android 12 (31) / 17 (37)</sub></td>
  <td align="center" width="130"><b>License</b><br/><sub>GPL-3.0-or-later</sub></td>
</tr>
</table>

</div>

<br/>

<div align="center"><img alt="" src="docs/readme/v2/divider.webp" width="100%"></div>

<a id="about"></a>

## <img alt="About" src="docs/readme/v2/h-about.webp" width="100%">

Spectra is an Android tweak and utility app built with Jetpack Compose in **Material 3 Expressive**. Many features use Shizuku or root for system-level control.

- Springy motion, shape morphing and dynamic colour
- AMOLED black mode, custom colour seeds, solid or outline icons
- Optional Bento Home layout (Beta) and legacy slider style
- Predictive back gestures

> Spectra is a fork of [**Everlasting Android Tweaks**](https://github.com/hari161008/Everlasting-Android-Tweak-Source-Code-Repo), rebuilt and redesigned in Material 3 Expressive.

<br/>

<div align="center"><img alt="" src="docs/readme/v2/divider.webp" width="100%"></div>

<a id="installation"></a>

## <img alt="Installation" src="docs/readme/v2/h-install.webp" width="100%">

When you install Spectra you may see a warning saying the app is **blocked by Google Play Protect**, with no option to continue.

This is an Android restriction on apps installed outside the Play Store that can use sensitive permissions such as **Accessibility** or **Notification Listener**. Spectra uses both for some features. The APK is not harmful. You can read and build the source yourself.

To install anyway:

1. On the blocked screen, tap **More details**, then **Install anyway** (if the option shows up).
2. If it does not, open the **Play Store**, tap your profile picture, then **Play Protect**, then the **settings** icon, and turn off **Scan apps with Play Protect** for the install. Turn it back on afterwards.
3. If the Play Protect toggle is greyed out, **Advanced Protection** (Pixel and some other phones) is blocking sideloading. Turn it off in **Settings > Security**, then try again.

Only download Spectra from the [official GitHub Releases](https://github.com/shreyagarwal72/Spectra/releases).

### VirusTotal & antivirus false positives

Scanning a Spectra APK on VirusTotal can show heuristic alerts (sometimes 10–20+). These are **false positives** — Spectra is completely open source and built publicly via GitHub Actions directly from this repository.

Why antivirus engines commonly flag system tweaker apps like Spectra:

- **Sensitive system permissions:** Features use **Accessibility Service**, **Notification Listener**, **Display Over Other Apps**, and **Device Admin**. Many static scanners automatically flag apps that combine these APIs.
- **Shizuku / root shell execution:** Checking for `su`/Shizuku and running `settings` or system shell commands resembles behavior looked for by heuristic malware detectors.
- **In-app updater & R8 shrinking:** Update checks, APK install handling, and R8/ProGuard shrinking on indie-signed APKs (not signed by Google Play) frequently trigger generic warnings.

You can inspect every line of code and the public build workflows in [`.github/workflows/`](.github/workflows/), or build the APK yourself from source. If you hit a suspicious alert, feel free to open an issue with the VirusTotal link and the engine names.

<br/>

<a id="screens"></a>

## <img alt="Screenshots" src="docs/readme/v2/h-screens.webp" width="100%">

<div align="center">
  <img alt="Spectra Home" src="docs/readme/v2/home.webp" width="100%">
<br/><br/>
  <img alt="Spectra Battery Health" src="docs/readme/v2/battery.webp" width="100%">
<br/><br/>
  <img alt="Spectra Control Center" src="docs/readme/v2/control.webp" width="100%">
<br/><br/>
  <img alt="Spectra Volume Styles" src="docs/readme/v2/volume.webp" width="100%">
<br/><br/>
  <img alt="Spectra Built-in Equalizer" src="docs/readme/v2/eq.webp" width="100%">
<br/><br/>
  <img alt="Spectra Power Menu" src="docs/readme/v2/power.webp" width="100%">
<br/><br/>
  <img alt="Spectra Spectra AI" src="docs/readme/v2/ai.webp" width="100%">
</div>

<br/>

<div align="center"><img alt="" src="docs/readme/v2/divider.webp" width="100%"></div>

<a id="features"></a>

## <img alt="Features" src="docs/readme/v2/h-features.webp" width="100%">

Spectra includes **50+ tools**. Availability depends on your device, Android version and the access you grant.

### <img alt="Spectra AI" src="docs/readme/v2/h-ai.webp" width="100%">

- **AI assistant**: Ask about storage, battery, apps and display. It asks before changing things and keeps an action log
- **Your own API key**: Gemini, Groq, OpenRouter, OpenAI, DeepSeek, Mistral or any OpenAI-compatible service

### <img alt="Control Center &amp; System UI" src="docs/readme/v2/h-ui.webp" width="100%">

- **Control Center**: Live-blur replacement for the quick settings shade with a tile editor, notifications and media controls
- **Custom Power Menu**: Blurred power dialog with triggers and shortcuts
- **Volume Styles**: Expressive side bar and full volume panel
- **Lock Screen Widgets**: Widgets and quick toggles on the lock screen
- **Quick Settings Tiles**: Extra Spectra tiles
- **Charging Animation**: Expressive charging overlays

### <img alt="Gestures &amp; Automation" src="docs/readme/v2/h-gestures.webp" width="100%">

- **Shake, Twist, Back Tap, Flip to DND**: Quick actions without opening an app
- **Spectra Flows**: Trigger and action automation rules
- **Spectra Studio**: Customisation for your phone's OS
- **Notification Hub**: History, auto-dismiss and snooze rules

### <img alt="Audio" src="docs/readme/v2/h-audio.webp" width="100%">

- **Equalizer, Volume Booster, SoundMaster**: Sound control, including per-app volume
- **Mixed Audio**: Play media together and mute per app
- **Live Caption**: Offline captions (optional add-on)
- **Custom Haptics & Sounds**: Your own vibration and sounds
- **Focus Soundscapes**: Offline noise and binaural beats
- **Music Light & Leveler**: Lights and bars that react to music

### <img alt="Security" src="docs/readme/v2/h-security.webp" width="100%">

- **Intruder Selfie**: Photo after a wrong unlock attempt
- **Fake Shutdown**: Screen looks powered off while the phone stays on
- **Motion Alert**: Alert when the phone is moved
- **APK Auditor**: Check app permissions and export APKs
- **Temporary Permissions**: Auto-revoked after a set time
- **Privacy & Standby Guard**: Clipboard wipe and camera/mic log

### <img alt="System &amp; Developer" src="docs/readme/v2/h-system.webp" width="100%">

- **Debloater**: UAD-rated app remover with dependency warnings, batch history and Canta preset import
- **Task Manager & Cache Cleaner**: Manage processes and junk
- **System Tuner & Time Machine**: Change hidden settings, compare and revert
- **GPU Renderer, DPI Scaling, Pixel Saver**: Display and performance controls
- **Live FPS Monitor**: Floating FPS and frame time
- **Terminal, Shizuku Bridge, Activity Studio**: Developer tools
- **Flagship Unlocks, OS Blur, Theme Patcher, AR Enabler**: Device-dependent extras
- **Accessibility Manager**: Toggle and keep services alive

### <img alt="Network &amp; Communication" src="docs/readme/v2/h-network.webp" width="100%">

- **Hotspot Manager, Signal Lock, LAN Inspector**: Wi-Fi and mobile network tools
- **Walkie Talkie**: Push-to-talk over Wi-Fi Direct
- **Fake Call**: Simulated incoming call

### <img alt="Visuals &amp; Sensors" src="docs/readme/v2/h-visuals.webp" width="100%">

- **Screensaver, Media Lab, Universal PiP, Extra Dim**: Screen and media tools
- **Sensor Lab & Battery Health**: Compass, level, light meter and battery data


<br/>

<div align="center"><img alt="" src="docs/readme/v2/divider.webp" width="100%"></div>

<a id="architecture"></a>

## <img alt="Architecture" src="docs/readme/v2/h-arch.webp" width="100%">

```mermaid
flowchart TB
    App["Spectra"] --> Theme["Material 3 Expressive theme"]
    Theme --> Nav["Compose navigation"]
    Nav --> Screens["Home and feature screens"]
    Screens --> Services["Accessibility, notification and foreground services"]
    Screens --> Bridge["Shizuku / Root"]
    Screens --> Data["DataStore preferences"]
```

<details>
<summary><b>Project Map</b></summary>

```text
app/            Main app (features, services, ui, data)
captionaddon/   Optional Live Caption add-on
spectra-site/   Website
```

</details>

<br/>

<a id="permissions-overview"></a>

## <img alt="Permissions Overview" src="docs/readme/v2/h-perms.webp" width="100%">

| Permission / Privilege | Purpose in Spectra | Required? |
| :--- | :--- | :--- |
| **Accessibility Service** | Control Center, power menu, volume panel, gestures | Feature-specific |
| **Display Over Other Apps** | Overlays such as volume panel and charging animation | Feature-specific |
| **Modify System Settings** | Brightness, sound mode and quick toggles | Feature-specific |
| **Notification / DND Access** | Control Center notifications, Notification Hub, Flip to DND | Feature-specific |
| **Camera / Device Admin** | Intruder Selfie photo and wrong-unlock detection | Feature-specific |
| **Shizuku / Root** | Privileged system controls and shell commands | Optional |

<br/>

<a id="tech-stack"></a>

## <img alt="Tech Stack" src="docs/readme/v2/h-tech.webp" width="100%">

| Layer | Technology |
| :--- | :--- |
| **Language & Runtime** | Kotlin `2.4.21`, Coroutines, AndroidX Lifecycle |
| **UI Toolkit** | Jetpack Compose BOM `2026.09.00`, Material 3 `1.5.0`, `androidx.graphics.shapes` `1.1.0` |
| **Typography** | Variable Fonts (`Google Sans Flex`, `Nunito`) via `VariableFontFactory` |
| **Build & CI** | Gradle `9.9.3`, AGP `9.5.1`, GitHub Actions Release APK Pipeline |

<br/>

## Building & CI

```bash
# Build signed release APK with local keystore properties
./gradlew :app:assembleGithubRelease --build-cache --parallel
```

Pushes to `main` run [android_build.yml](.github/workflows/android_build.yml), which checks the code, runs tests, builds signed APKs and publishes a GitHub release.

<br/>

<a id="license"></a>

## Translations

- **Brazilian Portuguese (`pt-BR`):** [@odorizzioficial](https://github.com/odorizzioficial) (Odorizzi) — [#32](https://github.com/shreyagarwal72/Spectra/pull/32)

<br/>

## <img alt="License" src="docs/readme/v2/h-license.webp" width="100%">

Released under the [GNU General Public License v3.0 or later](LICENSE). Copyright &copy; 2026 Spectra ([shreyagarwal72](https://github.com/shreyagarwal72)).
See [THIRD_PARTY.md](THIRD_PARTY.md) for third-party attributions and licenses.
