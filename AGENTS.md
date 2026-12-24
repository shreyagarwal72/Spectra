# Spectra Agent Rules

## Version Bumping

After importing or pushing any code change to the Spectra repo, **always bump the version** in `app/build.gradle.kts`:

- **Stable release (`X.Y`)**: two-part version (e.g., `2.0`, `2.1`, `3.0`).
- **Beta / Pre-release (`X.Y.Z`)**: three-part version (e.g., `2.0.1`, `2.0.8`). This applies from `2.0` onward (older releases like `1.14.1` remain stable).
- **`versionCode` formula**: `major * 100 + minor * 10 + patch` (with `minor` and `patch` limited to `0..9`).
  - Examples: `2.0` → `200`, `2.0.1` → `201`, `2.0.8` → `208`, `2.1` → `210`, `3.0` → `300`.
  - The Gradle build will fail if `versionName` and `versionCode` do not match this formula.
  - A stable version is always written with two parts: use `2.1`, never `2.1.0` (the build rejects it).
  - All flavors (`github`, `playstore`) share the same `versionCode`; there is no per-flavor override. Play Store uploads must use a versionCode above the last one uploaded.
  - Stable users never receive betas. Beta users (App Updates → Join beta program) get the next higher beta or stable build.

The two fields to update:
```kotlin
versionCode = <major * 100 + minor * 10 + patch>
versionName = "<major>.<minor>" // or "<major>.<minor>.<patch>" for beta
```

Commit the bump separately with the message format:
```
chore(release): bump version to <versionName> (versionCode <versionCode>)
```

Then push directly to `main` (no PR needed unless explicitly asked).

## Named Updates & Changelog (every version)

Every version gets a **name** and a **hand-written changelog entry**, in addition to the version bump above.

1. Create `release-notes/v<versionName>.md` in the same change as the version bump (e.g. `release-notes/v1.2.0.md`).
2. Line 1 is the update name as a heading: `# <Update name>`. Everything below it is a short, human-friendly
   summary (one sentence + a few highlight bullets) written for users, not a commit dump.
3. Naming guide:
   - **Patch** (`x.y.Z`, bug fixes / polish): `Polish & Bug Fixes Update`, `Stability Update`, `Security & Stability Update`, ...
   - **Minor** (`x.Y.0`, new feature): name it after the headline feature or theme, e.g. `GPU Renderer Update`, `Flows & Profiles Update`.
   - **Major** (`X.0.0`): a proper release name.
   - Add `& Bug Fixes` or `& Polish` when a release also contains notable fixes.
4. Do **not** edit `CHANGELOG.md` by hand. CI prepends the named entry and the commit-based list to it, uses
   `# <Update name>` in the GitHub release title (`Spectra v<versionName> (<versionCode>) - <Update name>`), and
   copies it to the website changelog. CI prints a warning if the notes file for the current version is missing.
   **Rule:** a stable release's notes always include the changelogs of every beta released since the previous stable
   (`### Included Beta Changes`, built by CI from `release-notes/v<beta>.md`, so keep one notes file per beta).
   Betas above the new stable are never included.
5. Use conventional commit prefixes (`feat:`, `fix:`, `ui:`, `chore:`, `docs:` ...) so the auto-generated list is grouped correctly.

Format example (`release-notes/v1.2.0.md`):
```markdown
# Polish & Bug Fixes Update
Security hardening, crash fixes and a new GPU Renderer tile.

- Fixed ...
- New ...
```


## Releases (CI)

- Stable (`X.Y`): signed GitHub APK + Play Store AAB (AAB is a workflow artifact, not on the release); published as **latest**.
- Beta (`X.Y.Z`): signed GitHub APK only, no AAB; published as a **pre-release**, never latest.
- Every push to `main` that changes code updates the release for the current version (assets replaced, title/notes updated, tag moved).
  CI warns when code changed but the version did not: users already on that version will not get the update, so bump it.
- The captions add-on is rebuilt only when `captionaddon/` or shared build files changed since the last captions build; otherwise the previous captions APKs are re-attached.

## Branch Workflow

- Work directly on **`main`**. Do not create feature branches unless explicitly asked.
- Delete merged local/remote branches after integrating them into `main`.

## Third-Party Licenses & Attribution

- Before porting features, setting keys, or command sets from any external repository, verify its license is compatible with Spectra's **`GPL-3.0-or-later`** (e.g., MIT, Apache-2.0, LGPL-3.0, GPL-3.0). Do **not** copy from unlicensed repos or incompatible licenses (such as `PolyForm Noncommercial`).
- Add proper attribution and license text/links to `NOTICE` for every external reference used.

## Pre-Push Checks

- Run `python3 scripts/check_wiring.py` before pushing any structural or screen changes.
- When adding a new `OemCategory` to `FlagshipUnlocksHelper.kt`, also update the exhaustive `when (tweak.oem)` in `app/src/main/kotlin/app/spectra/tweaker/features/studio/OsTweaks.kt`.

## Skipping Releases / Version Bumps

- If the user explicitly asks not to bump the version or publish a release, do not modify `app/build.gradle.kts` or create a tag (use `[skip ci]` on docs-only commits when CI is not needed).

## UI Components

- Do **not** handcraft custom UI components unless explicitly asked. Always reuse existing `Petal*`, `Spectra*`, and M3E components from `ui/m3e/`.
