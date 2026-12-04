# Spectra Agent Rules

## Version Bumping

After importing or pushing any code change to the Spectra repo, **always bump the version** in `app/build.gradle.kts`:

- **Stable release (`X.Y`)**: two-part version (e.g., `2.0`, `2.1`, `3.0`).
- **Beta / Pre-release (`X.Y.Z`)**: three-part version (e.g., `2.0.1`, `2.0.8`). This applies from `2.0` onward (older releases like `1.14.1` remain stable).
- **`versionCode` formula**: `major * 100 + minor * 10 + patch` (with `minor` and `patch` limited to `0..9`).
  - Examples: `2.0` → `200`, `2.0.1` → `201`, `2.0.8` → `208`, `2.1` → `210`, `3.0` → `300`.
  - The Gradle build will fail if `versionName` and `versionCode` do not match this formula.
  - All flavors (`github`, `playstore`, `fdroid`) share the same `versionCode`.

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
   For **stable** releases, CI also combines all changelogs of preceding **beta** releases since the last stable release.
5. Use conventional commit prefixes (`feat:`, `fix:`, `ui:`, `chore:`, `docs:` ...) so the auto-generated list is grouped correctly.

Format example (`release-notes/v1.2.0.md`):
```markdown
# Polish & Bug Fixes Update
Security hardening, crash fixes and a new GPU Renderer tile.

- Fixed ...
- New ...
```

