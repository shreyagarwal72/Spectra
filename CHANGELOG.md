# Spectra Changelog

## [v3.3] — 2027-01-02

### Spectra v3.3 (330)

#### 🌍 Localization (24 Languages — 100% Phrasebook Parity)
- Added full **102,212-row** phrasebook translations (`4,444` rows each) + `strings.xml`, `label_strings.xml`, and `widget_strings.xml` for **23 non-English languages**:
  - **Indian / South Asian:** Hindi (`hi`), Hinglish (`hi-Latn`), Bengali (`bn`), Malayalam (`ml`), Nepali (`ne`), Sinhala (`si`), Tamil (`ta`)
  - **Global Major:** Arabic (`ar`), German (`de`), Spanish (`es`), French (`fr`), Indonesian (`id`), Italian (`it`), Japanese (`ja`), Korean (`ko`), Dutch (`nl`), Polish (`pl`), Portuguese (Brazil) (`pt-BR`), Russian (`ru`), Turkish (`tr`), Ukrainian (`uk`), Vietnamese (`vi`), Simplified Chinese (`zh-CN`)
- Added **M3E searchable language picker** (`SpectraLanguageSheet`) in Settings & Welcome page with live search across native/English names and native intro greetings for all 24 languages.
- Added **`crowdin.yml`** for ongoing community translations across `main` and `m3e-refresh`.
- Refactored `SpectraTr.kt` for lazy on-demand phrasebook loading and updated `SpectraPhrasebookTest.kt` to automatically validate every `.tsv` file.

#### ✨ Material 3 Expressive (M3E) Refresh
- **Unified M3E design:** removed COUI and Glass preview themes in favor of a focused, cohesive M3E experience with rounder grouped rows (`28dp`/`8dp`), pill active rows, and official M3E components (`AlertDialog`, `Slider`, `SegmentedListItem`, `ToggleButton`, split buttons, icon buttons).
- **New M3E search:** typo-tolerant ranking, recents, suggestions, and highlights.
- **Expressive interactions:** hold-to-confirm, button loading states, Flows FAB menu, Clean split button, Freezer & Debloater floating selection toolbars, shape-changing hero badge, animated RAM counter, wavy ring gauges, pull-to-refresh, swipe-to-remove, and Home quick panel.
- **Sheets & onboarding:** bottom sheet popups with centered headers (model picker, tool info, Shizuku guide, Fake Shutdown PIN, filter sheet) and first-run tour.

#### 🐛 Bug Fixes & Polish
- Honoured *Blur During Back Gesture* setting and improved snow tilt visibility.
- Fixed reduce-motion pulse, touch targets, light dynamic color, and added confirmation dialog for *Apply All*.
- Added missing imports for flagship apply confirmation and kept `trailing` as the last `PetalGroupRow` parameter.

---


## [v3.2.4] — 2027-01-01

### Spectra v3.2.4 (324)

#### 🐛 Bug Fixes
- **captions**: download add-on from Spectra-Captions/releases/latest and trust standalone cert [skip ci]

---


## [v3.2.3] — 2027-01-01

### Spectra v3.2.3 (323)

#### ✨ New Features
- **captions**: trust standalone Spectra-Captions signing cert and lower min versionCode to 100
- **coui**: apply spectra-coui-tools2.patch (includes tools1 & tools2) [skip ci]
- **coui**: apply spectra-coui-backup.patch (includes navbar, settings, permissions, backup) [skip ci]
- **coui**: apply spectra-coui-all.patch [skip ci]

#### 🐛 Bug Fixes
- **manifest**: switch CAPTION_CONTROL to normal for standalone Spectra Captions [skip ci]
- **settings**: pass icon and position to COUI toggle row [skip ci]

---


## [v3.2.2] — 2027-01-01

### Spectra v3.2.2 (322)

#### ✨ New Features
- **welcome**: apply spectra-welcome-redesign.patch [skip ci]
- **launch**: make Shape Morph (M3E) the default splash animation
- **welcome**: apply welcome-all.patch (replacing welcome-m3e.patch)
- **welcome**: apply welcome-m3e.patch
- **launch**: apply splash-m3e.patch (M3E shape morph launch animation)
- **home,icon**: add Light Loop icon, sync splash geometry, and add one-row Expressive Home header
- **icon**: refine default launcher icon
- **miuix**: use Miuix text fields, buttons and dialog where Material was left
- **miuix**: import spectra-os4-glass.patch
- **miuix**: add OS4 glass libraries, capability gate and backdrop host
- **miuix**: import spectra-updated-files.zip
- **oneuix**: remove Satin theme completely and use Miuix Slider in Oneuix
- **oneuix**: wire containment, cards, Switch, Slider and BottomSheet
- **oneuix**: add Oneuix UI style using Apache-2.0 tokens
- **satin**: add distinct pill Switch, flat Slider, bordered Card and neutral NavBar
- **ui**: remove Glass UI completely and make Satin containment distinct from M3E
- **satin**: add clean-room Satin UI style (zero OEM assets)
- **miuix**: use Miuix TooltipBox and add UI Style translations
- **settings**: replace Glass and Miuix switches with unified UI style picker
- **miuix**: use real Miuix Card, IconButton, WindowBottomSheet, ColorPicker and PullToRefresh
- **miuix**: use Miuix BasicComponent, TopAppBar and WindowDialog
- **miuix**: search, segmented tabs, snackbar, loading, menus, hero and home tiles
- **miuix**: section headers, icon badges, chips and navbar colours
- **miuix**: progress indicators, text fields and bottom sheet
- **miuix**: component kit (buttons, switch, checkbox, radio) app-wide, Miuix header and dialog
- add optional Miuix UI style (beta): theme, group cards, switch, slider

