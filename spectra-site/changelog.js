/* =====================================================================
   changelog.js — renders Spectra's release history LIVE from the
   GitHub Releases API (each release body is Markdown). If GitHub can't
   be reached (offline, rate-limited), an embedded copy is shown.
   ===================================================================== */
(function () {
  "use strict";
  var REPO = "shreyagarwal72/Spectra";
  var API = "https://api.github.com/repos/" + REPO + "/releases?per_page=30";
  // EMBEDDED — offline/fallback copy. CI auto-prepends each release here via scripts/update_changelog_js.py.
  var EMBEDDED = [  {
    version: "2.3.9", date: "2026-12-07", url: "https://github.com/" + REPO + "/releases/tag/v2.3.9",
    body: "### Spectra v2.3.9 (239) - Home Favorites & M3E Swipe Actions (Beta)\n\nAdded Material 3 Expressive / Petal swipe-to-favorite and swipe-to-hide on Home.\n\n- **Swipe Right to Favorite:** Built `PetalSwipeActionRow` around `SwipeToDismissBox` with tonal M3E containers, `rememberPetalGroupShape` clipping, and `fastSpatialSpec` spring feedback (zero borders)\n- **Swipe Left to Hide + Undo:** Swiping left hides a feature via `HIDDEN_FEATURE_ROUTES` and shows an Undo snackbar\n- **Favorites Section & Filter Chip:** Added a collapsible **Favorites** section at the top of Home and a **Favorites** category filter chip, persisted in `FAVORITE_FEATURE_ROUTES`\n\n#### ✨ New Features\n- **home**: add Petal M3E swipe-to-favorite and swipe-to-hide with Undo\n\n#### 🐛 Bug Fixes\n- **ui**: restore TextField import in SpectraContainment"
  },
  {
    version: "2.3.8", date: "2026-12-07", url: "https://github.com/" + REPO + "/releases/tag/v2.3.8",
    body: "### Spectra v2.3.8 (238) - System, Display & Media Reliability Update (Beta)\n\nComprehensive bugfixes and open-source architecture upgrades across 12 Spectra features.\n\n- **Notifications & Permissions:** Added first-launch `POST_NOTIFICATIONS` prompt, dedicated Post Notifications row in Settings, API 30+ Notification Listener detail deep-link + App Info fallback, and fixed `NotificationHub` cold-start race & resume refresh\n- **OS Blur, Theme Patcher & GPU Renderer:** Fixed live Shizuku/Battery Saver blur status, `ThemePatcherService` cancellation/narrow store matching/running flow, and `GpuRenderer` `skiagl` prop + Gama-style user-app force-stop apply\n- **Hotspot Manager (Delta Binder IPC):** Upgraded to Shizuku `ITetheringConnector` + `IWifiManager` + atomic `SoftApConfiguration` with shell fallbacks, fixed SSID/passphrase save, and moved checks off the main thread\n- **Activity Studio & Universal PiP:** Fixed `LaunchProxyActivity` async finish race, typed extras (`int:`/`long:`/`bool:`), Activity filter chips, `PipHelper` overlay display ID & `mCurrentFocus` regex parsing, and added native freeform launch\n- **Secondary Display & Screensaver:** Moved external `Presentation` into `SecondaryDisplayManager` to survive rotation/navigation, fixed `screensaver_config.xml` settings activity, Matrix Rain trail bitmap, Deep Space star recycling, and Floating Orbs hue animation\n- **Walkie Talkie & Music Leveler:** Added UDP 50007 broadcast chat listener, self-echo filtering, `MulticastLock`, `MusicLeveler` `RECORD_AUDIO` prompt, `stopService()` background fix, and main-thread overlay posting\n\n#### 🐛 Bug Fixes\n- **build**: fix Kotlin compile errors and run unit tests in CI\n- **features**: repair and upgrade 12 system, display, and media features\n\n#### 🧪 Tests\n- **ci**: add ActivityStudioHelperTest and scope CI unit tests to maintained suites"
  },
  {
    version: "2.3.7", date: "2026-12-07", url: "https://github.com/" + REPO + "/releases/tag/v2.3.7",
    body: "### Spectra v2.3.7 (237) - Fake Shutdown Upgrade (Beta)\n\nFull Fake Shutdown overhaul with automatic power-dialog interception, persistent state, DND silence, custom PIN/duress exit, and selectable shutdown looks.\n\n- **Foundations & Persistence:** Fixed screen locking via `AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN`, persisted active state across process restarts, cleared state on real reboot, and added `ACTION_SCREEN_ON` re-locking\n- **Auto-Trigger:** Automatically intercepts the system power dialog when locked (or always active) using learned signatures + `GlobalActions` heuristics and repeated Back dismissal, with optional routing from Spectra's power menu\n- **Convincing Blackout:** Added DND / ringer silence (with alarm option), incoming-call cover-up, Pixel / One UI / Minimal / 0% Battery styles, and an offline charging indicator\n- **Exit & Safety:** Added 4–12 digit Spectra PIN exit, silent SOS duress PIN, intruder selfie on 3 wrong PINs, configurable max duration, and a 3-minute auto-ending test mode\n- **Settings UI:** Added a dedicated Security → Fake Shutdown screen with permission checks, dialog learning, and window diagnostics\n\n#### ✨ New Features\n- **powermenu**: upgrade Fake Shutdown with auto-trigger, PIN, DND, and looks\n\n#### 🐛 Bug Fixes\n- **ui**: fix PetalStatusHeroCard import and PetalInfoCard param in FakeShutdownScreen\n- **ui**: use PetalGroupTextFieldRow in FakeShutdownScreen"
  },
  {
    version: "2.3.6", date: "2026-12-07", url: "https://github.com/" + REPO + "/releases/tag/v2.3.6",
    body: "### Spectra v2.3.6 (236) - Charging Animation Lock Screen & M3E Polish Update\n\nLock screen charging animation support and Material 3 Expressive loader ring polish.\n\n- Added `ChargingLockScreenActivity` so charging animations display cleanly over the lock screen when locked, with Shizuku fallback if background activity launch is blocked\n- Upgraded the M3E Loader Ring style with `CircularWavyProgressIndicator`, scalloped bolt badge, and grouped stat tiles (Power, Time left, Temperature)\n- Enabled \"Show on Lock Screen\" by default and updated its description in Charging Animation settings\n\n#### ✨ New Features\n- **charging**: add lock screen activity and M3E wavy ring polish"
  },
  {
    version: "2.3.5", date: "2026-12-07", url: "https://github.com/" + REPO + "/releases/tag/v2.3.5",
    body: "### Spectra v2.3.5 (235) - Spectra AI Polish & Bug Fixes Update\n\nCleaner error handling and a searchable full model picker for Spectra AI.\n\n- Fixed OpenRouter low-credit errors by capping default output tokens and adding a clear credit message with a Top up shortcut\n- Fixed \"Answer without tools\" not appearing when a provider rejects tool parameters on a chat-only model\n- Rebuilt Browse models into a searchable floating picker showing all models with Tools, Free, context size, and price tags\n- Added a warning in AI settings when the selected model cannot use tools, and made Change model scroll straight to the Model section\n- Added spacing between the Spectra AI title and Trust chip, and collapsed older chat errors into expandable single-line rows\n\n#### 🐛 Bug Fixes\n- **ai**: handle 402 credits and requested-parameters errors, rebuild model picker, polish AI sheet"
  },
  {
    version: "2.3.4", date: "2026-12-07", url: "https://github.com/" + REPO + "/releases/tag/v2.3.4",
    body: "### Spectra v2.3.4 (234) - Spectra AI Polish & Bug Fixes Update\n\nSpectra AI works with more providers and explains problems clearly.\n\n- Fixed the \"No endpoints found that support tool use\" error with OpenRouter: Spectra now only routes to models that can use tools\n- If a model can't use tools, you get a clear message and an \"Answer without tools\" button instead of raw error text\n- New providers: OpenRouter, OpenAI, DeepSeek and Mistral, with \"Browse models\" for each\n- The Spectra AI title no longer breaks onto two lines, and the sheet grows as the chat gets longer\n- The Shizuku and API key notices are smaller and scroll with the chat\n- Starter prompts are grouped by topic, with haptic feedback and selectable replies\n\n#### 🐛 Bug Fixes\n- **ai**: handle models without tool support, add OpenRouter/OpenAI/DeepSeek/Mistral, fix AI sheet layout"
  },
  {
    version: "2.3.3", date: "2026-12-07", url: "https://github.com/" + REPO + "/releases/tag/v2.3.3",
    body: "### Spectra v2.3.3 (233) - Security Fixes Update\n\nApp Lock, motion alarm and the Armed tile are more reliable.\n\n- App Lock no longer asks again while you keep using an unlocked app, and no longer lets a locked app slip past after the unlock screen is dismissed\n- Three wrong fingerprints on the unlock screen now take an intruder photo\n- Motion alarm only watches while the phone is locked and follows sensitivity changes live\n- The Armed quick tile needs the phone unlocked to switch off\n- Locked Apps list opens without freezing the screen\n- Fake Shutdown rebuilt: it now shows above the lock screen, dims to black, silences the phone and locks it, so waking it shows the black screen\n- Exit with five taps and then your fingerprint or screen lock; Home, recents and the power menu can no longer reveal it\n- It no longer takes an intruder photo or counts as a failed unlock when started, and no longer needs the overlay permission\n- Volumes are restored even if the app is killed while shut down\n\n#### 🐛 Bug Fixes\n- **security**: import spectra-2.3.3-all-updated-files.zip (v2.3.3)"
  },
  {
    version: "2.3.2", date: "2026-12-07", url: "https://github.com/" + REPO + "/releases/tag/v2.3.2",
    body: "### Spectra v2.3.2 (232) - Polish & Bug Fixes Update\n\nCleaner dialogs and sheets across the app.\n\n- Dialogs now blur the whole page behind them and no longer show page text through the card\n- Long dialogs scroll inside, so the buttons are never pushed off screen\n- Dialogs and sheets stay clear of the keyboard and the navigation bar\n\n#### ✨ New Features\n- **ai**: import spectra-ai-phase6-7.zip\n\n#### 🐛 Bug Fixes\n- **ui**: import spectra-2.3.2-dialog-fix.zip (v2.3.2)"
  },
  {
    version: "2.3.1", date: "2026-12-07", url: "https://github.com/" + REPO + "/releases/tag/v2.3.1",
    body: "### Spectra v2.3.1 (231) - Frosted Volume Panel\n\nThe volume side bar and the open sheet are now frosted glass, and the Android 17 sheet follows the system panel layout.\n\n- The side bar and the open sheet use real system blur on devices that support it, and stay solid where blur is off (battery saver, some ROMs)\n- The open sheet docks to the bottom edge, slides in with its blur, and closes on a tap outside or a drag down on its header\n- Android 17 sheet footer matches the system panel: Device Settings and Live Caption pills with captions, then Settings and Done; the Media row gets the expand chevron\n- Android 15 header card and slider rows are see-through over the blur\n- Sheet sliders react correctly from the first touch, tap and drag no longer jump, and the fill no longer overlaps the handle at low volumes\n- The handle narrows when pressed, haptic ticks follow the real volume steps, and the slider no longer snaps back when you let go\n- The sheet keeps clear of the navigation bar, and the side bar fits short screens\n- A volume key press no longer moves a slider you are holding\n\n#### ✨ New Features\n- **volume**: import spectra-v2.3.1-volume.zip (v2.3.1)\n\n#### 🔧 Chores\n- **changelog**: auto-update changelog for v2.3 [skip ci]"
  },
  {
    version: "2.3", date: "2026-12-06", url: "https://github.com/" + REPO + "/releases/tag/v2.3",
    body: "### Spectra v2.3 (230) - Spectra v2.3 (Stable)\n\nA major feature and polish release bringing the **Spectra AI Assistant**, a complete **Anti-Theft & SOS Security Suite**, and **Material 3 Expressive** UI upgrades.\n\n### Highlights (v2.2 → v2.3)\n\n- **Spectra AI Assistant:** Built-in AI assistant integration across phases 1–5.\n- **Anti-Theft & Security Suite:**\n  - **Per-App Lock:** Pick apps to lock behind biometric/device PIN, with Back-button bypass protection and screen-off grace reset.\n  - **Fake Shutdown:** Immersive fullscreen simulated power-off overlay with audio mute/restore, power-dialog interception, intruder capture, and 5-tap secret exit.\n  - **Emergency SOS & Trusted Contacts:** Multi-contact SOS alerts (direct SMS in GitHub build, tap-to-send notification otherwise), Emergency Purge, and Low-Battery Last-Location Ping.\n  - **Tamper & Intruder Guards:** SIM-Swap Guard, Charger Tamper Guard, Failed-Unlock Escalation, Screen-Wake Audit Log, Safe-Zone Geofence, Quick-Tile Armed Mode, and Motion Alarm reliability fixes.\n  - **ARP Integrity Check:** Duplicate-MAC / rogue-device anomaly detection in LAN Inspector.\n  - **Unified Security Health Card:** Live protection summary in Privacy Guard.\n- **UI & Polish:**\n  - **Glass Header & Bottom Blur:** Expressive translucent headers and navbar blur refinements.\n  - **Smooth Predictive Back:** Improved predictive back transitions across screens.\n  - **Navbar & Volume Fixes:** Consistent floating navbar spacing, volume panel blur, and volume control fixes.\n\n#### ✨ New Features\n- **ui**: import spectra-smooth-back.zip\n- **volume**: import spectra-volume-blur.zip\n- **ui**: import spectra-glass-header.zip without version bump\n\n#### 🐛 Bug Fixes\n- **ci**: satisfy M3E text field and manifest wiring guardrails for v2.3\n- **security**: import spectra-hammer-fixes.zip\n- **volume**: import spectra-volume-fix.zip\n- **ui**: import spectra-navbar-fix.zip (v2.2.1)\n\n#### 🔧 Chores\n- **changelog**: auto-update changelog for v2.2.3 [skip ci]\n- **changelog**: auto-update changelog for v2.2.2 [skip ci]\n- **changelog**: auto-update changelog for v2.2.1 [skip ci]\n\n#### ⚙️ CI / Build\n- trigger full signed release build on v* tags and release commits\n\n### Included Beta Changes\n\n#### v2.2.1 - Polish & Bug Fixes Update\nFixed the black strip behind the bottom bar on feature pages.\n- Page content now scrolls under the blurred floating bar, like on Home and Settings\n\n#### v2.2.2 - Glass Header & Volume Panel Update\nThe header turns to glass on scroll, and the volume panel now behaves like the Android 15 and 17 ones.\n- Header goes see-through and blurs the content under it while you scroll (new Header Glass Blur toggle in Settings)\n- All feature pages now scroll under both the header and the bottom bar, no more black strip\n- Volume sheet sliders react correctly from the first touch, tap and drag no longer jump\n- Slider handle narrows when pressed, and the fill no longer overlaps it at low volumes\n- Haptic ticks follow the real volume steps, and the slider no longer snaps back when you let go\n- The sheet slides in cleanly, keeps clear of the navigation bar and can be dragged down to close\n- The side bar fits short screens, and a key press no longer moves a slider you are holding\n- The open volume sheet is now frosted glass over a blurred background, like the system panel\n- Where the system blur is off (battery saver, some ROMs) it falls back to a blurred screenshot\n- Settings and Done stay pinned at the bottom of the sheet instead of scrolling away\n\n#### v2.2.3 - Smooth Back Update\nGoing back from a page now flows straight into the bottom bar, with no wait or flicker.\n- Back swipe now pops at release, so the bar switches to its tabs while the page is still sliding away\n- The bar follows your finger with no lag during the swipe\n- No more soft, low-res flash when the page below appears\n- A page that is already leaving can no longer catch a second swipe\n\n#### v2.2.4 - Anti-Theft Fixes Update\nApp Lock, SOS and the tamper guards now actually work in the background.\n- SOS texts every saved contact (real SMS in the GitHub build, tap-to-send notification otherwise) and you can add contacts in Privacy Guard\n- App Lock: pick which apps to lock, Back no longer bypasses the lock, grace resets when the screen turns off\n- Charger, SIM and low-battery guards now fire reliably and only once per event\n- Motion alarm no longer false-triggers right after arming and keeps working with the screen off"
  },
  {
    version: "2.2.3", date: "2026-12-06", url: "https://github.com/" + REPO + "/releases/tag/v2.2.3",
    body: "### Spectra v2.2.3 (223)\n\n#### ✨ New Features\n- **ui**: import spectra-smooth-back.zip"
  },
  {
    version: "2.2.2", date: "2026-12-06", url: "https://github.com/" + REPO + "/releases/tag/v2.2.2",
    body: "### Spectra v2.2.2 (222) - Glass Header Update\n\nThe top header now turns to glass when you scroll, matching the bottom bar.\n\n- Header goes see-through and blurs the content under it while you scroll (new Header Glass Blur toggle in Settings)\n- All feature pages now scroll under both the header and the bottom bar, no more black strip\n- Blur is skipped in battery saver and the header stays solid\n\n#### 🐛 Bug Fixes\n- **volume**: import spectra-volume-fix.zip"
  },
  {
    version: "2.2.1", date: "2026-12-06", url: "https://github.com/" + REPO + "/releases/tag/v2.2.1",
    body: "### Spectra v2.2.1 (221) - Polish & Bug Fixes Update\n\nFixed the black strip behind the bottom bar on feature pages.\n\n- Page content now scrolls under the blurred floating bar, like on Home and Settings\n\n#### 🐛 Bug Fixes\n- **ui**: import spectra-navbar-fix.zip (v2.2.1)"
  },
  {
    version: "2.2", date: "2026-12-06", url: "https://github.com/" + REPO + "/releases/tag/v2.2",
    body: "### Spectra v2.2 (220) - Material 3 Expressive Polish Update\n\n- Replaced bordered color swatches in `SpectraTransientSurfaces.kt` with tonal `Surface` rings for consistent borderless M3E styling.\n\n#### ✨ New Features\n- **apppatcher**: add non-root Xposed App Patcher based on NPatch\n- import v2.1.4 changes (app controls, flagship unlocks, lookback)\n- replace synthesized sounds with AOSP recorded UI sounds\n- built-in ADB connection as an alternative to Shizuku\n- **studio**: replace App Profiles with Spectra Studio (2.1.2)\n- **profiles**: OS-aware profiles for One UI, import/export (2.1.1)\n\n#### 🐛 Bug Fixes\n- **m3e**: use ToggleButtonShapes in ExpressiveButtonGroup\n- **m3e**: fix M3 1.5.0 API calls and add ShellInputValidatorTest\n- **m3e**: resolve Material 3 1.5.0 import and API mismatches\n- **apppatcher**: fix remaining compile errors in AppPatcherScreen and HomeScreen\n- **apppatcher**: align Petal component parameters in AppPatcherScreen\n- **adb**: replace sun.security.x509 with pure DER X.509 cert generation\n- **build**: add --add-exports=java.base/sun.security.x509=ALL-UNNAMED to gradle.properties\n- **build**: export sun.security.x509 for Kotlin compiler\n- **build**: keep Java 17 for sun.security.x509 compatibility\n- **build**: allow libadb's spake2 group from JitPack\n\n#### 🎨 UI / Design\n- **m3e**: replace bordered color swatches with tonal Surface rings\n- **m3e**: add PetalTooltipBox with caret and apply in AppPatcherScreen\n- **m3e**: restyle PetalGroupTextFieldRow with TextFieldDefaults tonal colors\n- **m3e**: migrate ExpressiveButtonGroup to official ToggleButton with shape morphing\n\n#### 🔧 Chores\n- **deps**: upgrade material3 to 1.5.0 stable and remove unused Slider import\n- **changelog**: auto-update changelog for v2.1.5 [skip ci]\n- **ci**: update actions/upload-artifact to v6 (Node.js 24)\n- **changelog**: auto-update changelog for v2.1.4 [skip ci]\n- **build**: update Gradle to 9.9.3, Java to 21, and targetSdk to 37\n- **changelog**: auto-update changelog for v2.1.2 [skip ci]\n- **changelog**: auto-update changelog for v2.1.1 [skip ci]\n\n### Included Beta Changes\n\n#### v2.1.1 - OS Profiles Update\nApp Profiles can now carry options for your phone's OS, starting with Samsung One UI.\n- New experimental One UI and status bar options per app (needs Shizuku)\n- New import and export for app profiles\n\n#### v2.1.2 - Spectra Studio Update\nSpectra Studio replaces App Profiles with a customization hub for your phone's OS.\n- New studios with standard Android options and extras for some brands (experimental, needs Shizuku)\n- Restore a single studio or everything Studio changed\n- App Profiles has been removed, so saved per-app profiles no longer apply\n\n#### v2.1.3 - Polish & Bug Fixes Update\nTwo features no longer fail for reasons Android never allowed.\n- HyperOS Advanced Blur now applies correctly instead of always reporting a failure.\n- LookBack tells you up front when Android 14 or newer will refuse a downgrade, instead of ending in an install error.\n\n#### v2.1.4 - App Controls Update\nA new screen to control one app at a time, using official Android commands only.\n- New App Controls: allow or restrict background activity for an app.\n- Turn battery optimisation off or on for an app.\n- Set a per-app language on Android 13 and newer (the app must support it).\n\n#### v2.1.5 - App Patcher Update\n- Added **App Patcher** in Developer & Power: non-root Xposed APK patcher based on NPatch (GPL-3.0).\n- Supports selecting an installed app or external APK, optionally embedding Xposed module APKs, re-signing, and installing via Shizuku/ADB `pm install`.\n\n#### v2.1.6 - Material 3 Stable Update\n- Upgraded `androidx.compose.material3` from `1.5.0-alpha22` to stable `1.5.0` and removed an unused `Slider` import in `WidgetSettingsScreen`.\n\n#### v2.1.7 - Toggle Buttons Update\n- Updated `ExpressiveButtonGroup` in `SpectraControls.kt` to use the official Material 3 `ToggleButton` family with shape morphing while keeping all 21 calling screens unchanged.\n\n#### v2.1.8 - Text Field Polish Update\n- Restyled `PetalGroupTextFieldRow` in `SpectraContainment.kt` using Material 3 `TextField` and `TextFieldDefaults` tonal colors with an inside label while keeping all parameters and positional shapes unchanged.\n\n#### v2.1.9 - Tooltips Update\n- Added `PetalTooltipBox` in `SpectraTransientSurfaces.kt` using Material 3 1.5.0 `PlainTooltip` with `TooltipDefaults.caretShape()` and applied it to `AppPatcherScreen`.\n- Skipped `FloatingActionButtonMenu` because existing FABs (such as `WalkieTalkieScreen`) are single-action."
  },
  {
    version: "2.1.5", date: "2026-12-06", url: "https://github.com/" + REPO + "/releases/tag/v2.1.5",
    body: "### Spectra v2.1.5 (215) - App Patcher Update\n\n- Added **App Patcher** in Developer & Power: non-root Xposed APK patcher based on NPatch (GPL-3.0).\n- Supports selecting an installed app or external APK, optionally embedding Xposed module APKs, re-signing, and installing via Shizuku/ADB `pm install`.\n\n#### ✨ New Features\n- **apppatcher**: add non-root Xposed App Patcher based on NPatch\n\n#### 🐛 Bug Fixes\n- **apppatcher**: fix remaining compile errors in AppPatcherScreen and HomeScreen\n- **apppatcher**: align Petal component parameters in AppPatcherScreen"
  },
  {
    version: "2.1.4", date: "2026-12-06", url: "https://github.com/" + REPO + "/releases/tag/v2.1.4",
    body: "### Spectra v2.1.4 (214) - App Controls Update\n\nA new screen to control one app at a time, using official Android commands only.\n\n- New App Controls: allow or restrict background activity for an app.\n- Turn battery optimisation off or on for an app.\n- Set a per-app language on Android 13 and newer (the app must support it).\n\n#### ✨ New Features\n- import v2.1.4 changes (app controls, flagship unlocks, lookback)"
  },
  {
    version: "2.1.2", date: "2026-12-05", url: "https://github.com/" + REPO + "/releases/tag/v2.1.2",
    body: "### Spectra v2.1.2 (212) - Spectra Studio Update\n\nSpectra Studio replaces App Profiles with a customization hub for your phone's OS.\n\n- New studios with standard Android options and extras for some brands (experimental, needs Shizuku)\n- Restore a single studio or everything Studio changed\n- App Profiles has been removed, so saved per-app profiles no longer apply\n\n#### ✨ New Features\n- **studio**: replace App Profiles with Spectra Studio (2.1.2)"
  },
  {
    version: "2.1.1", date: "2026-12-05", url: "https://github.com/" + REPO + "/releases/tag/v2.1.1",
    body: "### Spectra v2.1.1 (211) - OS Profiles Update\n\nApp Profiles can now carry options for your phone's OS, starting with Samsung One UI.\n\n- New experimental One UI and status bar options per app (needs Shizuku)\n- New import and export for app profiles\n\n#### ✨ New Features\n- **profiles**: OS-aware profiles for One UI, import/export (2.1.1)"
  },
  {
    version: "2.1", date: "2026-12-04", url: "https://github.com/" + REPO + "/releases/tag/v2.1",
    body: "### Spectra v2.1 (210) - The End of The Beginning\n\nIntroduces Spectra's pre-release (beta) program, unified versioning, and a wave of polish across volume, security, and updates.\n\n- **Beta program & unified versioning**: 2-part versions (`2.1`) are stable and 3-part versions (`2.1.1`) are beta, with unified `versionCode` (`major*100 + minor*10 + patch`) across all flavors.\n- **In-app updater**: Join the beta program from App Updates with a clear downgrade warning, Beta badges, and highest-version selection.\n- **Intruder Selfie**: Capture a photo on failed unlock attempts with a dedicated management screen.\n- **Volume panel**: Fixed slider jumps during touch, added outside-tap dismissal, and added a DND access prompt when needed.\n- **CI**: Fixed release APK publishing and optimized conditional Captions Addon builds.\n\n#### ✨ New Features\n- **release**: add pre-release (beta) system and ship v2.1 (The End of The Beginning)\n\n#### 🐛 Bug Fixes\n- **ui**: add missing Material3 imports in AppUpdatesScreen\n\n#### ⚙️ CI / Build\n- fix job-level if expression in android_build.yml"
  },
  {
    version: "2.0", date: "2026-12-04", url: "https://github.com/" + REPO + "/releases/tag/v2.0",
    body: "### Spectra v2.0 (200)\n\n#### ✨ New Features\n- **support**: add Telegram channel and group to README, Settings and Updates\n- **updates**: real changelogs with search and filters, live alerts, M3E cards\n- **welcome**: M3E welcome screen with animated changelogs from release notes\n\n#### 🐛 Bug Fixes\n- **welcome**: show once per update and not again after Reset all"
  },
  {
    version: "1.15.0", date: "2026-12-04", url: "https://github.com/" + REPO + "/releases/tag/v1.15.0",
    body: "### Spectra v1.15.0 (200) - Volume Panel Refresh Update\n\nA cleaner, calmer volume panel with proper Android 17 and Android 15 layouts.\n\n- The panel now hides by itself like the system one and stays open while you touch it\n- More options (media keys, boost, DND, output, per-app, sleep) start closed; open them from the panel or turn on \"Open More Options by Default\"\n- Settings and Done are now an M3E connected button group, with Live Caption as a toggle in the middle\n- Fixed the sheet being cut off by the status bar and navigation bar\n- Fixed the faint square edge around the side bar when blur is on\n- Sheet sliders now share the side bar's split-track look\n\n#### ✨ New Features\n- **powermenu**: real Spectra power menu with Assistant and Cover triggers\n- **navbar**: pill follows back swipe from tab pages to Home\n\n#### 🐛 Bug Fixes\n- **powermenu**: remove unsupported supportsLaunchFromKeyguard attribute\n- **powermenu**: use PetalTonalButton instead of OutlinedButton\n- **volume**: use Icons.Rounded.SettingsIcon\n- **volume**: clean up SettingsIcon import\n- **volume**: alias Icons.Rounded.Settings as SettingsIcon\n- **volume**: add Icons.Rounded.Settings import\n- **volume**: restore ClosedCaptionOff import\n- **volume**: add missing Icons.Rounded.Settings import\n- **volume**: import spectra-volume-panel-fix"
  },
  {
    version: "1.14.1", date: "2026-12-04", url: "https://github.com/" + REPO + "/releases/tag/v1.14.1",
    body: "### Spectra v1.14.1 (199) - Polish & Bug Fixes Update\n\nBack navigation now looks the same everywhere.\n\n- Back blur stays visible while you drag and follows your Blur Strength and Backdrop Dim settings.\n- No more second ghost navigation bar behind the page during a back swipe.\n- Back button and back swipe now use matching motion.\n\n#### ✨ New Features\n- **extradim**: add Extra Dim feature from Bhanu7773-dev/extradim\n\n#### 🐛 Bug Fixes\n- **back**: consistent predictive back with settings-driven blur, no ghost nav bar\n- **ui**: enable predictive back and clear depth blur on bottom-navbar pages\n\n#### 🎨 UI / Design\n- **captionaddon**: use Spectra M3E containment, solid icons, borderless segmented buttons, and hide from launcher\n- **captionaddon**: redesign with M3E containment, icons, segmented buttons; only build changed modules"
  },
  {
    version: "1.14.0", date: "2026-12-03", url: "https://github.com/" + REPO + "/releases/tag/v1.14.0",
    body: "### Spectra v1.14.0 (198) - Expressive Widgets Update\n\nSpectra's home screen widgets have been rebuilt with Jetpack Glance and can now be customised.\n\n- Redesigned Quick Toggles, Status & Cache and Private DNS widgets\n- New Soundscapes, Battery Ring, App Freezer and Tool Launcher widgets\n- Customise colors, shapes, layout and content in Settings, or per widget\n- Previews in the system widget picker\n\n#### ✨ New Features\n- **widgets**: import spectra-widgets-v1.14.0 with M3E & HomeScreen fixes\n- featured carousel and reorganised sections on the home screen\n\n#### 🐛 Bug Fixes\n- **widgets,ci**: add Glance deps and only build :captionaddon when changed\n- **ui,ci**: fix HomeScreen toList() and label main/optional-captions APKs"
  },
  {
    version: "1.12.1", date: "2026-12-03", url: "https://github.com/" + REPO + "/releases/tag/v1.12.1",
    body: "### Spectra v1.12.1 (196) - Modular Live Caption Add-on Update\n\nMoved offline Live Caption (Vosk + JNA) into an optional signed add-on APK to keep the main Spectra app small.\n\n- Main Spectra APK no longer bundles Vosk or JNA, shrinking the download size back to ~8 MB.\n- Added optional `Spectra Captions` add-on (`arm64-v8a` & `armeabi-v7a`) with signature-verified IPC and in-app installer.\n- Self-updater now filters out add-on APKs when checking for main Spectra updates.\n\n#### ✨ New Features\n- **livecaption**: move offline Live Caption into optional :captionaddon APK"
  },
  {
    version: "1.12.0", date: "2026-12-03", url: "https://github.com/" + REPO + "/releases/tag/v1.12.0",
    body: "### Spectra v1.12.0 (195) - Volume Styles & Live Caption Update\n\nA new Android 15 volume slider, plus fixes for the volume panel.\n\n- New Android 15 style slider, selectable next to Android 17\n- Fixed a crash when opening more options on the volume panel\n- Android 17 slider has a cleaner split track and handle\n- Sliding now follows your finger from the first touch\n- Holding a volume key now keeps changing the volume\n- Always-on background blur on both volume panel styles\n- New offline Live Caption, from its own screen or the volume panel\n- Side slider now controls the sound that is active (media, call, ring or alarm)\n- Volume keys are left to the system during ringing calls and alarms\n- Expanded panel adds media controls, volume boost, Do Not Disturb, output, per-app and sleep timer\n\n#### ✨ New Features\n- import spectra-v1.12.0-full\n- import spectra-v1.12.0-all-changes\n\n#### 🐛 Bug Fixes\n- **volume**: qualify BoxWithConstraints.maxWidth receiver\n- **volume**: qualify BoxWithConstraints.maxWidth receiver\n- **ui**: add calculateStartPadding/calculateEndPadding imports\n- **ui**: import spectra-navbar-files"
  },
  {
    version: "1.11.1", date: "2026-12-03", url: "https://github.com/" + REPO + "/releases/tag/v1.11.1",
    body: "### Spectra v1.11.1 (194) - Polish & Bug Fixes Update\n\nClearer 5G SA control in Signal Lock.\n\n- 5G SA only now asks for confirmation\n- Mobile network mode is read back after each change\n\n#### ✨ New Features\n- **signallock**: import signal-lock-sa-update (v1.11.1)"
  },
  {
    version: "1.11.0", date: "2026-12-03", url: "https://github.com/" + REPO + "/releases/tag/v1.11.0",
    body: "### Spectra v1.11.0 (193) - Signal Lock Update\n\nSwitcher 5G is now Signal Lock, with a working Wi-Fi band lock.\n\n- Lock a network to 5/6 GHz or 2.4 GHz, with automatic fallback\n- Background watcher that re-arms after reboot\n- Mobile network mode now uses Android's phone service (Shizuku)\n- Redesigned Material 3 Expressive page\n\n#### ✨ New Features\n- **signallock**: import spectra-signal-lock-changes (v1.11.0)"
  },
  {
    version: "1.10.0", date: "2026-12-03", url: "https://github.com/" + REPO + "/releases/tag/v1.10.0",
    body: "### Spectra v1.10.0 (192) - Smart Updater Update\n\nSpectra now updates itself: it finds new releases, downloads them and installs them in the background, with a fresh updater screen and full changelogs.\n\n- New App updates screen in Material 3 Expressive with an update banner, live download progress and expandable \"What's new\" cards\n- Automatic install: new versions download over Wi-Fi and install on their own (silently with Shizuku, or with the Android installer)\n- Changelogs for every version you skipped, plus a \"Spectra updated\" notification after each update\n- Resumable downloads with checksum, package and version checks before anything is installed\n- Choose how often Spectra checks, Wi-Fi only, and whether to include pre-releases\n- Removed the old update checker, tracked-repo updater and its settings\n- Fixed the missing install permission that stopped in-app updates from installing\n\n#### ✨ New Features\n- **updater**: import spectra-smart-updater (v1.10.0)\n\n#### 🐛 Bug Fixes\n- update AutoMirrored icon imports\n\n#### 🔧 Chores\n- fix deprecated AutoMirrored icon and unnecessary !! warnings\n- **changelog**: auto-update changelog for v1.9.1 [skip ci]"
  },
  {
    version: "1.9.1", date: "2026-12-03", url: "https://github.com/" + REPO + "/releases/tag/v1.9.1",
    body: "### Spectra v1.9.1 (191)"
  },
  {
    version: "1.9.0", date: "2026-12-03", url: "https://github.com/" + REPO + "/releases/tag/v1.9.0",
    body: "### Spectra v1.9.0 (159) - Fake Call Redesign Update\n\nFake Call now has a full Android 17 style call screen, built with Material 3 Expressive.\n\n- New incoming and in-call screens with an expressive avatar, pill action buttons and a swipe-to-answer option\n- In-call tools: speaker and Bluetooth routing, mute, hold, keypad with tones, add call and a recording indicator\n- Reply with a message, remind me later, silence the ringer and spam-caller warning\n- Shows over the lock screen and wakes the display; minimizing leaves the status bar call chip\n- New \"System call\" engine registers a real self-managed Telecom call\n- Caller photo, custom ringtone, voice audio, auto-end timer and a live preview\n- Scheduled calls now fire even after the app is closed\n- Fixed the call service permissions required on Android 14+\n\n#### ✨ New Features\n- **fakecall**: import M3E Fake Call overhaul (v1.9.0)\n- **osblur**: add OS Level Blur toggle for supported devices\n\n#### 🐛 Bug Fixes\n- **ui**: wire onBack in PermissionSetupScreen and persist TaskManager interval\n- resolve Fake Call FGS crash, guard startActivity calls, offload PipHelper\n- **osblur,freezer**: fix OsBlur build and route AppFreezer through Shizuku\n\n#### 🎨 UI / Design\n- **nav**: add springy entrance and mode/FAB transitions to floating navbar\n- **nav**: use transparent scrim for progressive bottom blur on all pages\n- **nav**: keep bottom blur on subpages, remove dark scrim\n- **nav**: disable bottom blur scrim on subpages\n\n#### ⚙️ CI / Build\n- remove unit test step from release build workflow"
  },
  {
    version: "1.8.1", date: "2026-12-03", url: "https://github.com/" + REPO + "/releases/tag/v1.8.1",
    body: "### Spectra v1.8.1 (158) - Polish & Bug Fixes Update\n\nMixed Audio now uses the Spectra card style and fits on one row.\n\n- Fixed the \"Focus: Deny\" button squeezing into a tall narrow column\n- App cards use Spectra icon badges, a mute switch and a connected focus button group\n\n#### ✨ New Features\n- add AR Enabler page for ARCore checks and install\n\n#### 🐛 Bug Fixes\n- clip Home card watermark glyphs to the card\n- set compileSdkMinor 1 for Compose UI 1.13 build\n- seamless nav bar back-swipe fold and real progressive navbar blur\n- **ui**: remove full-screen Modifier.blur in spectraBottomBlur\n\n#### 🎨 UI / Design\n- rebuild Mixed Audio app cards with Spectra components and fix focus button layout\n- **settings**: remove back arrow from Settings header\n\n#### 📝 Docs\n- add Play Protect installation notes"
  },
  {
    version: "1.7.1", date: "2026-12-03", url: "https://github.com/" + REPO + "/releases/tag/v1.7.1",
    body: "### Spectra v1.7.1 (153) - Essentials Navbar & Polish Update\n\nThe bottom bar now looks and moves exactly like Essentials, and the back swipe finally behaves.\n\n- New primary coloured floating toolbar with a liquid sliding pill and animated tab icons\n- Pages morph the tabs into a back button with the page title, with a shared-bounds transition\n- Swiping back folds the title away and keeps a single back arrow, no more doubled or broken arrows\n- Search and Home shortcut buttons share the same Essentials style\n\n#### ✨ New Features\n- **nav**: import SpectraFloatingNavBar and apply essentials navbar patch\n- **ui**: enable in-app Gaussian blur in spectraBottomBlur independent of OS blur\n\n#### 🐛 Bug Fixes\n- **volume**: consume volume key events and adjust stream silently to hide system panel"
  },
  {
    version: "1.7.0", date: "2026-12-02", url: "https://github.com/" + REPO + "/releases/tag/v1.7.0",
    body: "### Spectra v1.7.0 (152) - M3E Volume & Power Update\n\nThe volume panel and power menu now match Android 17, and they finally work the way they should.\n\n- New side volume bar and bottom sheet with docked layout, real blur and a fixed icon slot on every slider\n- The expanded sheet stays open until you tap Done or outside it\n- Smoother dragging, no more jumping between volume steps\n- Hardware volume keys open the panel when the switch is on\n- Power off, Restart and Lockdown now work with Shizuku, root or the accessibility service\n- Fresh 2x2 power menu with a spring animation, and a live preview in Volume & Power\n\n#### ✨ New Features\n- **volume**: import spectra-volume-power"
  },
  {
    version: "1.6.0", date: "2026-12-02", url: "https://github.com/" + REPO + "/releases/tag/v1.6.0",
    body: "### Spectra v1.6.0 (151) - Essentials Navbar Update\n\nA new floating bottom bar with real blur, a ghost-shaped search button and back-swipe animation.\n\n- New liquid sliding pill for Home and Settings tabs\n- Real gaussian blur on the content behind the bar (toggle in Settings)\n- Floating ghost-shaped search button replaces the search bar on Home\n- The bar now shows on every page with a back button and the page title\n- Swiping back shrinks the bar into an arrow that follows your finger\n\n#### ✨ New Features\n- **nav**: import spectra-navbar-changes\n- **backtap**: add accelerometer BackTapDetector, Triple Tap, Sensitivity & Gates\n- **notifications**: add Android 16+ Live Actions with 5s auto-dismiss & deduplication\n- **nav**: add M3E floating 2-tab navbar with blur & predictive back arrow, remove top Settings icon\n- **volume**: add per-app volume control via Shizuku and Quick Settings tile\n- **volume**: Android 17 M3E volume bar, expanded sheet & 2x2 power menu\n- **onboarding**: show welcome/changelog only on first launch or after app update\n- **home**: add Home Card Watermark Glyphs toggle (default off)\n- **device-info**: upgrade DeviceInfoScreen with RvSystem Monitor M3E cards & glyph watermarks\n- **ui**: add M3E PetalSkeletonGroup and wire into ActivityStudioScreen\n\n#### 🐛 Bug Fixes\n- **ui**: replace remaining radioRow in DoubleTapBackScreen\n- **ui**: use PetalGroupRadioRow in DoubleTapBackScreen\n- **build**: resolve duplicate doubleTapBackApp, AppPickerDialog, and SpectraBottomBlur\n- **ui**: tighten home watermark glyph size and offset to prevent overflow\n- **ui**: use PetalSlider in VolumeStylesScreen\n- **build**: use Notifications icon in SettingsScreen and Slider in VolumeStylesScreen\n- **build**: fix Alignment import in Navigation and PetalRowGroup DSL in VolumeStylesScreen\n- **ui**: use FilledTonalButton instead of OutlinedButton in VolumeStylesScreen\n- **ui**: support solid icon badges in PetalSettingsToggleRow across all settings\n- **ui**: add missing Modifier.clip import in HomeScreen\n- **terminal**: use runCommandWithOutput().second and PetalText.sectionHeader\n- **build**: import PetalSkeletonGroup to avoid shadowing by AppEntry 'app' variable\n- **build**: add animateFloat import to SpectraTransientSurfaces\n- **build**: add animateFloat & offset imports and fix Column skeleton in ActivityStudioScreen\n\n#### 🎨 UI / Design\n- app-wide solid icon badges by default, cleaner home glyph cards, M3E changelog icons\n\n#### ♻️ Refactors\n- **local-adb**: recreate TerminalScreen in pure M3E UI and fix header overflow\n\n#### 🗒 Other\n- build: suppress AGP sdk.dir warning in gradle.properties\n- site: use Material Symbols Rounded icons in changelog section headers"
  },
  {
    version: "1.5.0", date: "2026-12-02", url: "https://github.com/" + REPO + "/releases/tag/v1.5.0",
    body: "### Spectra v1.5.0 (150)\n\n#### ✨ New Features\n- **haptics**: add Ever Haptics download card & remove Designed by Vanshu label\n- **local-adb**: upgrade TerminalScreen to Local ADB with bookmarks, history, search & copy\n- **a11ymanager**: integrate Accessibility Manager with toggle & keep-alive\n- **permissions**: include SpectraAccessibilityService in ADB & Shizuku grant-all script\n- **permissions**: include Notification Listener in ADB & Shizuku grant-all script\n- **onboarding**: add M3E feature highlights and ADB permissions setup to welcome screen\n- **permissions**: add Grant All via ADB command & Shizuku runner in Settings\n\n#### 🐛 Bug Fixes\n- **launch**: wait for DataStore before showing Quantum splash to prevent flash\n- **build**: fix ShizukuProcessHelper.runCommand Boolean return & Toast in AppUpdatesViewModel\n- **build**: add onClick to MainActivity PetalGroupRow & add Shizuku install to AppUpdater\n- **manifest**: remove unused sensitive permissions flagged by Play Protect (#2)\n- **build**: add Row, PetalGroupRow, PetalTonalButton imports in MainActivity\n- **build**: use PetalDialog signature and add missing fillMaxWidth import\n- **build**: add missing Compose imports and enable Gradle config cache + 4 R8 workers\n- **ui**: restore M3E expressive header and add toggle in Settings\n\n#### ♻️ Refactors\n- **ui**: remove SpectraSignatureFooter from HomeScreen and SettingsScreen\n\n#### 📝 Docs\n- **licenses**: add Accessibility-Manager and aShellYou attributions to THIRD_PARTY.md"
  },
  {
    version: "1.4.1", date: "2026-12-02", url: "https://github.com/" + REPO + "/releases/tag/v1.4.1",
    body: "### Spectra v1.4.1 (123) - Stability Update\n\nFixes a build error introduced with Chromatica.\n\n- Fixed release build failing on missing imports\n- Chromatica tile icon now resolves correctly on the home screen\n\n#### ✨ New Features\n- add Chromatica system Monet theming (root & non-root, boot restore)\n- **flagship**: add visual previews for flagship tweaks\n- AOD style picker, verified SystemUI restart/force-stop, exact reset\n- Oplus effects, AOD picker, verified SystemUI restart and exact reset\n\n#### 🐛 Bug Fixes\n- add missing imports breaking release build\n- **flagship**: detect blocked settings writes, verify writes by read-back, merge duplicate tweaks\n- **site**: repair changelog.js syntax error and escape bug in update_changelog_js.py\n\n#### 🔧 Chores\n- hide website and helper files from GitHub language stats\n\n#### 📝 Docs\n- **readme**: organize buttons/badges and make mockups full-width\n\n#### 🗒 Other\n- Chromatica: use PetalTonalButton for reset (fix CI guardrail)\n- Private DNS: use PetalGroupTextFieldRow in add-provider dialog (fix CI guardrail)\n- Official M3E motion tokens, button morph, wavy progress\n- Private DNS: editable providers, cycle mode, shared switcher\n- Fix segmented button labels and rework QS tile icons/behavior"
  },
  {
    version: "1.3.0", date: "2026-12-02", url: "https://github.com/" + REPO + "/releases/tag/v1.3.0",
    body: "### Spectra v1.3.0 (121) - Cache Cleaner & Debloater Update\n\nA rebuilt Cache Cleaner with a new Junk Files tab, and a safer, more capable Debloater.\n\n- **Fixed:** Cache Cleaner now really runs through Shizuku. It used to run as Spectra's own user and call a command that does not exist, so nothing was cleared\n- **New:** per-app cache sizes in one fast pass, \"Clean all caches\" in a single step, and freed-space reporting\n- **New:** Junk Files tab (inspired by LTE Cleaner FOSS): logs, temp files, empty folders, ad/tracker leftovers, installers and orphaned app folders, with review, whitelist, custom regex rules and daily/weekly scheduling\n- **Fixed:** Debloater disable now uses `pm disable-user`, so it works on system apps; restore targets user 0\n- **New:** Debloater confirmations for risky tiers, protected apps (launcher, keyboard, Shizuku, core system), state and source filters, select-all, result summary and one-tap Undo\n\n#### ✨ New Features\n- rebuild Cache Cleaner via Shizuku, add Junk Files tab, upgrade Debloater\n\n#### 🐛 Bug Fixes\n- **services**: stop foreground-service crashes, restore Flows after boot\n\n#### 🎨 UI / Design\n- restore v1.1.0 primary/secondary/tertiary PetalBadgeVariant icon colors in HomeScreen\n- restore v1.1.0 ExpressiveIconButton and PetalGroupIconBadge icon design\n- flat Material 3 Expressive redesign with Petal containment"
  },
  {
    version: "1.2.0", date: "2026-12-01", url: "https://github.com/" + REPO + "/releases/tag/v1.2.0",
    body: "### Spectra v1.2.0 (120) - Polish & Bug Fixes Update\n\nSecurity hardening, crash fixes, a more reliable updater and a new one-tap GPU Renderer tile.\n\n- **New:** GPU Renderer Quick Settings tile - switch Vulkan / OpenGL in one tap, verified by read-back (also listed in Custom QS Tiles)\n- **Better:** GPU renderer restore after reboot now retries with backoff and also handles quick-boot broadcasts\n- **Security:** Flows no longer listen on an exported receiver, Intent Shell has a global brute-force lockout, and Debloater / App Profiles shell arguments are validated and quoted\n- **Fixed:** crashes in the app icon picker, boot-time service start and the Hail unsuspend receiver; battery screens no longer risk a divide-by-zero\n- **Fixed:** app updater now has network timeouts, closes streams and deletes incomplete downloads\n- **Fixed:** Flagship Unlocks \"SkiaVK\" reset now clears the override instead of forcing OpenGL\n- **Dev:** repaired the unit tests, added JUnit, and CI now runs them\n\n#### 📝 Docs\n- **release**: add named update for v1.2.0 and release-notes rule\n\n#### 🗒 Other\n- fix+feat: security hardening, crash fixes, updater timeouts, GPU Renderer QS tile with boot retry, repair unit tests"
  },
  {
    version: "1.1.0", date: "2026-12-01", url: "https://github.com/" + REPO + "/releases/tag/v1.1.0",
    body: "### Spectra v1.1.0 (110)\n\n#### ✨ New Features\n- **renderer**: GPU Renderer — switch the system graphics API between Vulkan and OpenGL via Shizuku (`debug.hwui.renderer`), verified by read-back, with optional SystemUI soft-restart, reset to system default, and automatic restore after reboot (inspired by GAMA)\n\n#### 🐛 Bug Fixes\n- **ui**: pass the required `onClick` to `PetalGroupRow` in Install Quarantine and Temporary Permissions, fixing the release build\n\n#### 📝 Docs\n- **readme**: add the Get it on Orion Store badge and GPU Renderer feature entry; credit GAMA in THIRD_PARTY.md"
  },
{
    version: "1.0.7", date: "2026-12-01", url: "https://github.com/" + REPO + "/releases/tag/v1.0.7",
    body: "#### ✨ New Features\n" +
      "- **flows**: Spectra Flows — trigger → action automations (charger, battery, screen, headset, airplane mode → torch, ringer, DND, volume, launch app, notification, Shizuku shell)\n" +
      "- **profiles**: App Profiles — per-app refresh rate, ringer, DND, media volume and brightness that revert when you leave the app\n" +
      "- **notifications**: Notification Hub — local notification history log with dismiss/snooze rules by app or keyword\n" +
      "- **activity-studio**: Activity Studio — browse every activity of any app, launch private ones via Shizuku, pass action/data/extras, pin home-screen shortcuts, favorites, and a new Flows \"Launch activity\" action\n"
  },{
    version: "1.0.6", date: "2026-11-30", url: "https://github.com/" + REPO + "/releases/tag/v1.0.6",
    body: "#### 🎨 UI / Design\n" +
      "- **ui**: unify theming on SpectraExpressiveTheme, drop borders, remove dead Hail legacy code\n"
  },{
    version: "1.0.5", date: "2026-11-30", url: "https://github.com/" + REPO + "/releases/tag/v1.0.5",
    body: "#### ✨ New Features\n" +
      "- **reviews**: require 60s account age before first review (anti-spam)\n" +
      "- **reviews**: rate & review on website and app via Firebase\n" +
      "#### 🐛 Bug Fixes\n" +
      "- **reviews**: use PetalGroupTextFieldRow to satisfy M3E guardrails\n" +
      "#### ⚙️ CI / Build\n" +
      "- take version from build.gradle.kts instead of run number; set 1.0.4 (104)\n"
  },{
    version: "1.0.0", date: "2026-11-01", url: "https://github.com/" + REPO + "/releases",
    body: "### Material 3 Expressive architecture\n" +
      "* **Animated app icon and Quantum launch**: Android 12+ animated Spectra Prism splash that dissolves into the `SpectraQuantumSplashScreen` glyph stream.\n" +
      "* **Bloom morphing background**: `androidx.graphics.shapes.Morph` canvas background with `PetalSpring` motion and Reduce Motion support.\n" +
      "* **Petal containment UI**: every screen follows `SpectraScaffold` → `PetalSettingsSection` → `PetalRowGroup` with positional shapes and no dividers.\n" +
      "* **Predictive back**: native Android 14+ back progress via `SpectraPredictiveBackContainer`.\n" +
      "### Features\n" +
      "* **Gestures & power**: Shake for Torch, Twist for Camera, Double Tap Back, Flip to DND, Charging Animation, Screen-Off Actions.\n" +
      "* **Audio, haptics & soundscapes**: 5-band Equalizer, Volume Booster, Volume Styles, Custom Haptics and Sounds, Focus Soundscapes, Music Reactive Light and Leveler.\n" +
      "* **Visuals & media lab**: 15+ Quick Settings tiles, Screensaver, offline Image Upscaler, Display Scaling, Secondary Display, Eye Dropper.\n" +
      "* **System & Shizuku**: App Freezer (Hail engine), Flagship Unlocks, Hardware Benchmark, Battery Health, Charge Limit, Task Manager, Cache Cleaner, Terminal, Shizuku Bridge.\n" +
      "* **Security & diagnostics**: APK Auditor, Privacy Guard, Sensor Lab, LAN Inspector, Device Info, Walkie Talkie, Fake Call, Security Motion Alert.\n" +
      "### Build & CI\n" +
      "* Kotlin `2.4.21`, Compose BOM `2026.09.00`, Material 3 `1.5.0-alpha22`, AGP `9.5.1`.\n" +
      "* GitHub Actions verifies M3E UI guardrails (`check_m3e_ui.sh`) and wiring (`check_wiring.py`) before signing the release APK."
  }];
  var mount = document.getElementById("releases"); if (!mount) return;
  var status = document.getElementById("changelog-status");

  function esc(s) { return String(s).replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;"); }
  function inline(s) {
    return esc(s)
      .replace(/`([^`]+)`/g, "<code>$1</code>")
      .replace(/\*\*([^*]+)\*\*/g, "<strong>$1</strong>")
      .replace(/\[([^\]]+)\]\((https?:[^)\s]+)\)/g, '<a href="$2" rel="noopener">$1</a>');
  }
  function stripEmoji(s) { return s.replace(/^[^\p{L}\p{N}\[]+/u, "").trim(); }
  function sectionIconName(title) {
    var t = (title || "").toLowerCase();
    if (t.indexOf("feature") !== -1) return "auto_awesome";
    if (t.indexOf("bug") !== -1) return "bug_report";
    if (t.indexOf("perf") !== -1) return "speed";
    if (t.indexOf("ui") !== -1 || t.indexOf("design") !== -1) return "palette";
    if (t.indexOf("refactor") !== -1) return "recycling";
    if (t.indexOf("chore") !== -1) return "build";
    if (t.indexOf("ci") !== -1 || t.indexOf("build") !== -1) return "settings";
    if (t.indexOf("doc") !== -1) return "description";
    if (t.indexOf("checksum") !== -1) return "lock";
    return "new_releases";
  }
  function parseBody(md) {
    var groups = [], grp = null, stack = [], paras = [];
    (md || "").split(/\r?\n/).forEach(function (line) {
      var m;
      if ((m = line.match(/^#{1,4}\s+(.*)$/))) { grp = { title: stripEmoji(m[1]), items: [] }; groups.push(grp); stack = []; return; }
      if ((m = line.match(/^(\s*)[*-]\s+(.*)$/))) {
        if (!grp) { grp = { title: "Changes", items: [] }; groups.push(grp); }
        var depth = Math.floor(m[1].length / 2), node = { text: m[2], kids: [] };
        if (depth === 0 || !stack.length) { grp.items.push(node); stack = [node]; }
        else { var parent = stack[Math.min(depth, stack.length) - 1]; parent.kids.push(node); stack[depth] = node; stack.length = depth + 1; }
      } else if (line.trim() && !/^<|^---/.test(line.trim()) && !/^```/.test(line.trim())) {
        if (!grp) { grp = { title: "Notes", items: [] }; groups.push(grp); }
        grp.items.push({ text: line.trim(), kids: [], para: true });
      }
    });
    return groups.filter(function (g) { return g.items.length; });
  }
  function list(items) {
    return "<ul>" + items.map(function (i) { return "<li>" + inline(i.text) + (i.kids.length ? list(i.kids) : "") + "</li>"; }).join("") + "</ul>";
  }
  function fmt(d) { try { return new Date(d).toLocaleDateString(undefined, { year: "numeric", month: "long", day: "numeric" }); } catch (e) { return d; } }
  function render(rels, live) {
    mount.innerHTML = rels.map(function (r, i) {
      var groups = parseBody(r.body);
      var id = "v-" + esc(r.version);
      return '<article class="release" aria-labelledby="' + id + '"><div class="release__head">' +
        '<h2 class="release__ver" id="' + id + '">' + (/^\d/.test(r.version) ? "v" : "") + esc(r.version) + "</h2>" +
        (i === 0 ? '<span class="release__latest">Latest</span>' : "") +
        (r.pre ? '<span class="release__latest" style="background:var(--tertiary-container);color:var(--on-tertiary-container)">Beta</span>' : "") +
        (r.date ? '<time datetime="' + esc(r.date) + '">' + esc(fmt(r.date)) + "</time>" : "") + "</div>" +
        (groups.length ? groups.map(function (g) { return '<section class="release__group"><h3><span class="material-symbols-rounded" aria-hidden="true" style="font-size:18px;vertical-align:-3px;margin-right:6px;">' + sectionIconName(g.title) + '</span>' + inline(g.title) + "</h3>" + list(g.items) + "</section>"; }).join("") : "<p>No notes for this release.</p>") +
        (r.assets ? '<p class="meta">' + r.assets + "</p>" : "") +
        '<p><a class="btn btn--sm btn--tonal" href="' + esc(r.url) + '" rel="noopener">View on GitHub</a></p>' +
        "</article>";
    }).join("");
    mount.setAttribute("aria-busy", "false");
    if (status) status.textContent = live ? "Fetched live from GitHub Releases just now." : "Could not reach GitHub, so this is the bundled copy.";
  }
  render(EMBEDDED, false);
  if (status) status.textContent = "Checking GitHub for releases…";
  if (!window.fetch) return;
  fetch(API, { headers: { Accept: "application/vnd.github+json" } })
    .then(function (r) { if (!r.ok) throw new Error(r.status); return r.json(); })
    .then(function (j) {
      var rels = (j || []).filter(function (r) { return !r.draft; }).map(function (r) {
        var apks = (r.assets || []).filter(function (a) { return /\.apk$/i.test(a.name); });
        var dl = apks.reduce(function (s, a) { return s + (a.download_count || 0); }, 0);
        var ver = String(r.tag_name || r.name || "").replace(/^v/i, "");
        var vParts = ver.split("-")[0].split(".");
        var isBetaVer = ver.indexOf("-") !== -1 || (vParts.length === 3 && parseInt(vParts[0], 10) >= 2);
        return { version: ver, date: r.published_at, url: r.html_url, body: r.body, pre: Boolean(r.prerelease || isBetaVer),
          assets: apks.length ? apks.length + " APK" + (apks.length > 1 ? "s" : "") + " · " + dl.toLocaleString() + " downloads" : "" };
      });
      if (rels.length) render(rels, true); else if (status) status.textContent = "No published releases on GitHub yet, so this is the bundled copy.";
    })
    .catch(function () { if (status) status.textContent = "Could not reach GitHub, so this is the bundled copy."; });
})();
