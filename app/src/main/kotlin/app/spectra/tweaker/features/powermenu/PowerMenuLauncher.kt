// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.powermenu

import android.content.Context
import android.content.Intent
import android.provider.Settings
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.volume.PowerMenuOverlayService
import app.spectra.tweaker.services.SpectraAccessibilityService
import kotlinx.coroutines.flow.first

/**
 * Single entry point for every trigger (assistant, cover, Quick Settings tile, test button).
 * Prefers the accessibility service window (works above the lock screen and needs no overlay
 * permission), otherwise the overlay service.
 */
object PowerMenuLauncher {

    /** Returns null when a show was started, or the message explaining why not. */
    fun show(context: Context, source: String): String? {
        val a11y = SpectraAccessibilityService.instance
        if (a11y != null) {
            a11y.showPowerMenu(source)
            return null
        }
        val app = context.applicationContext
        if (!Settings.canDrawOverlays(app)) {
            return "Turn on the Spectra accessibility service or allow \"Display over other apps\" to show the power menu."
        }
        return try {
            app.startService(Intent(app, PowerMenuOverlayService::class.java))
            null
        } catch (e: Exception) {
            "Could not start the power menu: ${e.message ?: "service refused to start"}"
        }
    }

    /** Shows the menu, or a toast with the reason it could not be shown. */
    fun showOrToast(context: Context, source: String) {
        show(context, source)?.let { PowerMenuController.toast(context, it) }
    }

    /** Reads the existing colour settings plus the blur strength and dim for this menu. */
    suspend fun loadStyle(): PowerMenuStyle = PowerMenuStyle(
        blurDp = AppPreferences.get(AppPreferences.POWER_MENU_BLUR_DP, 24f).first().coerceIn(4f, 40f),
        dim = AppPreferences.get(AppPreferences.POWER_MENU_DIM, 0.35f).first().coerceIn(0f, 0.8f),
        useDynamicColor = AppPreferences.get(AppPreferences.VOLUME_USE_DYNAMIC_COLOR, true).first(),
        customHex = AppPreferences.get(AppPreferences.VOLUME_COLOR, "#D0BCFF").first(),
    )
}
