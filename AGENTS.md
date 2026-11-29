# Spectra Agent Rules

## Version Bumping

After importing or pushing any code change to the Spectra repo, **always bump the version** in `app/build.gradle.kts`:

- **Bug fix / patch**: increment the patch digit → `1.0.0` → `1.0.1`, versionCode +1
- **New feature / minor**: increment the minor digit → `1.0.x` → `1.1.0`, versionCode +1
- **Breaking change / major**: increment the major digit → `1.x.x` → `2.0.0`, versionCode +1

The two fields to update:
```kotlin
versionCode = <previous + 1>
versionName = "<major>.<minor>.<patch>"
```

Commit the bump separately with the message format:
```
chore(release): bump version to <versionName> (versionCode <versionCode>)
```

Then push directly to `main` (no PR needed unless explicitly asked).
