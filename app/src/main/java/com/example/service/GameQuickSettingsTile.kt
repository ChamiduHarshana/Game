package com.example.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity

/**
 * Optional Android Quick Settings TileService for xCHAMi GameSpace.
 * Displays active state when the In-Game Control Shade is running and lets players
 * toggle the shade or jump straight to the 12-tool control panel from the top bar.
 */
class GameQuickSettingsTile : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        val snap = GameShadeBus.snapshot.value
        if (snap.isActive) {
            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(GameShadeService.EXTRA_OPEN_SHADE_PANEL, true)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pi = PendingIntent.getActivity(
                    this,
                    401,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(openIntent)
            }
        } else {
            GameShadeService.start(
                context = this,
                gameTitle = "Quick Shade",
                packageName = packageName,
                tempC = snap.tempC,
                pingMs = snap.pingMs,
            )
            syncTileState()
        }
    }

    private fun syncTileState() {
        val tile = qsTile ?: return
        val active = GameShadeBus.snapshot.value.isActive
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "GameShade ON" else "xCHAMi Shade"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) "12 tools ready" else "Tap to start"
        }
        tile.updateTile()
    }
}
