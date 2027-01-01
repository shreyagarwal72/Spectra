// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.freezer

import app.spectra.tweaker.i18n.trText
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Quick Settings tile to freeze or unfreeze the default Freezer group. */
class FreezerTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            val state = FreezerStore.load()
            val group = state.groups.firstOrNull { it.id == state.settings.defaultGroupId }
                ?: state.groups.firstOrNull()
            val tile = qsTile ?: return@launch
            if (group == null || group.packages.isEmpty()) {
                tile.state = Tile.STATE_UNAVAILABLE
                tile.subtitle = trText("No group")
            } else {
                val allFrozen = group.packages.all { FreezerManager.isFrozen(applicationContext, it) }
                tile.state = if (allFrozen) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                tile.subtitle = group.name
            }
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val state = FreezerStore.load()
            val group = state.groups.firstOrNull { it.id == state.settings.defaultGroupId }
                ?: state.groups.firstOrNull() ?: return@launch
            if (group.packages.isEmpty()) return@launch
            val allFrozen = group.packages.all { FreezerManager.isFrozen(applicationContext, it) }
            if (allFrozen) {
                FreezerManager.unfreezeBatch(applicationContext, group.packages)
            } else {
                FreezerManager.freezeBatch(applicationContext, group.packages, state.settings.mode, state.settings.forceStop)
            }
            onStartListening()
        }
    }
}
