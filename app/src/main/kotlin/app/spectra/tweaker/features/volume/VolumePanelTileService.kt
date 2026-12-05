// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.volume

import app.spectra.tweaker.utils.SpectraSounds
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.annotation.RequiresApi
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.services.SpectraAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.N)
class VolumePanelTileService : TileService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onStartListening() {
        super.onStartListening()
        scope.launch {
            val enabled = AppPreferences.get(AppPreferences.VOLUME_STYLES_ENABLED, false).first()
            qsTile?.apply {
                state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                updateTile()
            }
        }
    }

    override fun onClick() {
        super.onClick()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            SpectraAccessibilityService.instance?.performGlobalAction(
                AccessibilityService.GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE,
            )
        }
        scope.launch {
            val enabled = AppPreferences.get(AppPreferences.VOLUME_STYLES_ENABLED, false).first()
            if (!enabled) {
                SpectraSounds.toastText(
                    this@VolumePanelTileService,
                    "Enable M3E Volume Panel in Spectra first",
                    Toast.LENGTH_SHORT,
                ).show()
                return@launch
            }
            runCatching {
                startService(Intent(this@VolumePanelTileService, VolumeOverlayService::class.java))
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
