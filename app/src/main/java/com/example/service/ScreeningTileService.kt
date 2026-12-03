package com.example.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.example.data.local.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.N)
class ScreeningTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            val active = runCatching {
                UserPreferences(applicationContext).settings.first().dndFavoritesOnly
            }.getOrDefault(false)
            updateTileState(active)
        }
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val prefs = UserPreferences(applicationContext)
            var nextState = false
            prefs.updateSettings { current ->
                nextState = !current.dndFavoritesOnly
                current.copy(dndFavoritesOnly = nextState)
            }
            updateTileState(nextState)
        }
    }

    private fun updateTileState(active: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) "Favorites Only" else "All Calls"
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        super.onDestroy()
        scope.cancel()
    }
}
