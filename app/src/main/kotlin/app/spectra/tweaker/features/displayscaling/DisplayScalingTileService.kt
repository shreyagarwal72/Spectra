// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.displayscaling

import app.spectra.tweaker.i18n.trText
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Quick Settings tile that cycles through saved Display Scaling presets (and stock reset).
 */
class DisplayScalingTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (!DisplayScalingManager.canApply(this)) {
            SpectraSounds.toastText(this, "Grant Shizuku or Secure Settings to scale display", Toast.LENGTH_SHORT).show()
            updateTile()
            return
        }
        val presets = DisplayScalingManager.getPresets(this)
        val currentWidth = DisplayScalingManager.getSmallestWidth(this)
        scope.launch {
            val nextPreset = if (presets.isEmpty()) null else {
                val idx = presets.indexOfFirst { kotlin.math.abs(it.widthDp - currentWidth) <= 2 }
                if (idx == -1) presets.first() else if (idx + 1 < presets.size) presets[idx + 1] else null
            }
            val result = withContext(Dispatchers.IO) {
                if (nextPreset != null) {
                    DisplayScalingManager.setSmallestWidth(this@DisplayScalingTileService, nextPreset.widthDp)
                } else {
                    DisplayScalingManager.setSmallestWidth(this@DisplayScalingTileService, 0)
                }
            }
            if (result.success) {
                val msg = if (nextPreset != null) "${nextPreset.name} (${nextPreset.widthDp} dp)" else "Reset to stock scaling"
                SpectraSounds.toastText(this@DisplayScalingTileService, msg, Toast.LENGTH_SHORT).show()
            } else {
                SpectraSounds.toastText(this@DisplayScalingTileService, "Failed to change display scaling", Toast.LENGTH_SHORT).show()
            }
            updateTile()
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val canApply = DisplayScalingManager.canApply(this)
        val currentWidth = DisplayScalingManager.getSmallestWidth(this)
        val forced = DisplayScalingManager.getForcedDensity(this) != null
        tile.label = trText("Display Scale")
        tile.subtitle = trText("${currentWidth} dp")
        tile.state = when {
            !canApply -> Tile.STATE_UNAVAILABLE
            forced -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.updateTile()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
