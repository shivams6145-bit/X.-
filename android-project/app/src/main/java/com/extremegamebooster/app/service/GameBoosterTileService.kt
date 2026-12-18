package com.extremegamebooster.app.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.extremegamebooster.app.data.BoosterPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Real Android Quick Settings tile allowing users to start or pause
 * GameMonitorService directly from the notification shade while gaming.
 */
class GameBoosterTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            val enabled = BoosterPreferences(this@GameBoosterTileService).state.first().autoGameModeEnabled
            updateTile(enabled)
        }
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val prefs = BoosterPreferences(this@GameBoosterTileService)
            val next = !prefs.state.first().autoGameModeEnabled
            prefs.setAutoGameMode(next)
            if (next) {
                runCatching { GameMonitorService.start(this@GameBoosterTileService) }
            } else {
                GameMonitorService.stop(this@GameBoosterTileService)
            }
            updateTile(next)
        }
    }

    private fun updateTile(active: Boolean) {
        qsTile?.apply {
            state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            label = "Game Booster"
            subtitle = if (active) "Monitoring" else "Paused"
            updateTile()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
