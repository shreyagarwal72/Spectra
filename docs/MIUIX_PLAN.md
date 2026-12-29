# Miuix theme: status

Branch `themes`, Miuix `0.9.5-rc06` (checked 27 Dec 2026: no newer tag). M3E is unchanged by all of this.
**Compiled by the branch APK workflow; not yet checked on a device.**

## Done

| Component | Under Miuix |
|---|---|
| Colours, fonts, shapes | mapped from the Material scheme and app font |
| Buttons, switch, slider, checkbox, radio, sheets, dialogs, progress, pull-to-refresh | Miuix |
| Page headers, navigation bar glass, drop-down menu | Miuix OS4 glass, with fallback below Android 13 |
| Text fields: search, Walkie Talkie chat, Screensaver, shade keyword, settings rows, Terminal | Miuix `TextField` (3.2.5 added the first four) |
| Button groups: 3+ choices | drop-down |
| Button groups: 2 choices | tabs |
| Button groups with icons, action groups | Miuix buttons (3.2.5) |
| Debloater state filter | tabs (it is a filter, so one tap) |
| Split button, AI send button, AI model picker | Miuix (3.2.5) |
| List rows | Miuix press feedback (3.2.5) |

## Kept Material, with Miuix styling

- Filter and assist chips: Miuix has no chip.
- Snackbar: the app uses the Material `SnackbarHostState` everywhere; Miuix's needs its own host state.
- Featured carousel cards: no Miuix carousel.
- AI chat input box: custom pill around a basic text field; only the send button changed.
- `OutlinedTextField` callers without `miuixLabel`/`miuixPlaceholder`, or with prefix/suffix.
- Clickable group cards that are not `PetalGroupRow` or list rows.

## Left

- Service overlays (control center, volume, lock screen, PiP, charging, fake call, screenshot): drawn outside
  the app theme; they need the theme wrapped around their windows first.
- Device check of every item above in light, dark and AMOLED, blur on and off, and on Android 12.

## Bottom navbar

Kept as it is.

## Dead code

The unused parts of Glass UI and their always-off checks were removed in 3.2.4. What is left in `ui/glass/`
is `GlassStyle.kt` plus the files used by the debug-only `GlassSpikeActivity`.
