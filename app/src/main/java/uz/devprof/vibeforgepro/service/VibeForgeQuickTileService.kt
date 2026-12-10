package uz.devprof.vibeforgepro.service

import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class VibeForgeQuickTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        val currentlyActive = GlobalDolbyAtmosEngine.isGlobalDolbyEnabled.value
        if (currentlyActive) {
            GlobalDolbyAtmosEngine.disableGlobalDolby(this)
            GlobalDolbyForegroundService.stopService(this)
        } else {
            GlobalDolbyAtmosEngine.enableGlobalDolby(this)
            GlobalDolbyForegroundService.startService(this)
        }
        syncTileState()
    }

    private fun syncTileState() {
        val tile = qsTile ?: return
        val active = GlobalDolbyAtmosEngine.isGlobalDolbyEnabled.value
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = "VibeForge Dolby"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (active) "Yoqilgan (3D)" else "O'chiq"
        }
        tile.updateTile()
    }
}
