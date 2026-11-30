# Implementation Specification: In-App Updates & Signed Release Pipeline

- **Slug:** `in-app-updates`
- **Status:** `APPROVED`
- **Triage Path:** `Path B (Full Pipeline)`
- **Routed Skills:**
  - `Developer`: `/Users/jay/.gemini/config/skills/ponytail/SKILL.md`, `/Users/jay/.gemini/config/skills/git-branching-workflow/SKILL.md`
  - `Tester`: Gradle build (`testDebugUnitTest`, `assembleRelease`), `apksigner verify --print-certs`

---

## 1. Goal & Non-Goals

- **Goal:** Add an in-app **Check for Updates** section in `MainActivity` that checks `BAT-Software-Solutions/BATControls` GitHub Releases, downloads the latest `.apk` asset, and installs it via Android `PackageInstaller` (`REQUEST_INSTALL_PACKAGES`), backed by a persistent release signing keystore and a GitHub Actions release workflow triggered on `v*.*.*` tags.
- **Non-Goals (Explicitly Out of Scope):**
  - No third-party HTTP/JSON/updater libraries (uses `HttpURLConnection`, `org.json.JSONObject`, and `android.content.pm.PackageInstaller`).
  - No background periodic update polling or notifications.

## 2. File Ownership & Integration Map

| File / Module | Action (`Create` / `Modify`) | Owner (`Developer` / `Tester`) | Purpose |
| :--- | :--- | :--- | :--- |
| `app/build.gradle.kts` | `Modify` | `Developer` | Add `signingConfigs.release` reading `key.properties` |
| `app/src/main/AndroidManifest.xml` | `Modify` | `Developer` | Add `INTERNET` and `REQUEST_INSTALL_PACKAGES` permissions |
| `app/src/main/java/com/bat/controls/AppUpdater.kt` | `Create` | `Developer` | GitHub Releases API check, `isNewerVersion`, APK download, and `PackageInstaller` session install |
| `app/src/main/java/com/bat/controls/MainActivity.kt` | `Modify` | `Developer` | Wire Check for Updates / Install Update UI and `canRequestPackageInstalls()` check |
| `app/src/main/res/layout/activity_main.xml` | `Modify` | `Developer` | Add Updates card (`tv_app_version`, `tv_update_status`, `btn_check_updates`) |
| `app/src/main/res/values/strings.xml` | `Modify` | `Developer` | Update card strings and status messages |
| `.github/workflows/release.yml` | `Create` | `Developer` | Build signed release APK on `v*.*.*` tags and publish GitHub Release |
| `app/src/test/java/com/bat/controls/AppUpdaterTest.kt` | `Create` | `Tester` | JVM unit tests for `isNewerVersion` semver comparison |

## 3. Data Model, Schema & Auth / Permissions Contracts

- **Permissions:**
  - `android.permission.INTERNET` (for GitHub Releases API + APK download).
  - `android.permission.REQUEST_INSTALL_PACKAGES` (for `PackageInstaller` session install; gated by `packageManager.canRequestPackageInstalls()`).
