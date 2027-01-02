// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.CircularWavyProgressIndicator
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.statusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun BatteryHealthScreen(navController: NavController) {
    val context = LocalContext.current
    val batteryIntent = remember {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }

    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val pct = if (level >= 0 && scale > 0) level * 100 / scale else 0
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    val temp = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
    val rawVoltage = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val voltage = if (rawVoltage in 1..20) rawVoltage * 1000 else rawVoltage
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
    var maxCapacityPct by remember { mutableFloatStateOf(-1f) }
    var fullChargeMah by remember { mutableIntStateOf(-1) }
    var designCapacityMah by remember { mutableIntStateOf(-1) }
    var cycleCount by remember { mutableIntStateOf(-1) }
    var firstUsageDate by remember { mutableStateOf<String?>(null) }
    var mfgDate by remember { mutableStateOf<String?>(null) }
    var liveCurrentMa by remember { mutableIntStateOf(0) }
    var liveWatts by remember { mutableDoubleStateOf(0.0) }
    var peakWatts by remember { mutableDoubleStateOf(0.0) }
    var shizukuRows by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var shizukuReady by remember { mutableStateOf(ShizukuManager.isReady()) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
            while (isActive) {
                val rawUa = runCatching { bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) }.getOrDefault(0)
                val ma = if (kotlin.math.abs(rawUa) > 10_000) rawUa / 1000 else rawUa
                val vVolts = (voltage.takeIf { it > 0 } ?: 3850) / 1000.0
                val watts = kotlin.math.abs(ma / 1000.0 * vVolts)
                withContext(Dispatchers.Main) {
                    liveCurrentMa = ma
                    liveWatts = watts
                    if (watts > peakWatts) peakWatts = watts
                }
                delay(2000L)
            }
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            try {
                val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
                val chargeCounter = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
                if (chargeCounter > 0) {
                    capacityInfo = "${chargeCounter / 1000} mAh remaining"
                }
            } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("BatteryHealthScreen", "Handled Exception", e) }

            val intentCycles = batteryIntent?.getIntExtra("android.os.extra.CYCLE_COUNT", -1) ?: -1
            if (intentCycles >= 0) cycleCount = intentCycles

            fun toMah(raw: Long): Int = if (raw > 100_000L) (raw / 1000L).toInt() else raw.toInt()

            fun readSysfsNode(node: String): String? {
                val direct = runCatching {
                    val f = File("/sys/class/power_supply/battery/$node")
                    if (f.exists() && f.canRead()) f.readText().trim() else null
                }.getOrNull()
                if (!direct.isNullOrBlank()) return direct
                if (ShizukuManager.isReady()) {
                    val (ok, out) = ShizukuProcessHelper.runCommandWithOutput("cat /sys/class/power_supply/battery/$node 2>/dev/null")
                    if (ok && out.isNotBlank()) return out.trim()
                }
                return null
            }

            shizukuReady = ShizukuManager.isReady()

            val fullRaw = readSysfsNode("charge_full")?.toLongOrNull()
            val designRaw = readSysfsNode("charge_full_design")?.toLongOrNull()
            val cyclesRaw = readSysfsNode("cycle_count")?.toIntOrNull()
            val firstUse = readSysfsNode("first_usage_date")
            val mfg = readSysfsNode("manufacturing_date")

            if (fullRaw != null && fullRaw > 0) fullChargeMah = toMah(fullRaw)
            if (designRaw != null && designRaw > 0) designCapacityMah = toMah(designRaw)
            if (cyclesRaw != null && cyclesRaw >= 0) cycleCount = cyclesRaw
            if (!firstUse.isNullOrBlank()) firstUsageDate = firstUse
            if (!mfg.isNullOrBlank()) mfgDate = mfg

            if (fullChargeMah > 0 && designCapacityMah > 0) {
                maxCapacityPct = ((fullChargeMah.toFloat() / designCapacityMah.toFloat()) * 100f).coerceIn(1f, 110f)
            }

            val dumpsysOut = if (ShizukuManager.isReady()) {
                ShizukuProcessHelper.runCommandWithOutput("dumpsys battery").second
            } else {
                runCatching {
                    val proc = Runtime.getRuntime().exec(arrayOf("sh", "-c", "dumpsys battery"))
                    proc.inputStream.bufferedReader().readText().also { proc.waitFor() }
                }.getOrDefault("")
            }

            if (dumpsysOut.isNotBlank()) {
                val parsed = dumpsysOut.lines()
                    .mapNotNull { line ->
                        val trimmed = line.trim()
                        val colonIdx = trimmed.indexOf(':')
                        if (colonIdx > 0) {
                            val key = trimmed.substring(0, colonIdx).trim()
                            val value = trimmed.substring(colonIdx + 1).trim()
                            if (key.isNotEmpty() && value.isNotEmpty()) key to value else null
                        } else null
                    }
                parsed.forEach { (k, v) ->
                    when {
                        k.equals("mSavedBatteryAsoc", true) -> {
                            v.toFloatOrNull()?.let { if (it > 0f) maxCapacityPct = it }
                        }
                        k.equals("mSavedBatteryUsage", true) -> {
                            v.toIntOrNull()?.let { if (it >= 0 && cycleCount < 0) cycleCount = it }
                        }
                    }
                }
                shizukuRows = parsed
                    .map { it.first.replaceFirstChar { c -> c.uppercase() } to it.second }
                    .distinctBy { it.first }
                    .take(14)
            }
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
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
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

            item(key = "charge_ring") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularWavyProgressIndicator(progress = { pct / 100f }, modifier = Modifier.size(160.dp))
                    Text("$pct%", style = MaterialTheme.typography.headlineLarge)
                }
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
                        stat(icon = Icons.Rounded.Speed, label = "Live Current", value = "$liveCurrentMa mA")
                        stat(
                            icon = Icons.Rounded.ElectricBolt,
                            label = "Live Power",
                            subtitle = "Peak ${"%.1f".format(peakWatts)} W",
                            value = "${"%.1f".format(liveWatts)} W",
                        )
                        stat(icon = Icons.Rounded.Memory, label = "Technology", value = techStr)
                        stat(icon = Icons.Rounded.Power, label = "Power Source", value = plugStr)
                        stat(icon = Icons.Rounded.Speed, label = "Charge Counter", value = capacityInfo ?: "—")
                    }
                }
            }

            item(key = "max_cap") {
                PetalSettingsSection(title = "Maximum Capacity (Shizuku)") {
                    if (maxCapacityPct > 0f || fullChargeMah > 0 || cycleCount >= 0) {
                        PetalRowGroup {
                            if (maxCapacityPct > 0f) {
                                progress(
                                    icon = Icons.Rounded.BatteryChargingFull,
                                    title = "Maximum Capacity",
                                    subtitle = if (fullChargeMah > 0 && designCapacityMah > 0) {
                                        "$fullChargeMah mAh / $designCapacityMah mAh"
                                    } else {
                                        "Estimated battery health vs design"
                                    },
                                    progress = (maxCapacityPct / 100f).coerceIn(0f, 1f),
                                    valueLabel = "${"%.1f".format(maxCapacityPct)}%",
                                )
                            }
                            if (designCapacityMah > 0) {
                                stat(icon = Icons.Rounded.BatteryFull, label = "Design Capacity", value = "$designCapacityMah mAh")
                            }
                            if (fullChargeMah > 0) {
                                stat(icon = Icons.Rounded.BatteryFull, label = "Current Full Charge", value = "$fullChargeMah mAh")
                            }
                            if (cycleCount >= 0) {
                                stat(icon = Icons.Rounded.Speed, label = "Cycle Count", value = "$cycleCount cycles")
                            }
                            firstUsageDate?.let {
                                stat(icon = Icons.Rounded.Info, label = "First Usage Date", value = it)
                            }
                            mfgDate?.let {
                                stat(icon = Icons.Rounded.Info, label = "Manufacturing Date", value = it)
                            }
                        }
                    } else {
                        PetalInfoCard(
                            icon = Icons.Rounded.Info,
                            title = if (shizukuReady) "Kernel Nodes Restricted" else "Shizuku Recommended",
                            subtitle = if (shizukuReady) {
                                "This kernel does not expose charge_full / charge_full_design."
                            } else {
                                "Grant Shizuku permission to read kernel charge_full, design capacity, and cycle count."
                            },
                            isError = false,
                        )
                    }
                }
            }

            item(key = "oem") {
                PetalSettingsSection(title = "OEM Battery Data") {
                    if (shizukuRows.isEmpty()) {
                        PetalInfoCard(
                            icon = Icons.Rounded.Info,
                            title = "OEM Data Unavailable",
                            subtitle = "Grant Shizuku to read full dumpsys battery diagnostics.",
                            isError = false,
                        )
                    } else {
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
