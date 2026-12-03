package com.bat.controls

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageInstaller
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast

/**
 * Minimal single-screen setup UI for granting WRITE_SETTINGS, customizing short/long timeout
 * presets, testing the timeout toggle, and checking for GitHub Releases updates.
 */
class MainActivity : Activity() {

    private lateinit var tvPermissionStatus: TextView
    private lateinit var tvCurrentTimeout: TextView
    private lateinit var btnGrantPermission: Button
    private lateinit var btnTestToggle: Button
    private lateinit var etShortSeconds: EditText
    private lateinit var etLongMinutes: EditText
    private lateinit var btnSavePresets: Button
    private lateinit var btnResetPresets: Button
    private lateinit var tvAppVersion: TextView
    private lateinit var tvUpdateStatus: TextView
    private lateinit var btnCheckUpdates: Button
    private lateinit var tvLockServiceStatus: TextView
    private lateinit var btnOpenAccessibility: Button
    private lateinit var tvBatteryStatus: TextView
    private lateinit var btnBatteryOptimization: Button
    private lateinit var badgeTimeoutStatus: TextView
    private lateinit var badgeLockStatus: TextView
    private lateinit var tvHeaderSubtitle: TextView
    private lateinit var tabWidgetsContainer: View
    private lateinit var tabSettingsContainer: View
    private lateinit var navWidgets: TextView
    private lateinit var navSettings: TextView

    private var pendingApkUrl: String? = null
    private var pendingTagName: String? = null

