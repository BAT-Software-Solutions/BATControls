# Implementation Specification: TimeoutToggle Android App

- **Slug:** `timeout-toggle`
- **Status:** `APPROVED`
- **Triage Path:** `Path B (Full Pipeline)`
- **Routed Skills:**
  - `UI/UX`: Native Android XML / Material You (`values-v31` dynamic colors + `values` fallback)
  - `Developer`: `/Users/jay/.gemini/config/skills/ponytail/SKILL.md`, `/Users/jay/.gemini/config/skills/git-branching-workflow/SKILL.md`
  - `Tester`: Gradle build, unit tests (`TimeoutManagerTest`), static lint/compile verification

---

## 1. Goal & Non-Goals

- **Goal:** Create a lightweight, minimal native Android application in Kotlin (XML Views / RemoteViews, no Jetpack Compose, zero heavy third-party dependencies) that toggles `Settings.System.SCREEN_OFF_TIMEOUT` between user-customizable short (seconds, default `30s`) and long (minutes, default `30m`) presets via both a 1x1 Home Screen Widget and a Quick Settings Tile, plus a single-screen setup & preset configuration `MainActivity`.
- **Non-Goals (Explicitly Out of Scope):**
  - No Jetpack Compose or Material Components (`com.google.android.material`) heavy dependencies.
  - No Accessibility Service, Device Admin, or System Alert Window / Overlay permissions.
  - No background foreground service or persistent notification.
  - No network calls, analytics, or local database (uses platform `SharedPreferences` only).

## 2. File Ownership & Integration Map

