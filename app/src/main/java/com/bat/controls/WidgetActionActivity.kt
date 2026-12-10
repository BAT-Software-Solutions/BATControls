package com.bat.controls

import android.app.Activity
import android.os.Bundle

/**
 * Invisible screen that widget taps open first, so the app is in the foreground before the action runs.
 * Android always lets a tap open an app, and the system output switcher only opens for a foreground app.
 */
class WidgetActionActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent.action) {
            TimeoutWidgetProvider.ACTION_TOGGLE_TIMEOUT -> TimeoutWidgetProvider.handleWidgetClick(this)
            MediaOutputWidgetProvider.ACTION_SHOW_OUTPUT_SWITCHER ->
                MediaOutputWidgetProvider.showOutputSwitcher(this)
        }
        finish()
    }
}
