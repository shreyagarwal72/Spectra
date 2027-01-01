// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.spectra.tweaker.data.AppPreferences

/** Wraps a COUI page in its theme, following the saved appearance settings. */
@Composable
fun CouiPageTheme(content: @Composable () -> Unit) {
    val themeMode by remember { AppPreferences.get(AppPreferences.DARK_THEME, 0) }.collectAsState(0)
    val dynamic by remember { AppPreferences.get(AppPreferences.DYNAMIC_COLOR, true) }.collectAsState(true)
    val dark = when (themeMode) {
        1, 4 -> false
        2, 3 -> true
        else -> isSystemInDarkTheme()
    }
    CouiSpectraTheme(darkTheme = dark, dynamicColor = dynamic, content = content)
}

@Composable
fun couiSnowEnabled(): Boolean {
    val mode by remember { AppPreferences.get(AppPreferences.HOLIDAY_THEME, "auto") }.collectAsState("off")
    return mode != "off"
}
