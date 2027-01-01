// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.navigation.Screen
import kotlinx.coroutines.launch
import androidx.datastore.preferences.core.Preferences
import app.spectra.tweaker.utils.Sfx
import app.spectra.tweaker.utils.SpectraSounds
import app.spectra.tweaker.utils.LiveActionManager

@Composable
fun CouiSettingsScreen(navController: NavController) = CouiPageTheme {
    val scope = rememberCoroutineScope()
    val themeMode by remember { AppPreferences.get(AppPreferences.DARK_THEME, 0) }.collectAsState(0)
    val dynamic by remember { AppPreferences.get(AppPreferences.DYNAMIC_COLOR, true) }.collectAsState(true)
    val snow = couiSnowEnabled()

    CouiScreen(
        title = "Settings",
        snow = snow,
        bottomBar = { CouiNavBar(navController, Screen.Settings.route) },
    ) {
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
        item { CouiSoundSettings() }
        item { CouiPermissionSettings() }
        item {
            CouiSection("System") {
                if (LiveActionManager.isSupported()) {
                    PrefToggle(AppPreferences.LIVE_ACTIONS_ENABLED, true, "Live Actions", CouiIcons.Info,
                        "Status bar Live Updates instead of normal notifications")
                }
                PrefToggle(AppPreferences.SCREENSHOT_BLOCK_ENABLED, false, "Block screenshots", CouiIcons.Lock)
                PrefToggle(AppPreferences.ALLOW_EXTERNAL_AUTOMATION, false, "Allow external automation", CouiIcons.Lock,
                    "Let Tasker and other apps trigger freeze and lock")
            }
        }
        item { CouiBackupSettings() }
        item {
            CouiSection("More") {
                CouiNavRow("Back to Material 3", CouiIcons.Settings, "All other settings are there for now") {
                    scope.launch { AppPreferences.set(AppPreferences.UI_STYLE, "M3E") }
                }
            }
        }
    }
}

@Composable
private fun PrefToggle(
    key: Preferences.Key<Boolean>,
    default: Boolean,
    title: String,
    icon: ImageVector,
    summary: String? = null,
    onEnabled: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val checked by remember(key) { AppPreferences.get(key, default) }.collectAsState(default)
    CouiToggleRow(title, checked, { on ->
        scope.launch { AppPreferences.set(key, on) }
        if (on) onEnabled()
    }, icon, summary)
}

@Composable
private fun CouiSoundSettings() {
    val scope = rememberCoroutineScope()
    val enabled by remember { AppPreferences.get(AppPreferences.SFX_ENABLED, true) }.collectAsState(true)
    val volume by remember { AppPreferences.get(AppPreferences.SFX_VOLUME, 0.7f) }.collectAsState(0.7f)
    val preview = { sfx: Sfx -> SpectraSounds.preview(sfx, volume) }
    CouiSection("Sound effects") {
        PrefToggle(AppPreferences.SFX_ENABLED, true, "Sound effects", CouiIcons.Volume) { preview(Sfx.TOGGLE_ON) }
        if (enabled) {
            CouiSliderRow("Volume", volume, { v -> scope.launch { AppPreferences.set(AppPreferences.SFX_VOLUME, v) } }, CouiIcons.Volume)
            PrefToggle(AppPreferences.SFX_TAPS, true, "Tap sounds", CouiIcons.Music) { preview(Sfx.CLICK) }
            PrefToggle(AppPreferences.SFX_TOGGLES, true, "Switch and slider sounds", CouiIcons.Music) { preview(Sfx.TOGGLE_ON) }
            PrefToggle(AppPreferences.SFX_NAV, true, "Navigation sounds", CouiIcons.Music) { preview(Sfx.NAV) }
            PrefToggle(AppPreferences.SFX_STATUS, true, "Status sounds", CouiIcons.Music)
        }
    }
}
