// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.SpectraScaffold

@Composable
fun HiddenFeaturesScreen(navController: NavController) {
    val context = LocalContext.current
    data class HiddenFeature(val icon: ImageVector, val title: String, val subtitle: String, val apply: (Boolean) -> Unit)
    val features = listOf(
        HiddenFeature(Icons.Rounded.DarkMode, "Force Dark Mode", "Force dark mode on all apps") { on ->
            try { Settings.Global.putInt(context.contentResolver, "ui_night_mode", if (on) 2 else 1) } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("HiddenFeaturesScreen", "Handled Exception", e) }
        },
        HiddenFeature(Icons.Rounded.TouchApp, "High Touch Sensitivity", "Enable for screen protectors") { on ->
            try { Settings.System.putInt(context.contentResolver, "touch_sensitivity", if (on) 1 else 0) } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("HiddenFeaturesScreen", "Handled Exception", e) }
        },
        HiddenFeature(Icons.Rounded.TouchApp, "Show Tap Circles", "Visual circles on touch") { on ->
            try { Settings.System.putInt(context.contentResolver, "show_touches", if (on) 1 else 0) } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("HiddenFeaturesScreen", "Handled Exception", e) }
        },
        HiddenFeature(Icons.Rounded.TouchApp, "Show Pointer Location", "Touch coordinate overlay") { on ->
            try { Settings.System.putInt(context.contentResolver, "pointer_location", if (on) 1 else 0) } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("HiddenFeaturesScreen", "Handled Exception", e) }
        },
        HiddenFeature(Icons.Rounded.VolumeOff, "Disable Screenshot Sound", "Silent screenshots") { on ->
            try { Settings.Global.putInt(context.contentResolver, "screenshot_shutter_sound", if (on) 0 else 1) } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("HiddenFeaturesScreen", "Handled Exception", e) }
        },
        HiddenFeature(Icons.Rounded.Refresh, "Force 60Hz (Battery Save)", "Lock refresh rate to 60Hz") { on ->
            try { Settings.System.putFloat(context.contentResolver, "min_refresh_rate", if (on) 60f else 0f) } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("HiddenFeaturesScreen", "Handled Exception", e) }
        },
        HiddenFeature(Icons.Rounded.BatterySaver, "Aggressive Doze", "More aggressive battery saving") { on ->
            try { Runtime.getRuntime().exec(arrayOf("sh", "-c", "settings put global device_idle_constants ${if (on) "light_after_inactive_to=15000,inactive_to=30000" else ""}")) } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("HiddenFeaturesScreen", "Handled Exception", e) }
        },
        HiddenFeature(Icons.Rounded.BluetoothDisabled, "Disable Bluetooth Scanning", "Stop background BT scanning") { on ->
            try { Settings.Global.putInt(context.contentResolver, "ble_scan_always_enabled", if (on) 0 else 1) } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("HiddenFeaturesScreen", "Handled Exception", e) }
        },
    )
    val states = remember { mutableStateListOf(*Array(features.size) { false }) }

    SpectraScaffold(
        title = "Hidden Android Features",
        subtitle = "System & developer flags",
        pageKey = "hidden_features",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Build,
                    title = "Advanced Settings",
                    subtitle = "Some settings require WRITE_SETTINGS or ADB. Changes may be overridden by system.",
                    isError = false,
                )
            }

            item(key = "settings") {
                PetalSettingsSection(title = "Hidden Settings") {
                    PetalRowGroup {
                        features.forEachIndexed { i, feature ->
                            toggle(
                                icon = feature.icon,
                                title = feature.title,
                                subtitle = feature.subtitle,
                                checked = states[i],
                                onCheckedChange = { isOn ->
                                    states[i] = isOn
                                    feature.apply(isOn)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
