// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import kotlinx.coroutines.launch

@Composable
fun CouiSettingsScreen(navController: NavController) = CouiPageTheme {
    val scope = rememberCoroutineScope()
    val themeMode by remember { AppPreferences.get(AppPreferences.DARK_THEME, 0) }.collectAsState(0)
    val dynamic by remember { AppPreferences.get(AppPreferences.DYNAMIC_COLOR, true) }.collectAsState(true)
    val snow = couiSnowEnabled()

    CouiScreen(title = "Settings", snow = snow) {
        item {
            CouiSection("Appearance") {
                // Turning a mode off returns to "follow system".
                CouiToggleRow("Light theme", themeMode == 1, { on ->
                    scope.launch { AppPreferences.set(AppPreferences.DARK_THEME, if (on) 1 else 0) }
                }, CouiIcons.Theme)
                CouiToggleRow("Dark theme", themeMode == 2 || themeMode == 3, { on ->
                    scope.launch { AppPreferences.set(AppPreferences.DARK_THEME, if (on) 2 else 0) }
                }, CouiIcons.Theme)
                CouiToggleRow("Dynamic colour", dynamic, { on ->
                    scope.launch { AppPreferences.set(AppPreferences.DYNAMIC_COLOR, on) }
                }, CouiIcons.Tune)
                CouiToggleRow("Snow", snow, { on ->
                    scope.launch { AppPreferences.set(AppPreferences.HOLIDAY_THEME, if (on) "auto" else "off") }
                }, CouiIcons.Theme)
            }
        }
        item {
            CouiSection("More") {
                CouiNavRow("Back to Material 3", CouiIcons.Settings, "All other settings are there for now") {
                    scope.launch { AppPreferences.set(AppPreferences.UI_STYLE, "M3E") }
                }
                CouiNavRow("Home", CouiIcons.Home) { navController.popBackStack() }
            }
        }
    }
}
