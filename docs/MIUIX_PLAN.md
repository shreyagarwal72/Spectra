# Miuix theme: component audit and plan

Branch `themes`, Miuix `0.9.5-rc06`. **The changes below have not been compiled or run on a device.**

## Audit

| Component | Before | Now |
|---|---|---|
| Miuix colour scheme | 6 colours mapped | mapped from the Material scheme (accent, surfaces, text, error, outline) |
| Miuix fonts | Miuix default | app font |
| IconButton (screens) | Material 3 | kit (Miuix aware) |
| Terminal fields, settings text row | Material 3 | Miuix TextField |
| Walkie Talkie tabs, send button | Material 3 | Miuix TabRow, FAB |
| Fake Shutdown PIN dialog | Material 3 | Miuix WindowDialog |
| PetalLinearProgress | wavy Material 3 | Miuix |
| Drop-down menu | none in live UI | `SpectraDropdownMenu` (frosted), used in Miuix by every button group with 3+ options and by choice grids |
| Buttons, Switch, Slider, Checkbox, Radio, sheets, dialogs, search, pull-to-refresh, tooltip | already Miuix | unchanged |

## Drop-down rules (Miuix only, M3E unchanged)

- 3 or more options: drop-down. 2 options: tabs, one tap is enough.
- Filter chips stay chips: they filter lists or allow several selections.
- Next: `PetalConnectedButtonGroup` with 3+ settings choices, radio lists in Double Tap Back.
- Idea from InstallerX-Revived (GPL-3.0, no code copied): title on the left and value on the right in one row.

## Still Material 3

1. Group cards (`PetalGroup*`): Miuix shape and colour, Material press feedback.
2. Filter and assist chips: Miuix 0.9.5 has no chip.
3. `OutlinedTextField`: restyled Material 3 (needs label and placeholder slots).
4. `ExpressiveButtonGroup` with icons, `PetalConnectedButtonGroup`: Miuix tabs take text only.
5. Service overlays (control center, volume, lock screen, PiP, charging, fake call): drawn outside the app theme.

## Dead code

Glass UI was switched off but its code remains: `ui/glass/` except `GlassStyle.kt`
(`val glass = false` in `Navigation.kt`, early return in `maybeGlass`).
This includes the only two other drop-downs.

## Plan

1. Build the APK and check every row above in light, dark and AMOLED; test the menu with blur on, off and in battery saver.
2. Delete the dead Glass code and the `maybeGlass` calls.
3. Move group cards to Miuix `Card` with press feedback.
4. Wrap overlay windows in the app theme, then route their controls through the kit.
5. Consider `miuix-glass` later: its blur module needs Android 13, Spectra supports 12.
