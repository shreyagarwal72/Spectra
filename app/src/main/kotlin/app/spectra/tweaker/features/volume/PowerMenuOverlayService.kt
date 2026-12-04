// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.volume

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.view.WindowManager
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.powermenu.PowerMenuBackdrop
import app.spectra.tweaker.features.powermenu.PowerMenuController
import app.spectra.tweaker.features.powermenu.PowerMenuLauncher
import app.spectra.tweaker.services.SpectraAccessibilityService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Hosts the power menu as an application overlay. Used by the Quick Settings tile and the test
 * button when the accessibility service is not running. The menu itself, its blur and its
 * confirmation step live in [PowerMenuController].
 *
 * The accessibility service shows the same menu as an accessibility overlay when it is enabled
 * (see [SpectraAccessibilityService.showPowerMenu]), which also works above the lock screen.
 */
class PowerMenuOverlayService : Service() {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var controller: PowerMenuController? = null
    private var starting = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        scope.launch { showPowerMenu() }
        return START_NOT_STICKY
    }

    private suspend fun showPowerMenu() {
        if (starting || controller?.isShowing == true) return
        starting = true
        try {
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            val style = PowerMenuLauncher.loadStyle()
            val forceShot = AppPreferences.get(AppPreferences.POWER_MENU_FORCE_SHOT_BLUR, false).first()
            val backdrop = PowerMenuBackdrop.prepare(wm, SpectraAccessibilityService.instance, forceShot)
            backdrop.note?.let { PowerMenuController.toast(this, it) }

            val c = PowerMenuController(
                context = this,
                windowType = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                openSystemMenu = {
                    SpectraAccessibilityService.instance?.openSystemPowerMenu()
                        ?: "Turn on the Spectra accessibility service to open the system power menu"
                },
                onClosed = { stopSelf() },
            )
            controller = c
            if (!c.show(backdrop, style)) {
                controller = null
                stopSelf()
            }
        } finally {
            starting = false
        }
    }

    override fun onDestroy() {
        controller?.dismiss()
        controller = null
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
