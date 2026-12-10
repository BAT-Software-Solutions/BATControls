package com.bat.controls

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaRouter2
import android.os.Build
import android.widget.RemoteViews

/**
 * 1x1 Home Screen Widget that opens the system media output switcher through [WidgetActionActivity].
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
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            updateAllWidgets(context)
        } else {
            super.onReceive(context, intent)
        }
    }

    companion object {
        const val ACTION_SHOW_OUTPUT_SWITCHER = "com.bat.controls.ACTION_SHOW_OUTPUT_SWITCHER"
        private const val ACTION_SYSTEMUI_MEDIA_OUTPUT =
            "com.android.systemui.action.LAUNCH_SYSTEM_MEDIA_OUTPUT_DIALOG"
        private const val PACKAGE_SYSTEMUI = "com.android.systemui"

        /** Runs from [WidgetActionActivity]: the official switcher call only works for a foreground app. */
        fun showOutputSwitcher(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                MediaRouter2.getInstance(context).showSystemOutputSwitcher()
            } else {
                // Android 13 and older have no official call, so use SystemUI's private action.
                context.sendBroadcast(Intent(ACTION_SYSTEMUI_MEDIA_OUTPUT).setPackage(PACKAGE_SYSTEMUI))
            }
        }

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

            val mediaPendingIntent = PendingIntent.getActivity(
                context,
                1,
                Intent(context, WidgetActionActivity::class.java).apply {
                    action = ACTION_SHOW_OUTPUT_SWITCHER
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val fgColor = context.getColor(R.color.widget_fg_inactive)

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_media_output).apply {
                    setInt(R.id.widget_media_icon, "setColorFilter", fgColor)
                    setOnClickPendingIntent(R.id.widget_media_root, mediaPendingIntent)
                }
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
