// SPDX-License-Identifier: GPL-3.0-or-later
package com.aistra.hail.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.m3e.AppFont
import app.spectra.tweaker.ui.m3e.ColorStyle
import app.spectra.tweaker.ui.m3e.GSFlexPreset
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme

/**
 * Theme for the legacy Hail entry points (ApiActivity dialogs/sheets).
 *
 * This is now a thin wrapper over [SpectraExpressiveTheme] so every surface in the app —
 * including automation dialogs launched from outside Spectra — shares one Material 3
 * Expressive theme (colour style, fonts, shapes, dynamic colour, AMOLED). It reads the same
 * DataStore preferences as MainActivity instead of duplicating colour schemes.
 */
@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()

    val themeMode by AppPreferences.get(AppPreferences.DARK_THEME, 0).collectAsState(0)
    val dynamicColor by AppPreferences.get(AppPreferences.DYNAMIC_COLOR, true).collectAsState(true)
    val amoled by AppPreferences.get(AppPreferences.AMOLED_ENABLED, false).collectAsState(false)
    val customPrimary by AppPreferences.get(AppPreferences.CUSTOM_PRIMARY_COLOR, "").collectAsState("")
    val appFontName by AppPreferences.get(AppPreferences.APP_FONT, AppFont.SPECTRA.name)
        .collectAsState(AppFont.SPECTRA.name)
    val fontPresetName by AppPreferences.get(AppPreferences.FONT_PRESET, GSFlexPreset.SIGNATURE.name)
        .collectAsState(GSFlexPreset.SIGNATURE.name)
    val colorStyleName by AppPreferences.get(AppPreferences.COLOR_STYLE, ColorStyle.EXPRESSIVE.name)
        .collectAsState(ColorStyle.EXPRESSIVE.name)
    val shapesEnabled by AppPreferences.get(AppPreferences.EXPRESSIVE_SHAPES_ENABLED, true).collectAsState(true)
    val expressiveHeaderEnabled by AppPreferences.get(AppPreferences.EXPRESSIVE_HEADER_ENABLED, true).collectAsState(true)

    val isDark = when (themeMode) {
        1, 4 -> false
        2, 3 -> true
        else -> systemDark
    }

    SpectraExpressiveTheme(
        darkTheme = isDark,
        dynamicColor = dynamicColor,
        useAmoled = amoled || themeMode == 3,
        customPrimaryHex = customPrimary,
        appFont = AppFont.fromName(appFontName),
        fontPreset = GSFlexPreset.fromName(fontPresetName),
        colorStyle = ColorStyle.fromName(colorStyleName),
        expressiveShapesEnabled = shapesEnabled,
        expressiveHeaderEnabled = expressiveHeaderEnabled,
        content = content,
    )
}
