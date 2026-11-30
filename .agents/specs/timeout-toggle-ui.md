# UI/UX Contract: TimeoutToggle

- **Spec Reference:** `.agents/specs/timeout-toggle.md` (`Status: APPROVED`)
- **Stack:** Native Android XML Views & `RemoteViews` (minSdk 26, targetSdk 35, zero third-party UI libraries)

---

## 1. Material You Color Tokens

### `res/values/colors.xml` (API 26–30 static fallback)
- `widget_bg_inactive`: `#EFF1F5`
- `widget_fg_inactive`: `#1F242D`
- `widget_bg_active`: `#1A73E8`
- `widget_fg_active`: `#FFFFFF`
- `app_bg`: `#F8F9FA`
- `card_bg`: `#FFFFFF`
- `card_stroke`: `#DADCE0`
- `text_primary`: `#1F242D`
- `text_secondary`: `#5F6368`
- `status_granted_bg`: `#E6F4EA`
- `status_granted_fg`: `#137333`
- `status_denied_bg`: `#FCE8E6`
- `status_denied_fg`: `#C5221F`
- `accent_primary`: `#1A73E8`
- `accent_on_primary`: `#FFFFFF`

### `res/values-v31/colors.xml` (API 31+ Material You dynamic tokens)
- `widget_bg_inactive`: `@android:color/system_neutral1_100`
- `widget_fg_inactive`: `@android:color/system_neutral1_900`
- `widget_bg_active`: `@android:color/system_accent1_600`
- `widget_fg_active`: `@android:color/white`
- `app_bg`: `@android:color/system_neutral1_50`
- `card_bg`: `@android:color/system_neutral1_0`
- `card_stroke`: `@android:color/system_neutral2_200`
- `text_primary`: `@android:color/system_neutral1_900`
- `text_secondary`: `@android:color/system_neutral2_700`
- `accent_primary`: `@android:color/system_accent1_600`
- `accent_on_primary`: `@android:color/white`

---

## 2. Home Screen Widget (`res/layout/widget_timeout.xml`)

- **Metadata (`res/xml/timeout_widget_info.xml`):** `minWidth="40dp"`, `minHeight="40dp"`, `targetCellWidth="1"`, `targetCellHeight="1"`, `updatePeriodMillis="0"`, `resizeMode="none"`, `widgetCategory="home_screen"`.
- **View Hierarchy (RemoteViews-safe):**
  - `LinearLayout` (`@+id/widget_root`): `match_parent` x `match_parent`, `orientation="vertical"`, `gravity="center"`, `padding="8dp"`, `background="@drawable/bg_widget_inactive"`
    - `ImageView` (`@+id/widget_icon`): `24dp` x `24dp`, `src="@drawable/ic_timeout_timer"`, `contentDescription="@string/widget_icon_desc"`
    - `TextView` (`@+id/widget_label`): `wrap_content` x `wrap_content`, `marginTop="4dp"`, `textSize="14sp"`, `textStyle="bold"`, `maxLines="1"`, `text="@string/state_30s"`
- **Active (`30m`) vs Default (`30s`) States:**
  - `30s`: `widget_root` background `@drawable/bg_widget_inactive`, `widget_label` text `"30s"`, text & icon tint `@color/widget_fg_inactive`.
  - `30m`: `widget_root` background `@drawable/bg_widget_active`, `widget_label` text `"30m"`, text & icon tint `@color/widget_fg_active`.

---

## 3. Setup Activity (`res/layout/activity_main.xml`)

- **Root:** `ScrollView` (`match_parent` x `match_parent`, `background="@color/app_bg"`, `fitsSystemWindows="true"`)
  - `LinearLayout` (`match_parent` x `wrap_content`, `orientation="vertical"`, `padding="20dp"`):
    1. **Header:** App title (`24sp`, bold) + concise subtitle (`14sp`, secondary).
    2. **Permission Card (`@drawable/bg_card`):**
       - `TextView` (`@+id/tv_permission_status`): shows `Modify System Settings: Granted` / `Not Granted` with `status_granted_bg` or `status_denied_bg` pill.
       - `Button` (`@+id/btn_grant_permission`): opens `Settings.ACTION_MANAGE_WRITE_SETTINGS` for `package:${packageName}`.
    3. **Custom Presets Card (`@drawable/bg_card`):**
       - `et_short_seconds`: `EditText` (`inputType="number"`, hint `"30"`, labeled `"Short timeout (seconds)"`).
       - `et_long_minutes`: `EditText` (`inputType="number"`, hint `"30"`, labeled `"Long timeout (minutes)"`).
       - Row of two buttons: `btn_save_presets` (`"Save Presets"`, `@drawable/bg_button_primary`) and `btn_reset_presets` (`"Reset"`, `@drawable/bg_card`).
    4. **Timeout Control Card (`@drawable/bg_card`):**
       - `TextView` (`@+id/tv_current_timeout`): live readout (`Current timeout: ...`).
       - `Button` (`@+id/btn_test_toggle`): dynamic label (`Toggle Timeout (<short> / <long>)`, `isEnabled = canWrite`).
    5. **Battery Note Card (`@drawable/bg_card`):**
       - `TextView`: title (`Background Activity`) + concise note reminding the user to allow background activity in Battery settings so the widget stays responsive.
