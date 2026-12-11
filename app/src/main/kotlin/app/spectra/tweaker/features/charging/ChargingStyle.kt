// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.charging
import app.spectra.tweaker.ui.m3e.SpectraIcons

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Every charging animation style. [key] is what is stored in
 * AppPreferences.CHARGING_ANIMATION_STYLE.
 */
enum class ChargingStyle(
    val key: String,
    val label: String,
    val description: String,
    val icon: ImageVector,
    /** Compact styles draw a small pill at the top and never block touches. */
    val compact: Boolean = false,
) {
    PIXEL_RIPPLE("pixel_ripple", "Pixel Ripple", "Android 17 Pixel sparkle ripple expanding from the USB-C port", SpectraIcons.Bolt),
    LOADER_RING("m3e_loader", "M3E Loader Ring", "Wavy circular progress ring that ripples faster on fast chargers", SpectraIcons.RadioButtonChecked),
    MORPH_ORBIT("m3e_orbit", "Morph Orbit", "Morphing Material shape inside a wavy ring with an orbiting bolt", SpectraIcons.FilterVintage),
    LIQUID("m3e_liquid", "Liquid Fill", "Layered waves rise to your battery level", SpectraIcons.Opacity),
    BLOOM("m3e_bloom", "Bloom", "Soft morphing shapes drifting behind a bold percentage", SpectraIcons.AutoAwesome),
    PILL("m3e_pill", "Pill", "Small pill at the top that never blocks touches", SpectraIcons.Percent, compact = true),
    MINIMAL("minimal", "Minimal", "Tiny text and a thin bar, easy on OLED", SpectraIcons.Remove);

    companion object {
        val Default = PIXEL_RIPPLE

        /** Removed legacy keys (lightning, ripple, pulse, fire) and unknown values fall back to [Default]. */
        fun fromKey(key: String?): ChargingStyle = entries.firstOrNull { it.key == key } ?: Default
    }
}
