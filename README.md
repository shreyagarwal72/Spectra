<div align="center">

<br/>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/hero.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/readme/hero.svg">
  <img alt="Spectra — Material 3 Expressive Android Tweak & Utility Suite" src="docs/readme/hero.svg" width="100%">
</picture>

<br/><br/>

<p>
  <a href="https://github.com/shreyagarwal72/Spectra/releases">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="docs/readme/dark/btn-download.svg">
      <source media="(prefers-color-scheme: light)" srcset="docs/readme/light/btn-download.svg">
      <img alt="Download APK" src="docs/readme/light/btn-download.svg" height="52">
    </picture>
  </a>
  &nbsp;&nbsp;
  <a href="https://github.com/shreyagarwal72/Spectra">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="docs/readme/dark/btn-github.svg">
      <source media="(prefers-color-scheme: light)" srcset="docs/readme/light/btn-github.svg">
      <img alt="View on GitHub" src="docs/readme/light/btn-github.svg" height="52">
    </picture>
  </a>
  &nbsp;&nbsp;
  <a href="https://github.com/shreyagarwal72/Spectra/issues">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="docs/readme/dark/btn-issues.svg">
      <source media="(prefers-color-scheme: light)" srcset="docs/readme/light/btn-issues.svg">
      <img alt="Report Issues" src="docs/readme/light/btn-issues.svg" height="52">
    </picture>
  </a>
</p>

<br/>

<p>
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/readme/dark/badge-android.svg">
    <source media="(prefers-color-scheme: light)" srcset="docs/readme/light/badge-android.svg">
    <img alt="Android 11+" src="docs/readme/light/badge-android.svg" height="32">
  </picture>
  &nbsp;
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/readme/dark/badge-m3e.svg">
    <source media="(prefers-color-scheme: light)" srcset="docs/readme/light/badge-m3e.svg">
    <img alt="Material 3 Expressive" src="docs/readme/light/badge-m3e.svg" height="32">
  </picture>
  &nbsp;
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/readme/dark/badge-kotlin.svg">
    <source media="(prefers-color-scheme: light)" srcset="docs/readme/light/badge-kotlin.svg">
    <img alt="Kotlin & Jetpack Compose" src="docs/readme/light/badge-kotlin.svg" height="32">
  </picture>
  &nbsp;
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/readme/dark/badge-shizuku.svg">
    <source media="(prefers-color-scheme: light)" srcset="docs/readme/light/badge-shizuku.svg">
    <img alt="Shizuku Ready" src="docs/readme/light/badge-shizuku.svg" height="32">
  </picture>
  &nbsp;
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/readme/dark/badge-mit.svg">
    <source media="(prefers-color-scheme: light)" srcset="docs/readme/light/badge-mit.svg">
    <img alt="GPL-3.0-or-later License" src="https://img.shields.io/badge/License-GPL--3.0--or--later-blue.svg" height="32">
  </picture>
  &nbsp;
  <a href="https://github.com/shreyagarwal72/Spectra/pulls">
    <picture>
      <source media="(prefers-color-scheme: dark)" srcset="docs/readme/dark/badge-prs.svg">
      <source media="(prefers-color-scheme: light)" srcset="docs/readme/light/badge-prs.svg">
      <img alt="PRs Welcome" src="docs/readme/light/badge-prs.svg" height="32">
    </picture>
  </a>
</p>

<br/>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/m3-divider-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/readme/m3-divider-light.svg">
  <img alt="" src="docs/readme/m3-divider-light.svg" width="100%">
</picture>

</div>

---

## Quick Facts

<div align="center">

<table>
<tr>
  <td align="center" width="160"><b>App Name</b><br/><sub>Spectra</sub></td>
  <td align="center" width="210"><b>Package ID</b><br/><sub><code>com.coolappstore.spectra</code></sub></td>
  <td align="center" width="150"><b>Design System</b><br/><sub>Material 3 Expressive</sub></td>
  <td align="center" width="150"><b>Min / Target SDK</b><br/><sub>Android 12 (31) / 16 (36)</sub></td>
  <td align="center" width="150"><b>License</b><br/><sub>GPL-3.0-or-later</sub></td>
</tr>
</table>

</div>

<br/>

<div align="center">
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/divider-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/readme/divider-light.svg">
  <img alt="" src="docs/readme/divider-light.svg" width="100%">
</picture>
</div>

## Material 3 Expressive Architecture

Spectra brings the complete **Petal Material 3 Expressive** visual language to Android system customization — built from the ground up with Jetpack Compose, spring physics, and adaptive dynamic theming:

