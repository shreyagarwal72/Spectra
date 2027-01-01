// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import app.spectra.tweaker.i18n.trText
import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.services.SpectraAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** A system Quick Settings tile that opens the Spectra Control Center: a fallback trigger. */
class ControlCenterTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            val enabled = AppPreferences.get(AppPreferences.CC_ENABLED, false).first()
            qsTile?.apply {
                state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                updateTile()
            }
        }
    }

    override fun onClick() {
        super.onClick()
        val service = SpectraAccessibilityService.instance
        scope.launch {
            val enabled = AppPreferences.get(AppPreferences.CC_ENABLED, false).first()
            when {
                !enabled -> Toast.makeText(
                    this@ControlCenterTileService, trText("Turn on Control Center in Spectra first"), Toast.LENGTH_SHORT
                ).show()
                service == null -> Toast.makeText(
                    this@ControlCenterTileService, trText("Turn on the Spectra accessibility service first"), Toast.LENGTH_SHORT
                ).show()
                else -> {
                    service.performGlobalAction(AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
                    // Let the system shade finish collapsing so it is not under the new panel.
                    Handler(Looper.getMainLooper()).postDelayed({ service.openControlCenter() }, 350L)
                }
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
