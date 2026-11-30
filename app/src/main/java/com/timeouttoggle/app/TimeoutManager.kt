package com.timeouttoggle.app

import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import android.service.quicksettings.TileService

/**
 * Reads, toggles, validates, and formats the system screen-off timeout (`Settings.System.SCREEN_OFF_TIMEOUT`)
 * and user-customizable short/long presets stored in `SharedPreferences`.
 */
object TimeoutManager {

    const val DEFAULT_SHORT_SECONDS = 30
    const val DEFAULT_LONG_MINUTES = 30
    const val TIMEOUT_SHORT_MS = DEFAULT_SHORT_SECONDS * 1_000
    const val TIMEOUT_LONG_MS = DEFAULT_LONG_MINUTES * 60_000

    const val MIN_SHORT_SECONDS = 5
    const val MAX_SHORT_SECONDS = 3600
    const val MIN_LONG_MINUTES = 1
    const val MAX_LONG_MINUTES = 1440

    private const val PREFS_NAME = "timeout_toggle_prefs"
    private const val KEY_SHORT_SECONDS = "short_seconds"
    private const val KEY_LONG_MINUTES = "long_minutes"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getShortSeconds(context: Context): Int =
        prefs(context).getInt(KEY_SHORT_SECONDS, DEFAULT_SHORT_SECONDS)

    fun getLongMinutes(context: Context): Int =
        prefs(context).getInt(KEY_LONG_MINUTES, DEFAULT_LONG_MINUTES)

    fun getShortTimeoutMs(context: Context): Int = getShortSeconds(context) * 1_000

    fun getLongTimeoutMs(context: Context): Int = getLongMinutes(context) * 60_000

    fun validatePresets(shortSeconds: Int, longMinutes: Int): String? = when {
        shortSeconds !in MIN_SHORT_SECONDS..MAX_SHORT_SECONDS ->
            "Short timeout must be between $MIN_SHORT_SECONDS and $MAX_SHORT_SECONDS seconds"
        longMinutes !in MIN_LONG_MINUTES..MAX_LONG_MINUTES ->
            "Long timeout must be between $MIN_LONG_MINUTES and $MAX_LONG_MINUTES minutes"
        shortSeconds * 1_000L >= longMinutes * 60_000L ->
            "Long timeout must be greater than short timeout"
        else -> null
    }

    fun savePresets(context: Context, shortSeconds: Int, longMinutes: Int): String? {
        val error = validatePresets(shortSeconds, longMinutes)
        if (error != null) return error
        prefs(context).edit()
            .putInt(KEY_SHORT_SECONDS, shortSeconds)
            .putInt(KEY_LONG_MINUTES, longMinutes)
            .apply()
        return null
    }

    fun resetPresets(context: Context) {
        prefs(context).edit()
            .putInt(KEY_SHORT_SECONDS, DEFAULT_SHORT_SECONDS)
            .putInt(KEY_LONG_MINUTES, DEFAULT_LONG_MINUTES)
            .apply()
    }

    fun canWrite(context: Context): Boolean = Settings.System.canWrite(context)

    fun getTimeoutMs(context: Context): Int =
        Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_OFF_TIMEOUT,
            getShortTimeoutMs(context)
        )

    fun computeNextTimeoutMs(
        currentMs: Int,
        shortMs: Int = TIMEOUT_SHORT_MS,
        longMs: Int = TIMEOUT_LONG_MS
    ): Int = if (currentMs <= shortMs) longMs else shortMs

    fun isExtendedTimeout(context: Context): Boolean =
        getTimeoutMs(context) > getShortTimeoutMs(context)

    fun formatCompactLabel(timeoutMs: Int): String =
        if (timeoutMs >= 60_000 && timeoutMs % 60_000 == 0) {
            "${timeoutMs / 60_000}m"
        } else {
            "${timeoutMs / 1_000}s"
        }

    fun formatReadableLabel(timeoutMs: Int): String =
        if (timeoutMs >= 60_000 && timeoutMs % 60_000 == 0) {
            "${timeoutMs / 60_000} min"
        } else {
            "${timeoutMs / 1_000} sec"
        }

    fun getActiveStateLabel(context: Context): String {
        val targetMs = if (isExtendedTimeout(context)) {
            getLongTimeoutMs(context)
        } else {
            getShortTimeoutMs(context)
        }
        return formatCompactLabel(targetMs)
    }

    fun formatTimeoutReadout(timeoutMs: Int): String = when {
        timeoutMs < 0 -> "Never ($timeoutMs ms)"
        timeoutMs >= 60_000 && timeoutMs % 60_000 == 0 -> "${timeoutMs / 60_000} min ($timeoutMs ms)"
        timeoutMs >= 1_000 && timeoutMs % 1_000 == 0 -> "${timeoutMs / 1_000} sec ($timeoutMs ms)"
        else -> "$timeoutMs ms"
    }

    /**
     * Toggles between the saved short and long timeout presets. Returns the new timeout in ms,
     * or null if permission is missing or the system write fails.
     */
    fun toggleTimeout(context: Context): Int? {
        if (!canWrite(context)) return null
        val shortMs = getShortTimeoutMs(context)
        val longMs = getLongTimeoutMs(context)
        val nextTimeout = computeNextTimeoutMs(getTimeoutMs(context), shortMs, longMs)
        return try {
            val written = Settings.System.putInt(
                context.contentResolver,
                Settings.System.SCREEN_OFF_TIMEOUT,
                nextTimeout
            )
            if (written) nextTimeout else null
        } catch (_: SecurityException) {
            null
        }
    }

    fun requestTileSync(context: Context) {
        TileService.requestListeningState(
            context,
            ComponentName(context, TimeoutTileService::class.java)
        )
    }
}
