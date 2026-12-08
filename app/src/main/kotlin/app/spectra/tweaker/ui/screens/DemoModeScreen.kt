// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SimCardAlert
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.systemsettings.DemoModeConfig
import app.spectra.tweaker.features.systemsettings.DemoModeController
import app.spectra.tweaker.features.systemsettings.SystemSettingsRepository
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupSliderRow
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalGroupToggleRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun DemoModeScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shellReady by ShizukuManager.readyFlow.collectAsState()
    var cfg by remember { mutableStateOf(DemoModeConfig()) }
    var active by remember { mutableStateOf(DemoModeController.active) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { cfg = DemoModeController.loadConfig() }

    fun update(next: DemoModeConfig) {
        cfg = next
        scope.launch { DemoModeController.saveConfig(next) }
    }

    fun toggleDemo(enter: Boolean) {
        busy = true
        scope.launch {
            val err = if (enter) DemoModeController.enter(context, cfg) else DemoModeController.exit()
            active = DemoModeController.active
            busy = false
            SpectraSounds.toastText(context, err ?: if (enter) "Demo mode on" else "Demo mode off", Toast.LENGTH_SHORT).show()
        }
    }

    SpectraScaffold(
        title = "Demo mode",
        subtitle = "Clean status bar for screenshots",
        pageKey = "demo_mode",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = if (active) "Demo mode is on" else "Demo mode is off",
                    subtitle = "SystemUI shows the fixed clock, battery and signal below until you turn it off. Also available as a Quick Settings tile.",
                    statusText = if (active) "On" else "Off",
                    icon = Icons.Rounded.Wallpaper,
                    statusActive = active,
                    busy = busy,
                    actionLabel = if (active) "Turn off" else "Turn on",
                    onActionClick = { toggleDemo(!active) },
                )
            }
            if (!shellReady && !SystemSettingsRepository.isRootAvailable()) item(key = "warn") {
                PetalInfoCard(
                    icon = Icons.Rounded.Warning, isError = true,
                    title = "Shell access needed",
                    subtitle = "The demo broadcast needs Shizuku, wireless ADB or root.",
                    actionLabel = "Grant", onAction = { ShizukuManager.requestPermission() },
                )
            }
            item(key = "clock") {
                PetalSettingsSection(title = "Clock & battery") {
                    PetalGroupTextFieldRow(
                        icon = Icons.Rounded.AccessTime, label = "Clock (HHMM)", value = cfg.clock,
                        onValueChange = { v -> update(cfg.copy(clock = v.filter { it.isDigit() }.take(4))) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        position = PetalGroupPosition.TOP,
                    )
                    PetalGroupSliderRow(
                        icon = Icons.Rounded.BatteryFull, title = "Battery level", valueLabel = "${cfg.batteryLevel}%",
                        value = cfg.batteryLevel.toFloat(), valueRange = 0f..100f,
                        onValueChange = { update(cfg.copy(batteryLevel = it.roundToInt())) },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalGroupToggleRow(icon = Icons.Rounded.BatteryChargingFull, title = "Charging", checked = cfg.plugged,
                        onCheckedChange = { update(cfg.copy(plugged = it)) }, position = PetalGroupPosition.MIDDLE)
                    PetalGroupToggleRow(icon = Icons.Rounded.BatterySaver, title = "Battery saver look", checked = cfg.powerSave,
                        onCheckedChange = { update(cfg.copy(powerSave = it)) }, position = PetalGroupPosition.BOTTOM)
                }
            }
            item(key = "network") {
                PetalSettingsSection(title = "Signal") {
                    PetalGroupToggleRow(icon = Icons.Rounded.Wifi, title = "Show Wi-Fi", checked = cfg.wifi,
                        onCheckedChange = { update(cfg.copy(wifi = it)) }, position = PetalGroupPosition.TOP)
                    PetalGroupSliderRow(icon = Icons.Rounded.Wifi, title = "Wi-Fi bars", valueLabel = "${cfg.wifiLevel}",
                        value = cfg.wifiLevel.toFloat(), valueRange = 0f..4f, steps = 3, enabled = cfg.wifi,
                        onValueChange = { update(cfg.copy(wifiLevel = it.roundToInt())) }, position = PetalGroupPosition.MIDDLE)
                    PetalGroupToggleRow(icon = Icons.Rounded.SignalCellularAlt, title = "Show mobile signal", checked = cfg.mobile,
                        onCheckedChange = { update(cfg.copy(mobile = it)) }, position = PetalGroupPosition.MIDDLE)
                    PetalGroupSliderRow(icon = Icons.Rounded.SignalCellularAlt, title = "Mobile bars", valueLabel = "${cfg.mobileLevel}",
                        value = cfg.mobileLevel.toFloat(), valueRange = 0f..4f, steps = 3, enabled = cfg.mobile,
                        onValueChange = { update(cfg.copy(mobileLevel = it.roundToInt())) }, position = PetalGroupPosition.MIDDLE)
                    PetalGroupContainerCard(position = PetalGroupPosition.MIDDLE) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Mobile data type", style = PetalText.rowTitle)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                items(DemoModeConfig.MOBILE_TYPES) { t ->
                                    PetalFilterChip(selected = cfg.mobileType == t, onClick = { update(cfg.copy(mobileType = t)) },
                                        label = { Text(t, style = PetalText.chip) })
                                }
                            }
                        }
                    }
                    PetalGroupToggleRow(icon = Icons.Rounded.AirplanemodeActive, title = "Airplane icon", checked = cfg.airplane,
                        onCheckedChange = { update(cfg.copy(airplane = it)) }, position = PetalGroupPosition.MIDDLE)
                    PetalGroupToggleRow(icon = Icons.Rounded.SimCardAlert, title = "No-SIM icon", checked = cfg.noSim,
                        onCheckedChange = { update(cfg.copy(noSim = it)) }, position = PetalGroupPosition.BOTTOM)
                }
            }
            item(key = "bars") {
                PetalSettingsSection(title = "Bars & icons") {
                    PetalGroupToggleRow(icon = Icons.Rounded.Notifications, title = "Show notification icons", checked = cfg.showNotifications,
                        onCheckedChange = { update(cfg.copy(showNotifications = it)) }, position = PetalGroupPosition.TOP)
                    PetalGroupToggleRow(icon = Icons.Rounded.VisibilityOff, title = "Hide other status icons",
                        subtitle = "Volume, Bluetooth, location, alarm, DND, cast, hotspot and more", checked = cfg.hideStatusIcons,
                        onCheckedChange = { update(cfg.copy(hideStatusIcons = it)) }, position = PetalGroupPosition.MIDDLE)
                    PetalGroupContainerCard(position = PetalGroupPosition.BOTTOM) {
                        Column(Modifier.padding(16.dp)) {
                            Text("Bar style", style = PetalText.rowTitle)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                                items(DemoModeConfig.BAR_MODES) { m ->
                                    PetalFilterChip(selected = cfg.barMode == m, onClick = { update(cfg.copy(barMode = m)) },
                                        label = { Text(m, style = PetalText.chip) })
                                }
                            }
                        }
                    }
                }
            }
            item(key = "actions") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 16.dp)) {
                    PetalButton(enabled = !busy, onClick = { toggleDemo(true) }) { Text(if (active) "Re-apply" else "Turn on") }
                    PetalTonalButton(enabled = !busy && active, onClick = { toggleDemo(false) }) { Text("Turn off") }
                }
            }
        }
    }
}
