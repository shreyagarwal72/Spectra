// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.systemsettings

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Quick Settings tile that toggles SystemUI demo mode with the saved configuration. */
class DemoModeTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onStartListening() {
        super.onStartListening()
        render()
    }

    override fun onClick() {
        super.onClick()
        scope.launch {
            val err = runCatching {
                if (DemoModeController.active) DemoModeController.exit()
                else DemoModeController.enter(applicationContext, DemoModeController.loadConfig())
            }.getOrElse { it.message ?: "Demo mode failed" }
            if (err != null) runCatching { Toast.makeText(applicationContext, err, Toast.LENGTH_SHORT).show() }
            render()
        }
    }

    private fun render() {
        val tile = qsTile ?: return
        runCatching {
            tile.state = if (DemoModeController.active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.subtitle = if (DemoModeController.active) "On" else "Off"
            tile.updateTile()
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
