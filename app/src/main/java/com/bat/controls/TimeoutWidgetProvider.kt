package com.bat.controls

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.Toast

/**
 * 1x1 Home Screen Widget that toggles screen timeout between 30s and 30m.
 */
class TimeoutWidgetProvider : AppWidgetProvider() {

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
        const val ACTION_TOGGLE_TIMEOUT = "com.bat.controls.ACTION_TOGGLE_TIMEOUT"

        /** Runs from [WidgetActionActivity], so the app is already in the foreground. */
        fun handleWidgetClick(context: Context) {
            if (!TimeoutManager.canWrite(context)) {
                val setupIntent = Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(setupIntent)
                return
            }

            val newTimeout = TimeoutManager.toggleTimeout(context)
            if (newTimeout == null) {
                Toast.makeText(context, R.string.toast_update_failed, Toast.LENGTH_SHORT).show()
                return
            }

            updateAllWidgets(context)
            TimeoutManager.requestTileSync(context)

            val message = context.getString(
                R.string.toast_timeout_format,
                TimeoutManager.formatReadableLabel(newTimeout)
            )
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, TimeoutWidgetProvider::class.java)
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

            val isExtended = TimeoutManager.isExtendedTimeout(context)
            val bgRes = if (isExtended) R.drawable.bg_widget_active else R.drawable.bg_widget_inactive
            val fgColor = context.getColor(
                if (isExtended) R.color.widget_fg_active else R.color.widget_fg_inactive
            )
            val labelText = TimeoutManager.getActiveStateLabel(context)

            val clickIntent = Intent(context, WidgetActionActivity::class.java).apply {
                action = ACTION_TOGGLE_TIMEOUT
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                0,
                clickIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_timeout).apply {
                    setInt(R.id.widget_root, "setBackgroundResource", bgRes)
                    setTextViewText(R.id.widget_label, labelText)
                    setTextColor(R.id.widget_label, fgColor)
                    setInt(R.id.widget_icon, "setColorFilter", fgColor)
                    setOnClickPendingIntent(R.id.widget_root, pendingIntent)
                }
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
