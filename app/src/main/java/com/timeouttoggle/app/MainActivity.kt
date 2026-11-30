package com.timeouttoggle.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast

/**
 * Minimal single-screen setup UI for granting WRITE_SETTINGS, customizing short/long timeout
 * presets, and testing the timeout toggle.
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

        if (savedInstanceState == null) {
            etShortSeconds.setText(TimeoutManager.getShortSeconds(this).toString())
            etLongMinutes.setText(TimeoutManager.getLongMinutes(this).toString())
        }

        btnGrantPermission.setOnClickListener { openWriteSettings() }
        btnTestToggle.setOnClickListener { handleTestToggle() }
        btnSavePresets.setOnClickListener { handleSavePresets() }
        btnResetPresets.setOnClickListener { handleResetPresets() }
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
        syncExternalSurfaces()
    }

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

        btnTestToggle.isEnabled = granted
        btnTestToggle.alpha = if (granted) 1.0f else 0.5f

        val shortLabel = TimeoutManager.formatCompactLabel(TimeoutManager.getShortTimeoutMs(this))
        val longLabel = TimeoutManager.formatCompactLabel(TimeoutManager.getLongTimeoutMs(this))
        btnTestToggle.text = getString(R.string.btn_test_toggle_format, shortLabel, longLabel)

        val readout = TimeoutManager.formatTimeoutReadout(TimeoutManager.getTimeoutMs(this))
        tvCurrentTimeout.text = getString(R.string.current_timeout_format, readout)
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
        TimeoutManager.requestTileSync(this)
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
}
