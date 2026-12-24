# Third-Party Notices & Attributions

- Vosk (com.alphacephei:vosk-android) and the vosk-model-small-en-us model, Apache-2.0. JNA, Apache-2.0 / LGPL-2.1.
- UI sound effects (`res/raw/sfx_*.ogg`): Android Open Source Project effect sounds (frameworks/base/data/sounds/effects), Apache-2.0.

Spectra is licensed under the **GNU General Public License v3.0 or later** (`GPL-3.0-or-later`).
Spectra is a fork of **Everlasting Android Tweaks** rebuilt in **Material 3 Expressive (M3E) UI**.
The following upstream and third-party projects, libraries, and assets are used or adapted in Spectra:

## 0. Everlasting Android Tweaks (Upstream Fork Base)
- **Source**: https://github.com/hari161008/Everlasting-Android-Tweak-Source-Code-Repo
- **Usage**: Original Android tweak suite base, forked and redesigned into Spectra with Material 3 Expressive (M3E) UI, Petal components, and expanded Shizuku/system utilities.

## 1. Reserved
(Hail App Freezer removed)

## 2. FancySlider / Custom Slider (`ui/m3e/sliders/`)
- **Copyright**: T8RIN and The Android Open Source Project (Google)
- **License**: Apache License 2.0

## 3. Fonts (`app/src/main/res/font/`)
- **Nunito** (`nunito_variable.ttf`): SIL Open Font License 1.1 (OFL-1.1).
- **Google Sans Flex** (`google_sans_flex_variable.ttf`): Google Font / Android system typeface. Verify redistribution rights before publishing outside personal/sideloaded builds, or replace with an OFL-1.1 typeface (e.g., Plus Jakarta Sans or Inter).

## 4. ShizuTools (`legendsayantan/ShizuTools`)
- **Source**: https://github.com/legendsayantan/ShizuTools
- **License**: GPL-3.0
- **Usage**: Debloater (UAD list integration), ThemePatcher, MixedAudio, SoundMaster, UniversalPiP, and Shizuku LocalShell concepts and system-command workflows adapted to Spectra's Jetpack Compose M3E architecture.

## 5. Petal Browser (`SpectraWindowBlur.kt`)
- **License**: MIT License
- **Usage**: Adaptive System (`blurBehindRadius`) + In-App (`PixelCopy` + 3-pass box blur) live background blur engine for bottom sheets and dialogs.

## 6. Reserved
(ADNS Private DNS removed)

## 7. Zenith (`1372Slash/Zenith`)
- **Source**: https://github.com/1372Slash/Zenith
- **License**: GPL-3.0
- **Usage**: The featured carousel on the home screen (`SpectraFeaturedCarousel.kt`) is adapted from Zenith's `FeaturedCarousel`: weighted focus cards, pager gestures, auto-advance and the progress page indicator.

## 8. Libraries
See `app/src/main/res/raw/licenses` for the complete list of Jetpack, Kotlin, Shizuku, Dhizuku, Coil, Gson, and Material dependencies.

## GAMA — Graphics API Manager for Android
- **Source**: https://github.com/palincat/gama (popovicialinc/gama)
- **License**: MIT
- **Usage**: The GPU Renderer screen (`features/renderer/`) re-implements GAMA's `debug.hwui.renderer` switching approach (set, read-back verify, SystemUI soft-restart, restore after reboot) on top of Spectra's Shizuku layer and Petal UI. No GAMA source files are copied.

## LTE Cleaner FOSS (`features/cache/JunkCleanerHelper.kt`, `JunkCleanScheduler.kt`)
- **Source**: https://github.com/mdp43140/LTECleanerFOSS
- **License**: GPL-3.0-or-later (c) 2020-2023 Hunter J Drum, (c) 2024-2025 MDP43140
- **Usage**: Junk Cleaner scan rules (log/temp filters, protected folder names, ad/analytics junk folder patterns, empty-folder handling) and the scheduled-cleanup idea, re-implemented in Kotlin coroutines with Spectra's M3E UI.

## ColorBlendr (`Mahmud0808/ColorBlendr`) — basis of Chromatica
- **Source**: https://github.com/Mahmud0808/ColorBlendr
- **Copyright**: Mahmud0808 (DrDisagree) and contributors
- **License**: GPL-3.0
- **Usage**: Chromatica (`features/chromatica/`, `ChromaticaScreen`) re-implements ColorBlendr's theming approach (the `theme_customization_overlay_packages` secure setting and fabricated palette overlays) in Spectra's M3E UI. Chromatica is a separate, renamed feature.