- **Bloom Morphing Background**: Animated `androidx.graphics.shapes.Morph` canvas background (`PetalPageBackground`) paired with smooth spring motion (`PetalSpring`) and opt-out Reduce Motion compliance.
- **Petal Containment UI (Home Pattern)**: Every screen follows `SpectraScaffold` → `LazyColumn` (`horizontal = 16.dp`, `vertical = 14.dp`, `spacedBy(18.dp)`) → optional `PetalStatusHeroCard` (only on screens with a real on/off or status state) → `PetalSettingsSection(title)` → `PetalRowGroup` / `PetalGroupRow` rows with positional shapes (`TOP` / `MIDDLE` / `BOTTOM` / `SINGLE` via `petalGroupPositionFor`, spaced `3.dp` apart with no `HorizontalDivider`s).
- **Consistent Icons, Toggles & Semantic Colours**: Every row uses `Icons.Rounded.*` inside `PetalGroupIconBadge` with rotating `PetalBadgeVariant` colours (`PRIMARY`, `SECONDARY`, `TERTIARY`, `SURFACE_TONAL`), `PetalSwitch` / `IconSwitch` for toggles, `PetalSlider` for sliders, `PetalButton` / `PetalTonalButton` / `PetalOutlinedButton` for actions, and `MaterialTheme.colorScheme` / `ColorScheme.statusColors` (`success`, `warning`, `danger`) with zero hardcoded hex colours outside `SpectraTheme.kt` (and the themed Terminal exception). Guarded in CI by `scripts/check_m3e_ui.sh`.
- **Expressive Controls & Typography**: Animated `PetalSwitch` & `IconSwitch`, physics-driven `PetalSlider` tracks, `ExpressiveButtonGroup` segmented controls, variable fonts (`Google Sans Flex` & `Nunito` via `VariableFontFactory`), and custom color style seeds + AMOLED pure-black mode.
- **Predictive Back Gestures**: Native Android 14+ back gesture progress via `SpectraPredictiveBackContainer` and `android:enableOnBackInvokedCallback="true"`.

<br/>

<div align="center">
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/divider-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/readme/divider-light.svg">
  <img alt="" src="docs/readme/divider-light.svg" width="100%">
</picture>
</div>

## Features

Spectra packs **41 native Android utilities & tweaks** organized into 11 focused categories:

<table>
<tr>
<td width="50%" valign="top">

### <img src="docs/readme/shape-1.svg" width="22" valign="middle"/> &nbsp;Gestures & Power
- **Shake for Torch** — Instant flashlight toggle with adjustable shake sensitivity
- **Twist for Camera** — Double-twist wrist gesture to launch the camera
- **Double Tap Back** — Back-of-device double-tap triggers torch, screenshot, or any app
- **Flip to DND** — Place device face-down to toggle Do Not Disturb
- **Charging Animation** — Expressive fullscreen & edge charging animations
- **Custom Nav Bar** — Floating customizable overlay navigation pill bar
- **Custom Power Menu** — Replace the system power dialog via Accessibility
- **Double Power Press & Screen-Off Actions** — Fast hardware button shortcuts

### <img src="docs/readme/shape-2.svg" width="22" valign="middle"/> &nbsp;Audio, Haptics & Music
- **Built-in Equalizer** — 5-band audio EQ with presets and bass boost
- **Volume Booster** — Gain boost beyond default media limits
- **Volume Styles** — Custom on-screen volume panel themes
- **Custom Haptics & Vibration Patterns** — Fine-tuned tap, scroll, call & alarm vibrations
- **Custom System Sounds** — Lock, unlock, tap, and charger connect sounds
- **Music Reactive Light & Leveler** — Beat-synced flashlight pulse and animated overlay bars

### <img src="docs/readme/shape-3.svg" width="22" valign="middle"/> &nbsp;Visuals & Customization
- **15+ Custom Quick Settings Tiles** — UI blur, mono audio, sound mode, stay awake, and more
- **Screensaver** — Interactive DreamService clock, matrix rain, orbs, space, and retro themes
- **Wallpaper Effects** — Pixel-style atmospheric & blur wallpaper filters
- **On-Device Image Upscaler** — Offline 2×, 4×, and 8× progressive upscaling with unsharp-mask sharpening saved straight to `Pictures/Spectra`
- **Eye Dropper & Animated Compass** — Screen color sampler and calibrated magnetic compass

</td>
<td width="50%" valign="top">

### <img src="docs/readme/shape-4.svg" width="22" valign="middle"/> &nbsp;Productivity & App Freezing
- **App Freezer (Hail Engine)** — Freeze, hide, or suspend background apps via Shizuku, Dhizuku, Root, or Device Owner
- **GitHub App Updater** — Track sideloaded GitHub releases, inspect release notes, and update Spectra itself
- **Charge Limit Alarm** — Battery threshold chimes to extend cell health
- **Keep Screen On** — Quick tile & toggle to inhibit display sleep