#### 🐛 Bug Fixes
- **welcome**: use ToggleButtonShapes instead of ToggleButtonDefaults.shapes
- **manifest**: handle orientation/screenSize configChanges in MainActivity (issue #25)
- **glass**: guard localPositionOf against cross-hierarchy crash (fixes #27)
- **home**: import SpectraHomeHeader and HomeHeaderAction
- **miuix**: type the padded leading icon explicitly
- **miuix**: remove misplaced GlassCard block in PetalGroupRow
- **satin**: add missing clickable import in SpectraControls
- **satin**: add missing background import in SpectraControls
- **satin**: add missing clip, offset and Slider imports in SpectraControls
- **miuix**: pass named content parameter to M3 IconButton and restore Miuix transient surfaces
- **miuix**: revert SpectraTransientSurfaces to fe48263 to isolate release build failure
- **miuix**: disambiguate Card overload by passing onClick = null
- **miuix**: Compose 1.13.0 blur API and expressive button shapes

#### 🎨 UI / Design
- remove Oneuix style and unused Glass UI code

#### 🔧 Chores
- drop imports left over from the Oneuix switch

#### 📝 Docs
- explain VirusTotal false positives in README [skip ci]

#### 🗒 Other
- revert: restore Spectra codebase to v3.2 (versionCode 320)
- build: compile against Android 37.2 for Miuix

---


## [v3.2] — 2026-12-25

### Spectra v3.2 (320) - Christmas Gift Update

A Christmas Gift for everyone, plus new launch animations and a richer winter.

- Christmas Gift: Aurora colours, yours to keep
- New Prism Depth: the logo layers assemble and you fly through them into Home
- New Spectrum Reveal: light enters the prism, splits into seven colours and opens Home
- Pick one in Settings; the launch animation is now always on (it still respects your system's reduced-motion setting)
- Removed Theme Patcher and LAN Inspector
- New Audio Hub and App Manager group related tools
- Clearer names: Charge Alarm, ARCore Checker, Image Resizer
- Winter season theme now runs December to February
- Deeper snow with three layers, scroll wind, sliding drifts, shake to swirl, a dark mode aurora and a snowflake burst on launch
- Seasonal app icons: Christmas icon from 20 Dec to 1 Jan, Frost Prism for 1–19 Dec & 2 Jan to end Feb (can be turned off)

#### ✨ New Features
- **v3.2**: add Christmas/Frost seasonal icons (Christmas 20 Dec–1 Jan, Winter 1–19 Dec & 2 Jan–end Feb)
- **holiday**: apply SpectraHoliday and SpectraSnowCap updates from v3.1.2 patch
- **v3.1.2**: import remaining files from spectra-v3.1.2.patch
- **launch**: import v3.1.2 launch animations
- **taskmanager**: add background services tab and confirm risky force stops

#### 🐛 Bug Fixes
- **launch**: remove duplicate firstScreenReady declaration in MainActivity
- **oplus**: include Setting_AodUserEnergySavingSet in AOD resetCmd (7 keys)
- **manifest**: add IconFrost and IconChristmas activity-aliases
- **ui**: use PetalSwitch and updated seasonal dates in AppIconPicker
- **manifest**: restore ThemePatcherService to satisfy wiring check
- **manifest**: restore WalkieTalkieService and CHANGE_WIFI_MULTICAST_STATE
- **ui**: enable contentBehindNavBar on Debloater, SystemTuner, and WalkieTalkie

#### 🔧 Chores
- **changelog**: auto-update changelog for v3.1.1 [skip ci]
- **captions**: migrate captionaddon out of main Spectra repo and releases

#### 📝 Docs
- **agents**: reuse Petal/Spectra UI components unless asked [skip ci]
- **agents**: add branch, license, pre-push, and skip-release rules [skip ci]

#### 🧪 Tests
- **studio**: update oplus_full_screen_aod key count to 7 for TrueColorOS bundle

### Included Beta Changes

#### v3.1.1 - Background Apps Update
See which apps have services running in the background and force stop them.
- New Background tab in Active Apps, listing each app's running services
- Force stopping system apps, your launcher, keyboard or Shizuku now asks you to confirm first

#### v3.1.2 - Prism Launch Update
Two new 3D opening animations for Spectra.
- New Prism Depth: the logo layers assemble and you fly through them into Home
- New Spectrum Reveal: light enters the prism, splits into seven colours and opens Home
- Pick one in Settings; the launch animation is now always on (it still respects your system's reduced-motion setting)

---


## [v3.1.1] — 2026-12-24

### Spectra v3.1.1 (311) - Background Apps Update

See which apps have services running in the background and force stop them.

- New Background tab in Active Apps, listing each app's running services
- Force stopping system apps, your launcher, keyboard or Shizuku now asks you to confirm first

#### ✨ New Features
- **taskmanager**: add background services tab and confirm risky force stops

#### 🐛 Bug Fixes
- **ui**: enable contentBehindNavBar on Debloater, SystemTuner, and WalkieTalkie

#### 🔧 Chores
- **captions**: migrate captionaddon out of main Spectra repo and releases

#### 📝 Docs
- **agents**: reuse Petal/Spectra UI components unless asked [skip ci]
- **agents**: add branch, license, pre-push, and skip-release rules [skip ci]

---


## [v3.1] — 2026-12-24

### Spectra v3.1 (310)

#### ✨ New Features
- **flagship**: show detected OEM by default with Other OEMs toggle
- **flagship**: add One UI hidden controls from galaxy-goat (GPL-3.0)
- **flagship**: add Nothing OS support and update NOTICE with all OEM licenses
- **flagship**: add OriginOS / FuntouchOS support from originos-toolkit
- **flagship**: rebuild OPlus (TrueColorOS) and HyperOS (hyperosunfcker) for v3.1
- **glass**: optional glass containment cards and fix CustomSoundsScreen M3E guardrails
- **sounds**: add EventSounds packs (aurora, glass, retro) and custom sound UI
- **glass**: port GlassSplitButton, GlassButtonGroup, GlassIconButton, and PressSpring from MaterialGlass
- **glass**: propagate LocalGlassScope and wire Petal buttons, toolbar, and chips to real AGSL glass
- **glass**: show Spectra Glass toggle on Android 14+ release builds
- **glass**: phase 6 quality policy, power-saver/a11y centralization
- **glass**: phase 5 custom layouts and preset strips (Volume, EQ, Control Center)
- **glass**: phase 4 in-window overlays, tile menu, and undo pill
- **glass**: phase 3 shell (GlassShell, PrismDock wiring, passive root status)
- Spectra Glass phase 1 fixes and phase 2 style toggle
- Spectra Glass phase 1 spike (engine, Prism Dock, radial menu in a debug screen)

#### 🐛 Bug Fixes
- **studio**: handle ORIGINOS and NOTHING in OsTweaks OemCategory when

#### ♻️ Refactors
- **flagship**: split FlagshipUnlocksScreen into modular per-OEM sections

### Included Beta Changes

#### v3.0.1 - Smooth Motion & Bug Fixes Update
Page changes and the back gesture are rebuilt to feel smooth and consistent.
- Fixed two screens showing through each other during the back gesture.
- The bottom bar now follows your finger when you swipe back.
- Home keeps your selected filter, and your list and header stay where you left them.
- One consistent animation for opening and closing pages.

#### v3.0.2 - Polish & Bug Fixes Update
Fixes for the back swipe.
- Fixed the page you swipe away turning blurry and shrinking.

#### v3.0.3 - Polish & Bug Fixes Update
Fixes for search.
- Fixed the app shrinking and showing a black border while searching.
- Fixed the search hint wrapping onto two lines.

#### v3.0.4 - Polish & Bug Fixes Update
A cleaner grid home.
- New grid and list button on Home (the switch has moved out of Settings).
- New Bento Colors setting: theme colors or soft colors.
- New tile shapes, and favorites shown above the grid.
- Fixed cut-off and scrolling text on tiles.
- Tiles no longer spin all the time.

#### v3.0.5 - Polish & Bug Fixes Update
A new welcome screen.
- New opening with a prism animation.
- Pick your home layout, theme and wallpaper colors during setup.
- Set up permissions from the last page.
- "What's new" can switch on Bento Home.

---


## [v3.0] — 2026-12-24

### Spectra v3.0 — Smooth Spectrum

#### Back Gesture & Motion
- One consistent back animation when Bento Home is off.
- Fixed pages sometimes turning see-through while going back.
- Fixed headers staying full size during the swipe.
- The page shrinks as you swipe back and slides away when you let go.
- The page underneath stays blurred and dimmed until then.
- Page changes and the back gesture are rebuilt to feel smooth and consistent.
- Fixed two screens showing through each other during the back gesture.
- The bottom bar now follows your finger when you swipe back.
- Home keeps your selected filter, and your list and header stay where you left them.
- One consistent animation for opening and closing pages.
- Fixed the page you swipe away turning blurry and shrinking.

#### Winter Spectrum (Holiday Decorations)
Optional holiday decorations. Your colors stay the same.
- New Holiday theme setting: Automatic (20 December to 2 January), On or Off.
- A star on the welcome prism, snowflakes in headers and a star burst at launch.
- Home says Happy holidays.

#### Welcome Screen
- New opening with a prism animation.
- Pick your home layout, theme and wallpaper colors during setup.
- Set up permissions from the last page.
- "What's new" can switch on Bento Home.

#### Grid Home & Search
- New grid and list button on Home (the switch has moved out of Settings).
- New Bento Colors setting: theme colors or soft colors.
- New tile shapes, and favorites shown above the grid.
- Fixed cut-off and scrolling text on tiles.
- Tiles no longer spin all the time.
- Fixed the app shrinking and showing a black border while searching.
- Fixed the search hint wrapping onto two lines.

#### Flows Integrations
- Added `FlowIntegrations` with typed HTTP/MQTT request builders for Home Assistant, MQTT, ntfy, Telegram, Discord, Slack, and Tasker intents.
- Verified Play flavor gating remains in place via `FlowCapabilityRegistry`.

#### Flows Editor Model
- Added `FlowUndoStack`, `FlowOrganizer` (search and move), and `FlowAiDraftValidator` (imported/AI-drafted flows always arrive disabled until approved).

#### Flows Entry Points
- Added `FlowEntryPoints` for `spectra://flow/run` links, token-protected `RUN_FLOW` requests, and opt-in local webhook configuration (off by default, token required).

#### Flows NFC Library
- Added `FlowNfcLibrary` with `application/vnd.spectra.tag` MIME validation (rejecting web links), JSON tag persistence helpers, and six disabled starter NFC templates.

#### Flows Action Safety
- Added `FlowActionApproval` with nested block scanning, import sanitization, and SDK guard checks returning structured `StepResult` skip reasons.
- Dangerous actions now require per-flow approval, and imported flows always arrive disabled.

#### Flows Event Bus
- Added `FlowEventBus` with active-source filtering, trigger parameter matching, and per-rule cooldown routing.
- Enabled flows now register only the event sources they actually need behind one unified router.

#### Flows Capability Registry
- Added `FlowCapabilityRegistry` for permissions, Shizuku, accessibility, notification listener, Play flavor gating, and dangerous-action approval.
- Added `SpectraFeatureRegistry` exposing Back Tap, Flip to DND, Motion Alert, Intruder Selfie, SOS, Notification Hub, Freezer, Temp Permissions, and Charge Limit to Flows.

#### Flows Engine
- Added `FlowBlock` AST supporting If/Else-if/Else, ForEach, Repeat, While, TryCatch, RunFlow with parameters, and WaitUntil.
- Added `ConditionNode` boolean trees (AND / OR / NOT / expressions) and a safe recursive-descent expression evaluator.
- Added local, global, and persistent variable scopes with `FlowVarStore`.
- Added run modes (normal, test, dry run), cooperative kill switch, loop/recursion guards, and flow timeout handling.
- Upgraded `FlowCodec` with backward-compatible loading of older flow schemas.

#### Flows Hardening
- **Clearer failures**: Every step ends as done, skipped or failed with a reason, for example `"Step 2 'Turn Wi-Fi on' skipped: Shizuku is not running"`. Steps that need Shizuku or the accessibility service are skipped up front instead of failing silently.
- **If this step fails**: Each step has a new setting: carry on (as before), stop the flow, or retry with a growing pause, then carry on.
- **History that survives**: The Logs tab keeps the last runs after the app restarts. Notification text, web responses and other apps' content are never written to it.
- **Safer variables**: `{{name}}` works alongside `%NAME`. A variable name is now matched as a whole word, so `%APP` no longer breaks `%APP_NAME`, and unknown names stay as typed.
- **Safer saving**: Your flows now carry a format version. If a save would change the stored format or drop something a newer build wrote, the previous copy is kept first.
- **Fix**: Set global variable now updates the value for the later steps of the same run.
- **Note**: A step that crashes no longer ends the whole flow on its own. It follows its "If this step fails" setting, which defaults to carry on.

#### Debloater Rebuild
The Debloater is rebuilt from scratch on Canta's package engine: it reports what really happened, shows icons and ratings, and keeps a history you can undo.
- **Direct package engine**: With Shizuku, apps are removed through the system package installer and re-checked afterwards, so a failed removal is reported instead of shown as done. Updated system apps can be reset to their factory version first.
- **Smarter list**: The UAD list updates only when it changed, falls back to a mirror, and your saved copy is never replaced by a broken download.
- **Safer batches**: Dependency warnings, a stop button, and protected apps (launcher, keyboard, core system, Shizuku, Spectra) are always skipped.
- **History & undo**: The last 20 batches are kept and can each be undone. Old backups still import, and Canta presets can be imported too.
- **New screen**: App icons, tier badges, version and size, a detail sheet, long-press multi-select and a floating action bar.

---


## [v3.0.8] — 2026-12-23

### Spectra v3.0.8 (308)

#### 🐛 Bug Fixes
- import back-fix.patch

---


## [v3.0.1] — 2026-12-23

### Spectra v3.0.1 (301) - Smooth Motion & Bug Fixes Update

Page changes and the back gesture are rebuilt to feel smooth and consistent.

- Fixed two screens showing through each other during the back gesture.
- The bottom bar now follows your finger when you swipe back.
- Home keeps your selected filter, and your list and header stay where you left them.
- One consistent animation for opening and closing pages.

#### ✨ New Features
- import spectra-motion-update.patch
- import spectra-smooth-motion.patch

---


## [v2.9] — 2026-12-20

### Spectra v2.9 (290) - Debloater Rebuild Update

The Debloater is rebuilt from scratch on Canta's package engine: it reports what really happened, shows icons and ratings, and keeps a history you can undo.

- **Direct package engine**: With Shizuku, apps are removed through the system package installer and re-checked afterwards, so a failed removal is reported instead of shown as done. Updated system apps can be reset to their factory version first.
- **Smarter list**: The UAD list updates only when it changed, falls back to a mirror, and your saved copy is never replaced by a broken download.
- **Safer batches**: Dependency warnings, a stop button, and protected apps (launcher, keyboard, core system, Shizuku, Spectra) are always skipped.
- **History & undo**: The last 20 batches are kept and can each be undone. Old backups still import, and Canta presets can be imported too.
- **New screen**: App icons, tier badges, version and size, a detail sheet, long-press multi-select and a floating action bar.

#### ✨ New Features
- **debloater**: rebuild debloater on Canta package engine (v2.9)
- **ai**: retry HTTP 429 and 5xx with Retry-After backoff in AiHttp
- **flows**: wire APP_CLOSED trigger from accessibility foreground transitions
- **privilege**: add PrivilegeManager.default(context) singleton
- **privilege**: wire Dhizuku <queries> and add ShizukuBackend/AdbBackend wrappers
- **privilege**: add AdbScript exit-marker helper, DhizukuBackend & unit tests
- **privilege**: add unified PrivilegeManager, capability model & unit tests

#### 🐛 Bug Fixes
- **flows**: add companion onAppClosed(pkg) wrapper for FlowEngine
- **debloater**: replace PetalOutlinedButton with PetalTonalButton for M3E guardrail
- **privilege**: route Signal Lock shell through ShizukuProcessHelper and guard Hotspot Binder IPC

---


## [v2.8] — 2026-12-18

### Spectra v2.8 (280) - Spectra Flows UI & Polish Update

A cleaner, more informative Spectra Flows screen with live stats, search, filters, and smart trigger icons.

- **Quick Stats Strip**: See total triggers, conditions, actions, and live NFC status right under the hero card.
- **Search & Status Filters**: Quickly filter your flows by name, trigger, action, or status (**All**, **Active**, **Paused**).
- **Smart Trigger Icons**: Flows now display category-specific icons for **NFC & Tags**, **Sensors**, **Apps & Time**, and system events.
- **Updated Hero Card**: Now shows live NFC readiness alongside your active flow count.

#### 🎨 UI / Design
- **flows**: add quick stats strip, search, status filters & smart trigger icons

---


## [v2.6] — 2026-12-16

### Spectra v2.6 (260)

#### 🔧 Chores
- **release**: bump to v2.6 with UI & animation upgrades

### Included Beta Changes

#### v2.5.1 - Polish & Bug Fixes Update
The Control Center brightness slider now works smoothly and stays in sync with the system.
- Brightness slider now uses Shizuku to control the display directly, so the screen follows your finger instantly
- Slider stays in sync when brightness changes from the system panel, adaptive brightness or other apps
- Fixed the slider jumping back after letting go
- Fixed brightness not changing in adaptive mode

#### v2.5.2 - Control Center Smoothness Update
The Control Center now follows your finger exactly and opens like the Pixel shade.
- The panel's bottom edge stays right under your finger while you pull
- No more hitch when the pull starts
- Smoother blur while opening
- Icons and text are no longer stretched or faded while the panel slides
- Opens and closes with a smooth Pixel-style animation, with no bounce

#### v2.5.3 - Control Center Gestures Update
You can now catch the Control Center in the middle of opening or closing and move it with your finger.
- Touch the panel while it is moving to stop it and take over
- Swipe the panel closed even while it is still opening
- Start a new pull from the top edge while the panel is animating
- Opening and closing can always be reversed smoothly

#### v2.5.4 - Control Center Motion Update
The Control Center now opens with the same layered motion as the Pixel shade.
- Dimming and background fade in during the first part of the pull
- Quick settings tiles squish into place without stretching icons or text
- Sliders, header and footer fade in on their own timing
- Rows follow one after another with a smaller, cleaner slide
- Tile press bounce retuned to Pixel's 8dp / 334 ms timing

#### v2.5.5 - Smooth Blur Update
The Control Center background blur now follows your finger without any lag.
- Blur is drawn on the render thread, so it changes smoothly with every frame
- Automatically falls back to the previous blur if your phone does not support it

#### v2.5.6 - Shade Cover Polish Update
Opening the Control Center from the system Quick Settings is now cleaner.
- Less flash of the system shade when the Control Center covers it
- No more double animation as the system shade collapses
- Actions after closing (settings, notifications, screenshot) now wait for the panel to finish closing instead of a fixed delay

#### v2.5.7 - Reliable Flick & Warm Start Update
Opening the Control Center with a quick flick is now fast and reliable, with a pre-composed window ready in memory.
- Pre-composed warm Control Center window with no view or backdrop allocation on touch down
- Pull distance mapped directly from the touch-down point with a smooth initial ease-in
- Release detection now combines direction, distance, duration, and fallback velocity for quick swipes
- Added trace sections and optional frame/gap timing instrumentation in debug state

#### v2.5.8 - Per-Frame Cost & Blur Verification Update
Removed per-frame relayout and offscreen alpha layers during pull, and added hidden-blur verification.
- Replaced layout-based tile squish with render-thread-only clip and translation transforms
- Switched section fades to draw-time ModulateAlpha so blurred album art is not re-rasterised every frame
- Added a one-time probe in CcBlurLayer to verify BackgroundBlurDrawable takes effect, with automatic fallback to stepped window blur
- Exposed active blur path in Control Center debug state

#### v2.5.9 - Non-Blocking Edge Zone Update
The Control Center edge swipe zone now uses the real status bar height and steps out of the way in fullscreen apps.
- Removed the 42dp minimum height floor in favor of the actual status bar height
- Added a Zone height setting (50%–150% of status bar height) under Swipe Zone
- Automatically shrinks the zone to a thin 6dp top handle in fullscreen or immersive apps and restores it when system bars return

---


## [v2.5] — 2026-12-11

### Spectra v2.5 (250) - Spectra v2.5 is here

> **Upgrading from a 2.5.x–3.0.x beta?** Back up your settings, uninstall the old beta build, and then install v2.5 (beta `versionCode` > 250).

- **Control Center**: Live blur, smoother gestures, split shade, new tile editor and notification panel, Pixel-style media bar and torch slider
- **New & Improved**: Custom Power Menu page, new Fake Shutdown flow, blurred M3E volume panel, Bento Home (Beta), System Tuner (Beta), Spectra Flows automation, Back Tap, Live FPS, solid and outline icons
- **Fixes**: Brightness slider, lock screen widgets, Control Center opening by itself
- **Removed**: App Freezer, App Controls, App Patcher, Benchmark, Chromatica, Demo Mode, Device Info, Eye Dropper, Install Quarantine, Intent Shell, LookBack, Pixel Extras, Private DNS tool, Raw Settings Editor, Screen-Off Actions, and Secondary Display

---

## [v3.0.7] — 2026-12-11

### Spectra v3.0.7 (307) - UI & Feature Polish Update

#### ✨ New Features
- **Adaptive Solid & Non-Solid Icons**: Every icon across the app now supports both solid (`Rounded`) and non-solid (`Outlined`) variants controlled by the **Solid Icons** toggle in Settings (`SpectraIcons`).
- **Control Center Pill Slider UI**: Replaced the app-wide slider UI with the Control Center brightness pill slider (`PetalPillSlider`), with a **Legacy Slider UI** toggle in Settings to switch back to the star-thumb slider.

#### 🐛 Bug Fixes
- **Lock Screen Widgets**: Fixed `TYPE_ACCESSIBILITY_OVERLAY` window token handling, added `FLAG_SHOW_WHEN_LOCKED`, and wired SystemUI lock screen triggers so widgets reliably appear on the lock screen.
- **Control Center Tiles**: Filtered out unsupported system tiles on the current device, improved Screen Record tile detection (MIUI, Samsung, SystemUI fallback), and added `ACTION_QS_TILE_PREFERENCES` fallback for 3rd-party/system tiles.
- **Cache Manager**: Reported completion progress in `CacheCleanerHelper.clearAllCaches` when `pm trim-caches` succeeds.
- **Undo Snackbar UI**: Updated `PetalSnackbarHost` to a high-contrast M3E pill (`inverseSurface` / `inverseOnSurface`) with single-line ellipsized text.

---

## [v3.0.6] — 2026-12-10

### Spectra v3.0.6 (306) - Polish & Bug Fixes Update

Control Center no longer folds up when you swipe to a page with fewer tiles.

- Fixed the panel shrinking and jumping while swiping between tile pages of different lengths
- The tile area now keeps the height of the tallest page

#### 🐛 Bug Fixes
- keep Control Center tile pager at the tallest page height

---


## [v3.0.5] — 2026-12-10

### Spectra v3.0.5 (305) - Polish & Bug Fixes Update

Control Center no longer opens by itself when locking or unlocking.

- Fixed Control Center opening when the screen turns off or on, or when unlocking to the launcher
- Lock screen windows are no longer mistaken for the system shade

#### 🐛 Bug Fixes
- stop Control Center opening on lock, wake and unlock

---


## [v3.0.4] — 2026-12-10

### Spectra v3.0.4 (304) - Polish & Bug Fixes Update

Control Center notification actions are now a connected button group.

- Notification actions share the row as one segmented group, so a long action no longer squeezes the next into a sliver
- Media controls with long names show their icons instead

#### 🎨 UI / Design
- segmented connected button group for Control Center notification actions
- match Pixel notification badge (+N pill, chevron) sizing in Control Center

#### 🗒 Other
- Revert "ui: match Pixel notification badge (+N pill, chevron) sizing in Control Center"

---


## [v3.0.3] — 2026-12-10

### Spectra v3.0.3 (303) - Polish & Bug Fixes Update

Home tiles show full names and category pages close smoothly.

- Fixed truncated titles on Home tiles (Customization, Audio & Haptics, Productivity, Communication)
- Category pages now shrink back into their tile without the title re-wrapping

#### 🐛 Bug Fixes
- stop bento tile titles truncating and make category close animation scale like Orion Store

---


## [v3.0.2] — 2026-12-10

### Spectra v3.0.2 (302) - Spectra v3.0.2 (Beta)

- **Hammer-style Fake Power Off**: Recreated the exact Hammer Security fake shutdown flow with `FLAG_SECURE`, full-black `Power off / Tap again to turn off your phone` confirmation prompt, 2.5s shutdown animation, 1200ms vibration, DND/audio mute, `0f` brightness, and lock-screen enforcement (while preserving 5-tap PIN/biometric exit).
- **Dedicated Custom Power Menu Page**: Created `PowerMenuScreen` (`Custom Power Menu`) under Customization and migrated all Power Menu launcher, blur, dim, and trigger settings out of `VolumeStylesScreen`.
- **Clean Volume Styles**: Removed Fake Shutdown and Custom Power Menu controls from the Volume Styles screen.

#### ✨ New Features
- **powermenu**: recreate Hammer Fake Power Off and add dedicated PowerMenuScreen
- **controlcenter**: categorize Edit Mode tiles like Pixel with collapsible app groups and search

#### 🐛 Bug Fixes
- **powermenu**: use PermissionManager.hasOverlayPermission in PowerMenuScreen

---


## [v2.9.9] — 2026-12-10

### Spectra v2.9.9 (299) - Flush Pixel Contained Notification Stack & 2x2 QQS Full Mode

- Removed the double-nested outer container padding and idle `errorContainer` tint from `ControlCenterNotifications` so notification cards sit flush inside a `28.dp` Pixel stack with `2.dp` gaps and `28.dp`/`6.dp` connected corners.
- Removed the mid-screen `CcGrabber()` from `CcQsPeek` and upgraded Full-mode QQS to Pixel's `2x2` wide-tile grid above Brightness, Media, and Notifications.

#### 🐛 Bug Fixes
- **controlcenter**: flush Pixel notification stack and 2x2 wide QQS in Full mode

---


## [v2.9.8] — 2026-12-10

### Spectra v2.9.8 (298) - Pixel Contained Notifications Panel UI

- Rebuilt `ControlCenterNotifications` with Pixel's M3 Expressive **contained notification stack** (`28.dp` outer `NotificationScrim` container, `2.dp` stacked card gaps, connected `24.dp`/`6.dp` card corner radii, and bottom **Manage** + **Clear all** `40.dp` pills).
- Added same-app notification grouping with `+N` badge, `24.dp` rotating expand/collapse chevron (`animateContentSize` spring revealing `bigText` + action pills), `largeIcon` avatar support, and swipe-to-dismiss haptic + delete icon feedback.

#### ✨ New Features
- **site**: sync website with current app, Reviews in bottom nav
- **controlcenter**: rebuild Notifications panel with Pixel contained stack UI
- **controlcenter**: add Pixel combined shade UI for Full mode in portrait and landscape
- **ui**: add Pixel Split-Shade 2-column landscape layout for Control Center and Volume Panel

#### 🐛 Bug Fixes
- **controlcenter**: expose zoneSide in CcConfig for Full combined mode

---


## [v2.9.5] — 2026-12-10

### Spectra v2.9.5 (295) - Background & Task-Removal Persistence

- Added `android:stopWithTask="false"` to `SpectraAccessibilityService`, `SpectraForegroundService`, `VolumeOverlayService`, `PowerMenuOverlayService`, and `SpectraNotificationListenerService` so closing Spectra from Recents no longer tears down Control Center, Volume Panel, or Power Menu.
- Refreshed `ShizukuManager` in `SpectraAccessibilityService.onServiceConnected()` and added `onTaskRemoved()` recovery to re-sync the Control Center trigger and Shizuku services automatically.

#### 🐛 Bug Fixes
- **services**: keep Control Center and overlay services alive when app is closed from Recents

---


## [v2.9.4] — 2026-12-10

### Spectra v2.9.4 (294) - Effortless Top-Edge Swipe-to-Open (InputMonitor + VelocityTracker)

- Added `VelocityTracker` to `CcInputMonitorService.MonitorReceiver` so Tier-S Shizuku `InputMonitor` pulls report accurate release velocity instead of instantaneous last-move velocity.
- Preserved downward velocity when `ACTION_CANCEL` arrives after `pulling` has already started (`distancePx > slop`), preventing other windows from zeroing out an opening flick.
- Lowered pull-start threshold (`0.35 * slop`, `dy >= 0.75 * |dx|`) and ensured a minimum `48.dp` top-edge catch height in `buildTriggerConfig()`.

#### 🐛 Bug Fixes
- **controlcenter**: add VelocityTracker and preserve pull velocity in InputMonitor

---


## [v2.9.3] — 2026-12-10

### Spectra v2.9.3 (293) - Simplified Settings & Guaranteed System Shade Restore

- Linked `CcShadeSuppressService` to the main app process via `IBinder.linkToDeath` and added orphaned `:cc_suppress` cleanup on disable/stop so turning off Control Center or "Hide system shade" always restores the stock system shade immediately.
- Simplified Control Center Settings to 3 primary toggles (**Enable Control Center**, **Hide system shade**, **Allow on Lock Screen**) and tucked advanced edge/Shizuku/debug controls behind a collapsible **Advanced & Diagnostics** toggle.

#### 🐛 Bug Fixes
- **controlcenter**: use background Thread for orphaned cc_suppress cleanup
- **controlcenter**: simplify settings and guarantee system shade restore on disable
- **controlcenter**: make top-edge swipe-to-open effortless and relax diagonal thumb slope

---


## [v2.9.1] — 2026-12-10

### Spectra v2.9.1 (291) - Pixel Live Blur Volume Panel & Borderless Expressive UI

- Added **live `SurfaceControl` blur (`CcSurfaceBlur`)** + `applyBlurBehind` fallback to `VolumeOverlayService` for both the collapsed side pill and expanded bottom sheet, with rounded outline clipping and `0.62f` frosted glass surfaces.
- Redesigned the expanded **Volume Main Menu** with a Pixel top drag handle (`32.dp x 4.dp`), full-sheet swipe-down-to-dismiss, interactive **Audio Output** card (opens Bluetooth/output settings), and live `%` readouts on `M3EStreamRow` sliders.
- Removed any card borders (`BorderStroke`) across Power Menu and Volume Panel for a clean borderless Pixel M3 Expressive look.

#### ✨ New Features
- **volume**: add live SurfaceControl blur and borderless Pixel volume main menu

---


## [v2.8.9] — 2026-12-10

### Spectra v2.8.9 (289) - Pixel M3 Expressive Power Menu Polish

- Upgraded Power Menu (`PowerMenuController`) with a translucent Pixel-style container (`40.dp` rounded corners, subtle `outlineVariant` border), staggered tile entrance animations (`0ms`/`35ms`/`70ms`/`105ms`), `0.91f` spring press-scale + `44.dp -> 22.dp` corner morph, and a `CircleShape` tonal pill for **System power menu**.

#### ✨ New Features
- **powermenu**: add Pixel M3 Expressive translucent card, staggered entrance and pill actions
- **controlcenter**: add Pixel ContainerColors mirror transition, tile marquee and dual-target chevron
- **controlcenter**: use Pixel M3 Expressive slider UI for torch variants

#### 🐛 Bug Fixes
- **controlcenter**: fix Float maxOf and missing Notifications icon import
- **controlcenter**: make swipe-to-close effortless and add bidirectional panel switch

---


## [v2.8.5] — 2026-12-10

### Spectra v2.8.5 (285) - Pixel Seamless Shade Transitions & Effortless Close

- Moved `ccSwipeToClose` to a non-translating outer wrapper so `VelocityTracker` measures true screen-space finger velocity without `translationY` dampening.
- Made swipe-to-close scroll-aware (works whenever scrolled to bottom or non-scrollable) and added symmetric `quickUpSwipe` + responsive close thresholds (`computeSettleTarget`) so a light upward flick closes both Notification Panel and Control Center effortlessly.
- Added Pixel-style `AnimatedContent` + `animateContentSize` spring transitions when morphing between Notification Panel (`CcQsPeek`) and full Control Center.

#### ✨ New Features
- **controlcenter**: seamless Pixel panel morph and effortless swipe-to-close
- **controlcenter**: add multi-variant torch sliders, Shizuku fallback and Pixel dual-target tile

#### 🐛 Bug Fixes
- **controlcenter**: import mutableIntStateOf for torch level slider state

---


## [v2.8.3] — 2026-12-09

### Spectra v2.8.3 (283) - Pixel Flagship Control Center Animations & UX

- Added **Pixel Unfold Reveal** (`ccContentFade` with staggered Y-translation and alpha ramp) across Header, Sliders, Tile Grid, Media Card, and Footer during shade pull.
- Added **Pixel Brightness Mirror** UX: dragging the brightness slider smoothly dims surrounding panels (`alpha = 0.08f`) so screen brightness is visible, restoring with a spring on release.
- Added **Media Metadata Crossfade** (`AnimatedContent` exit-then-enter transition + animated tonal colors) when tracks or album art change.
- Upgraded **Pager Dots** to elastic capsule dots synced to `currentPageOffsetFraction` in a `48.dp` footer bar, and added spring press-scale physics + `animateContentSize` to footer actions and the `40.dp` Active Apps pill.

#### ✨ New Features
- **controlcenter**: add Pixel unfold reveal, brightness mirror, media crossfade and elastic pager dots

---


## [v2.8.2] — 2026-12-09

### Spectra v2.8.2 (282) - Fix System Control Center Shade Lockup

- Fixed a Shizuku UserService lifecycle leak where `CcShadeSuppressService` (`:cc_suppress`) and `CcInputMonitorService` (`:cc_input`) could remain alive as zombie shell processes after unbinding or app updates, keeping `StatusBarManagerService` Quick Settings / Notification Shade disabled (`DISABLE_EXPAND` / `DISABLE2_QUICK_SETTINGS`).
- Ensured `unbindUserService` uses the exact same `UserServiceArgs` (including `version` and `daemon(false)`) and `TRANSACTION_DESTROY` exits the helper process cleanly after clearing disable flags.

#### ✨ New Features
- **flows**: upgrade Spectra Flows with non-root Tasker triggers, conditions, multi-step tasks and variables

#### 🐛 Bug Fixes
- **controlcenter**: prevent zombie Shizuku user services from locking system shade
- restore OverlayLifecycleOwner and remove remaining lockscreen/quarantine references

#### 🔧 Chores
- remove 16 requested features, unused permissions, and Hail/Dhizuku dependencies

---


## [v2.7] — 2026-12-09

### Spectra v2.7 (270) - Control Center & Live Blur Update

Major Control Center upgrade with Pixel-style live blur, squiggly media seekbar, reliable notification launches, and full 1st/2nd/3rd-party Quick Settings tiles.

- **Pixel-style Live Blur:** Added direct `SurfaceControl.Transaction.setBackgroundBlurRadius` live blur and fixed `BackgroundBlurDrawable` fallback on OEM ROMs where `isCrossWindowBlurEnabled` reports false despite SurfaceFlinger blur support.
- **Notifications & QS Tiles:** Fixed Android 14+ BAL notification launches and action pills, fixed tile tap/hold gesture state, and added full 1st, 2nd (OEM/Google), and 3rd-party `TileService` discovery and support.
- **Gestures & Brightness:** Added Shizuku system-shade suppression and `InputMonitor` pass-through trigger, fixed the 18px edge-zone shrink, and fixed non-normalized OEM brightness scaling.

#### ✨ New Features
- **controlcenter**: add Pixel-style SurfaceControl live blur and fix OEM blur fallback
- **controlcenter**: fix notification BAL launch, tile tap/hold, and add 1st/2nd/3rd-party QS tiles
- **controlcenter**: replace media slider with Pixel squiggly seekbar and fix sync bugs
- **controlcenter**: implement Shizuku shade suppression, InputMonitor trigger, and Accessibility tier upgrades
- **controlcenter**: load third-party and SystemUI tile icons and extend spec mappings
- **controlcenter**: add Shizuku pass-through touch feasibility spike and fallback
- **controlcenter**: real status bar height, zone height setting and fullscreen shrinking
- **controlcenter**: render-thread squish, ModulateAlpha fades and CcBlurLayer verification
- **controlcenter**: warm pre-composed window, reliable flick detection and trace instrumentation
- **controlcenter**: smooth Pixel-style motion, catchable gestures, render-thread blur & shade cover polish
- **pixel-ui**: wire automatic Camera/Mic Privacy Chip, Cutout Rim, Rotate Pill, Shizuku Screen Record & Lockscreen sync
- **lockscreen**: Pixel Lock Screen Widgets carousel, quick toggles & Hub drawer
- **pixel-ui**: rotate pill, cutout scanning rim, screen-record pill, action corners & quick note
- **pixel-ui**: Pixel charging ripple default, flashlight beam slider, media output, clipboard, screenshot, privacy chip & StandBy
- **pixel-ui**: inline CC details, art-tinted media, volume ringer drawer, power lock tile & captions polish
- **controlcenter**: Android 17 Control Center update (v2.4.8)
- **systemsettings**: System Tuner, shared settings layer, persistence, demo mode and raw editor
- **controlcenter,taskmanager**: brightness curve, slider styles, Settings overlay fix, QS import, split shade & Active Apps
- **controlcenter**: import Control Center 2.4.2 changes (keep v2.4.3)
- **home**: add blurred rating prompt on first update or 3 days after install
- **home**: import Bento Home Beta v2.4.3
- **captions**: sync M3E kit with latest Spectra (containment, transient surfaces)
- **captions**: port Spectra M3E kit and add caption position remapping
- **controlcenter**: import Spectra Control Center 2.4.1

#### 🐛 Bug Fixes
- **controlcenter**: support non-normalized OEM brightness bounds and sync system settings
- **controlcenter**: prevent false 6dp edge-zone shrink from overlay window insets
- **controlcenter**: fix edge zone 6dp false-fullscreen shrink and OEM Control Center cover detection
- **controlcenter**: shrink-to-fit labels, single-path slider corners and blur edge cleanup
- **controlcenter**: Shizuku IDisplayManager brightness slider & sync (v2.5.1)
- **pixel-ui**: use observable mutableStateOf for flashlight toggle in ActionCorners
- **ci**: use ChargingUiState.watts and imported PixelScreenshotOverlay
- **captions**: use inverseSurface/inverseOnSurface tokens in LiveCaptionScreen preview
- **ci**: use CcSnapshot wifiOn/dataOn/airplaneOn and ShizukuProcessHelper.runCommand
- **systemsettings**: import shared settings types instead of fully-qualified app.* names
- **systemsettings**: use PetalSwitch, PetalSlider and PetalGroupTextFieldRow for M3E guardrails
- **notifications**: keep AutoFreezeService NotificationListener enabled and support Shizuku grant
- **taskmanager**: use PetalGroupTextFieldRow and PetalFilterChip for M3E guardrails
- **controlcenter**: restore HotspotManagerHelper.isHotspotEnabledAsync
- **ui**: use ResizeMode.scaleToBounds() in SpectraSharedTransition
- **ci**: allow multi-line composable() with arguments in check_wiring.py
- **controlcenter**: use HotspotManagerHelper.isHotspotEnabledAsync

#### ⚡ Performance
- **build**: shrink release APK (ARM ABIs, drop PQC tables, tighten ProGuard) and import Bento Beta v2.4.3 (2)

#### 🎨 UI / Design
- **home**: surface Pixel Extras and Lock Screen Widgets under Customization
- **a15**: separate 56dp floating odi_captions circle below Android 15 volume pill
- **a15**: Pixel Android 15 QS 80dp/28dp tiles, 48dp rounded brightness fill, 56dp/192dp volume pill & ringer drawer
- **volume,cc,captions,soundmaster**: recreate full Pixel volume sheet, fix slider icon/dot, add live previews
- **volume**: interactive full-panel preview, ringer drawer & live theme in VolumeStylesScreen
- **volume,powermenu**: Pixel Android 17 volume pill/slider specs, ringer squircle morph & power menu transitions
- **controlcenter**: Pixel Android 17 QS tile morphing, neighbor-squish bounce, expressive sliders & drag-to-resize
- Android 16/17 style Edit tiles screen and one-row page dots + pencil in Control Center
- **controlcenter**: use PetalSlider in CcMediaCard instead of raw Material Slider

#### 🔧 Chores
- **changelog**: auto-update changelog for v2.6.7 [skip ci]
- **changelog**: auto-update changelog for v2.6.6 [skip ci]
- **changelog**: auto-update changelog for v2.6.5 [skip ci]
- **changelog**: auto-update changelog for v2.6.4 [skip ci]
- **changelog**: auto-update changelog for v2.6.3 [skip ci]
- **changelog**: auto-update changelog for v2.5.8 [skip ci]
- **changelog**: auto-update changelog for v2.5.6 [skip ci]
- **changelog**: auto-update changelog for v2.5.1 [skip ci]
- **changelog**: auto-update changelog for v2.4.9 [skip ci]
- **changelog**: auto-update changelog for v2.4.8 [skip ci]
- **changelog**: auto-update changelog for v2.4.7 [skip ci]
- **changelog**: auto-update changelog for v2.4.6 [skip ci]
- **changelog**: auto-update changelog for v2.4.5 [skip ci]
- **changelog**: auto-update changelog for v2.4.4 [skip ci]
- **changelog**: auto-update changelog for v2.4.3 [skip ci]
- **changelog**: auto-update changelog for v2.4.2 [skip ci]

### Included Beta Changes

#### v2.4.1 - Control Center Update
A Material 3 Expressive Control Center that replaces the system quick settings shade, in Android 17 and Android 15 styles.
- Added Control Center with live blur that follows your finger as you pull it down, opened from a top-edge swipe zone or by covering the system Quick Settings shade
- Added two styles: Android 17 (round and pill tiles, thick brightness slider) and Android 15 (two-column label tiles, media card)
- Added essential tiles with Shizuku, ADB, root and system-settings fallbacks, plus brightness, volume and media controls
- Added a tile editor with wide and small sizes, add, remove and drag to reorder
- Added Control Center settings (style, swipe zone, blur, dim, theme, colors, permissions) and an optional Quick Settings tile

#### v2.4.2 - Control Center Update
A Material 3 Expressive Control Center and notification panel that replace the system shade, in Android 17 and Android 15 styles.
- Added Control Center with live blur that follows your finger as you pull it down, plus a split shade: swipe the left half for notifications and the right half for Control Center
- Added a Material 3 Expressive notification panel with swipe to dismiss, tap to open and Clear all
- Added two styles: Android 17 (expressive slider, round and pill tiles) and Android 15 (pill tiles with details chevrons)
- Added a "Copy tiles from system Quick Settings" button, Private DNS tile, and support for other apps' tiles through Shizuku, ADB or root
- Fixed the panel staying on screen: it now closes on Home, app switch, screen off and rotation, and the system shade is collapsed straight away
- Fixed the accessibility service switching itself off after a failed tile action, and a stuck panel that blocked later swipes
- Fixed truncated tile labels, the stray slider circle and the cramped media card

#### v2.4.3 - Bento Home Beta Update
Optional tile grid for Home, with a full page for every category.
- Added "Bento Home (Beta)" in Settings > Theme & Color; off by default, so the classic Home list is unchanged
- New Home layout: Material 3 Expressive bento tiles with tonal colors, rotating shape accents and live tweak counts, grouped under the existing section dividers
- Tiles now morph into their category page (container transform) and the page shrinks back into the tile on return; reduce motion and back gestures skip the morph
- Added a full page per category with a tinted hero and that category's features; Developer & Power is split into Developer tools and App & process control
- Falls back to a single column at large font sizes; searching still shows the classic grouped results

#### v2.4.4 - Control Center & Active Apps Update
Accurate Android 12+ brightness, reliable split-edge notification panel, Settings overlay fix, expanded Quick Settings import, and a new Shizuku-powered Active Apps manager.
- Brightness now reads and writes float brightness (`screen_brightness_float` / `DisplayManager`) with real display min/max bounds, AOSP gamma mapping, adaptive mode support via `screen_auto_brightness_adj`, live content observers, and throttled drag updates.
- Restored the Android 17 expressive slider right-end indicator circle and matched the Android 15 slider pill with the icon on the right.
- Fixed Control Center closing over the Settings app by only dismissing on real navigation (Home, Recents, new app launch, screen off, rotation).
- Improved Quick Settings import to read `sysui_qs_tiles` via Shizuku/ADB/root first, expanded Pixel/AOSP tile mappings, and added clear status toasts without silent default fallbacks.
- Hardened split-edge notification panel detection, added a live Swipe Zone debug line in settings, and prevented the QS shade cover from hijacking the notification shade.
- Added the footer Active Apps pill and M3E bottom sheet in Control Center, backed by a rewritten Active Apps screen with real PSS/RSS memory, foreground service flags, CPU, uptime, search, system toggle, and force-stop via Shizuku.

#### v2.4.5 - Notification Access Fix Update
Fixes Spectra missing or losing Notification Listener access on Android devices.
- Prevented `HailApp` from disabling the `AutoFreezeService` NotificationListenerService component when auto-freeze is off, which hid Spectra from System Settings -> Notification access and broke Control Center notifications and Media Card.
- Added `ensureNotificationListenerComponentEnabled` + `requestRebind` and direct Shizuku `cmd notification allow_listener` grant support when tapping Grant in Control Center settings.

#### v2.4.6 - Control Center Media Slider Polish
Replaced the raw Material slider in the Control Center media card with Spectra's M3E `PetalSlider`.
- Updated `CcMediaCard` seek bar to use `PetalSlider` with spring smoothing and stepped haptics.

#### v2.4.7 - System Tuner Beta Update
Hidden Android settings in one place, with backup, undo and a way to keep them applied.
- New System Tuner: status bar icons, clock seconds, Quick Settings tiles (drag-and-drop editor with app tiles), heads-up, display, gestures, animation scales, radios, tethering, storage and more, each with Undo, Default and Keep
- One shared settings layer for the whole app: tries the Android API, then WRITE_SECURE_SETTINGS, then Shizuku, wireless ADB or root, and tells you if a change was applied, ignored by the phone or blocked
- Keep applied: chosen values come back after reboot, after a SystemUI restart and every 15 minutes, with a master switch and Restore all
- New Raw settings editor (search, add, edit, delete, favourites, export and import) and Demo mode with a Quick Settings tile
- Control Center can copy your system tiles through Shizuku/ADB and write its layout back to system Quick Settings; Private DNS, Flagship Unlocks and Intent Shell settings now share the same backups
- Home search also finds hidden system settings
- Settings your phone or Android version doesn't support are hidden, with the reason shown

#### v2.4.8 - Android 17 Control Center Update
The Android 17 control center now looks and moves much more like the official shade.
- Quick settings tiles are split into swipeable pages with page dots
- Live subtitles on more tiles (alarm time, Do Not Disturb mode name, cast, screenshot, screen record)
- Battery pill shows a "Full in …" estimate while charging
- Brightness slider handle squishes while dragging, with stronger haptic detents at the ends
- New media card with a blurred album-art backdrop, morphing play pill, inline progress, output chip and swipe to skip
- Tighter footer with a user chip and compact round buttons
- Tile rows stagger in as you pull the panel down
- The tile editor shows where each page starts
- Large 2×2 tiles (Android 17 style), with the editor cycling small, wide and large
- Long-press a tile for an in-shade details sheet instead of leaving the shade
- Notifications shade has a compact quick settings strip; pull it down to morph into full quick settings

#### v2.4.9 - Control Center Editor Update
The Control Center tile editor now follows the Android 16/17 "Edit tiles" screen.
- Edit tiles opens as its own screen with a back arrow, title and Reset pill
- Minus badge on every tile, selection ring, and Small / Wide / Large size picker
- Drop-target highlight while dragging a tile
- Missing tiles are grouped into Connectivity, Display, Privacy and Utilities
- Page dots and the edit pencil share one row under the tiles

#### v2.5.1 - Polish & Bug Fixes Update
The Control Center brightness slider now works smoothly and stays in sync with the system.
- Brightness slider now uses Shizuku to control the display directly, so the screen follows your finger instantly
- Slider stays in sync when brightness changes from the system panel, adaptive brightness or other apps
- Fixed the slider jumping back after letting go
- Fixed brightness not changing in adaptive mode

#### v2.5.2 - Control Center Smoothness Update
The Control Center now follows your finger exactly and opens like the Pixel shade.
- The panel's bottom edge stays right under your finger while you pull
- No more hitch when the pull starts
- Smoother blur while opening
- Icons and text are no longer stretched or faded while the panel slides
- Opens and closes with a smooth Pixel-style animation, with no bounce

#### v2.5.3 - Control Center Gestures Update
You can now catch the Control Center in the middle of opening or closing and move it with your finger.
- Touch the panel while it is moving to stop it and take over
- Swipe the panel closed even while it is still opening
- Start a new pull from the top edge while the panel is animating
- Opening and closing can always be reversed smoothly

#### v2.5.4 - Control Center Motion Update
The Control Center now opens with the same layered motion as the Pixel shade.
- Dimming and background fade in during the first part of the pull
- Quick settings tiles squish into place without stretching icons or text
- Sliders, header and footer fade in on their own timing
- Rows follow one after another with a smaller, cleaner slide
- Tile press bounce retuned to Pixel's 8dp / 334 ms timing

#### v2.5.5 - Smooth Blur Update
The Control Center background blur now follows your finger without any lag.
- Blur is drawn on the render thread, so it changes smoothly with every frame
- Automatically falls back to the previous blur if your phone does not support it

#### v2.5.6 - Shade Cover Polish Update
Opening the Control Center from the system Quick Settings is now cleaner.
- Less flash of the system shade when the Control Center covers it
- No more double animation as the system shade collapses
- Actions after closing (settings, notifications, screenshot) now wait for the panel to finish closing instead of a fixed delay

#### v2.5.7 - Reliable Flick & Warm Start Update
Opening the Control Center with a quick flick is now fast and reliable, with a pre-composed window ready in memory.
- Pre-composed warm Control Center window with no view or backdrop allocation on touch down
- Pull distance mapped directly from the touch-down point with a smooth initial ease-in
- Release detection now combines direction, distance, duration, and fallback velocity for quick swipes
- Added trace sections and optional frame/gap timing instrumentation in debug state

#### v2.5.8 - Per-Frame Cost & Blur Verification Update
Removed per-frame relayout and offscreen alpha layers during pull, and added hidden-blur verification.
- Replaced layout-based tile squish with render-thread-only clip and translation transforms
- Switched section fades to draw-time ModulateAlpha so blurred album art is not re-rasterised every frame
- Added a one-time probe in CcBlurLayer to verify BackgroundBlurDrawable takes effect, with automatic fallback to stepped window blur
- Exposed active blur path in Control Center debug state

#### v2.5.9 - Non-Blocking Edge Zone Update
The Control Center edge swipe zone now uses the real status bar height and steps out of the way in fullscreen apps.
- Removed the 42dp minimum height floor in favor of the actual status bar height
- Added a Zone height setting (50%–150% of status bar height) under Swipe Zone
- Automatically shrinks the zone to a thin 6dp top handle in fullscreen or immersive apps and restores it when system bars return

#### v2.6.1 - Pass-Through Touch Spike Update
Added an experimental Shizuku gesture-monitor feasibility spike with automatic fallback to the edge swipe zone.
- Added Pass-through touch (experimental) toggle under Control Center settings (off by default)
- Added Shizuku UserService spike probing InputManager.monitorGestureInput via HiddenApiBypass
- Automatically falls back to the edge swipe zone if Shizuku is unavailable or the monitor cannot be created

#### v2.6.2 - All Tile Icons Update
Third-party and system Quick Settings tiles now load real icons instead of the default puzzle icon.
- Third-party tiles now load their service or app icon from PackageManager and tint it to match the tile
- System tiles look up com.android.systemui drawables in the matching on/off state before falling back to Spectra vectors
- Added missing tile definitions and spec mappings for Color correction, Hearing devices, Wallet, and Record issue
- Logged any unmapped system tile specs in Control Center debug state

#### v2.6.3 - Control Center UI Polish Update
Fixed tile label clipping, slider corner alignment, and backdrop blur edge artifacts.
- Replaced tile label marquee and fade mask with shrink-to-fit sizing and clean ellipsis so labels never clip mid-scroll
- Rebuilt the Android 17 slider fill and track with single per-corner rounded paths to eliminate the corner bump
- Clipped the fallback blur backdrop to bounds with Rectangle edge treatment and skipped zero-radius blur draws to prevent corner/bottom-right blur artifacts
- Added horizontal clearance to page indicator dots so they never overlap the edit button

#### v2.6.4 - Edge Zone & System Shade Cover Fix
Fixed the edge swipe zone shrinking to 6dp when accessibility windows are empty and improved automatic hiding of OEM system Control Centers.
- Fixed fullscreen detection so an empty AccessibilityService windows list no longer shrinks the swipe zone to 6dp
- Added Control Center / OEM Quick Settings keywords to CcShadeDetector so system Control Center is automatically hidden and covered when enabled

#### v2.6.5 - Control Center Gesture & Shade Update
Seamless Shizuku-powered gesture recognition and system shade suppression, plus upgraded Accessibility fallback.
- Added **Hide system shade (Shizuku)** to disable the stock notification shade and Quick Settings while unlocked so they never flash underneath.
- Completed **Pass-through touch (Shizuku)** with an `InputEventReceiver` gesture recognizer and `pilferPointers()` so top-edge swipes work without a blocking overlay.
- Upgraded the Accessibility fallback with tap replay for status-bar icons and heads-up notifications, broader shade detection (including notification shade), and tighter pull slope filtering.
- Added Control Center gesture diagnostics counters and unit tests for the pull recognizer and shade detector.

#### v2.6.6 - Control Center Edge Zone Fix
Fixes the invisible top-edge swipe zone shrinking to 18px (6dp) on realmeUI / ColorOS ROMs.
- Removed false fullscreen shrink from `TYPE_ACCESSIBILITY_OVERLAY` window insets so the edge zone stays at full status-bar height (`~110px`).
- Raised minimum fullscreen zone height from `6dp` to `20dp` so swipes remain reachable.

#### v2.6.7 - Brightness Slider & Sync Fix
Fixes Control Center brightness slider range and system sync on OEM multi-bit dimming displays (realmeUI / ColorOS / OnePlus).
- Stopped clamping `Display.getBrightnessInfo()` min/max bounds to `0..1`, which broke displays using raw integer/nit scales (e.g. `6..9114`).
- Fixed `screen_brightness` and `screen_auto_brightness_adj` read/write scaling for both standard AOSP `[0..1]` and OEM non-normalized brightness scales.
- Synced `Settings.System` alongside `IDisplayManager` commits when `WRITE_SETTINGS` is granted, and added unit tests for both scales.

#### v2.6.8 - Pixel Media Seekbar Update
Replaced the Control Center media slider with Pixel SystemUI's animated squiggly seekbar and fixed playback sync bugs.
- Added `CcSquigglySeekBar` matching Pixel's `SquigglyProgress` wave animation, vertical pill thumb, and `750ms` track-reset animation.
- Displays elapsed/total timestamps while scrubbing and hides the thumb when `ACTION_SEEK_TO` is unavailable.
- Fixed mid-drag scrubbing resets on `PlaybackState` updates, stale `lastPositionUpdateTime == 0` jumps, and card/slider gesture conflicts.

#### v2.6.9 - Notifications, Tile Gestures & All QS Tiles Update
Fixes notification launches, Quick Settings tile tap/hold behavior, and adds full 1st, 2nd, and 3rd-party tile support.
- **Notification launches:** Added Android 14+ BAL-allowed `ActivityOptions` when sending notification `PendingIntent`s, `FLAG_AUTO_CANCEL` dismissal, fallback to app launch, and notification action pills.
- **QS tile tap & hold:** Fixed stale lambda capture in `CcTileView`, restricted Android 17 dual-target split taps to tiles with inline details, and wired custom tile long-presses to `QS_TILE_PREFERENCES`.
- **1st, 2nd & 3rd-party tiles:** Added Ringer mode, Adaptive brightness, Screen saver, Notes, and OEM spec aliases (`darkmode`, `autoscreentemperature`, `ringermode`), plus automatic discovery of installed System/OEM and 3rd-party `TileService`s in the tile editor with `add-tile` fallback on click.

---


## [v2.6.7] — 2026-12-09

### Spectra v2.6.7 (267) - Brightness Slider & Sync Fix

Fixes Control Center brightness slider range and system sync on OEM multi-bit dimming displays (realmeUI / ColorOS / OnePlus).

- Stopped clamping `Display.getBrightnessInfo()` min/max bounds to `0..1`, which broke displays using raw integer/nit scales (e.g. `6..9114`).
- Fixed `screen_brightness` and `screen_auto_brightness_adj` read/write scaling for both standard AOSP `[0..1]` and OEM non-normalized brightness scales.
- Synced `Settings.System` alongside `IDisplayManager` commits when `WRITE_SETTINGS` is granted, and added unit tests for both scales.

#### 🐛 Bug Fixes
- **controlcenter**: support non-normalized OEM brightness bounds and sync system settings

---


## [v2.6.6] — 2026-12-09

### Spectra v2.6.6 (266) - Control Center Edge Zone Fix

Fixes the invisible top-edge swipe zone shrinking to 18px (6dp) on realmeUI / ColorOS ROMs.

- Removed false fullscreen shrink from `TYPE_ACCESSIBILITY_OVERLAY` window insets so the edge zone stays at full status-bar height (`~110px`).
- Raised minimum fullscreen zone height from `6dp` to `20dp` so swipes remain reachable.

#### 🐛 Bug Fixes
- **controlcenter**: prevent false 6dp edge-zone shrink from overlay window insets

---


## [v2.6.5] — 2026-12-09

### Spectra v2.6.5 (265) - Control Center Gesture & Shade Update

Seamless Shizuku-powered gesture recognition and system shade suppression, plus upgraded Accessibility fallback.

- Added **Hide system shade (Shizuku)** to disable the stock notification shade and Quick Settings while unlocked so they never flash underneath.
- Completed **Pass-through touch (Shizuku)** with an `InputEventReceiver` gesture recognizer and `pilferPointers()` so top-edge swipes work without a blocking overlay.
- Upgraded the Accessibility fallback with tap replay for status-bar icons and heads-up notifications, broader shade detection (including notification shade), and tighter pull slope filtering.
- Added Control Center gesture diagnostics counters and unit tests for the pull recognizer and shade detector.

#### ✨ New Features
- **controlcenter**: implement Shizuku shade suppression, InputMonitor trigger, and Accessibility tier upgrades

---


## [v2.6.4] — 2026-12-09

### Spectra v2.6.4 (264) - Edge Zone & System Shade Cover Fix

Fixed the edge swipe zone shrinking to 6dp when accessibility windows are empty and improved automatic hiding of OEM system Control Centers.

- Fixed fullscreen detection so an empty AccessibilityService windows list no longer shrinks the swipe zone to 6dp
- Added Control Center / OEM Quick Settings keywords to CcShadeDetector so system Control Center is automatically hidden and covered when enabled

#### 🐛 Bug Fixes
- **controlcenter**: fix edge zone 6dp false-fullscreen shrink and OEM Control Center cover detection

---


## [v2.6.3] — 2026-12-09

### Spectra v2.6.3 (263) - Control Center UI Polish Update

Fixed tile label clipping, slider corner alignment, and backdrop blur edge artifacts.

- Replaced tile label marquee and fade mask with shrink-to-fit sizing and clean ellipsis so labels never clip mid-scroll
- Rebuilt the Android 17 slider fill and track with single per-corner rounded paths to eliminate the corner bump
- Clipped the fallback blur backdrop to bounds with Rectangle edge treatment and skipped zero-radius blur draws to prevent corner/bottom-right blur artifacts
- Added horizontal clearance to page indicator dots so they never overlap the edit button

#### ✨ New Features
- **controlcenter**: load third-party and SystemUI tile icons and extend spec mappings
- **controlcenter**: add Shizuku pass-through touch feasibility spike and fallback
- **controlcenter**: real status bar height, zone height setting and fullscreen shrinking

#### 🐛 Bug Fixes
- **controlcenter**: shrink-to-fit labels, single-path slider corners and blur edge cleanup

---


## [v2.5.8] — 2026-12-09

### Spectra v2.5.8 (258) - Per-Frame Cost & Blur Verification Update

Removed per-frame relayout and offscreen alpha layers during pull, and added hidden-blur verification.

- Replaced layout-based tile squish with render-thread-only clip and translation transforms
- Switched section fades to draw-time ModulateAlpha so blurred album art is not re-rasterised every frame
- Added a one-time probe in CcBlurLayer to verify BackgroundBlurDrawable takes effect, with automatic fallback to stepped window blur
- Exposed active blur path in Control Center debug state

#### ✨ New Features
- **controlcenter**: render-thread squish, ModulateAlpha fades and CcBlurLayer verification
- **controlcenter**: warm pre-composed window, reliable flick detection and trace instrumentation

---


## [v2.5.6] — 2026-12-09

### Spectra v2.5.6 (256) - Shade Cover Polish Update

Opening the Control Center from the system Quick Settings is now cleaner.

- Less flash of the system shade when the Control Center covers it
- No more double animation as the system shade collapses
- Actions after closing (settings, notifications, screenshot) now wait for the panel to finish closing instead of a fixed delay

#### ✨ New Features
- **controlcenter**: smooth Pixel-style motion, catchable gestures, render-thread blur & shade cover polish

---


## [v2.5.1] — 2026-12-09

### Spectra v2.5.1 (251) - Polish & Bug Fixes Update

The Control Center brightness slider now works smoothly and stays in sync with the system.

- Brightness slider now uses Shizuku to control the display directly, so the screen follows your finger instantly
- Slider stays in sync when brightness changes from the system panel, adaptive brightness or other apps
- Fixed the slider jumping back after letting go
- Fixed brightness not changing in adaptive mode

#### 🐛 Bug Fixes
- **controlcenter**: Shizuku IDisplayManager brightness slider & sync (v2.5.1)

---


## [v2.4.9] — 2026-12-08

### Spectra v2.4.9 (249) - Control Center Editor Update

The Control Center tile editor now follows the Android 16/17 "Edit tiles" screen.

- Edit tiles opens as its own screen with a back arrow, title and Reset pill
- Minus badge on every tile, selection ring, and Small / Wide / Large size picker
- Drop-target highlight while dragging a tile
- Missing tiles are grouped into Connectivity, Display, Privacy and Utilities
- Page dots and the edit pencil share one row under the tiles

#### 🎨 UI / Design
- Android 16/17 style Edit tiles screen and one-row page dots + pencil in Control Center

---


## [v2.4.8] — 2026-12-08

### Spectra v2.4.8 (248) - Android 17 Control Center Update

The Android 17 control center now looks and moves much more like the official shade.

- Quick settings tiles are split into swipeable pages with page dots
- Live subtitles on more tiles (alarm time, Do Not Disturb mode name, cast, screenshot, screen record)
- Battery pill shows a "Full in …" estimate while charging
- Brightness slider handle squishes while dragging, with stronger haptic detents at the ends
- New media card with a blurred album-art backdrop, morphing play pill, inline progress, output chip and swipe to skip
- Tighter footer with a user chip and compact round buttons
- Tile rows stagger in as you pull the panel down
- The tile editor shows where each page starts
- Large 2×2 tiles (Android 17 style), with the editor cycling small, wide and large
- Long-press a tile for an in-shade details sheet instead of leaving the shade
- Notifications shade has a compact quick settings strip; pull it down to morph into full quick settings

#### ✨ New Features
- **controlcenter**: Android 17 Control Center update (v2.4.8)

---


## [v2.4.7] — 2026-12-08

### Spectra v2.4.7 (247) - System Tuner Beta Update

Hidden Android settings in one place, with backup, undo and a way to keep them applied.

- New System Tuner: status bar icons, clock seconds, Quick Settings tiles (drag-and-drop editor with app tiles), heads-up, display, gestures, animation scales, radios, tethering, storage and more, each with Undo, Default and Keep
- One shared settings layer for the whole app: tries the Android API, then WRITE_SECURE_SETTINGS, then Shizuku, wireless ADB or root, and tells you if a change was applied, ignored by the phone or blocked
- Keep applied: chosen values come back after reboot, after a SystemUI restart and every 15 minutes, with a master switch and Restore all
- New Raw settings editor (search, add, edit, delete, favourites, export and import) and Demo mode with a Quick Settings tile
- Control Center can copy your system tiles through Shizuku/ADB and write its layout back to system Quick Settings; Private DNS, Flagship Unlocks and Intent Shell settings now share the same backups
- Home search also finds hidden system settings
- Settings your phone or Android version doesn't support are hidden, with the reason shown

#### ✨ New Features
- **systemsettings**: System Tuner, shared settings layer, persistence, demo mode and raw editor

#### 🐛 Bug Fixes
- **systemsettings**: import shared settings types instead of fully-qualified app.* names
- **systemsettings**: use PetalSwitch, PetalSlider and PetalGroupTextFieldRow for M3E guardrails

---


## [v2.4.6] — 2026-12-08

### Spectra v2.4.6 (246) - Control Center Media Slider Polish

Replaced the raw Material slider in the Control Center media card with Spectra's M3E `PetalSlider`.

- Updated `CcMediaCard` seek bar to use `PetalSlider` with spring smoothing and stepped haptics.

#### 🎨 UI / Design
- **controlcenter**: use PetalSlider in CcMediaCard instead of raw Material Slider

---


## [v2.4.5] — 2026-12-08

### Spectra v2.4.5 (245) - Notification Access Fix Update

Fixes Spectra missing or losing Notification Listener access on Android devices.

- Prevented `HailApp` from disabling the `AutoFreezeService` NotificationListenerService component when auto-freeze is off, which hid Spectra from System Settings -> Notification access and broke Control Center notifications and Media Card.
- Added `ensureNotificationListenerComponentEnabled` + `requestRebind` and direct Shizuku `cmd notification allow_listener` grant support when tapping Grant in Control Center settings.

#### 🐛 Bug Fixes
- **notifications**: keep AutoFreezeService NotificationListener enabled and support Shizuku grant

---


## [v2.4.4] — 2026-12-08

### Spectra v2.4.4 (244) - Control Center & Active Apps Update

Accurate Android 12+ brightness, reliable split-edge notification panel, Settings overlay fix, expanded Quick Settings import, and a new Shizuku-powered Active Apps manager.

- Brightness now reads and writes float brightness (`screen_brightness_float` / `DisplayManager`) with real display min/max bounds, AOSP gamma mapping, adaptive mode support via `screen_auto_brightness_adj`, live content observers, and throttled drag updates.
- Restored the Android 17 expressive slider right-end indicator circle and matched the Android 15 slider pill with the icon on the right.
- Fixed Control Center closing over the Settings app by only dismissing on real navigation (Home, Recents, new app launch, screen off, rotation).
- Improved Quick Settings import to read `sysui_qs_tiles` via Shizuku/ADB/root first, expanded Pixel/AOSP tile mappings, and added clear status toasts without silent default fallbacks.
- Hardened split-edge notification panel detection, added a live Swipe Zone debug line in settings, and prevented the QS shade cover from hijacking the notification shade.
- Added the footer Active Apps pill and M3E bottom sheet in Control Center, backed by a rewritten Active Apps screen with real PSS/RSS memory, foreground service flags, CPU, uptime, search, system toggle, and force-stop via Shizuku.

#### ✨ New Features
- **controlcenter,taskmanager**: brightness curve, slider styles, Settings overlay fix, QS import, split shade & Active Apps

#### 🐛 Bug Fixes
- **taskmanager**: use PetalGroupTextFieldRow and PetalFilterChip for M3E guardrails

---


## [v2.4.3] — 2026-12-08

### Spectra v2.4.3 (243) - Bento Home Beta Update

Optional Orion-style tile grid for Home, with a full page for every category.

- Added "Bento Home (Beta)" in Settings > Theme & Color; off by default, so the classic Home list is unchanged
- New Home layout: Material 3 Expressive bento tiles with tonal colors, rotating shape accents and live tweak counts, grouped under the existing section dividers
- Added a full page per category with a tinted hero and that category's features; Developer & Power is split into Developer tools and App & process control
- Falls back to a single column at large font sizes; searching still shows the classic grouped results

#### ✨ New Features
- **home**: add blurred rating prompt on first update or 3 days after install
- **home**: import Bento Home Beta v2.4.3

#### 🐛 Bug Fixes
- **ci**: allow multi-line composable() with arguments in check_wiring.py

---


## [v2.4.2] — 2026-12-07

### Spectra v2.4.2 (242) - Captions Redesign Update

Spectra Captions now looks and feels like Spectra, and you can put captions anywhere on screen.

- Captions add-on now uses Spectra's full Material 3 Expressive kit: same header, fonts, icons, shapes and grouped cards
- New caption position controls: Top / Middle / Bottom presets, distance slider, or drag the box anywhere
- Lock position and snap-to-centre options
- Adjustable text size, box width, background opacity and number of lines
- Option to hide the close button, plus one-tap reset
- Changes apply instantly while captions are running

#### ✨ New Features
- **captions**: sync M3E kit with latest Spectra (containment, transient surfaces)
- **captions**: port Spectra M3E kit and add caption position remapping
- **controlcenter**: import Spectra Control Center 2.4.1

#### 🐛 Bug Fixes
- **controlcenter**: use HotspotManagerHelper.isHotspotEnabledAsync

---


## [v2.4] — 2026-12-07

### Spectra v2.4 (240) - Spectra 2.4 — Fake Shutdown, M3E Polish & Reliability Update

Major stable release consolidating all 2.3.x beta improvements: a full Fake Shutdown overhaul, Material 3 Expressive frosted volume & charging UI, Home Favorites with spring-driven swipe actions, and reliability fixes across 12 system, display, and media features.

## Highlights
- **Home Favorites & M3E Swipe Actions:** Swipe right on any Home feature to pin/unpin it in a collapsible **Favorites** section and filter chip; swipe left to hide it with an M3E floating **Undo** snackbar (`PetalSnackbarHost`) positioned cleanly above the floating nav bar
- **Fake Shutdown Overhaul:** Automatic system power-dialog interception (learned signature + `GlobalActions` fallback), `GLOBAL_ACTION_LOCK_SCREEN` instant locking, `ACTION_SCREEN_ON` re-locking, process-kill persistence & boot cleanup, DND total silence, incoming-call cover-up, Pixel / One UI / Minimal / 0% Battery styles, offline charging indicator, 4–12 digit PIN + silent SOS duress PIN, intruder selfie on 3 wrong PINs, 3-minute test mode, and a dedicated **Security → Fake Shutdown** screen
- **System, Display & Media Fixes (12 Areas):**
  - **Notifications & Permissions:** First-launch `POST_NOTIFICATIONS` prompt, dedicated Post Notifications row in Settings, API 30+ Notification Listener deep-link + App Info fallback, and `NotificationHub` resume refresh + cold-start race fix
  - **OS Blur, Theme Patcher & GPU Renderer:** Live `WindowManager` blur listener & Battery Saver hint, `ThemePatcherService` cancellation & narrow OEM store matching, and `skiagl` OpenGL prop + Gama-style user-app force-stop apply
  - **Hotspot Manager:** Delta-style Shizuku `ITetheringConnector` + `IWifiManager` + atomic `SoftApConfiguration` binder IPC with shell fallbacks and an explicit **Apply Network Settings** action
  - **Activity Studio & Universal PiP:** Fixed `LaunchProxyActivity` async finish race, typed extras (`int:`/`long:`/`bool:`), Exported/Private activity filters, `PipHelper` display ID & focus parsing, and native freeform window launch
  - **Secondary Display & Screensaver:** Persistent `SecondaryDisplayManager` across rotation/navigation, fixed `screensaver_config.xml` settings activity, Matrix Rain trail bitmap, Deep Space star recycling, and Floating Orbs hue animation
  - **Walkie Talkie & Music Leveler:** Added UDP 50007 broadcast chat listener, self-echo filtering, `MulticastLock`, `MusicLeveler` `RECORD_AUDIO` prompt, `stopService()` background fix, and main-thread overlay posting
- **Frosted Volume Panel, Charging Lock Screen & Spectra AI:** Real system blur on the volume sidebar and Android 17 sheet, `ChargingLockScreenActivity` with M3E wavy loader ring, and Spectra AI multi-provider support (OpenRouter, OpenAI, DeepSeek, Mistral) with searchable model picker

#### ✨ New Features
- **home**: add Petal M3E swipe-to-favorite and swipe-to-hide with Undo
- **powermenu**: upgrade Fake Shutdown with auto-trigger, PIN, DND, and looks
- **charging**: add lock screen activity and M3E wavy ring polish
- M3E charging animation redesign with shared renderer
- **ai**: import spectra-ai-phase6-7.zip
- **volume**: import spectra-v2.3.1-volume.zip (v2.3.1)

#### 🐛 Bug Fixes
- **home**: use spring-driven PetalSwipeActionRow, atomic prefs, and M3E PetalSnackbarHost
- **ui**: restore TextField import in SpectraContainment
- **build**: fix Kotlin compile errors and run unit tests in CI
- **features**: repair and upgrade 12 system, display, and media features
- **ui**: fix PetalStatusHeroCard import and PetalInfoCard param in FakeShutdownScreen
- **ui**: use PetalGroupTextFieldRow in FakeShutdownScreen
- **ai**: handle 402 credits and requested-parameters errors, rebuild model picker, polish AI sheet
- **ai**: handle models without tool support, add OpenRouter/OpenAI/DeepSeek/Mistral, fix AI sheet layout
- **security**: import spectra-2.3.3-all-updated-files.zip (v2.3.3)
- **ui**: import spectra-2.3.2-dialog-fix.zip (v2.3.2)

#### 🔧 Chores
- **changelog**: auto-update changelog for v2.3.9 [skip ci]
- **changelog**: auto-update changelog for v2.3.8 [skip ci]
- **changelog**: auto-update changelog for v2.3.7 [skip ci]
- **changelog**: auto-update changelog for v2.3.6 [skip ci]
- **changelog**: auto-update changelog for v2.3.5 [skip ci]
- **changelog**: auto-update changelog for v2.3.4 [skip ci]
- **changelog**: auto-update changelog for v2.3.3 [skip ci]
- **changelog**: auto-update changelog for v2.3.2 [skip ci]
- **changelog**: auto-update changelog for v2.3.1 [skip ci]
- **changelog**: auto-update changelog for v2.3 [skip ci]

#### ⚙️ CI / Build
- upload debug APK artifact first, then build and publish release APK
- build proper outputs/apk debug APK without injected ABI or captions addon
- search app/build for debug APK and fail clearly if missing
- fix debug APK path selection and changelog push rebase

#### 🧪 Tests
- **ci**: add ActivityStudioHelperTest and scope CI unit tests to maintained suites

### Included Beta Changes

#### v2.3.1 - Frosted Volume Panel
The volume side bar and the open sheet are now frosted glass, and the Android 17 sheet follows the system panel layout.
- The side bar and the open sheet use real system blur on devices that support it, and stay solid where blur is off (battery saver, some ROMs)
- The open sheet docks to the bottom edge, slides in with its blur, and closes on a tap outside or a drag down on its header
- Android 17 sheet footer matches the system panel: Device Settings and Live Caption pills with captions, then Settings and Done; the Media row gets the expand chevron
- Android 15 header card and slider rows are see-through over the blur
- Sheet sliders react correctly from the first touch, tap and drag no longer jump, and the fill no longer overlaps the handle at low volumes
- The handle narrows when pressed, haptic ticks follow the real volume steps, and the slider no longer snaps back when you let go
- The sheet keeps clear of the navigation bar, and the side bar fits short screens
- A volume key press no longer moves a slider you are holding

#### v2.3.2 - Polish & Bug Fixes Update
Cleaner dialogs and sheets across the app.
- Dialogs now blur the whole page behind them and no longer show page text through the card
- Long dialogs scroll inside, so the buttons are never pushed off screen
- Dialogs and sheets stay clear of the keyboard and the navigation bar

#### v2.3.3 - Security Fixes Update
App Lock, motion alarm and the Armed tile are more reliable.
- App Lock no longer asks again while you keep using an unlocked app, and no longer lets a locked app slip past after the unlock screen is dismissed
- Three wrong fingerprints on the unlock screen now take an intruder photo
- Motion alarm only watches while the phone is locked and follows sensitivity changes live
- The Armed quick tile needs the phone unlocked to switch off
- Locked Apps list opens without freezing the screen
- Fake Shutdown rebuilt: it now shows above the lock screen, dims to black, silences the phone and locks it, so waking it shows the black screen
- Exit with five taps and then your fingerprint or screen lock; Home, recents and the power menu can no longer reveal it
- It no longer takes an intruder photo or counts as a failed unlock when started, and no longer needs the overlay permission
- Volumes are restored even if the app is killed while shut down

#### v2.3.4 - Spectra AI Polish & Bug Fixes Update
Spectra AI works with more providers and explains problems clearly.
- Fixed the "No endpoints found that support tool use" error with OpenRouter: Spectra now only routes to models that can use tools
- If a model can't use tools, you get a clear message and an "Answer without tools" button instead of raw error text
- New providers: OpenRouter, OpenAI, DeepSeek and Mistral, with "Browse models" for each
- The Spectra AI title no longer breaks onto two lines, and the sheet grows as the chat gets longer
- The Shizuku and API key notices are smaller and scroll with the chat
- Starter prompts are grouped by topic, with haptic feedback and selectable replies

#### v2.3.5 - Spectra AI Polish & Bug Fixes Update
Cleaner error handling and a searchable full model picker for Spectra AI.
- Fixed OpenRouter low-credit errors by capping default output tokens and adding a clear credit message with a Top up shortcut
- Fixed "Answer without tools" not appearing when a provider rejects tool parameters on a chat-only model
- Rebuilt Browse models into a searchable floating picker showing all models with Tools, Free, context size, and price tags
- Added a warning in AI settings when the selected model cannot use tools, and made Change model scroll straight to the Model section
- Added spacing between the Spectra AI title and Trust chip, and collapsed older chat errors into expandable single-line rows

#### v2.3.6 - Charging Animation Lock Screen & M3E Polish Update
Lock screen charging animation support and Material 3 Expressive loader ring polish.
- Added `ChargingLockScreenActivity` so charging animations display cleanly over the lock screen when locked, with Shizuku fallback if background activity launch is blocked
- Upgraded the M3E Loader Ring style with `CircularWavyProgressIndicator`, scalloped bolt badge, and grouped stat tiles (Power, Time left, Temperature)
- Enabled "Show on Lock Screen" by default and updated its description in Charging Animation settings

#### v2.3.7 - Fake Shutdown Upgrade (Beta)
Full Fake Shutdown overhaul with automatic power-dialog interception, persistent state, DND silence, custom PIN/duress exit, and selectable shutdown looks.
- **Foundations & Persistence:** Fixed screen locking via `AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN`, persisted active state across process restarts, cleared state on real reboot, and added `ACTION_SCREEN_ON` re-locking
- **Auto-Trigger:** Automatically intercepts the system power dialog when locked (or always active) using learned signatures + `GlobalActions` heuristics and repeated Back dismissal, with optional routing from Spectra's power menu
- **Convincing Blackout:** Added DND / ringer silence (with alarm option), incoming-call cover-up, Pixel / One UI / Minimal / 0% Battery styles, and an offline charging indicator
- **Exit & Safety:** Added 4–12 digit Spectra PIN exit, silent SOS duress PIN, intruder selfie on 3 wrong PINs, configurable max duration, and a 3-minute auto-ending test mode
- **Settings UI:** Added a dedicated Security → Fake Shutdown screen with permission checks, dialog learning, and window diagnostics

#### v2.3.8 - System, Display & Media Reliability Update (Beta)
Comprehensive bugfixes and open-source architecture upgrades across 12 Spectra features.
- **Notifications & Permissions:** Added first-launch `POST_NOTIFICATIONS` prompt, dedicated Post Notifications row in Settings, API 30+ Notification Listener detail deep-link + App Info fallback, and fixed `NotificationHub` cold-start race & resume refresh
- **OS Blur, Theme Patcher & GPU Renderer:** Fixed live Shizuku/Battery Saver blur status, `ThemePatcherService` cancellation/narrow store matching/running flow, and `GpuRenderer` `skiagl` prop + Gama-style user-app force-stop apply
- **Hotspot Manager (Delta Binder IPC):** Upgraded to Shizuku `ITetheringConnector` + `IWifiManager` + atomic `SoftApConfiguration` with shell fallbacks, fixed SSID/passphrase save, and moved checks off the main thread
- **Activity Studio & Universal PiP:** Fixed `LaunchProxyActivity` async finish race, typed extras (`int:`/`long:`/`bool:`), Activity filter chips, `PipHelper` overlay display ID & `mCurrentFocus` regex parsing, and added native freeform launch
- **Secondary Display & Screensaver:** Moved external `Presentation` into `SecondaryDisplayManager` to survive rotation/navigation, fixed `screensaver_config.xml` settings activity, Matrix Rain trail bitmap, Deep Space star recycling, and Floating Orbs hue animation
- **Walkie Talkie & Music Leveler:** Added UDP 50007 broadcast chat listener, self-echo filtering, `MulticastLock`, `MusicLeveler` `RECORD_AUDIO` prompt, `stopService()` background fix, and main-thread overlay posting

#### v2.3.9 - Home Favorites & M3E Swipe Actions (Beta)
Added Material 3 Expressive / Petal swipe-to-favorite and swipe-to-hide on Home.
- **Swipe Right to Favorite:** Built `PetalSwipeActionRow` around `SwipeToDismissBox` with tonal M3E containers, `rememberPetalGroupShape` clipping, and `fastSpatialSpec` spring feedback (zero borders)
- **Swipe Left to Hide + Undo:** Swiping left hides a feature via `HIDDEN_FEATURE_ROUTES` and shows an Undo snackbar
- **Favorites Section & Filter Chip:** Added a collapsible **Favorites** section at the top of Home and a **Favorites** category filter chip, persisted in `FAVORITE_FEATURE_ROUTES`

---


## [v2.3.9] — 2026-12-07

### Spectra v2.3.9 (239) - Home Favorites & M3E Swipe Actions (Beta)

Added Material 3 Expressive / Petal swipe-to-favorite and swipe-to-hide on Home.

- **Swipe Right to Favorite:** Built `PetalSwipeActionRow` around `SwipeToDismissBox` with tonal M3E containers, `rememberPetalGroupShape` clipping, and `fastSpatialSpec` spring feedback (zero borders)
- **Swipe Left to Hide + Undo:** Swiping left hides a feature via `HIDDEN_FEATURE_ROUTES` and shows an Undo snackbar
- **Favorites Section & Filter Chip:** Added a collapsible **Favorites** section at the top of Home and a **Favorites** category filter chip, persisted in `FAVORITE_FEATURE_ROUTES`

#### ✨ New Features
- **home**: add Petal M3E swipe-to-favorite and swipe-to-hide with Undo

#### 🐛 Bug Fixes
- **ui**: restore TextField import in SpectraContainment

---


## [v2.3.8] — 2026-12-07

### Spectra v2.3.8 (238) - System, Display & Media Reliability Update (Beta)

Comprehensive bugfixes and open-source architecture upgrades across 12 Spectra features.

- **Notifications & Permissions:** Added first-launch `POST_NOTIFICATIONS` prompt, dedicated Post Notifications row in Settings, API 30+ Notification Listener detail deep-link + App Info fallback, and fixed `NotificationHub` cold-start race & resume refresh
- **OS Blur, Theme Patcher & GPU Renderer:** Fixed live Shizuku/Battery Saver blur status, `ThemePatcherService` cancellation/narrow store matching/running flow, and `GpuRenderer` `skiagl` prop + Gama-style user-app force-stop apply
- **Hotspot Manager (Delta Binder IPC):** Upgraded to Shizuku `ITetheringConnector` + `IWifiManager` + atomic `SoftApConfiguration` with shell fallbacks, fixed SSID/passphrase save, and moved checks off the main thread
- **Activity Studio & Universal PiP:** Fixed `LaunchProxyActivity` async finish race, typed extras (`int:`/`long:`/`bool:`), Activity filter chips, `PipHelper` overlay display ID & `mCurrentFocus` regex parsing, and added native freeform launch
- **Secondary Display & Screensaver:** Moved external `Presentation` into `SecondaryDisplayManager` to survive rotation/navigation, fixed `screensaver_config.xml` settings activity, Matrix Rain trail bitmap, Deep Space star recycling, and Floating Orbs hue animation
- **Walkie Talkie & Music Leveler:** Added UDP 50007 broadcast chat listener, self-echo filtering, `MulticastLock`, `MusicLeveler` `RECORD_AUDIO` prompt, `stopService()` background fix, and main-thread overlay posting

#### 🐛 Bug Fixes
- **build**: fix Kotlin compile errors and run unit tests in CI
- **features**: repair and upgrade 12 system, display, and media features

#### 🧪 Tests
- **ci**: add ActivityStudioHelperTest and scope CI unit tests to maintained suites

---


## [v2.3.7] — 2026-12-07

### Spectra v2.3.7 (237) - Fake Shutdown Upgrade (Beta)

Full Fake Shutdown overhaul with automatic power-dialog interception, persistent state, DND silence, custom PIN/duress exit, and selectable shutdown looks.

- **Foundations & Persistence:** Fixed screen locking via `AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN`, persisted active state across process restarts, cleared state on real reboot, and added `ACTION_SCREEN_ON` re-locking
- **Auto-Trigger:** Automatically intercepts the system power dialog when locked (or always active) using learned signatures + `GlobalActions` heuristics and repeated Back dismissal, with optional routing from Spectra's power menu
- **Convincing Blackout:** Added DND / ringer silence (with alarm option), incoming-call cover-up, Pixel / One UI / Minimal / 0% Battery styles, and an offline charging indicator
- **Exit & Safety:** Added 4–12 digit Spectra PIN exit, silent SOS duress PIN, intruder selfie on 3 wrong PINs, configurable max duration, and a 3-minute auto-ending test mode
- **Settings UI:** Added a dedicated Security → Fake Shutdown screen with permission checks, dialog learning, and window diagnostics

#### ✨ New Features
- **powermenu**: upgrade Fake Shutdown with auto-trigger, PIN, DND, and looks

#### 🐛 Bug Fixes
- **ui**: fix PetalStatusHeroCard import and PetalInfoCard param in FakeShutdownScreen
- **ui**: use PetalGroupTextFieldRow in FakeShutdownScreen

---


## [v2.3.6] — 2026-12-07

### Spectra v2.3.6 (236) - Charging Animation Lock Screen & M3E Polish Update

Lock screen charging animation support and Material 3 Expressive loader ring polish.

- Added `ChargingLockScreenActivity` so charging animations display cleanly over the lock screen when locked, with Shizuku fallback if background activity launch is blocked
- Upgraded the M3E Loader Ring style with `CircularWavyProgressIndicator`, scalloped bolt badge, and grouped stat tiles (Power, Time left, Temperature)
- Enabled "Show on Lock Screen" by default and updated its description in Charging Animation settings

#### ✨ New Features
- **charging**: add lock screen activity and M3E wavy ring polish

---


## [v2.3.5] — 2026-12-07

### Spectra v2.3.5 (235) - Spectra AI Polish & Bug Fixes Update

Cleaner error handling and a searchable full model picker for Spectra AI.

- Fixed OpenRouter low-credit errors by capping default output tokens and adding a clear credit message with a Top up shortcut
- Fixed "Answer without tools" not appearing when a provider rejects tool parameters on a chat-only model
- Rebuilt Browse models into a searchable floating picker showing all models with Tools, Free, context size, and price tags
- Added a warning in AI settings when the selected model cannot use tools, and made Change model scroll straight to the Model section
- Added spacing between the Spectra AI title and Trust chip, and collapsed older chat errors into expandable single-line rows

#### 🐛 Bug Fixes
- **ai**: handle 402 credits and requested-parameters errors, rebuild model picker, polish AI sheet

---


## [v2.3.4] — 2026-12-07

### Spectra v2.3.4 (234) - Spectra AI Polish & Bug Fixes Update

Spectra AI works with more providers and explains problems clearly.

- Fixed the "No endpoints found that support tool use" error with OpenRouter: Spectra now only routes to models that can use tools
- If a model can't use tools, you get a clear message and an "Answer without tools" button instead of raw error text
- New providers: OpenRouter, OpenAI, DeepSeek and Mistral, with "Browse models" for each
- The Spectra AI title no longer breaks onto two lines, and the sheet grows as the chat gets longer
- The Shizuku and API key notices are smaller and scroll with the chat
- Starter prompts are grouped by topic, with haptic feedback and selectable replies

#### 🐛 Bug Fixes
- **ai**: handle models without tool support, add OpenRouter/OpenAI/DeepSeek/Mistral, fix AI sheet layout

---


## [v2.3.3] — 2026-12-07

### Spectra v2.3.3 (233) - Security Fixes Update

App Lock, motion alarm and the Armed tile are more reliable.

- App Lock no longer asks again while you keep using an unlocked app, and no longer lets a locked app slip past after the unlock screen is dismissed
- Three wrong fingerprints on the unlock screen now take an intruder photo
- Motion alarm only watches while the phone is locked and follows sensitivity changes live
- The Armed quick tile needs the phone unlocked to switch off
- Locked Apps list opens without freezing the screen
- Fake Shutdown rebuilt: it now shows above the lock screen, dims to black, silences the phone and locks it, so waking it shows the black screen
- Exit with five taps and then your fingerprint or screen lock; Home, recents and the power menu can no longer reveal it
- It no longer takes an intruder photo or counts as a failed unlock when started, and no longer needs the overlay permission
- Volumes are restored even if the app is killed while shut down

#### 🐛 Bug Fixes
- **security**: import spectra-2.3.3-all-updated-files.zip (v2.3.3)

---


## [v2.3.2] — 2026-12-07

### Spectra v2.3.2 (232) - Polish & Bug Fixes Update

Cleaner dialogs and sheets across the app.

- Dialogs now blur the whole page behind them and no longer show page text through the card
- Long dialogs scroll inside, so the buttons are never pushed off screen
- Dialogs and sheets stay clear of the keyboard and the navigation bar

#### ✨ New Features
- **ai**: import spectra-ai-phase6-7.zip

#### 🐛 Bug Fixes
- **ui**: import spectra-2.3.2-dialog-fix.zip (v2.3.2)

---


## [v2.3.1] — 2026-12-07

### Spectra v2.3.1 (231) - Frosted Volume Panel

The volume side bar and the open sheet are now frosted glass, and the Android 17 sheet follows the system panel layout.

- The side bar and the open sheet use real system blur on devices that support it, and stay solid where blur is off (battery saver, some ROMs)
- The open sheet docks to the bottom edge, slides in with its blur, and closes on a tap outside or a drag down on its header
- Android 17 sheet footer matches the system panel: Device Settings and Live Caption pills with captions, then Settings and Done; the Media row gets the expand chevron
- Android 15 header card and slider rows are see-through over the blur
- Sheet sliders react correctly from the first touch, tap and drag no longer jump, and the fill no longer overlaps the handle at low volumes
- The handle narrows when pressed, haptic ticks follow the real volume steps, and the slider no longer snaps back when you let go
- The sheet keeps clear of the navigation bar, and the side bar fits short screens
- A volume key press no longer moves a slider you are holding

#### ✨ New Features
- **volume**: import spectra-v2.3.1-volume.zip (v2.3.1)

#### 🔧 Chores
- **changelog**: auto-update changelog for v2.3 [skip ci]

---


## [v2.3] — 2026-12-06

### Spectra v2.3 (230) - Spectra v2.3 (Stable)

A major feature and polish release bringing the **Spectra AI Assistant**, a complete **Anti-Theft & SOS Security Suite**, and **Material 3 Expressive** UI upgrades.

### Highlights (v2.2 → v2.3)

- **Spectra AI Assistant:** Built-in AI assistant integration across phases 1–5.
- **Anti-Theft & Security Suite:**
  - **Per-App Lock:** Pick apps to lock behind biometric/device PIN, with Back-button bypass protection and screen-off grace reset.
  - **Fake Shutdown:** Immersive fullscreen simulated power-off overlay with audio mute/restore, power-dialog interception, intruder capture, and 5-tap secret exit.
  - **Emergency SOS & Trusted Contacts:** Multi-contact SOS alerts (direct SMS in GitHub build, tap-to-send notification otherwise), Emergency Purge, and Low-Battery Last-Location Ping.
  - **Tamper & Intruder Guards:** SIM-Swap Guard, Charger Tamper Guard, Failed-Unlock Escalation, Screen-Wake Audit Log, Safe-Zone Geofence, Quick-Tile Armed Mode, and Motion Alarm reliability fixes.
  - **ARP Integrity Check:** Duplicate-MAC / rogue-device anomaly detection in LAN Inspector.
  - **Unified Security Health Card:** Live protection summary in Privacy Guard.
- **UI & Polish:**
  - **Glass Header & Bottom Blur:** Expressive translucent headers and navbar blur refinements.
  - **Smooth Predictive Back:** Improved predictive back transitions across screens.
  - **Navbar & Volume Fixes:** Consistent floating navbar spacing, volume panel blur, and volume control fixes.

#### ✨ New Features
- **ui**: import spectra-smooth-back.zip
- **volume**: import spectra-volume-blur.zip
- **ui**: import spectra-glass-header.zip without version bump

#### 🐛 Bug Fixes
- **ci**: satisfy M3E text field and manifest wiring guardrails for v2.3
- **security**: import spectra-hammer-fixes.zip
- **volume**: import spectra-volume-fix.zip
- **ui**: import spectra-navbar-fix.zip (v2.2.1)

#### 🔧 Chores
- **changelog**: auto-update changelog for v2.2.3 [skip ci]
- **changelog**: auto-update changelog for v2.2.2 [skip ci]
- **changelog**: auto-update changelog for v2.2.1 [skip ci]

#### ⚙️ CI / Build
- trigger full signed release build on v* tags and release commits

### Included Beta Changes

#### v2.2.1 - Polish & Bug Fixes Update
Fixed the black strip behind the bottom bar on feature pages.
- Page content now scrolls under the blurred floating bar, like on Home and Settings

#### v2.2.2 - Glass Header & Volume Panel Update
The header turns to glass on scroll, and the volume panel now behaves like the Android 15 and 17 ones.
- Header goes see-through and blurs the content under it while you scroll (new Header Glass Blur toggle in Settings)
- All feature pages now scroll under both the header and the bottom bar, no more black strip
- Volume sheet sliders react correctly from the first touch, tap and drag no longer jump
- Slider handle narrows when pressed, and the fill no longer overlaps it at low volumes
- Haptic ticks follow the real volume steps, and the slider no longer snaps back when you let go
- The sheet slides in cleanly, keeps clear of the navigation bar and can be dragged down to close
- The side bar fits short screens, and a key press no longer moves a slider you are holding
- The open volume sheet is now frosted glass over a blurred background, like the system panel
- Where the system blur is off (battery saver, some ROMs) it falls back to a blurred screenshot
- Settings and Done stay pinned at the bottom of the sheet instead of scrolling away

#### v2.2.3 - Smooth Back Update
Going back from a page now flows straight into the bottom bar, with no wait or flicker.
- Back swipe now pops at release, so the bar switches to its tabs while the page is still sliding away
- The bar follows your finger with no lag during the swipe
- No more soft, low-res flash when the page below appears
- A page that is already leaving can no longer catch a second swipe

#### v2.2.4 - Anti-Theft Fixes Update
App Lock, SOS and the tamper guards now actually work in the background.
- SOS texts every saved contact (real SMS in the GitHub build, tap-to-send notification otherwise) and you can add contacts in Privacy Guard
- App Lock: pick which apps to lock, Back no longer bypasses the lock, grace resets when the screen turns off
- Charger, SIM and low-battery guards now fire reliably and only once per event
- Motion alarm no longer false-triggers right after arming and keeps working with the screen off

---


## [v2.2.3] — 2026-12-06

### Spectra v2.2.3 (223)

#### ✨ New Features
- **ui**: import spectra-smooth-back.zip

---


## [v2.2.2] — 2026-12-06

### Spectra v2.2.2 (222) - Glass Header Update

The top header now turns to glass when you scroll, matching the bottom bar.

- Header goes see-through and blurs the content under it while you scroll (new Header Glass Blur toggle in Settings)
- All feature pages now scroll under both the header and the bottom bar, no more black strip
- Blur is skipped in battery saver and the header stays solid

#### 🐛 Bug Fixes
- **volume**: import spectra-volume-fix.zip

---


## [v2.2.1] — 2026-12-06

### Spectra v2.2.1 (221) - Polish & Bug Fixes Update

Fixed the black strip behind the bottom bar on feature pages.

- Page content now scrolls under the blurred floating bar, like on Home and Settings

#### 🐛 Bug Fixes
- **ui**: import spectra-navbar-fix.zip (v2.2.1)

---


## [v2.2] — 2026-12-06

### Spectra v2.2 (220) - Material 3 Expressive Polish Update

Highlights from `v2.1` to `v2.2`:
- **App Patcher (Non-root Xposed)**: New NPatch-based APK patcher in Developer & Power to embed Xposed modules, re-sign, and install via Shizuku/ADB.
- **Spectra Studio & OS-Aware Profiles**: Replaced App Profiles with Spectra Studio, adding One UI options and profile import/export.
- **Built-in Wireless ADB**: Added native ADB connection as an alternative to Shizuku, with pure DER X.509 certificate generation.
- **AOSP Recorded UI Sounds**: Replaced synthesized sound effects with recorded AOSP UI sounds.
- **Material 3 `1.5.0` Stable & Expressive UI**: Upgraded to Material 3 `1.5.0`, migrated `ExpressiveButtonGroup` to `ToggleButton` with shape morphing, restyled `PetalGroupTextFieldRow` with `TextFieldDefaults` tonal colors, added `PetalTooltipBox`, and replaced bordered color swatches with tonal `Surface` rings.
- **Toolchain & Platform**: Updated Gradle to `9.9.3`, `targetSdk` to `37` (Android 17), and added `ShellInputValidatorTest` unit tests.

#### ✨ New Features
- **apppatcher**: add non-root Xposed App Patcher based on NPatch
- import v2.1.4 changes (app controls, flagship unlocks, lookback)
- replace synthesized sounds with AOSP recorded UI sounds
- built-in ADB connection as an alternative to Shizuku
- **studio**: replace App Profiles with Spectra Studio (2.1.2)
- **profiles**: OS-aware profiles for One UI, import/export (2.1.1)

#### 🐛 Bug Fixes
- **m3e**: use ToggleButtonShapes in ExpressiveButtonGroup
- **m3e**: fix M3 1.5.0 API calls and add ShellInputValidatorTest
- **m3e**: resolve Material 3 1.5.0 import and API mismatches
- **apppatcher**: fix remaining compile errors in AppPatcherScreen and HomeScreen
- **apppatcher**: align Petal component parameters in AppPatcherScreen
- **adb**: replace sun.security.x509 with pure DER X.509 cert generation
- **build**: add --add-exports=java.base/sun.security.x509=ALL-UNNAMED to gradle.properties
- **build**: export sun.security.x509 for Kotlin compiler
- **build**: keep Java 17 for sun.security.x509 compatibility
- **build**: allow libadb's spake2 group from JitPack

#### 🎨 UI / Design
- **m3e**: replace bordered color swatches with tonal Surface rings
- **m3e**: add PetalTooltipBox with caret and apply in AppPatcherScreen
- **m3e**: restyle PetalGroupTextFieldRow with TextFieldDefaults tonal colors
- **m3e**: migrate ExpressiveButtonGroup to official ToggleButton with shape morphing

#### 🔧 Chores
- **deps**: upgrade material3 to 1.5.0 stable and remove unused Slider import
- **changelog**: auto-update changelog for v2.1.5 [skip ci]
- **ci**: update actions/upload-artifact to v6 (Node.js 24)
- **changelog**: auto-update changelog for v2.1.4 [skip ci]
- **build**: update Gradle to 9.9.3, Java to 21, and targetSdk to 37
- **changelog**: auto-update changelog for v2.1.2 [skip ci]
- **changelog**: auto-update changelog for v2.1.1 [skip ci]

### Included Beta Changes

#### v2.1.1 - OS Profiles Update
App Profiles can now carry options for your phone's OS, starting with Samsung One UI.
- New experimental One UI and status bar options per app (needs Shizuku)
- New import and export for app profiles

#### v2.1.2 - Spectra Studio Update
Spectra Studio replaces App Profiles with a customization hub for your phone's OS.
- New studios with standard Android options and extras for some brands (experimental, needs Shizuku)
- Restore a single studio or everything Studio changed
- App Profiles has been removed, so saved per-app profiles no longer apply

#### v2.1.3 - Polish & Bug Fixes Update
Two features no longer fail for reasons Android never allowed.
- HyperOS Advanced Blur now applies correctly instead of always reporting a failure.
- LookBack tells you up front when Android 14 or newer will refuse a downgrade, instead of ending in an install error.

#### v2.1.4 - App Controls Update
A new screen to control one app at a time, using official Android commands only.
- New App Controls: allow or restrict background activity for an app.
- Turn battery optimisation off or on for an app.
- Set a per-app language on Android 13 and newer (the app must support it).

#### v2.1.5 - App Patcher Update
- Added **App Patcher** in Developer & Power: non-root Xposed APK patcher based on NPatch (GPL-3.0).
- Supports selecting an installed app or external APK, optionally embedding Xposed module APKs, re-signing, and installing via Shizuku/ADB `pm install`.

#### v2.1.6 - Material 3 Stable Update
- Upgraded `androidx.compose.material3` from `1.5.0-alpha22` to stable `1.5.0` and removed an unused `Slider` import in `WidgetSettingsScreen`.

#### v2.1.7 - Toggle Buttons Update
- Updated `ExpressiveButtonGroup` in `SpectraControls.kt` to use the official Material 3 `ToggleButton` family with shape morphing while keeping all 21 calling screens unchanged.

#### v2.1.8 - Text Field Polish Update
- Restyled `PetalGroupTextFieldRow` in `SpectraContainment.kt` using Material 3 `TextField` and `TextFieldDefaults` tonal colors with an inside label while keeping all parameters and positional shapes unchanged.

#### v2.1.9 - Tooltips Update
- Added `PetalTooltipBox` in `SpectraTransientSurfaces.kt` using Material 3 1.5.0 `PlainTooltip` with `TooltipDefaults.caretShape()` and applied it to `AppPatcherScreen`.
- Skipped `FloatingActionButtonMenu` because existing FABs (such as `WalkieTalkieScreen`) are single-action.

---


## [v2.1.5] — 2026-12-06

### Spectra v2.1.5 (215) - App Patcher Update

- Added **App Patcher** in Developer & Power: non-root Xposed APK patcher based on NPatch (GPL-3.0).
- Supports selecting an installed app or external APK, optionally embedding Xposed module APKs, re-signing, and installing via Shizuku/ADB `pm install`.

#### ✨ New Features
- **apppatcher**: add non-root Xposed App Patcher based on NPatch

#### 🐛 Bug Fixes
- **apppatcher**: fix remaining compile errors in AppPatcherScreen and HomeScreen
- **apppatcher**: align Petal component parameters in AppPatcherScreen

---


## [v2.1.4] — 2026-12-06

### Spectra v2.1.4 (214) - App Controls Update

A new screen to control one app at a time, using official Android commands only.

- New App Controls: allow or restrict background activity for an app.
- Turn battery optimisation off or on for an app.
- Set a per-app language on Android 13 and newer (the app must support it).

#### ✨ New Features
- import v2.1.4 changes (app controls, flagship unlocks, lookback)

---


## [v2.1.2] — 2026-12-05

### Spectra v2.1.2 (212) - Spectra Studio Update

Spectra Studio replaces App Profiles with a customization hub for your phone's OS.

- New studios with standard Android options and extras for some brands (experimental, needs Shizuku)
- Restore a single studio or everything Studio changed
- App Profiles has been removed, so saved per-app profiles no longer apply

#### ✨ New Features
- **studio**: replace App Profiles with Spectra Studio (2.1.2)

---


## [v2.1.1] — 2026-12-05

### Spectra v2.1.1 (211) - OS Profiles Update

App Profiles can now carry options for your phone's OS, starting with Samsung One UI.

- New experimental One UI and status bar options per app (needs Shizuku)
- New import and export for app profiles

#### ✨ New Features
- **profiles**: OS-aware profiles for One UI, import/export (2.1.1)

---


## [v2.1] — 2026-12-04

### Spectra v2.1 (210) - The End of The Beginning

Introduces Spectra's pre-release (beta) program, unified versioning, and a wave of polish across volume, security, and updates.

- **Beta program & unified versioning**: 2-part versions (`2.1`) are stable and 3-part versions (`2.1.1`) are beta, with unified `versionCode` (`major*100 + minor*10 + patch`) across all flavors.
- **In-app updater**: Join the beta program from App Updates with a clear downgrade warning, Beta badges, and highest-version selection.
- **Intruder Selfie**: Capture a photo on failed unlock attempts with a dedicated management screen.
- **Volume panel**: Fixed slider jumps during touch, added outside-tap dismissal, and added a DND access prompt when needed.
- **CI**: Fixed release APK publishing and optimized conditional Captions Addon builds.

#### ✨ New Features
- **release**: add pre-release (beta) system and ship v2.1 (The End of The Beginning)

#### 🐛 Bug Fixes
- **ui**: add missing Material3 imports in AppUpdatesScreen

#### ⚙️ CI / Build
- fix job-level if expression in android_build.yml

---


## [v2.0] — 2026-12-04

### Spectra v2.0 (200) - Major Release

#### ✨ New Features
- **welcome**: M3E welcome screen with animated changelogs from release notes
- **updates**: real changelogs with search and filters, live alerts, M3E cards
- **support**: add Telegram channel and group to README, Settings and Updates

#### 🐛 Bug Fixes
- **welcome**: show once per update and not again after Reset all

---


## [v1.15.0] — 2026-12-04

### Spectra v1.15.0 (200) - Volume Panel Refresh Update

A cleaner, calmer volume panel with proper Android 17 and Android 15 layouts.

- The panel now hides by itself like the system one and stays open while you touch it
- More options (media keys, boost, DND, output, per-app, sleep) start closed; open them from the panel or turn on "Open More Options by Default"
- Settings and Done are now an M3E connected button group, with Live Caption as a toggle in the middle
- Fixed the sheet being cut off by the status bar and navigation bar
- Fixed the faint square edge around the side bar when blur is on
- Sheet sliders now share the side bar's split-track look

#### ✨ New Features
- **powermenu**: real Spectra power menu with Assistant and Cover triggers
- **navbar**: pill follows back swipe from tab pages to Home

#### 🐛 Bug Fixes
- **powermenu**: remove unsupported supportsLaunchFromKeyguard attribute
- **powermenu**: use PetalTonalButton instead of OutlinedButton
- **volume**: use Icons.Rounded.SettingsIcon
- **volume**: clean up SettingsIcon import
- **volume**: alias Icons.Rounded.Settings as SettingsIcon
- **volume**: add Icons.Rounded.Settings import
- **volume**: restore ClosedCaptionOff import
- **volume**: add missing Icons.Rounded.Settings import
- **volume**: import spectra-volume-panel-fix

---


## [v1.14.1] — 2026-12-04

### Spectra v1.14.1 (199) - Polish & Bug Fixes Update

Back navigation now looks the same everywhere.

- Back blur stays visible while you drag and follows your Blur Strength and Backdrop Dim settings.
- No more second ghost navigation bar behind the page during a back swipe.
- Back button and back swipe now use matching motion.

#### ✨ New Features
- **extradim**: add Extra Dim feature from Bhanu7773-dev/extradim

#### 🐛 Bug Fixes
- **back**: consistent predictive back with settings-driven blur, no ghost nav bar
- **ui**: enable predictive back and clear depth blur on bottom-navbar pages

#### 🎨 UI / Design
- **captionaddon**: use Spectra M3E containment, solid icons, borderless segmented buttons, and hide from launcher
- **captionaddon**: redesign with M3E containment, icons, segmented buttons; only build changed modules

---


## [v1.14.0] — 2026-12-03

### Spectra v1.14.0 (198) - Expressive Widgets Update

Spectra's home screen widgets have been rebuilt with Jetpack Glance and can now be customised.

- Redesigned Quick Toggles, Status & Cache and Private DNS widgets
- New Soundscapes, Battery Ring, App Freezer and Tool Launcher widgets
- Customise colors, shapes, layout and content in Settings, or per widget
- Previews in the system widget picker

#### ✨ New Features
- **widgets**: import spectra-widgets-v1.14.0 with M3E & HomeScreen fixes
- featured carousel and reorganised sections on the home screen

#### 🐛 Bug Fixes
- **widgets,ci**: add Glance deps and only build :captionaddon when changed
- **ui,ci**: fix HomeScreen toList() and label main/optional-captions APKs

---


## [v1.12.1] — 2026-12-03

### Spectra v1.12.1 (196) - Modular Live Caption Add-on Update

Moved offline Live Caption (Vosk + JNA) into an optional signed add-on APK to keep the main Spectra app small.

- Main Spectra APK no longer bundles Vosk or JNA, shrinking the download size back to ~8 MB.
- Added optional `Spectra Captions` add-on (`arm64-v8a` & `armeabi-v7a`) with signature-verified IPC and in-app installer.
- Self-updater now filters out add-on APKs when checking for main Spectra updates.

#### ✨ New Features
- **livecaption**: move offline Live Caption into optional :captionaddon APK

---


## [v1.12.0] — 2026-12-03

### Spectra v1.12.0 (195) - Volume Styles & Live Caption Update

A new Android 15 volume slider, plus fixes for the volume panel.

- New Android 15 style slider, selectable next to Android 17
- Fixed a crash when opening more options on the volume panel
- Android 17 slider has a cleaner split track and handle
- Sliding now follows your finger from the first touch
- Holding a volume key now keeps changing the volume
- Always-on background blur on both volume panel styles
- New offline Live Caption, from its own screen or the volume panel
- Side slider now controls the sound that is active (media, call, ring or alarm)
- Volume keys are left to the system during ringing calls and alarms
- Expanded panel adds media controls, volume boost, Do Not Disturb, output, per-app and sleep timer

#### ✨ New Features
- import spectra-v1.12.0-full
- import spectra-v1.12.0-all-changes

#### 🐛 Bug Fixes
- **volume**: qualify BoxWithConstraints.maxWidth receiver
- **volume**: qualify BoxWithConstraints.maxWidth receiver
- **ui**: add calculateStartPadding/calculateEndPadding imports
- **ui**: import spectra-navbar-files

---


## [v1.11.1] — 2026-12-03

### Spectra v1.11.1 (194) - Polish & Bug Fixes Update

Clearer 5G SA control in Signal Lock.

- 5G SA only now asks for confirmation
- Mobile network mode is read back after each change

#### ✨ New Features
- **signallock**: import signal-lock-sa-update (v1.11.1)

---


## [v1.11.0] — 2026-12-03

### Spectra v1.11.0 (193) - Signal Lock Update

Switcher 5G is now Signal Lock, with a working Wi-Fi band lock.

- Lock a network to 5/6 GHz or 2.4 GHz, with automatic fallback
- Background watcher that re-arms after reboot
- Mobile network mode now uses Android's phone service (Shizuku)
- Redesigned Material 3 Expressive page

#### ✨ New Features
- **signallock**: import spectra-signal-lock-changes (v1.11.0)

---


## [v1.10.0] — 2026-12-03

### Spectra v1.10.0 (192) - Smart Updater Update

Spectra now updates itself: it finds new releases, downloads them and installs them in the background, with a fresh updater screen and full changelogs.

- New App updates screen in Material 3 Expressive with an update banner, live download progress and expandable "What's new" cards
- Automatic install: new versions download over Wi-Fi and install on their own (silently with Shizuku, or with the Android installer)
- Changelogs for every version you skipped, plus a "Spectra updated" notification after each update
- Resumable downloads with checksum, package and version checks before anything is installed
- Choose how often Spectra checks, Wi-Fi only, and whether to include pre-releases
- Removed the old update checker, tracked-repo updater and its settings
- Fixed the missing install permission that stopped in-app updates from installing

#### ✨ New Features
- **updater**: import spectra-smart-updater (v1.10.0)

#### 🐛 Bug Fixes
- update AutoMirrored icon imports

#### 🔧 Chores
- fix deprecated AutoMirrored icon and unnecessary !! warnings
- **changelog**: auto-update changelog for v1.9.1 [skip ci]

---


## [v1.9.1] — 2026-12-03

### Spectra v1.9.1 (191)

---


## [v1.9.0] — 2026-12-03

### Spectra v1.9.0 (159) - Fake Call Redesign Update

Fake Call now has a full Android 17 style call screen, built with Material 3 Expressive.

- New incoming and in-call screens with an expressive avatar, pill action buttons and a swipe-to-answer option
- In-call tools: speaker and Bluetooth routing, mute, hold, keypad with tones, add call and a recording indicator
- Reply with a message, remind me later, silence the ringer and spam-caller warning
- Shows over the lock screen and wakes the display; minimizing leaves the status bar call chip
- New "System call" engine registers a real self-managed Telecom call
- Caller photo, custom ringtone, voice audio, auto-end timer and a live preview
- Scheduled calls now fire even after the app is closed
- Fixed the call service permissions required on Android 14+

#### ✨ New Features
- **fakecall**: import M3E Fake Call overhaul (v1.9.0)
- **osblur**: add OS Level Blur toggle for supported devices

#### 🐛 Bug Fixes
- **ui**: wire onBack in PermissionSetupScreen and persist TaskManager interval
- resolve Fake Call FGS crash, guard startActivity calls, offload PipHelper
- **osblur,freezer**: fix OsBlur build and route AppFreezer through Shizuku

#### 🎨 UI / Design
- **nav**: add springy entrance and mode/FAB transitions to floating navbar
- **nav**: use transparent scrim for progressive bottom blur on all pages
- **nav**: keep bottom blur on subpages, remove dark scrim
- **nav**: disable bottom blur scrim on subpages

#### ⚙️ CI / Build
- remove unit test step from release build workflow

---


## [v1.8.1] — 2026-12-03

### Spectra v1.8.1 (158) - Polish & Bug Fixes Update

Mixed Audio now uses the Spectra card style and fits on one row.

- Fixed the "Focus: Deny" button squeezing into a tall narrow column
- App cards use Spectra icon badges, a mute switch and a connected focus button group

#### ✨ New Features
- add AR Enabler page for ARCore checks and install

#### 🐛 Bug Fixes
- clip Home card watermark glyphs to the card
- set compileSdkMinor 1 for Compose UI 1.13 build
- seamless nav bar back-swipe fold and real progressive navbar blur
- **ui**: remove full-screen Modifier.blur in spectraBottomBlur

#### 🎨 UI / Design
- rebuild Mixed Audio app cards with Spectra components and fix focus button layout
- **settings**: remove back arrow from Settings header

#### 📝 Docs
- add Play Protect installation notes

---


## [v1.7.1] — 2026-12-03

### Spectra v1.7.1 (153) - Essentials Navbar & Polish Update

The bottom bar now looks and moves exactly like Essentials, and the back swipe finally behaves.

- New primary coloured floating toolbar with a liquid sliding pill and animated tab icons
- Pages morph the tabs into a back button with the page title, with a shared-bounds transition
- Swiping back folds the title away and keeps a single back arrow, no more doubled or broken arrows
- Search and Home shortcut buttons share the same Essentials style

#### ✨ New Features
- **nav**: import SpectraFloatingNavBar and apply essentials navbar patch
- **ui**: enable in-app Gaussian blur in spectraBottomBlur independent of OS blur

#### 🐛 Bug Fixes
- **volume**: consume volume key events and adjust stream silently to hide system panel

---


## [v1.7.0] — 2026-12-02

### Spectra v1.7.0 (152) - M3E Volume & Power Update

The volume panel and power menu now match Android 17, and they finally work the way they should.

- New side volume bar and bottom sheet with docked layout, real blur and a fixed icon slot on every slider
- The expanded sheet stays open until you tap Done or outside it
- Smoother dragging, no more jumping between volume steps
- Hardware volume keys open the panel when the switch is on
- Power off, Restart and Lockdown now work with Shizuku, root or the accessibility service
- Fresh 2x2 power menu with a spring animation, and a live preview in Volume & Power

#### ✨ New Features
- **volume**: import spectra-volume-power

---


## [v1.6.0] — 2026-12-02

### Spectra v1.6.0 (151) - Essentials Navbar Update

A new floating bottom bar with real blur, a ghost-shaped search button and back-swipe animation.

- New liquid sliding pill for Home and Settings tabs
- Real gaussian blur on the content behind the bar (toggle in Settings)
- Floating ghost-shaped search button replaces the search bar on Home
- The bar now shows on every page with a back button and the page title
- Swiping back shrinks the bar into an arrow that follows your finger

#### ✨ New Features
- **nav**: import spectra-navbar-changes
- **backtap**: add accelerometer BackTapDetector, Triple Tap, Sensitivity & Gates
- **notifications**: add Android 16+ Live Actions with 5s auto-dismiss & deduplication
- **nav**: add M3E floating 2-tab navbar with blur & predictive back arrow, remove top Settings icon
- **volume**: add per-app volume control via Shizuku and Quick Settings tile
- **volume**: Android 17 M3E volume bar, expanded sheet & 2x2 power menu
- **onboarding**: show welcome/changelog only on first launch or after app update
- **home**: add Home Card Watermark Glyphs toggle (default off)
- **device-info**: upgrade DeviceInfoScreen with RvSystem Monitor M3E cards & glyph watermarks
- **ui**: add M3E PetalSkeletonGroup and wire into ActivityStudioScreen

#### 🐛 Bug Fixes
- **ui**: replace remaining radioRow in DoubleTapBackScreen
- **ui**: use PetalGroupRadioRow in DoubleTapBackScreen
- **build**: resolve duplicate doubleTapBackApp, AppPickerDialog, and SpectraBottomBlur
- **ui**: tighten home watermark glyph size and offset to prevent overflow
- **ui**: use PetalSlider in VolumeStylesScreen
- **build**: use Notifications icon in SettingsScreen and Slider in VolumeStylesScreen
- **build**: fix Alignment import in Navigation and PetalRowGroup DSL in VolumeStylesScreen
- **ui**: use FilledTonalButton instead of OutlinedButton in VolumeStylesScreen
- **ui**: support solid icon badges in PetalSettingsToggleRow across all settings
- **ui**: add missing Modifier.clip import in HomeScreen
- **terminal**: use runCommandWithOutput().second and PetalText.sectionHeader
- **build**: import PetalSkeletonGroup to avoid shadowing by AppEntry 'app' variable
- **build**: add animateFloat import to SpectraTransientSurfaces
- **build**: add animateFloat & offset imports and fix Column skeleton in ActivityStudioScreen

#### 🎨 UI / Design
- app-wide solid icon badges by default, cleaner home glyph cards, M3E changelog icons

#### ♻️ Refactors
- **local-adb**: recreate TerminalScreen in pure M3E UI and fix header overflow

#### 🗒 Other
- build: suppress AGP sdk.dir warning in gradle.properties
- site: use Material Symbols Rounded icons in changelog section headers

---


## [v1.5.0] — 2026-12-02

### Spectra v1.5.0 (150) - Local ADB, Accessibility Manager & M3E Polish
- **Expressive Header Toggle**: Restored M3E expressive header UI and added a toggle in Settings.
- **Accessibility Manager**: Integrated service listing, `WRITE_SECURE_SETTINGS`/Shizuku toggling, and Keep-Alive pinning.
- **Local ADB**: Upgraded Terminal to Local ADB (inspired by `aShellYou`) with bookmarks, command history, output search, and copy.
- **Grant All via ADB & Shizuku**: One-tap ADB command copy and Shizuku runner in Settings & Welcome screen (including Notification Listener and Accessibility Service).
- **Builtin App Updater**: Added silent Shizuku APK installation (`pm install -r -d`) with `PackageInstaller` fallback.
- **Ever Haptics**: Added download link in Custom Haptics settings.
- **Play Protect**: Removed unused sensitive permissions (`REQUEST_INSTALL_PACKAGES`, `CALL_PHONE`, `MANAGE_OWN_CALLS`, `GET_TASKS`) from `AndroidManifest.xml`.
- **Launch Animation**: Fixed Quantum splash flash when normal app launch animation is selected.
- **UI Cleanup**: Removed `SpectraSignatureFooter` from Home & Settings.
- **Build & CI**: Enabled Gradle configuration cache and 4 R8 workers.

## [v1.4.1] — 2026-12-02

### Spectra v1.4.1 (123) - Stability Update

Fixes a build error introduced with Chromatica.

- Fixed release build failing on missing imports
- Chromatica tile icon now resolves correctly on the home screen

#### ✨ New Features
- add Chromatica system Monet theming (root & non-root, boot restore)
- **flagship**: add visual previews for flagship tweaks
- AOD style picker, verified SystemUI restart/force-stop, exact reset
- Oplus effects, AOD picker, verified SystemUI restart and exact reset

#### 🐛 Bug Fixes
- add missing imports breaking release build
- **flagship**: detect blocked settings writes, verify writes by read-back, merge duplicate tweaks
- **site**: repair changelog.js syntax error and escape bug in update_changelog_js.py

#### 🔧 Chores
- hide website and helper files from GitHub language stats

#### 📝 Docs
- **readme**: organize buttons/badges and make mockups full-width

#### 🗒 Other
- Chromatica: use PetalTonalButton for reset (fix CI guardrail)
- Private DNS: use PetalGroupTextFieldRow in add-provider dialog (fix CI guardrail)
- Official M3E motion tokens, button morph, wavy progress
- Private DNS: editable providers, cycle mode, shared switcher
- Fix segmented button labels and rework QS tile icons/behavior

---


## [v1.3.0] — 2026-12-02

### Spectra v1.3.0 (121) - Cache Cleaner & Debloater Update

A rebuilt Cache Cleaner with a new Junk Files tab, and a safer, more capable Debloater.

- **Fixed:** Cache Cleaner now really runs through Shizuku. It used to run as Spectra's own user and call a command that does not exist, so nothing was cleared
- **New:** per-app cache sizes in one fast pass, "Clean all caches" in a single step, and freed-space reporting
- **New:** Junk Files tab (inspired by LTE Cleaner FOSS): logs, temp files, empty folders, ad/tracker leftovers, installers and orphaned app folders, with review, whitelist, custom regex rules and daily/weekly scheduling
- **Fixed:** Debloater disable now uses `pm disable-user`, so it works on system apps; restore targets user 0
- **New:** Debloater confirmations for risky tiers, protected apps (launcher, keyboard, Shizuku, core system), state and source filters, select-all, result summary and one-tap Undo

#### ✨ New Features
- rebuild Cache Cleaner via Shizuku, add Junk Files tab, upgrade Debloater

#### 🐛 Bug Fixes
- **services**: stop foreground-service crashes, restore Flows after boot

#### 🎨 UI / Design
- restore v1.1.0 primary/secondary/tertiary PetalBadgeVariant icon colors in HomeScreen
- restore v1.1.0 ExpressiveIconButton and PetalGroupIconBadge icon design
- flat Material 3 Expressive redesign with Petal containment

---


## [v1.2.0] — 2026-12-01

### Spectra v1.2.0 (120) - Polish & Bug Fixes Update

Security hardening, crash fixes, a more reliable updater and a new one-tap GPU Renderer tile.

- **New:** GPU Renderer Quick Settings tile - switch Vulkan / OpenGL in one tap, verified by read-back (also listed in Custom QS Tiles)
- **Better:** GPU renderer restore after reboot now retries with backoff and also handles quick-boot broadcasts
- **Security:** Flows no longer listen on an exported receiver, Intent Shell has a global brute-force lockout, and Debloater / App Profiles shell arguments are validated and quoted
- **Fixed:** crashes in the app icon picker, boot-time service start and the Hail unsuspend receiver; battery screens no longer risk a divide-by-zero
- **Fixed:** app updater now has network timeouts, closes streams and deletes incomplete downloads
- **Fixed:** Flagship Unlocks "SkiaVK" reset now clears the override instead of forcing OpenGL
- **Dev:** repaired the unit tests, added JUnit, and CI now runs them

#### 📝 Docs
- **release**: add named update for v1.2.0 and release-notes rule

#### 🗒 Other
- fix+feat: security hardening, crash fixes, updater timeouts, GPU Renderer QS tile with boot retry, repair unit tests

---


All notable changes to Spectra are documented here.
Auto-generated by CI on every release — do **not** edit manually.

---

## [v1.1.0] — 2026-12-01

### Spectra v1.1.0 (110)

#### ✨ New Features
- **renderer**: GPU Renderer — switch the system graphics API between Vulkan and OpenGL via Shizuku (`debug.hwui.renderer`), verified by read-back, with optional SystemUI soft-restart, reset to system default, and automatic restore after reboot (inspired by GAMA)

#### 🐛 Bug Fixes
- **ui**: pass the required `onClick` to `PetalGroupRow` in Install Quarantine and Temporary Permissions, fixing the release build

#### 📝 Docs
- **readme**: add the Get it on Orion Store badge and GPU Renderer feature entry; credit GAMA in THIRD_PARTY.md

---

## [v1.0.7] — 2026-12-01

### Spectra v1.0.7 (107)

#### ✨ New Features
- **flows**: Spectra Flows — trigger → action automations (charger, battery, screen, headset, airplane mode → torch, ringer, DND, volume, launch app, notification, Shizuku shell)
- **profiles**: App Profiles — per-app refresh rate, ringer, DND, media volume and brightness that revert when you leave the app
- **notifications**: Notification Hub — local notification history log with dismiss/snooze rules by app or keyword
- **activity-studio**: Activity Studio — browse every activity of any app, launch private ones via Shizuku, pass action/data/extras, pin home-screen shortcuts, favorites, and a new Flows "Launch activity" action

---

## [v1.0.6] — 2026-11-30

### Spectra v1.0.6 (106)

#### 🎨 UI / Design
- **ui**: unify theming on SpectraExpressiveTheme, drop borders, remove dead Hail legacy code

---

## [v1.0.5] — 2026-11-30

### Spectra v1.0.5 (105)

#### ✨ New Features
- **reviews**: require 60s account age before first review (anti-spam)
- **reviews**: rate & review on website and app via Firebase
- **site**: social preview image + SEO for reviews page; use pages.dev domain

#### 🐛 Bug Fixes
- **reviews**: use PetalGroupTextFieldRow to satisfy M3E guardrails
- **header**: animate only on title changes; subtitle updates in place

#### 🔧 Chores
- add AGENTS.md with version bump rule
- **reviews**: add Firebase project config for reviews

#### ⚙️ CI / Build
- take version from build.gradle.kts instead of run number; set 1.0.4 (104)

---

## [v1.0.0] — 2026-11-01

### Spectra v1.0.0 (100)

#### ✨ New Features
- **Animated app icon and Quantum launch**: Android 12+ animated Spectra Prism splash screen
- **Bloom morphing background**: `androidx.graphics.shapes.Morph` canvas background with `PetalSpring` motion and Reduce Motion support
- **Petal containment UI**: every screen follows `SpectraScaffold` → `PetalSettingsSection` → `PetalRowGroup` with positional shapes and no dividers
- **Predictive back**: native Android 14+ back progress via `SpectraPredictiveBackContainer`
- **Gestures & power**: Shake for Torch, Twist for Camera, Double Tap Back, Flip to DND, Charging Animation, Screen-Off Actions
- **Audio, haptics & soundscapes**: 5-band Equalizer, Volume Booster, Volume Styles, Custom Haptics and Sounds, Focus Soundscapes, Music Reactive Light and Leveler
- **Visuals & media lab**: 15+ Quick Settings tiles, Screensaver, offline Image Upscaler, Display Scaling, Secondary Display, Eye Dropper
- **System & Shizuku**: App Freezer (Hail engine), Flagship Unlocks, Hardware Benchmark, Battery Health, Charge Limit, Task Manager, Cache Cleaner, Terminal, Shizuku Bridge
- **Security & diagnostics**: APK Auditor, Privacy Guard, Sensor Lab, LAN Inspector, Device Info, Walkie Talkie, Fake Call, Security Motion Alert

#### ⚙️ CI / Build
- Kotlin `2.4.21`, Compose BOM `2026.09.00`, Material 3 `1.5.0-alpha22`, AGP `9.5.1`
- GitHub Actions verifies M3E UI guardrails and wiring before signing the release APK

---
