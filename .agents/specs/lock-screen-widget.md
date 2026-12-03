# Implementation Specification: 1-Tap Lock Screen Widget

- **Slug:** `lock-screen-widget`
- **Status:** `APPROVED`
- **Triage Path:** `Path B (Full Pipeline)`
- **Routed Skills:**
  - `Developer`: `/Users/jay/.gemini/config/skills/ponytail/SKILL.md`, `/Users/jay/.gemini/config/skills/git-branching-workflow/SKILL.md`
  - `Tester`: Gradle build (`testDebugUnitTest`, `assembleRelease`)

---

## 1. Goal & Non-Goals

- **Goal:** Add a 1x1 **Lock** Home Screen Widget (`LockWidgetProvider`) backed by an `AccessibilityService` (`LockAccessibilityService`) using `performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)` (API 28+) so users (e.g., Pixel 7 with a broken power button) can lock the screen in one tap while preserving Fingerprint and Face Unlock. Add a minimal **Lock Screen Service** status/setup card in `MainActivity` to open Accessibility Settings.
- **Non-Goals (Explicitly Out of Scope):**
  - No `DevicePolicyManager.lockNow()` (which disables biometric unlock).
  - No window/event listening or content retrieval in `LockAccessibilityService` (`canRetrieveWindowContent="false"`).
  - No custom wake-from-screen-off logic (handled by Pixel's native *Tap to check phone* gesture).

## 2. File Ownership & Integration Map

| File / Module | Action (`Create` / `Modify`) | Owner (`Developer` / `Tester`) | Purpose |
| :--- | :--- | :--- | :--- |
| `app/src/main/AndroidManifest.xml` | `Modify` | `Developer` | Register `LockAccessibilityService` (`BIND_ACCESSIBILITY_SERVICE`) and `LockWidgetProvider` |
| `app/src/main/java/com/bat/controls/LockAccessibilityService.kt` | `Create` | `Developer` | `AccessibilityService` executing `GLOBAL_ACTION_LOCK_SCREEN` via static weak/instance reference |
| `app/src/main/java/com/bat/controls/LockWidgetProvider.kt` | `Create` | `Developer` | 1x1 `AppWidgetProvider` handling `ACTION_LOCK_SCREEN` click, `MY_PACKAGE_REPLACED`, and launching `MainActivity` if service is disabled |
| `app/src/main/java/com/bat/controls/MainActivity.kt` | `Modify` | `Developer` | Display Accessibility Service status (`Enabled` / `Not Enabled`) and open `Settings.ACTION_ACCESSIBILITY_SETTINGS` |
| `app/src/main/res/layout/widget_lock.xml` | `Create` | `Developer` | 1x1 Material You pill (`ic_lock` + `"Lock"`) |
| `app/src/main/res/layout/activity_main.xml` | `Modify` | `Developer` | Add Lock Screen Service card (`tv_lock_service_status`, `btn_open_accessibility`) |
| `app/src/main/res/xml/lock_accessibility_service.xml` | `Create` | `Developer` | Minimal `accessibility-service` metadata (`canRetrieveWindowContent="false"`) |
| `app/src/main/res/xml/lock_widget_info.xml` | `Create` | `Developer` | `appwidget-provider` metadata for 1x1 home screen widget |
| `app/src/main/res/drawable/ic_lock.xml` | `Create` | `Developer` | 24dp vector lock icon |
| `app/src/main/res/values/strings.xml` | `Modify` | `Developer` | Lock widget, accessibility service description, and setup card strings |

## 3. Data Model, Schema & Auth / Permissions Contracts

- **Permissions / Service Protection:**
  - `LockAccessibilityService` is protected by `android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE"` and `android:exported="false"` (or `true` as required by framework; `BIND_ACCESSIBILITY_SERVICE` restricts binding to system only).
  - `lock_accessibility_service.xml` sets `android:accessibilityFlags="flagDefault"`, `android:canRetrieveWindowContent="false"`, `android:accessibilityFeedbackType="feedbackGeneric"`.
  - `LockWidgetProvider` uses explicit `Intent(context, LockWidgetProvider::class.java)` with `PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE`.

## 4. API & State Contracts

### `LockAccessibilityService`
- Holds `@Volatile private var instance: LockAccessibilityService? = null` set in `onServiceConnected()` and cleared in `onUnbind()` / `onDestroy()`.
- `fun isEnabled(): Boolean = instance != null`
- `fun lockScreen(): Boolean`:
  - Returns `false` if `instance == null` or `Build.VERSION.SDK_INT < Build.VERSION_CODES.P`.
  - Calls `instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true`.

### `LockWidgetProvider`
- `ACTION_LOCK_SCREEN = "com.bat.controls.ACTION_LOCK_SCREEN"` (internal explicit broadcast).
- `onReceive`:
  - `ACTION_LOCK_SCREEN`: calls `LockAccessibilityService.lockScreen()`. If `false`, launches `MainActivity` with `FLAG_ACTIVITY_NEW_TASK` and shows Toast `"Enable BAT Controls in Accessibility Settings"`.
  - `Intent.ACTION_MY_PACKAGE_REPLACED`: calls `updateAllWidgets(context)`.

### `MainActivity`
- `onResume()`: updates `tv_lock_service_status` (`Lock Service: Enabled` / `Not Enabled`).
- `btn_open_accessibility` click: launches `Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)` (catching `ActivityNotFoundException` with Toast).

## 5. Edge Cases & Failure Modes

- **Accessibility service disabled or killed:** `lockScreen()` returns `false`, widget opens `MainActivity` with a clear Toast.
- **API < 28 (minSdk 26–27):** `Build.VERSION.SDK_INT < Build.VERSION_CODES.P` returns `false` safely without `NoSuchFieldError`.

## 6. Acceptance Criteria

| ID | Criterion | Verification Method |
| :--- | :--- | :--- |
| `AC-1` | `./gradlew testDebugUnitTest assembleRelease` succeeds cleanly | `Gradle Build` |
| `AC-2` | `LockAccessibilityService` uses `GLOBAL_ACTION_LOCK_SCREEN` with `canRetrieveWindowContent="false"` | `Code Review & Build` |
| `AC-3` | `LockWidgetProvider` locks screen when enabled and opens `MainActivity` when disabled | `Code Review & Build` |

## 7. EGM Review Log

- **Round 1:** `APPROVED` (Goldfish 1 & 2: `APPROVED`, 0 blocking).