### <img src="docs/readme/shape-5.svg" width="22" valign="middle"/> &nbsp;Device, Security & Sensors
- **Task Manager** — Inspect active app processes and memory usage
- **Inbuilt Terminal** — Local shell command runner with customizable themes
- **Cache Cleaner & Shizuku Bridge** — Privileged app cache cleanup & shell bridge management
- **Secondary Display** — Project content to external or virtual displays
- **Auto Reboot & Hidden Features** — Scheduled device reboots and hidden Android activity launcher
- **Security Motion Alert & Screenshot Blocker** — Anti-theft motion siren & window capture protection
- **Battery Health, Magnetic Field & Device Info** — Real-time sensor gauges and hardware diagnostics
- **Walkie Talkie & Fake Call** — Local Wi-Fi Direct push-to-talk and simulated incoming calls

</td>
</tr>
</table>

<br/>

<div align="center">
<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/readme/divider-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/readme/divider-light.svg">
  <img alt="" src="docs/readme/divider-light.svg" width="100%">
</picture>
</div>

## Architecture

```mermaid
flowchart TB
    App["SpectraApp / HailApp"] --> Theme["SpectraExpressiveTheme<br/>Monet Dynamic Color · AMOLED · Google Sans Flex"]
    Theme --> Nav["SpectraNavHost<br/>Predictive Back · PetalMotion Springs"]
    Nav --> Home["HomeScreen<br/>Search · Category Chips · PetalGroups"]
    Home --> Screens["43 Feature Items & Settings"]
    Screens --> Services["Background Services<br/>SpectraAccessibilityService · SpectraForegroundService · ScreensaverService"]
    Screens --> Bridge["System Privileges<br/>Shizuku · Dhizuku · Root · Hail Freeze Engine"]
    Screens --> Data["AppPreferences (DataStore) & SharedPreferences Sync"]
```

<details>
<summary><b>Package Structure Map</b></summary>

```text
app/src/main/kotlin/
├── com/coolappstore/spectra/
│   ├── SpectraApp.kt                  # Application initialization & notification channels
│   ├── data/                          # DataStore preferences & state persistence
│   ├── features/                      # 40+ native hardware/system tweak engines & QS tiles
│   ├── services/                      # Foreground & SpectraAccessibilityService
│   ├── ui/
│   │   ├── MainActivity.kt            # Edge-to-edge host, splash & M3E theme root
│   │   ├── m3e/                       # Petal M3 Expressive containment, shapes, fonts, Bloom & controls
│   │   ├── navigation/                # SpectraNavHost & PredictiveBackHandler transitions
│   │   └── screens/                   # Home, Settings, Equalizer, Upscaler, Terminal & feature UIs
│   └── utils/                         # PermissionManager, Shizuku & Root helpers
└── com/aistra/hail/                   # App Freezer subsystem synced with Spectra's theme
```

</details>

<br/>

## Permissions Overview

| Permission / Privilege | Purpose in Spectra | Required? |
| :--- | :--- | :--- |
| **Accessibility Service** | Custom power menu, double power press, screen-off button actions, tap haptics | Feature-specific |
| **Display Over Other Apps** | Custom nav bar pill, music leveler, charging animations, volume styles | Feature-specific |
| **Modify System Settings** | Brightness, sound mode, stay awake & system-level quick toggles | Feature-specific |
| **Notification / DND Access** | Flip to DND, charge limit alarms, foreground service status | Feature-specific |
| **Shizuku / Root (Optional)** | App Freezer, Cache Cleaner, Task Manager & privileged shell commands | Optional |
| **ADB / Shizuku-Granted** | `WRITE_SECURE_SETTINGS`, `FORCE_STOP_PACKAGES`, `CHANGE_COMPONENT_ENABLED_STATE`, `MANAGE_APP_OPS_MODES` (granted via Shizuku/ADB, not normal runtime prompts) | Optional |

<br/>

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & Runtime** | Kotlin `2.4.21`, Coroutines, AndroidX Lifecycle |
| **UI Toolkit** | Jetpack Compose BOM `2026.09.00`, Material 3 `1.5.0-alpha22`, `androidx.graphics.shapes` `1.1.0` |
| **Typography** | Variable Fonts (`Google Sans Flex`, `Nunito`) via `VariableFontFactory` |
| **Build & CI** | Gradle `9.9.1`, AGP `9.5.1`, GitHub Actions Release APK Pipeline |

<br/>

## Building & CI

```bash
# Build signed release APK with local keystore properties
./gradlew :app:assembleRelease --build-cache --parallel
```

Every push to `main` triggers [android_build.yml](.github/workflows/android_build.yml), which builds and signs `Spectra-v8.0.0-release.apk` with Gradle build caching enabled and uploads the APK artifact.

<br/>

## License

Released under the [GNU General Public License v3.0 or later](LICENSE). Copyright &copy; 2026 Spectra ([shreyagarwal72](https://github.com/shreyagarwal72)).
See [THIRD_PARTY.md](THIRD_PARTY.md) for third-party attributions and licenses.