| File / Module | Action (`Create` / `Modify` / `Existing`) | Owner (`UI/UX` / `Developer` / `Tester`) | Purpose |
| :--- | :--- | :--- | :--- |
| `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `gradle/wrapper/*`, `gradlew` | `Existing` | `Developer` | Gradle Kotlin DSL project & wrapper setup (AGP + Kotlin plugin) |
| `app/build.gradle.kts`, `app/proguard-rules.pro` | `Existing` | `Developer` | App module config: `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`, Kotlin stdlib only |
| `app/src/main/AndroidManifest.xml` | `Existing` | `Developer` | `WRITE_SETTINGS` permission only; registers `MainActivity`, `TimeoutWidgetProvider`, `TimeoutTileService` |
| `app/src/main/java/com/timeouttoggle/app/TimeoutManager.kt` | `Modify` | `Developer` | Core `ContentResolver` read/write/toggle logic, `SharedPreferences` custom presets, validation, and formatting |
| `app/src/main/java/com/timeouttoggle/app/TimeoutWidgetProvider.kt` | `Modify` | `Developer` | `AppWidgetProvider` displaying dynamic preset label, handling clicks, `APPWIDGET_UPDATE`, `MY_PACKAGE_REPLACED` |
| `app/src/main/java/com/timeouttoggle/app/TimeoutTileService.kt` | `Modify` | `Developer` | `TileService` syncing QS tile state/dynamic subtitle and toggling timeout + widgets on click |
| `app/src/main/java/com/timeouttoggle/app/MainActivity.kt` | `Modify` | `Developer` | Single-screen setup UI for `WRITE_SETTINGS` grant, custom presets, manual test-toggle, live readout, and battery note |
| `app/src/main/res/layout/widget_timeout.xml` | `Existing` | `UI/UX` -> `Developer` | Compact 1x1 pill/rounded-square Material You widget layout |
| `app/src/main/res/layout/activity_main.xml` | `Modify` | `UI/UX` -> `Developer` | Minimal setup & custom preset configuration screen layout |
| `app/src/main/res/drawable/*.xml` | `Existing` | `UI/UX` -> `Developer` | Vector timer/screen icon and active/inactive rounded card backgrounds |
| `app/src/main/res/values/colors.xml`, `app/src/main/res/values-v31/colors.xml` | `Existing` | `UI/UX` -> `Developer` | Material You dynamic color tokens (API 31+) with static fallback (API 26–30) |
| `app/src/main/res/values/strings.xml`, `app/src/main/res/values/themes.xml`, `app/src/main/res/values-v29/themes.xml` | `Modify` | `Developer` | App strings (including preset labels/validation messages), widget/tile labels, and platform DayNight theme |
| `app/src/main/res/xml/timeout_widget_info.xml` | `Existing` | `Developer` | `appwidget-provider` metadata for 1x1 home screen widget |
| `app/src/test/java/com/timeouttoggle/app/TimeoutManagerTest.kt` | `Modify` | `Tester` | JVM unit tests for preset validation, toggle calculation, and label formatting |

## 3. Data Model, Schema & Auth / Permissions Contracts

- **Local Preferences (`SharedPreferences`):**
  - File: `"timeout_toggle_prefs"` (`Context.MODE_PRIVATE`)
  - `short_seconds`: `Int` (default `30`, valid range `5..3600`)
  - `long_minutes`: `Int` (default `30`, valid range `1..1440`)
  - Invariant: `short_seconds * 1000 < long_minutes * 60_000`
- **Database / Schema:** None. System timeout is read directly from `Settings.System.SCREEN_OFF_TIMEOUT` via `ContentResolver`.
- **Permissions Boundary:**
  - `AndroidManifest.xml` declares **only** `<uses-permission android:name="android.permission.WRITE_SETTINGS" />`.
  - Every write to `Settings.System.SCREEN_OFF_TIMEOUT` is gated by `Settings.System.canWrite(context)`.
  - `TimeoutTileService` is protected by `android:permission="android.permission.BIND_QUICK_SETTINGS_TILE"` and `android:exported="true"`.
  - `TimeoutWidgetProvider` has `android:exported="true"` (required for system `APPWIDGET_UPDATE` / `MY_PACKAGE_REPLACED` broadcasts on API 31+) and validates `canWrite` before mutating settings.

## 4. API & State Contracts

### `TimeoutManager`
- Constants:
  - `DEFAULT_SHORT_SECONDS = 30`
  - `DEFAULT_LONG_MINUTES = 30`
  - `TIMEOUT_SHORT_MS = DEFAULT_SHORT_SECONDS * 1_000` (30,000 ms, kept as default alias)
  - `TIMEOUT_LONG_MS = DEFAULT_LONG_MINUTES * 60_000` (1,800,000 ms, kept as default alias)
  - `MIN_SHORT_SECONDS = 5`, `MAX_SHORT_SECONDS = 3600`
  - `MIN_LONG_MINUTES = 1`, `MAX_LONG_MINUTES = 1440`
- Methods:
  - `getShortSeconds(context: Context): Int` / `getLongMinutes(context: Context): Int` -> read from `SharedPreferences` with defaults `30` and `30`.
  - `getShortTimeoutMs(context: Context): Int` -> `getShortSeconds(context) * 1_000`
  - `getLongTimeoutMs(context: Context): Int` -> `getLongMinutes(context) * 60_000`
  - `validatePresets(shortSeconds: Int, longMinutes: Int): String?` -> pure validator returning `null` if valid (`shortSeconds in 5..3600`, `longMinutes in 1..1440`, and `shortSeconds * 1_000 < longMinutes * 60_000`), or a human-readable error message otherwise.
  - `savePresets(context: Context, shortSeconds: Int, longMinutes: Int): String?` -> validates via `validatePresets`; if valid, persists to `SharedPreferences` and returns `null`, else returns the validation error.
  - `resetPresets(context: Context)` -> restores `30` seconds and `30` minutes in `SharedPreferences`.
  - `canWrite(context: Context): Boolean` -> `Settings.System.canWrite(context)`
  - `getTimeoutMs(context: Context): Int` -> `Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, getShortTimeoutMs(context))`
  - `computeNextTimeoutMs(currentMs: Int, shortMs: Int = 30_000, longMs: Int = 1_800_000): Int` -> returns `longMs` if `currentMs <= shortMs`, else `shortMs` (pure function, unit-testable)
  - `isExtendedTimeout(context: Context): Boolean` -> `getTimeoutMs(context) > getShortTimeoutMs(context)`
  - `formatCompactLabel(timeoutMs: Int): String` -> `"${timeoutMs / 60_000}m"` if `timeoutMs >= 60_000 && timeoutMs % 60_000 == 0`, else `"${timeoutMs / 1_000}s"`
  - `formatReadableLabel(timeoutMs: Int): String` -> `"${timeoutMs / 60_000} min"` if `timeoutMs >= 60_000 && timeoutMs % 60_000 == 0`, else `"${timeoutMs / 1_000} sec"`
  - `getActiveStateLabel(context: Context): String` -> `formatCompactLabel(if (isExtendedTimeout(context)) getLongTimeoutMs(context) else getShortTimeoutMs(context))`
  - `formatTimeoutReadout(timeoutMs: Int): String` -> pure formatter for `MainActivity` live readout:
    - `timeoutMs < 0` -> `"Never ($timeoutMs ms)"`
    - `timeoutMs >= 60_000 && timeoutMs % 60_000 == 0` -> `"${timeoutMs / 60_000} min ($timeoutMs ms)"`
    - `timeoutMs >= 1_000 && timeoutMs % 1_000 == 0` -> `"${timeoutMs / 1_000} sec ($timeoutMs ms)"`
    - otherwise -> `"$timeoutMs ms"`
  - `toggleTimeout(context: Context): Int?` -> if `!canWrite(context)` returns `null`; otherwise computes `next = computeNextTimeoutMs(getTimeoutMs(context), getShortTimeoutMs(context), getLongTimeoutMs(context))`, writes `Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, next)` inside `try { ... } catch (_: SecurityException) { return null }`, and returns `next` if `putInt` returns `true`, else `null`.
  - `requestTileSync(context: Context)` -> calls `TileService.requestListeningState(context, ComponentName(context, TimeoutTileService::class.java))`.

### `TimeoutWidgetProvider`
- Custom click action: `com.timeouttoggle.app.ACTION_TOGGLE_TIMEOUT` (internal explicit broadcast only; NOT declared in `AndroidManifest.xml`).
- `onReceive(context, intent)`:
  - `ACTION_TOGGLE_TIMEOUT`: checks `TimeoutManager.canWrite(context)`.
    - If `false`: launches `MainActivity` via `Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)`.
    - If `true`: calls `val newTimeout = TimeoutManager.toggleTimeout(context)`.
      - If `newTimeout != null`: calls `updateAllWidgets(context)`, calls `TimeoutManager.requestTileSync(context)`, and shows `Toast` (`"Screen timeout: ${TimeoutManager.formatReadableLabel(newTimeout)}"`).
      - If `newTimeout == null`: shows `Toast` (`"Unable to update screen timeout"`).
  - `Intent.ACTION_MY_PACKAGE_REPLACED` or `AppWidgetManager.ACTION_APPWIDGET_UPDATE`: calls `updateAllWidgets(context)`.
- `updateAllWidgets(context: Context)`: fetches `appWidgetIds` via `AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, TimeoutWidgetProvider::class.java))`; if `appWidgetIds.isEmpty()`, returns immediately without calling `updateAppWidget`. Displays `TimeoutManager.getActiveStateLabel(context)` (`"30s"` / `"30m"` by default, or custom preset).
- `PendingIntent`: explicit `Intent(context, TimeoutWidgetProvider::class.java).apply { action = ACTION_TOGGLE_TIMEOUT }` wrapped with `PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)`.

### `TimeoutTileService`
- `onStartListening()`:
  - Guards `val tile = qsTile ?: return`.
  - Reads `isExtended = TimeoutManager.isExtendedTimeout(this)`.
  - Sets `tile.state = if (isExtended) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE`, `tile.label = getString(R.string.tile_label)`, and on `Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q` sets `tile.subtitle = TimeoutManager.formatReadableLabel(if (isExtended) TimeoutManager.getLongTimeoutMs(this) else TimeoutManager.getShortTimeoutMs(this))`.
  - Calls `tile.updateTile()`.
- `onClick()`:
  - If `TimeoutManager.canWrite(this)` is `true`:
    - Calls `val newTimeout = TimeoutManager.toggleTimeout(this)`.
    - If `newTimeout != null`: refreshes tile via `onStartListening()` and calls `TimeoutWidgetProvider.updateAllWidgets(this)`.
    - If `newTimeout == null`: shows `Toast` (`"Unable to update screen timeout"`).
  - If `false`:
    - Builds `val intent = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)`.
    - On `Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE` (API 34+): calls `startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))`.
    - On API 26–33: calls `@Suppress("DEPRECATION") startActivityAndCollapse(intent)`.

### `MainActivity`
- `onCreate(savedInstanceState)`:
  - Populates `et_short_seconds` and `et_long_minutes` from `TimeoutManager.getShortSeconds(this)` and `TimeoutManager.getLongMinutes(this)` only when `savedInstanceState == null` so configuration changes preserve unsaved edits.
- `onResume()`:
  - Checks `val granted = TimeoutManager.canWrite(this)`.
  - Updates permission status text (`Modify System Settings: Granted` / `Modify System Settings: Not Granted`).
  - Sets test-toggle button `isEnabled = granted` (deterministic disabled state when permission is missing) and updates its text to `"Toggle Timeout (${formatCompactLabel(shortMs)} / ${formatCompactLabel(longMs)})"` via `R.string.btn_test_toggle_format`.
  - Updates live timeout readout using `TimeoutManager.formatTimeoutReadout(TimeoutManager.getTimeoutMs(this))`.
  - Calls `TimeoutWidgetProvider.updateAllWidgets(this)` and `TimeoutManager.requestTileSync(this)`.
- Grant Permission button click:
  - Launches `Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:$packageName"))`.
  - Catches `ActivityNotFoundException`, falling back to `Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS)` (also wrapped in `try/catch ActivityNotFoundException`, showing Toast `"Unable to open system settings"` if unavailable).
- Manual Test-Toggle button click:
  - Only enabled when `canWrite` is `true`. Calls `val newTimeout = TimeoutManager.toggleTimeout(this)`.
  - If `newTimeout != null`: updates live readout, calls `TimeoutWidgetProvider.updateAllWidgets(this)`, and calls `TimeoutManager.requestTileSync(this)`.
  - If `newTimeout == null`: shows `Toast` (`"Unable to update screen timeout"`).
- Custom Presets (`et_short_seconds`, `et_long_minutes`, `btn_save_presets`, `btn_reset_presets`):
  - `btn_save_presets` click: parses `et_short_seconds.text.toString().trim().toIntOrNull()` and `et_long_minutes.text.toString().trim().toIntOrNull()`. If either is `null`, shows `Toast` `"Enter valid numbers for both timeouts"` (`R.string.toast_invalid_preset_input`). Otherwise calls `TimeoutManager.savePresets(this, shortSeconds, longMinutes)`; if non-null error string is returned, shows `Toast` with that error; on success (`null`), refreshes UI (updating `btn_test_toggle` label to `"Toggle Timeout (<short> / <long>)"`), calls `TimeoutWidgetProvider.updateAllWidgets(this)` and `TimeoutManager.requestTileSync(this)`, and shows `Toast` `"Saved: ${shortSeconds}s / ${longMinutes}m"`.
  - `btn_reset_presets` click: calls `TimeoutManager.resetPresets(this)`, sets `et_short_seconds` and `et_long_minutes` to `"30"`, refreshes UI, syncs widgets & QS tile, and shows `Toast` `"Reset to 30s / 30m"`.

## 5. UI/UX Boundaries (Input to `ui-ux-designer`)

- **Affected Screens / Surfaces:**
  1. `widget_timeout.xml`: 1x1 home screen widget (`40dp` min, `targetCellWidth="1"`, `targetCellHeight="1"`). Rounded-square/pill Material You card with a timer/screen vector icon and status text (`30s` / `30m` by default, or active custom preset label). Distinct visual state between short (default/inactive surface) and long (active/awake accent surface).
  2. `activity_main.xml`: Minimal single-screen setup & preset UI inside a `ScrollView` (ensuring scrollability when the soft keyboard opens on small screens):
     - App title & short description
     - Permission status badge/text (`Modify System Settings: Granted` / `Not Granted`)
     - Primary action button to open `Settings.ACTION_MANAGE_WRITE_SETTINGS` for `package:${packageName}`
     - Custom Presets card (`et_short_seconds` with `inputType="number"` & hint `"30"`, labeled `"Short timeout (seconds)"`; `et_long_minutes` with `inputType="number"` & hint `"30"`, labeled `"Long timeout (minutes)"`; `btn_save_presets` `"Save Presets"` and `btn_reset_presets` `"Reset"`)
     - Current system timeout live readout (e.g., `Current timeout: 30 sec (30000 ms)`)
     - Dynamic test-toggle button (`btn_test_toggle`: `"Toggle Timeout (30s / 30m)"` reflecting saved presets)
     - Brief note reminding user to allow background activity in Battery settings (e.g., Realme UI / ColorOS) so the widget stays responsive.
- *(UI/UX Designer attaches concrete tokens, hierarchy, and state styling after EGM approval.)*

## 6. Edge Cases & Failure Modes

- **Permission revoked externally or TOCTOU race:** Both Widget `onClick` and Tile `onClick` check `Settings.System.canWrite(context)` at invocation time and redirect to `MainActivity`. `TimeoutManager.toggleTimeout` also catches `SecurityException` and returns `null` so concurrent revocation never crashes.
- **System timeout set to an arbitrary or OEM value (e.g., 15s, 1m, 2m, 10m, or `-1` Never):** `<= getShortTimeoutMs(context)` toggles to `getLongTimeoutMs(context)`; `> getShortTimeoutMs(context)` toggles to `getShortTimeoutMs(context)`. `formatTimeoutReadout` formats negative values as `"Never (<ms> ms)"`.
- **API 34+ `TileService.startActivityAndCollapse(Intent)` deprecation/UnsupportedOperationException:** Guard with `Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE` to use `PendingIntent.getActivity(..., FLAG_IMMUTABLE)` with `FLAG_ACTIVITY_NEW_TASK`.
- **Widget state stale after app update or external timeout change:** Synced on `ACTION_MY_PACKAGE_REPLACED`, `ACTION_APPWIDGET_UPDATE`, `TimeoutTileService.onClick()`, `MainActivity.onResume()`, and `MainActivity` manual toggle.
- **No `WRITE_SETTINGS` on `MainActivity` test-toggle click:** Test-toggle button is deterministically disabled (`isEnabled = false`) when `!canWrite`.
- **Missing `ACTION_MANAGE_WRITE_SETTINGS` handler on custom ROMs:** Caught via `ActivityNotFoundException` with fallback to generic `ACTION_MANAGE_WRITE_SETTINGS` or Toast.

## 7. Acceptance Criteria (Verified by `tester`)

| ID | Criterion | Verification Method |
| :--- | :--- | :--- |
| `AC-1` | Project compiles cleanly with `./gradlew assembleDebug` targeting SDK 35, minSdk 26, Kotlin DSL, zero heavy third-party deps | `Gradle Build` |
| `AC-2` | `AndroidManifest.xml` requests only `WRITE_SETTINGS` (no Accessibility, Device Admin, or Overlay) and exports `TimeoutTileService` with `BIND_QUICK_SETTINGS_TILE` | `Manifest Inspection` |
| `AC-3` | `TimeoutManager.computeNextTimeoutMs` toggles `<= 30_000` -> `1_800_000` and `> 30_000` -> `30_000` | `Unit Test` |
| `AC-4` | `TimeoutWidgetProvider` uses `FLAG_IMMUTABLE`, handles `ACTION_APPWIDGET_UPDATE` and `ACTION_MY_PACKAGE_REPLACED`, shows Toast on toggle, and opens `MainActivity` when `!canWrite` | `Code Review & Build` |
| `AC-5` | `TimeoutTileService` updates `Tile.STATE_ACTIVE`/`STATE_INACTIVE` and dynamic `formatReadableLabel(...)` subtitle (defaulting to `30 min`/`30 sec`), syncs widgets on click, and uses `startActivityAndCollapse` when `!canWrite` | `Code Review & Build` |
| `AC-6` | `MainActivity` displays permission status, opens `ACTION_MANAGE_WRITE_SETTINGS` with `package:${packageName}`, provides manual test-toggle + live readout, and includes battery background activity note | `Code Review & Build` |
| `AC-7` | `TimeoutManager.validatePresets` enforces `5..3600` seconds, `1..1440` minutes, and `shortMs < longMs` | `Unit Test` |
| `AC-8` | `TimeoutManager.computeNextTimeoutMs` and `formatCompactLabel`/`formatReadableLabel` work with custom short/long values while defaulting to `30s` / `30m` | `Unit Test` |
| `AC-9` | `MainActivity` allows editing/saving/resetting short (seconds) and long (minutes) presets and immediately syncs widgets and QS tile | `Code Review & Build` |

## 8. EGM Review Log

- **Round 1:** `CHANGES_REQUESTED` (Goldfish 1: 3 blocking gaps; Goldfish 2: `APPROVED`). Resolved in Round 2.
- **Round 2:** `APPROVED` (Goldfish 1 & 2: `APPROVED`, 0 blocking).
- **Round 3 (Custom Timeout Presets):** `APPROVED` (Goldfish 1: `APPROVED`, 0 blocking; Goldfish 2: `APPROVED`, 0 blocking). Spec locked for UI/UX and Developer execution.
