// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.pixelui

import android.content.Context

/**
 * Preferences for automatic, real-time Pixel SystemUI triggers inside SpectraAccessibilityService.
 */
data class PixelExtrasConfig(
    val autoPrivacyChip: Boolean = false,
    val autoCutoutRim: Boolean = false,
    val autoRotatePill: Boolean = false,
    val standbyOnCharge: Boolean = false,
)

object PixelExtrasPrefs {
    private const val PREF = "pixel_extras_prefs"

    fun load(context: Context): PixelExtrasConfig {
        val p = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        return PixelExtrasConfig(
            autoPrivacyChip = p.getBoolean("auto_privacy_chip", false),
            autoCutoutRim = p.getBoolean("auto_cutout_rim", false),
            autoRotatePill = p.getBoolean("auto_rotate_pill", false),
            standbyOnCharge = p.getBoolean("standby_on_charge", false),
        )
    }

    fun save(context: Context, cfg: PixelExtrasConfig) {
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit()
            .putBoolean("auto_privacy_chip", cfg.autoPrivacyChip)
            .putBoolean("auto_cutout_rim", cfg.autoCutoutRim)
            .putBoolean("auto_rotate_pill", cfg.autoRotatePill)
            .putBoolean("standby_on_charge", cfg.standbyOnCharge)
            .apply()
    }
}
