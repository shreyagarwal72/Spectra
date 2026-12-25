// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.spectra.tweaker.ui.kit.isMiuix
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRenderEffectSupported

/**
 * The single gate for OS4 glass: Miuix style, Android 13+, render effects, blur setting on and
 * battery saver off. When false, surfaces stay solid.
 */
@Composable
fun useGlass(blurEnabled: Boolean): Boolean {
    val powerSave = rememberSpectraPowerSave()
    return isMiuix() &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        blurEnabled &&
        !powerSave &&
        isRenderEffectSupported()
}

/** The backdrop that glass surfaces sample, or null when glass is off. */
@Composable
fun rememberSpectraGlassBackdrop(enabled: Boolean, background: Color): LayerBackdrop? =
    if (enabled) rememberLayerBackdrop(backgroundColor = background) else null

/** Records this content into [backdrop]. Glass surfaces must not be inside it. */
fun Modifier.spectraGlassSource(backdrop: LayerBackdrop?): Modifier =
    if (backdrop != null) layerBackdrop(backdrop) else this
