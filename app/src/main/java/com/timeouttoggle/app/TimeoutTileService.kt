package com.timeouttoggle.app

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast

/**
 * Quick Settings Tile that toggles screen timeout between 30s and 30m and syncs widgets.
 */
class TimeoutTileService : TileService() {

    override fun onStartListening() {
        val tile = qsTile ?: return
        val isExtended = TimeoutManager.isExtendedTimeout(this)

        tile.state = if (isExtended) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val activeMs = if (isExtended) {
                TimeoutManager.getLongTimeoutMs(this)
            } else {
                TimeoutManager.getShortTimeoutMs(this)
            }
            tile.subtitle = TimeoutManager.formatReadableLabel(activeMs)
        }
        tile.updateTile()
    }

    override fun onClick() {
        if (!TimeoutManager.canWrite(this)) {
            launchSetupActivity()
            return
        }

        val newTimeout = TimeoutManager.toggleTimeout(this)
        if (newTimeout == null) {
            Toast.makeText(this, R.string.toast_update_failed, Toast.LENGTH_SHORT).show()
            return
        }

        onStartListening()
        TimeoutWidgetProvider.updateAllWidgets(this)
    }

    private fun launchSetupActivity() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
