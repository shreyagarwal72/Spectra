// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.glass

import android.animation.ValueAnimator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import app.spectra.tweaker.ui.glass.engine.rememberGlassPowerSave
import app.spectra.tweaker.ui.m3e.PetalSpring

/**
 * Snapshot of accessibility, motion, transparency, and power-saver settings
 * governing Spectra Glass rendering.
 *
 * Centralizing this avoids repeating system lookups across glass components
 * and ensures every surface degrades cleanly to solid high-contrast rendering.
 */
@Immutable
data class GlassQualityPolicy(
    val powerSave: Boolean,
    val reducedMotion: Boolean,
    val reducedTransparency: Boolean,
    val largeFont: Boolean,
) {
    /** Alpha applied to glass tints; becomes fully opaque when transparency is reduced. */
    fun tintAlpha(defaultAlpha: Float): Float = if (reducedTransparency) 1f else defaultAlpha

    companion object {
        /**
         * Kept false until all 67 Screen routes are runtime-verified in Glass mode on Android 14+.
         */
        const val SHOW_PICKER_IN_RELEASE: Boolean = false
    }
}

@Composable
fun rememberGlassQualityPolicy(): GlassQualityPolicy {
    val powerSave = rememberGlassPowerSave()
    val fontScale = LocalDensity.current.fontScale
    val animatorsOff = remember { !ValueAnimator.areAnimatorsEnabled() }
    val reducedMotion = powerSave || PetalSpring.reduceMotion || animatorsOff
    val reducedTransparency = powerSave
    val largeFont = fontScale >= 1.3f

    return remember(powerSave, reducedMotion, reducedTransparency, largeFont) {
        GlassQualityPolicy(
            powerSave = powerSave,
            reducedMotion = reducedMotion,
            reducedTransparency = reducedTransparency,
            largeFont = largeFont,
        )
    }
}
