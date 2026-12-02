// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.volume

import android.content.Intent
import android.os.Build
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi

@RequiresApi(Build.VERSION_CODES.N)
class VolumePanelTileService : TileService() {

    override fun onClick() {
        super.onClick()
        runCatching {
            startService(Intent(this, VolumeOverlayService::class.java))
        }
    }
}
