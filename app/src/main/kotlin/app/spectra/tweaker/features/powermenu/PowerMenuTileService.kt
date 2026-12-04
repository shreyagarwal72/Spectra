// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.spectra.tweaker.services.SpectraAccessibilityService

/**
 * Backup trigger: shows the Spectra power menu from Quick Settings, whatever the trigger setting
 * is (also when it is Off), so there is always a way in if a long press does not work.
 */
class PowerMenuTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        // On a locked phone the system asks to unlock first, then runs this.
        if (isLocked) unlockAndRun { open() } else open()
    }

    private fun open() {
        val app = applicationContext
        // Pull the shade up first so it is not part of the blurred background.
        val closedShade = SpectraAccessibilityService.instance
            ?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE) == true
        Handler(Looper.getMainLooper()).postDelayed(
            { PowerMenuLauncher.showOrToast(app, "tile") },
            if (closedShade) 420L else 0L,
        )
    }
}
