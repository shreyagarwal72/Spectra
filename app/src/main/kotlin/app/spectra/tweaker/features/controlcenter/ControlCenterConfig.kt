// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** The look of the panel, read live from settings so changes show without reopening it. */
class CcConfig(
    val style: String,
    val blurDp: Float,
    val dim: Float,
    val theme: String,
    val dynamicColor: Boolean,
    val customHex: String,
    val haptics: Boolean,
    val showVolume: Boolean,
    val showMedia: Boolean,
    /** Layout of the style that is currently selected. */
    val layout: List<CcLayoutItem>,
    val zoneSide: String = CcPrefs.ZONE_SPLIT,
)

object CcPrefs {
    const val THEME_SYSTEM = "system"
    const val THEME_LIGHT = "light"
    const val THEME_DARK = "dark"

    const val ZONE_RIGHT = "right"
    const val ZONE_LEFT = "left"
    const val ZONE_FULL = "full"

    /** Left half pulls the notification panel, right half pulls the Control Center. */
    const val ZONE_SPLIT = "split"

    fun configFlow(): Flow<CcConfig> {
        val flows: List<Flow<Any>> = listOf(
            AppPreferences.get(AppPreferences.CC_STYLE, CC_STYLE_17),
            AppPreferences.get(AppPreferences.CC_BLUR_DP, 28f),
            AppPreferences.get(AppPreferences.CC_DIM, 0.25f),
            AppPreferences.get(AppPreferences.CC_THEME, THEME_SYSTEM),
            AppPreferences.get(AppPreferences.CC_DYNAMIC, true),
            AppPreferences.get(AppPreferences.CC_COLOR, "#D0BCFF"),
            AppPreferences.get(AppPreferences.CC_HAPTICS, true),
            AppPreferences.get(AppPreferences.CC_SHOW_VOLUME, false),
            AppPreferences.get(AppPreferences.CC_SHOW_MEDIA, true),
            AppPreferences.get(AppPreferences.CC_LAYOUT_17, ""),
            AppPreferences.get(AppPreferences.CC_LAYOUT_15, ""),
            AppPreferences.get(AppPreferences.CC_ZONE_SIDE, ZONE_SPLIT),
        )
        return combine(flows) { v ->
            val style = if (v[0] as String == CC_STYLE_15) CC_STYLE_15 else CC_STYLE_17
            CcConfig(
                style = style,
                blurDp = (v[1] as Float).coerceIn(4f, 60f),
                dim = (v[2] as Float).coerceIn(0f, 0.8f),
                theme = v[3] as String,
                dynamicColor = v[4] as Boolean,
                customHex = v[5] as String,
                haptics = v[6] as Boolean,
                showVolume = v[7] as Boolean,
                showMedia = v[8] as Boolean,
                layout = CcTiles.parse(if (style == CC_STYLE_15) v[10] as String else v[9] as String, style),
                zoneSide = v[11] as String,
            )
        }
    }

    suspend fun saveLayout(style: String, items: List<CcLayoutItem>) {
        val key = if (style == CC_STYLE_15) AppPreferences.CC_LAYOUT_15 else AppPreferences.CC_LAYOUT_17
        AppPreferences.set(key, CcTiles.serialize(items))
    }
}
