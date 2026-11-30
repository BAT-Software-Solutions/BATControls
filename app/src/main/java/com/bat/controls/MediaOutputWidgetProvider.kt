package com.bat.controls

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.RemoteViews
import android.widget.Toast

/**
 * 1x1 split Home Screen Widget:
 * - Top half: dispatches SystemUI's media output bottom-sheet broadcast.
 * - Bottom half: opens Bluetooth Settings (with Sound Settings fallback).
 */
class MediaOutputWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_OPEN_MEDIA_OUTPUT -> {
                val mediaIntent = Intent(ACTION_SYSTEMUI_MEDIA_OUTPUT)
                    .setPackage(PACKAGE_SYSTEMUI)
                context.sendBroadcast(mediaIntent)
            }
            ACTION_OPEN_BLUETOOTH_SETTINGS -> openBluetoothOrSoundSettings(context)
            Intent.ACTION_MY_PACKAGE_REPLACED -> updateAllWidgets(context)
            else -> super.onReceive(context, intent)
        }
    }

    private fun openBluetoothOrSoundSettings(context: Context) {
        val btIntent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(btIntent)
        } catch (_: ActivityNotFoundException) {
            val soundIntent = Intent(Settings.ACTION_SOUND_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try {
                context.startActivity(soundIntent)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(context, R.string.toast_settings_unavailable, Toast.LENGTH_SHORT).show()
            }
        }
    }

    companion object {
        private const val ACTION_OPEN_MEDIA_OUTPUT = "com.bat.controls.ACTION_OPEN_MEDIA_OUTPUT"
        private const val ACTION_OPEN_BLUETOOTH_SETTINGS = "com.bat.controls.ACTION_OPEN_BLUETOOTH_SETTINGS"
        private const val ACTION_SYSTEMUI_MEDIA_OUTPUT = "com.android.systemui.action.LAUNCH_SYSTEM_MEDIA_OUTPUT_DIALOG"
        private const val PACKAGE_SYSTEMUI = "com.android.systemui"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, MediaOutputWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            updateWidgets(context, manager, ids)
        }

        private fun updateWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            if (appWidgetIds.isEmpty()) return

            val mediaPendingIntent = PendingIntent.getBroadcast(
                context,
                1,
                Intent(context, MediaOutputWidgetProvider::class.java).apply {
                    action = ACTION_OPEN_MEDIA_OUTPUT
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val btPendingIntent = PendingIntent.getBroadcast(
                context,
                2,
                Intent(context, MediaOutputWidgetProvider::class.java).apply {
                    action = ACTION_OPEN_BLUETOOTH_SETTINGS
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val fgColor = context.getColor(R.color.widget_fg_inactive)

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_media_output).apply {
                    setInt(R.id.widget_media_icon, "setColorFilter", fgColor)
                    setInt(R.id.widget_bt_icon, "setColorFilter", fgColor)
                    setOnClickPendingIntent(R.id.widget_media_top, mediaPendingIntent)
                    setOnClickPendingIntent(R.id.widget_media_bottom, btPendingIntent)
                }
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
