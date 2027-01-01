// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.tiles

import app.spectra.tweaker.i18n.trText
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.spectra.tweaker.features.securitymotion.ChargerTamperReceiver
import app.spectra.tweaker.features.sos.EmergencySosManager
import app.spectra.tweaker.features.sos.SimStateReceiver

/**
 * Quick Settings tile to arm or disarm Spectra's anti-theft guards together.
 */
class ArmedModeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTile()
    }

    override fun onClick() {
        super.onClick()
        // The tile is reachable from the lock screen: whoever holds a stolen phone must not be able
        // to switch the guards off without unlocking it first.
        if (isLocked) unlockAndRun { toggleArmed() } else toggleArmed()
    }

    private fun toggleArmed() {
        val armed = !isArmed()
        SimStateReceiver.setEnabled(this, armed)
        ChargerTamperReceiver.setEnabled(this, armed)
        EmergencySosManager.setLowBatteryPingEnabled(this, armed)
        if (armed) runCatching { app.spectra.tweaker.services.SpectraForegroundService.start(this) }
        syncTile()
    }

    private fun isArmed(): Boolean =
        SimStateReceiver.isEnabled(this) &&
            ChargerTamperReceiver.isEnabled(this) &&
            EmergencySosManager.isLowBatteryPingEnabled(this)

    private fun syncTile() {
        val tile = qsTile ?: return
        val armed = isArmed()
        tile.state = if (armed) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = trText(if (armed) "Spectra Armed" else "Arm Spectra")
        tile.updateTile()
    }
}
