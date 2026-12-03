# BAT Controls

Lightweight, minimal native Android utility app (Kotlin + XML Views / `RemoteViews`, zero third-party runtime dependencies) by **BAT software solutions**.

## Features

1. **Screen Timeout Widget & Quick Settings Tile**
   - Toggles `Settings.System.SCREEN_OFF_TIMEOUT` between customizable short (default `30s`) and long (default `30m`) presets.
   - 1x1 Material You Home Screen Widget + Quick Settings Tile (`TileService`).
2. **Media Output Widget**
   - 1x1 Home Screen Widget that opens Android's native SystemUI Media Output bottom-sheet (`LAUNCH_SYSTEM_MEDIA_OUTPUT_DIALOG`) directly via `PendingIntent.getBroadcast`.
3. **1-Tap Lock Screen Widget**
   - 1x1 Home Screen Widget backed by `LockAccessibilityService` (`GLOBAL_ACTION_LOCK_SCREEN`, API 28+), preserving Fingerprint & Face Unlock.
4. **In-App Updates**
   - Checks `BAT-Software-Solutions/BATControls` GitHub Releases and installs signed APK updates via `PackageInstaller`.

## Build & Test

```bash
./gradlew testDebugUnitTest assembleDebug
./gradlew assembleRelease
```

Release builds are signed via `key.properties` (and `KEYSTORE_BASE64` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD` secrets in `.github/workflows/release.yml` on `v*.*.*` tags).
