package com.bat.controls

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * 1x1 Home Screen Widget that opens SystemUI's native Media Output bottom-sheet directly via
 * PendingIntent.getBroadcast (bypassing app-process wakeup on OEM background managers).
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
        private const val ACTION_SYSTEMUI_MEDIA_OUTPUT =
            "com.android.systemui.action.LAUNCH_SYSTEM_MEDIA_OUTPUT_DIALOG"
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
                Intent(ACTION_SYSTEMUI_MEDIA_OUTPUT).setPackage(PACKAGE_SYSTEMUI),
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