- **Signing:**
  - `bat-controls-release.jks` and `key.properties` are gitignored (`*.jks`, `key.properties`) and stored in GitHub Actions Secrets (`KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).

## 4. API & State Contracts

### `AppUpdater`
- `sealed class UpdateCheckResult`:
  - `object UpToDate : UpdateCheckResult()`
  - `data class UpdateAvailable(val tagName: String, val apkUrl: String) : UpdateCheckResult()`
  - `data class Error(val message: String) : UpdateCheckResult()`
- `isNewerVersion(remoteTag: String, currentVersion: String): Boolean` — strips leading `v`/`V` and any `-...` pre-release suffix, splits on `.`, and compares `toIntOrNull() ?: 0` segments left-to-right.
- `checkLatestRelease(currentVersion: String, callback: (UpdateCheckResult) -> Unit)` — runs on background thread, queries `https://api.github.com/repos/BAT-Software-Solutions/BATControls/releases/latest`, parses `tag_name` and first `.apk` asset `browser_download_url`. Returns `Error("No APK found in latest release")` if no `.apk` asset exists, or `Error(...)` on non-200 HTTP / network error.
- `downloadAndInstall(context: Context, apkUrl: String, onError: (String) -> Unit)`:
  - Downloads APK via `HttpURLConnection` (checking `responseCode == 200`), streams bytes into `PackageInstaller.Session` (`MODE_FULL_INSTALL`), and calls `session.commit(...)` with `PendingIntent.getBroadcast(context, 100, Intent(ACTION_INSTALL_RESULT).setPackage(context.packageName), FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE_OR_MUTABLE)` (`FLAG_MUTABLE` on API 31+ so `PackageInstaller` can populate `EXTRA_STATUS` / `EXTRA_INTENT`).
  - On any exception or non-200 response, calls `session?.abandon()` in `catch` and invokes `onError(message)`.

### `MainActivity` Update UI State Machine
- **Receiver lifecycle:** Registers `installReceiver` for `ACTION_INSTALL_RESULT` in `onStart()` (`RECEIVER_NOT_EXPORTED` on API 33+) and unregisters in `onStop()`.
  - `STATUS_PENDING_USER_ACTION`: extracts `EXTRA_INTENT` and calls `startActivity(confirmIntent)` (catching `ActivityNotFoundException`).
  - `STATUS_SUCCESS`: sets `tv_update_status` to `"Update installed"`.
  - `STATUS_FAILURE*`: sets `tv_update_status` to `"Install failed: ${statusMessage ?: "unknown"}"` and re-enables `btn_check_updates`.
- **UI States (`btn_check_updates`, `tv_update_status`):**
  - Idle: `btn_check_updates` enabled (`"Check for Updates"`), `tv_update_status` = `"Tap to check for updates"`.
  - Checking: `btn_check_updates` disabled (`"Checking..."`), `tv_update_status` = `"Checking GitHub Releases..."`.
  - UpToDate: `btn_check_updates` enabled (`"Check for Updates"`), `tv_update_status` = `"Up to date (v$currentVersion)"`.
  - UpdateAvailable: stores `pendingApkUrl`, `btn_check_updates` enabled (`"Install $tagName"`), `tv_update_status` = `"Update available: $tagName"`.
  - Downloading: `btn_check_updates` disabled (`"Downloading..."`), `tv_update_status` = `"Downloading update..."`.
  - Unknown sources missing (`!packageManager.canRequestPackageInstalls()`): opens `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` (`package:$packageName`, catching `ActivityNotFoundException` with Toast) and keeps `pendingApkUrl` so user taps `"Install $tagName"` upon returning.

### `.github/workflows/release.yml`
- Triggers on `push: tags: ['v*.*.*']` and `workflow_dispatch`.
- Steps: `actions/checkout@v4`, `actions/setup-java@v4` (Temurin 21), `gradle/actions/setup-gradle@v4`, decode `KEYSTORE_BASE64` to `bat-controls-release.jks` + write `key.properties` from `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`, run `./gradlew testDebugUnitTest assembleRelease`, and upload `app/build/outputs/apk/release/app-release.apk` as `BATControls-${{ github.ref_name }}.apk` via `softprops/action-gh-release@v2`.

## 5. Edge Cases & Failure Modes

- **No network / GitHub rate limit / no releases yet (404):** Caught and surfaced cleanly in `tv_update_status` without crashing.
- **`canRequestPackageInstalls()` is false:** Opens `Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES` for `package:$packageName`.
- **Missing `key.properties` in local dev:** `signingConfigs.release` only configures signing when `key.properties` exists.

## 6. Acceptance Criteria

| ID | Criterion | Verification Method |
| :--- | :--- | :--- |
| `AC-1` | `./gradlew testDebugUnitTest assembleRelease` succeeds and produces signed release APK | `Gradle Build` |
| `AC-2` | `apksigner verify --print-certs` confirms consistent release certificate | `CLI Verification` |
| `AC-3` | `AppUpdaterTest` verifies `isNewerVersion` across semver cases | `Unit Test` |

## 7. EGM Review Log

- **Round 1:** `CHANGES_REQUESTED` (Goldfish 1: 5 blocking items; Goldfish 2: `APPROVED`). Resolved in Round 2.
- **Round 2:** `APPROVED` (Goldfish 1 & 2: `APPROVED`, 0 blocking). Spec locked for execution.
