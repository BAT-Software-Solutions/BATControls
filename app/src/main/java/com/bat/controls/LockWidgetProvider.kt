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
 * 1x1 Home Screen Widget that locks the screen in one tap via LockAccessibilityService.
 */
class LockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_LOCK_SCREEN -> {
                if (!LockAccessibilityService.lockScreen()) {
                    Toast.makeText(
                        context,
                        R.string.toast_enable_accessibility,
                        Toast.LENGTH_SHORT
                    ).show()
                    val setupIntent = Intent(context, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(setupIntent)
                }
            }
            Intent.ACTION_MY_PACKAGE_REPLACED -> updateAllWidgets(context)
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        private const val ACTION_LOCK_SCREEN = "com.bat.controls.ACTION_LOCK_SCREEN"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, LockWidgetProvider::class.java)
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

            val lockPendingIntent = PendingIntent.getBroadcast(
                context,
                3,
                Intent(context, LockWidgetProvider::class.java).apply {
                    action = ACTION_LOCK_SCREEN
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val fgColor = context.getColor(R.color.widget_fg_inactive)

            for (appWidgetId in appWidgetIds) {
                val views = RemoteViews(context.packageName, R.layout.widget_lock).apply {
                    setInt(R.id.widget_lock_icon, "setColorFilter", fgColor)
                    setOnClickPendingIntent(R.id.widget_lock_root, lockPendingIntent)
                }
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