## Accessibility Manager (`shreyagarwal72/Accessibility-Manager`)
- **Source**: https://github.com/shreyagarwal72/Accessibility-Manager
- **License**: GPL-3.0-or-later
- **Usage**: Accessibility Manager (`features/a11ymanager/AccessibilityManager.kt`, `AccessibilityManagerScreen.kt`) integrates service listing, `WRITE_SECURE_SETTINGS`/Shizuku toggling, and Keep-Alive pinning in Spectra's M3E UI.

## aShellYou (`DP-Hridayan/aShellYou`)
- **Source**: https://github.com/DP-Hridayan/aShellYou
- **License**: GPL-3.0-or-later
- **Usage**: Local ADB (`TerminalScreen.kt`) adapts aShellYou's local Shizuku ADB shell concepts (bookmarks, command history, output search, and copy/export) in Spectra's M3E UI.

## BandLock (`features/signallock/`)
- **Source**: https://github.com/nourddinak/BandLock (1.x source)
- **License**: MIT (see `docs/LICENSE.BandLock`)
- **Usage**: Wi-Fi band lock engine behind Signal Lock.

## ADB client (`adb/`)
- **libadb-android** (https://github.com/MuntashirAkon/libadb-android), GPL-3.0-or-later or Apache-2.0. Built-in ADB pairing, connect and shell streams.
- **sun-security-android** (https://github.com/MuntashirAkon/sun-security-android), GPL-2.0 with Classpath Exception. Generates the ADB key certificate.
- **Conscrypt** (https://github.com/google/conscrypt), Apache-2.0. TLS 1.3 for Wireless debugging.

## NPatch (`7723mod/NPatch` / HSSkyBoy) — basis of App Patcher
- **Source**: https://github.com/7723mod/NPatch
- **License**: GPL-3.0 (compatible with Spectra's `GPL-3.0-or-later`)
- **Usage**: Non-root Xposed APK patching architecture (local/integrated mode, embedded module packaging, APK re-signing, and rootless `pm install` workflow) adapted into Spectra's `features/apppatcher/` and `AppPatcherScreen`.

## SystemUI Tuner (`zacharee/Tweaker`)
- **Source**: https://github.com/zacharee/Tweaker
- **License**: MIT (full notice in `NOTICE`)
- **Usage**: System Tuner, Raw settings editor and Demo mode (`features/systemsettings/`) are rewritten in Spectra's Compose M3E style from SystemUI Tuner's feature set and setting keys. No XML preference fragments and no hidden-API SDK JAR are used; writes go through public APIs, WRITE_SECURE_SETTINGS, Shizuku, wireless ADB or root.

## CustomAnimator (`AhmetCanArslan/CustomAnimator`)
- **Source**: https://github.com/AhmetCanArslan/CustomAnimator
- **License**: GPL-3.0 (compatible with Spectra's `GPL-3.0-or-later`)
- **Usage**: Display Scaling (`features/displayscaling/`, `DisplayScalingScreen`) adapts CustomAnimator's Smallest Width (dp) <-> DPI scaling, dual Shizuku/`WRITE_SECURE_SETTINGS` backend, saved width presets, Quick Settings tile, and per-app Smallest Width overrides (`FORCE_RESIZE_APP` compat sync) in Spectra's M3E UI.

## LockscreenWidgets (`zacharee/LockscreenWidgets`)
- **Source**: https://github.com/zacharee/LockscreenWidgets
- **License**: MIT
- **Usage**: Lock Screen Widgets (`features/lockscreen/`, `LockscreenWidgetsScreen`) adapts LockscreenWidgets' hosted `AppWidgetHost` frame & side widget drawer, on-screen drag/resize edit mode, touch protection, masked mode, blur, and smart visibility rules in Spectra's M3E UI.

## 8. Canta (`samolego/Canta`)
- **Source**: https://github.com/samolego/Canta
- **License**: GNU LGPL v3 (combined here under GPL-3.0-or-later, which LGPL-3.0 permits)
- **Usage**: The Debloater's direct package engine (`BinderPackageEngine.kt`) is adapted from Canta's `PackageOperations`, `HiddenApis` and `LocalIntentSender`, and its UAD update flow and preset format follow Canta's. Changes: reflection instead of compile-time hidden-API stubs, Shizuku wired in directly, and Spectra's result types.

## MaterialGlass (`Rahkeen/MaterialGlass`) — Spectra Glass engine
- **Source**: https://github.com/Rahkeen/MaterialGlass (commit b7e7b67)
- **License**: MIT
- **Usage**: `ui/glass/engine/` and `ui/glass/components/GlassRadialMenu.kt` are copied from MaterialGlass, with the package renamed, API 34 annotations and a reduced-motion option added.

```
MIT License

Copyright (c) 2026 Rikin Marfatia

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```