    private val installReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val status = intent.getIntExtra(
                PackageInstaller.EXTRA_STATUS,
                PackageInstaller.STATUS_FAILURE
            )
            when (status) {
                PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                    val confirmIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        intent.getParcelableExtra(Intent.EXTRA_INTENT)
                    }
                    if (confirmIntent != null) {
                        try {
                            startActivity(confirmIntent)
                        } catch (_: ActivityNotFoundException) {
                            tvUpdateStatus.setText(R.string.update_status_install_failed_generic)
                            resetUpdateButton()
                        }
                    }
                }
                PackageInstaller.STATUS_SUCCESS -> {
                    tvUpdateStatus.setText(R.string.update_status_installed)
                    pendingApkUrl = null
                    pendingTagName = null
                    resetUpdateButton()
                }
                else -> {
                    val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "unknown"
                    tvUpdateStatus.text = getString(R.string.update_status_install_failed, msg)
                    resetUpdateButton()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvPermissionStatus = findViewById(R.id.tv_permission_status)
        tvCurrentTimeout = findViewById(R.id.tv_current_timeout)
        btnGrantPermission = findViewById(R.id.btn_grant_permission)
        btnTestToggle = findViewById(R.id.btn_test_toggle)
        etShortSeconds = findViewById(R.id.et_short_seconds)
        etLongMinutes = findViewById(R.id.et_long_minutes)
        btnSavePresets = findViewById(R.id.btn_save_presets)
        btnResetPresets = findViewById(R.id.btn_reset_presets)
        tvAppVersion = findViewById(R.id.tv_app_version)
        tvUpdateStatus = findViewById(R.id.tv_update_status)
        btnCheckUpdates = findViewById(R.id.btn_check_updates)
        tvLockServiceStatus = findViewById(R.id.tv_lock_service_status)
        btnOpenAccessibility = findViewById(R.id.btn_open_accessibility)
        tvBatteryStatus = findViewById(R.id.tv_battery_status)
        btnBatteryOptimization = findViewById(R.id.btn_battery_optimization)
        badgeTimeoutStatus = findViewById(R.id.badge_timeout_status)
        badgeLockStatus = findViewById(R.id.badge_lock_status)
        tvHeaderSubtitle = findViewById(R.id.tv_header_subtitle)
        tabWidgetsContainer = findViewById(R.id.tab_widgets_container)
        tabSettingsContainer = findViewById(R.id.tab_settings_container)
        navWidgets = findViewById(R.id.nav_widgets)
        navSettings = findViewById(R.id.nav_settings)

        (findViewById<TextView>(R.id.badge_media_status).background as? GradientDrawable)
            ?.setColor(getColor(R.color.status_granted_bg))

        setupTabs()
        setupAccordion(R.id.header_timeout_widget, R.id.body_timeout_widget, R.id.chevron_timeout)
        setupAccordion(R.id.header_lock_widget, R.id.body_lock_widget, R.id.chevron_lock)
        setupAccordion(R.id.header_media_widget, R.id.body_media_widget, R.id.chevron_media)

        findViewById<Button>(R.id.btn_pin_timeout_widget).setOnClickListener {
            pinWidget(TimeoutWidgetProvider::class.java)
        }
        findViewById<Button>(R.id.btn_pin_lock_widget).setOnClickListener {
            pinWidget(LockWidgetProvider::class.java)
        }
        findViewById<Button>(R.id.btn_pin_media_widget).setOnClickListener {
            pinWidget(MediaOutputWidgetProvider::class.java)
        }

        if (savedInstanceState == null) {
            etShortSeconds.setText(TimeoutManager.getShortSeconds(this).toString())
            etLongMinutes.setText(TimeoutManager.getLongMinutes(this).toString())
        }

        tvAppVersion.text = getString(R.string.app_version_format, getCurrentVersionName())
        findViewById<TextView>(R.id.tv_about_version).text =
            getString(R.string.app_version_format, getCurrentVersionName())
        findViewById<View>(R.id.row_contact_email).setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:info@batss.in")))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, R.string.toast_settings_unavailable, Toast.LENGTH_SHORT).show()
            }
        }

        btnGrantPermission.setOnClickListener { openWriteSettings() }
        btnTestToggle.setOnClickListener { handleTestToggle() }
        btnSavePresets.setOnClickListener { handleSavePresets() }
        btnResetPresets.setOnClickListener { handleResetPresets() }
        btnCheckUpdates.setOnClickListener { handleUpdateClick() }
        btnOpenAccessibility.setOnClickListener { openAccessibilitySettings() }
        btnBatteryOptimization.setOnClickListener { openBatteryOptimizationSettings() }
        findViewById<Button>(R.id.btn_view_github).setOnClickListener { openUrl(R.string.github_repo_url) }
        findViewById<Button>(R.id.btn_visit_website).setOnClickListener { openUrl(R.string.website_url) }
    }

    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(AppUpdater.ACTION_INSTALL_RESULT)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(installReceiver, filter, RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(installReceiver, filter)
        }
    }

    override fun onStop() {
        super.onStop()
        unregisterReceiver(installReceiver)
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
        syncExternalSurfaces()
    }

    private fun getCurrentVersionName(): String =
        packageManager.getPackageInfo(packageName, 0).versionName ?: "1.0"

    private fun refreshUi() {
        val granted = TimeoutManager.canWrite(this)
        tvPermissionStatus.setText(
            if (granted) R.string.permission_granted else R.string.permission_denied
        )
        tvPermissionStatus.setTextColor(
            getColor(if (granted) R.color.status_granted_fg else R.color.status_denied_fg)
        )
        (tvPermissionStatus.background as? GradientDrawable)?.setColor(
            getColor(if (granted) R.color.status_granted_bg else R.color.status_denied_bg)
        )
        updateStatusBadge(badgeTimeoutStatus, granted)

        btnTestToggle.isEnabled = granted
        btnTestToggle.alpha = if (granted) 1.0f else 0.5f

        val shortLabel = TimeoutManager.formatCompactLabel(TimeoutManager.getShortTimeoutMs(this))
        val longLabel = TimeoutManager.formatCompactLabel(TimeoutManager.getLongTimeoutMs(this))
        btnTestToggle.text = getString(R.string.btn_test_toggle_format, shortLabel, longLabel)

        val readout = TimeoutManager.formatTimeoutReadout(TimeoutManager.getTimeoutMs(this))
        tvCurrentTimeout.text = getString(R.string.current_timeout_format, readout)

        val lockEnabled = LockAccessibilityService.isEnabled()
        tvLockServiceStatus.setText(
            if (lockEnabled) R.string.lock_service_enabled else R.string.lock_service_disabled
        )
        tvLockServiceStatus.setTextColor(
            getColor(if (lockEnabled) R.color.status_granted_fg else R.color.status_denied_fg)
        )
        (tvLockServiceStatus.background as? GradientDrawable)?.setColor(
            getColor(if (lockEnabled) R.color.status_granted_bg else R.color.status_denied_bg)
        )
        updateStatusBadge(badgeLockStatus, lockEnabled)

        val powerManager = getSystemService(PowerManager::class.java)
        val unrestricted = powerManager?.isIgnoringBatteryOptimizations(packageName) == true
        tvBatteryStatus.setText(
            if (unrestricted) R.string.battery_unrestricted else R.string.battery_restricted
        )
        tvBatteryStatus.setTextColor(
            getColor(if (unrestricted) R.color.status_granted_fg else R.color.status_denied_fg)
        )
        (tvBatteryStatus.background as? GradientDrawable)?.setColor(
            getColor(if (unrestricted) R.color.status_granted_bg else R.color.status_denied_bg)
        )
    }

    private fun handleUpdateClick() {
        val apkUrl = pendingApkUrl
        if (apkUrl != null) {
            if (!packageManager.canRequestPackageInstalls()) {
                openUnknownSourcesSettings()
                return
            }
            btnCheckUpdates.isEnabled = false
            btnCheckUpdates.setText(R.string.btn_downloading_update)
            tvUpdateStatus.setText(R.string.update_status_downloading)
            AppUpdater.downloadAndInstall(this, apkUrl) { error ->
                runOnUiThread {
                    tvUpdateStatus.text = error
                    resetUpdateButton()
                }
            }
            return
        }

        val currentVersion = getCurrentVersionName()
        btnCheckUpdates.isEnabled = false
        btnCheckUpdates.setText(R.string.btn_checking_updates)
        tvUpdateStatus.setText(R.string.update_status_checking)

        AppUpdater.checkLatestRelease(currentVersion) { result ->
            runOnUiThread {
                when (result) {
                    is UpdateCheckResult.UpToDate -> {
                        tvUpdateStatus.text = getString(R.string.update_status_up_to_date, currentVersion)
                        resetUpdateButton()
                    }
                    is UpdateCheckResult.UpdateAvailable -> {
                        pendingApkUrl = result.apkUrl
                        pendingTagName = result.tagName
                        tvUpdateStatus.text = getString(R.string.update_status_available, result.tagName)
                        btnCheckUpdates.isEnabled = true
                        btnCheckUpdates.text = getString(R.string.btn_install_update, result.tagName)
                    }
                    is UpdateCheckResult.Error -> {
                        tvUpdateStatus.text = result.message
                        resetUpdateButton()
                    }
                }
            }
        }
    }

    private fun resetUpdateButton() {
        btnCheckUpdates.isEnabled = true
        val tag = pendingTagName
        btnCheckUpdates.text = if (tag != null) {
            getString(R.string.btn_install_update, tag)
        } else {
            getString(R.string.btn_check_updates)
        }
    }

    private fun openUnknownSourcesSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:$packageName")
        )
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.toast_settings_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleTestToggle() {
        val newTimeout = TimeoutManager.toggleTimeout(this)
        if (newTimeout == null) {
            Toast.makeText(this, R.string.toast_update_failed, Toast.LENGTH_SHORT).show()
            refreshUi()
            return
        }

        refreshUi()
        syncExternalSurfaces()
    }

    private fun handleSavePresets() {
        val shortSeconds = etShortSeconds.text.toString().trim().toIntOrNull()
        val longMinutes = etLongMinutes.text.toString().trim().toIntOrNull()
        if (shortSeconds == null || longMinutes == null) {
            Toast.makeText(this, R.string.toast_invalid_preset_input, Toast.LENGTH_SHORT).show()
            return
        }

        val error = TimeoutManager.savePresets(this, shortSeconds, longMinutes)
        if (error != null) {
            Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
            return
        }

        refreshUi()
        syncExternalSurfaces()
        Toast.makeText(
            this,
            getString(R.string.toast_presets_saved, shortSeconds, longMinutes),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun handleResetPresets() {
        TimeoutManager.resetPresets(this)
        etShortSeconds.setText(TimeoutManager.DEFAULT_SHORT_SECONDS.toString())
        etLongMinutes.setText(TimeoutManager.DEFAULT_LONG_MINUTES.toString())
        refreshUi()
        syncExternalSurfaces()
        Toast.makeText(this, R.string.toast_presets_reset, Toast.LENGTH_SHORT).show()
    }

    private fun syncExternalSurfaces() {
        TimeoutWidgetProvider.updateAllWidgets(this)
        MediaOutputWidgetProvider.updateAllWidgets(this)
        LockWidgetProvider.updateAllWidgets(this)
        TimeoutManager.requestTileSync(this)
    }

    private fun openAccessibilitySettings() {
        try {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.toast_settings_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openUrl(urlResId: Int) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(getString(urlResId))))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.toast_settings_unavailable, Toast.LENGTH_SHORT).show()
        }
    }

    private fun openBatteryOptimizationSettings() {
        val intent = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.parse("package:$packageName")
        )
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, R.string.toast_settings_unavailable, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun openWriteSettings() {
        val packageIntent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:$packageName")
        )
        try {
            startActivity(packageIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS))
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(this, R.string.toast_settings_unavailable, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun setupTabs() {
        fun selectTab(showWidgets: Boolean) {
            tabWidgetsContainer.visibility = if (showWidgets) View.VISIBLE else View.GONE
            tabSettingsContainer.visibility = if (showWidgets) View.GONE else View.VISIBLE
            tvHeaderSubtitle.setText(if (showWidgets) R.string.tab_widgets else R.string.tab_settings)

            val activeColor = getColor(R.color.accent_primary)
            val inactiveColor = getColor(R.color.text_secondary)

            navWidgets.setTextColor(if (showWidgets) activeColor else inactiveColor)
            navWidgets.compoundDrawableTintList = android.content.res.ColorStateList.valueOf(if (showWidgets) activeColor else inactiveColor)
            navWidgets.setTypeface(null, if (showWidgets) Typeface.BOLD else Typeface.NORMAL)

            navSettings.setTextColor(if (showWidgets) inactiveColor else activeColor)
            navSettings.compoundDrawableTintList = android.content.res.ColorStateList.valueOf(if (showWidgets) inactiveColor else activeColor)
            navSettings.setTypeface(null, if (showWidgets) Typeface.NORMAL else Typeface.BOLD)
        }

        navWidgets.setOnClickListener { selectTab(true) }
        navSettings.setOnClickListener { selectTab(false) }
    }

    private fun setupAccordion(headerId: Int, bodyId: Int, chevronId: Int) {
        val header = findViewById<View>(headerId)
        val body = findViewById<View>(bodyId)
        val chevron = findViewById<TextView>(chevronId)
        header.setOnClickListener {
            val isExpanded = body.visibility == View.VISIBLE
            body.visibility = if (isExpanded) View.GONE else View.VISIBLE
            chevron.text = if (isExpanded) "▼" else "▲"
        }
    }

    private fun updateStatusBadge(badge: TextView, ready: Boolean) {
        badge.setText(if (ready) R.string.status_ready else R.string.status_needs_permission)
        badge.setTextColor(getColor(if (ready) R.color.status_granted_fg else R.color.status_denied_fg))
        (badge.background as? GradientDrawable)?.setColor(
            getColor(if (ready) R.color.status_granted_bg else R.color.status_denied_bg)
        )
    }

    private fun pinWidget(providerClass: Class<*>) {
        val appWidgetManager = AppWidgetManager.getInstance(this)
        if (appWidgetManager.isRequestPinAppWidgetSupported) {
            val provider = ComponentName(this, providerClass)
            appWidgetManager.requestPinAppWidget(provider, null, null)
        } else {
            Toast.makeText(this, R.string.toast_pin_unsupported, Toast.LENGTH_SHORT).show()
        }
    }
}
