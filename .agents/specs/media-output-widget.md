# Implementation Specification: Media Output Switcher Widget

- **Slug:** `media-output-widget`
- **Status:** `APPROVED`
- **Triage Path:** `Path B (Full Pipeline)`
- **Routed Skills:**
  - `UI/UX`: Native Android XML / Material You (`values-v31` dynamic colors + `values` fallback)
  - `Developer`: `/Users/jay/.gemini/config/skills/ponytail/SKILL.md`, `/Users/jay/.gemini/config/skills/git-branching-workflow/SKILL.md`
  - `Tester`: Gradle build (`assembleDebug`, `testDebugUnitTest`)

---

## 1. Goal & Non-Goals

- **Goal:** Add a second 1x1 Home Screen Widget (`MediaOutputWidgetProvider`) to `TimeoutToggle` as a compact split card:
  - Top/Main tap target: dispatches `com.android.systemui.action.LAUNCH_SYSTEM_MEDIA_OUTPUT_DIALOG` via `context.sendBroadcast(intent)` with `intent.setPackage("com.android.systemui")` to open the native Android SystemUI media output bottom-sheet.
  - Bottom tap target: opens Bluetooth Settings (`Settings.ACTION_BLUETOOTH_SETTINGS`, falling back to `Settings.ACTION_SOUND_SETTINGS` if unavailable).
- **Non-Goals (Explicitly Out of Scope):**
  - No new runtime or manifest permissions (no `BLUETOOTH_CONNECT`, `MODIFY_AUDIO_SETTINGS`, Accessibility, or Overlay).
  - No `MainActivity` changes or Quick Settings tile for media output.

## 2. File Ownership & Integration Map

| File / Module | Action (`Create` / `Modify`) | Owner (`UI/UX` / `Developer` / `Tester`) | Purpose |
| :--- | :--- | :--- | :--- |
| `app/src/main/AndroidManifest.xml` | `Modify` | `Developer` | Register `MediaOutputWidgetProvider` receiver with `APPWIDGET_UPDATE` and `MY_PACKAGE_REPLACED` |
| `app/src/main/java/com/timeouttoggle/app/MediaOutputWidgetProvider.kt` | `Create` | `Developer` | `AppWidgetProvider` handling `ACTION_OPEN_MEDIA_OUTPUT`, `ACTION_OPEN_BLUETOOTH_SETTINGS`, `APPWIDGET_UPDATE`, and `MY_PACKAGE_REPLACED` |
| `app/src/main/res/layout/widget_media_output.xml` | `Create` | `UI/UX` -> `Developer` | 1x1 compact split Material You card (top: Media Output, bottom: Bluetooth/Sound) |
| `app/src/main/res/xml/media_output_widget_info.xml` | `Create` | `Developer` | `appwidget-provider` metadata for 1x1 home screen widget |
| `app/src/main/res/drawable/ic_media_output.xml` | `Create` | `UI/UX` -> `Developer` | 20dp vector speaker/cast icon for media output |
| `app/src/main/res/drawable/ic_bluetooth.xml` | `Create` | `UI/UX` -> `Developer` | 16dp vector Bluetooth icon for settings action |
| `app/src/main/res/values/strings.xml` | `Modify` | `Developer` | Widget label, accessibility descriptions, and fallback Toast string |

## 3. Data Model, Schema & Auth / Permissions Contracts

- **Database / Preferences:** None.
- **Permissions Boundary:** Zero new permissions. `MediaOutputWidgetProvider` is `android:exported="true"` for system `APPWIDGET_UPDATE` / `MY_PACKAGE_REPLACED` broadcasts; custom click actions use explicit `Intent(context, MediaOutputWidgetProvider::class.java)` with `PendingIntent.FLAG_IMMUTABLE`.

## 4. API & State Contracts

