// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.features.appfreezer.AppFreezerHelper
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.ui.m3e.statusColors
import java.io.File

@Composable
fun BatteryHealthScreen(navController: NavController) {
    val context = LocalContext.current
    val batteryIntent = remember {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0) level * 100 / scale else 0
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    val temp = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
    val voltage = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val techStr = batteryIntent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Unknown"
    val health = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        ?: BatteryManager.BATTERY_HEALTH_UNKNOWN

    val healthStr = when (health) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheating"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
        BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
        else -> "Unknown"
    }
    val statusStr = when (status) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
        BatteryManager.BATTERY_STATUS_FULL -> "Full"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
        else -> "Unknown"
    }
    val plugStr = when (plugged) {
        BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
        BatteryManager.BATTERY_PLUGGED_USB -> "USB"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
        else -> "Unplugged"
    }

    var capacityInfo by remember { mutableStateOf<String?>(null) }
    var shizukuRows by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var shizukuReady by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            val chargeCounter = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            if (chargeCounter > 0) {
                capacityInfo = "${chargeCounter / 1000} mAh remaining"
            }
        } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("BatteryHealthScreen", "Handled Exception", e) }

        var dataLoaded = false

        try {
            val psDir = File("/sys/class/power_supply")
            val battDir = psDir.listFiles()?.firstOrNull {
                it.name.lowercase().contains("battery") || it.name.lowercase() == "bms"
            }
            if (battDir != null && battDir.exists()) {
                val rows = mutableListOf<Pair<String, String>>()
                val interestingFiles = listOf(
                    "capacity" to "Capacity (%)",
                    "charge_full" to "Full Charge (µAh)",
                    "charge_full_design" to "Design Capacity (µAh)",
                    "charge_now" to "Charge Now (µAh)",
                    "cycle_count" to "Cycle Count",
                    "health" to "Health",
                    "present" to "Present",
                    "status" to "Status",
                    "technology" to "Technology",
                    "temp" to "Temperature (×10 °C)",
                    "voltage_now" to "Voltage Now (µV)",
                    "current_now" to "Current Now (µA)",
                )
                interestingFiles.forEach { (filename, label) ->
                    try {
                        val f = File(battDir, filename)
                        if (f.exists() && f.canRead()) {
                            val v = f.readText().trim()
                            if (v.isNotEmpty()) rows.add(label to v)
                        }
                    } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("BatteryHealthScreen", "Handled Exception", e) }
                }
                if (rows.isNotEmpty()) {
                    shizukuRows = rows
                    shizukuReady = true
                    dataLoaded = true
                }
            }
        } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("BatteryHealthScreen", "Handled Exception", e) }

        if (!dataLoaded) {
            try {
                val proc = Runtime.getRuntime().exec(arrayOf("sh", "-c", "dumpsys battery"))
                val rawOutput = proc.inputStream.bufferedReader().readText()
                proc.waitFor()
                val parsed = rawOutput.lines()
                    .mapNotNull { line ->
                        val trimmed = line.trim()
                        val colonIdx = trimmed.indexOf(':')
                        if (colonIdx > 0) {
                            val key = trimmed.substring(0, colonIdx).trim().replaceFirstChar { it.uppercase() }
                            val value = trimmed.substring(colonIdx + 1).trim()
                            if (key.isNotEmpty() && value.isNotEmpty()) key to value else null
                        } else null
                    }
                    .distinctBy { it.first }
                    .take(14)
                if (parsed.isNotEmpty()) {
                    shizukuRows = parsed
                    shizukuReady = true
                    dataLoaded = true
                }
            } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("BatteryHealthScreen", "Handled Exception", e) }
        }

        if (!dataLoaded) {
            try {
                shizukuReady = AppFreezerHelper.isShizukuReady()
                if (shizukuReady) {
                    val proc = Runtime.getRuntime().exec(arrayOf("sh", "-c", "dumpsys battery"))
                    val rawOutput = proc.inputStream.bufferedReader().readText()
                    proc.waitFor()
                    val parsed = rawOutput.lines()
                        .mapNotNull { line ->
                            val trimmed = line.trim()
                            val colonIdx = trimmed.indexOf(':')
                            if (colonIdx > 0) {
                                val key = trimmed.substring(0, colonIdx).trim().replaceFirstChar { it.uppercase() }
                                val value = trimmed.substring(colonIdx + 1).trim()
                                if (key.isNotEmpty() && value.isNotEmpty()) key to value else null
                            } else null
                        }
                        .distinctBy { it.first }
                        .take(14)
                    if (parsed.isNotEmpty()) shizukuRows = parsed
                }
            } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("BatteryHealthScreen", "Handled Exception", e) }
        }
    }

    val statusColors = androidx.compose.material3.MaterialTheme.colorScheme.statusColors
    val tempColor = when {
        temp > 45f -> statusColors.danger
        temp > 35f -> statusColors.warning
        else -> statusColors.success
    }

    SpectraScaffold(
        title = "Battery Health",
        subtitle = "$pct% · $statusStr",
        pageKey = "battery_health",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "$pct% — $statusStr",
                    subtitle = "Health: $healthStr · $plugStr",
                    statusText = "${temp}°C · ${voltage} mV",
                    icon = Icons.Rounded.BatteryChargingFull,
                    statusActive = pct > 15,
                )
            }

            item(key = "details") {
                PetalSettingsSection(title = "Battery Details") {
                    PetalRowGroup {
                        progress(
                            icon = Icons.Rounded.BatteryFull,
                            title = "Charge Level",
                            subtitle = statusStr,
                            progress = pct / 100f,
                            valueLabel = "$pct%",
                        )
                        stat(icon = Icons.Rounded.Info, label = "Health", value = healthStr)
                        stat(icon = Icons.Rounded.Thermostat, label = "Temperature", value = "${temp}°C", valueColor = tempColor)
                        stat(icon = Icons.Rounded.ElectricBolt, label = "Voltage", value = "$voltage mV")
                        stat(icon = Icons.Rounded.Memory, label = "Technology", value = techStr)
                        stat(icon = Icons.Rounded.Power, label = "Power Source", value = plugStr)
                        stat(icon = Icons.Rounded.Speed, label = "Charge Counter", value = capacityInfo ?: "—")
                    }
                }
            }

            item(key = "oem") {
                PetalSettingsSection(title = "OEM Battery Data") {
                    if (!shizukuReady) {
                        PetalInfoCard(
                            icon = Icons.Rounded.Info,
                            title = "OEM Data Unavailable",
                            subtitle = "OEM data is read from /sys/class/power_supply/ or dumpsys battery — some devices restrict this.",
                            isError = false,
                        )
                    } else if (shizukuRows.isNotEmpty()) {
                        PetalRowGroup {
                            shizukuRows.forEach { (key, value) ->
                                stat(icon = Icons.Rounded.BatteryFull, label = key, value = value)
                            }
                        }
                    }
                }
            }

            item(key = "tip") {
                PetalInfoCard(
                    icon = Icons.Rounded.BatteryFull,
                    title = "Keep Battery Healthy",
                    subtitle = "Stay between 20–80% charge, avoid overnight charging, and keep temperature below 35°C for maximum battery lifespan.",
                    isError = false,
                )
            }
        }
    }
}
