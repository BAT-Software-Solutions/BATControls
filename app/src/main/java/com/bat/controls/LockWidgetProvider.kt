package com.bat.controls

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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
            ACTION_LOCK_SCREEN -> lockWhenServiceReady(context, goAsync())
            Intent.ACTION_MY_PACKAGE_REPLACED -> updateAllWidgets(context)
            else -> super.onReceive(context, intent)
        }
    }

    // A tap on a closed app restarts it a moment before Android reconnects the lock service,
    // so wait for the service while it is switched on instead of reporting it as disabled.
    private fun lockWhenServiceReady(context: Context, result: PendingResult) {
        val handler = Handler(Looper.getMainLooper())
        val giveUpAt = SystemClock.uptimeMillis() + SERVICE_WAIT_MS
        val attempt = object : Runnable {
            override fun run() {
                when {
                    LockAccessibilityService.lockScreen() -> result.finish()
                    LockAccessibilityService.isConnecting(context) &&
                        SystemClock.uptimeMillis() < giveUpAt -> handler.postDelayed(this, 100)
                    else -> {
                        Toast.makeText(
                            context,
                            R.string.toast_enable_accessibility,
                            Toast.LENGTH_SHORT
                        ).show()
                        val setupIntent = Intent(context, MainActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(setupIntent)
                        result.finish()
                    }
                }
            }
        }
        attempt.run()
    }

    companion object {
        private const val ACTION_LOCK_SCREEN = "com.bat.controls.ACTION_LOCK_SCREEN"
        private const val SERVICE_WAIT_MS = 3_000L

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