### `MediaOutputWidgetProvider`
- Custom explicit click actions (NOT declared in `AndroidManifest.xml`):
  - `ACTION_OPEN_MEDIA_OUTPUT = "com.timeouttoggle.app.ACTION_OPEN_MEDIA_OUTPUT"`
  - `ACTION_OPEN_BLUETOOTH_SETTINGS = "com.timeouttoggle.app.ACTION_OPEN_BLUETOOTH_SETTINGS"`
- `onReceive(context, intent)`:
  - `ACTION_OPEN_MEDIA_OUTPUT`: creates `Intent("com.android.systemui.action.LAUNCH_SYSTEM_MEDIA_OUTPUT_DIALOG").setPackage("com.android.systemui")` and calls `context.sendBroadcast(mediaIntent)`.
  - `ACTION_OPEN_BLUETOOTH_SETTINGS`: launches `Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)` inside `try { ... } catch (_: ActivityNotFoundException)`, falling back to `Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)` (also caught with `Toast` `"Unable to open settings"` if unavailable).
  - `Intent.ACTION_MY_PACKAGE_REPLACED`: calls `updateAllWidgets(context)`.
  - `else`: calls `super.onReceive(context, intent)`.
- `onUpdate(context, appWidgetManager, appWidgetIds)`:
  - Calls `updateWidgets(context, appWidgetManager, appWidgetIds)`.
- `updateWidgets(context, appWidgetManager, appWidgetIds)`:
  - If `appWidgetIds.isEmpty()`, returns immediately.
  - Binds `PendingIntent.getBroadcast(context, 1, explicitMediaIntent, FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE)` to `R.id.widget_media_top`.
  - Binds `PendingIntent.getBroadcast(context, 2, explicitBtIntent, FLAG_UPDATE_CURRENT or FLAG_IMMUTABLE)` to `R.id.widget_media_bottom`.

## 5. UI/UX Boundaries (Input to `ui-ux-designer`)

- `widget_media_output.xml`: 1x1 home screen widget (`minWidth="40dp"`, `minHeight="40dp"`, `targetCellWidth="1"`, `targetCellHeight="1"`, `resizeMode="none"`).
  - Root `LinearLayout` (`orientation="vertical"`, `background="@drawable/bg_widget_inactive"`).
  - Top half (`@+id/widget_media_top`, `layout_weight="1"`): speaker/media icon (`ic_media_output`) + `"Output"` label.
  - Hairline divider (`1dp`, `@color/card_stroke`).
  - Bottom half (`@+id/widget_media_bottom`, `layout_weight="1"`): Bluetooth icon (`ic_bluetooth`) + `"BT"` label.

## 6. Edge Cases & Failure Modes

- **SystemUI broadcast ignored on non-AOSP/older OEMs:** `sendBroadcast` is a safe no-op if SystemUI doesn't handle the action; no crash.
- **Missing Bluetooth Settings activity:** Caught via `ActivityNotFoundException` with fallback to `Settings.ACTION_SOUND_SETTINGS` and Toast.
- **PendingIntent collision:** Uses distinct request codes (`1` and `2`) for top and bottom `PendingIntent`s.

## 7. Acceptance Criteria

| ID | Criterion | Verification Method |
| :--- | :--- | :--- |
| `AC-1` | `./gradlew testDebugUnitTest assembleDebug` succeeds cleanly | `Gradle Build` |
| `AC-2` | `AndroidManifest.xml` adds no new permissions and registers `MediaOutputWidgetProvider` | `Manifest Inspection` |
| `AC-3` | `MediaOutputWidgetProvider` dispatches `LAUNCH_SYSTEM_MEDIA_OUTPUT_DIALOG` via `sendBroadcast` with `setPackage("com.android.systemui")` and `FLAG_IMMUTABLE` `PendingIntent`s | `Code Review & Build` |

## 8. EGM Review Log

- **Round 1:** `APPROVED` (Goldfish 1 & 2: `APPROVED`, 0 blocking).
