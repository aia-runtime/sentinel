package de.alkhemeia.sentinel.plugin.dnsshield.app

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import de.alkhemeia.sentinel.plugin.dnsshield.DnsShieldStore

/**
 * Quick Settings Tile to quickly toggle DNS Shield on or off.
 */
class DnsShieldTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val store = DnsShieldStore(this)
        store.isMasterEnabled = !store.isMasterEnabled
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val active = DnsShieldStore(this).isMasterEnabled
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
