// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.shizuku.ShizukuManager
import com.coolappstore.spectra.shizuku.ShizukuProcessHelper
import com.coolappstore.spectra.ui.m3e.HeaderActionIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import java.io.File
import kotlin.math.sqrt

@Composable
fun DeviceInfoScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var thermalSummary by remember { mutableStateOf("Tap Scan to inspect via Shizuku") }
    var wakelockSummary by remember { mutableStateOf("Not scanned") }
    data class InfoItem(val label: String, val value: String, val icon: ImageVector)

    val items = remember {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val dm = context.resources.displayMetrics
        val battIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val battLevel = ((battIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0) * 100f /
            (battIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100)).toInt()
        listOf(
            // Device
            InfoItem("Brand", Build.BRAND.replaceFirstChar { it.uppercase() }, Icons.Rounded.PhoneAndroid),
            InfoItem("Model", Build.MODEL, Icons.Rounded.PhoneAndroid),
            InfoItem("Manufacturer", Build.MANUFACTURER.replaceFirstChar { it.uppercase() }, Icons.Rounded.Business),
            InfoItem("Device", Build.DEVICE, Icons.Rounded.Devices),
            InfoItem("Product", Build.PRODUCT, Icons.Rounded.Label),
            InfoItem("Hardware", Build.HARDWARE, Icons.Rounded.Memory),
            // Android
            InfoItem("Android Version", Build.VERSION.RELEASE, Icons.Rounded.Android),
            InfoItem("API Level", Build.VERSION.SDK_INT.toString(), Icons.Rounded.Code),
            InfoItem("Security Patch", Build.VERSION.SECURITY_PATCH, Icons.Rounded.Security),
            InfoItem("Build ID", Build.ID, Icons.Rounded.Tag),
            InfoItem("Build Type", Build.TYPE, Icons.Rounded.Build),
            InfoItem("Fingerprint", Build.FINGERPRINT.take(50), Icons.Rounded.Fingerprint),
            // CPU
            InfoItem("CPU ABI", Build.SUPPORTED_ABIS.firstOrNull() ?: "Unknown", Icons.Rounded.Memory),
            InfoItem("CPU Cores", Runtime.getRuntime().availableProcessors().toString(), Icons.Rounded.Memory),
            InfoItem(
                "Processor",
                try {
                    File("/proc/cpuinfo").readLines().firstOrNull { it.startsWith("Hardware") }?.substringAfter(":")?.trim() ?: "Unknown"
                } catch (_: Exception) {
                    "Unknown"
                },
                Icons.Rounded.Memory,
            ),
            // RAM
            InfoItem("Total RAM", "${memInfo.totalMem / 1024 / 1024} MB", Icons.Rounded.Storage),
            InfoItem("Available RAM", "${memInfo.availMem / 1024 / 1024} MB", Icons.Rounded.Storage),
            InfoItem("Low RAM Device", if (memInfo.lowMemory) "Yes" else "No", Icons.Rounded.Warning),
            // Display
            InfoItem("Resolution", "${dm.widthPixels} × ${dm.heightPixels}", Icons.Rounded.AspectRatio),
            InfoItem("Density", "${dm.densityDpi} dpi (${dm.density}x)", Icons.Rounded.BlurOn),
            InfoItem(
                "Screen Size",
                "${String.format("%.1f", sqrt((dm.widthPixels.toDouble() / dm.xdpi).let { it * it } + (dm.heightPixels.toDouble() / dm.ydpi).let { it * it }))}\"",
                Icons.Rounded.AspectRatio,
            ),
            InfoItem(
                "Refresh Rate",
                try {
                    "${context.display?.refreshRate?.toInt() ?: 60} Hz"
                } catch (_: Exception) {
                    "60 Hz"
                },
                Icons.Rounded.Speed,
            ),
            // Battery
            InfoItem("Battery Level", "$battLevel%", Icons.Rounded.BatteryFull),
            InfoItem("Battery Voltage", "${battIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0} mV", Icons.Rounded.ElectricBolt),
            InfoItem("Battery Temp", "${(battIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f}°C", Icons.Rounded.Thermostat),
            InfoItem("Battery Tech", battIntent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Unknown", Icons.Rounded.BatteryFull),
            // System
            InfoItem("Bootloader", Build.BOOTLOADER, Icons.Rounded.Settings),
            InfoItem(
                "Kernel",
                try {
                    File("/proc/version").readText().take(60)
                } catch (_: Exception) {
                    "Unknown"
                },
                Icons.Rounded.Terminal,
            ),
        )
    }

    val clipService = context.getSystemService(ClipboardManager::class.java)
    val sections = remember(items) {
        listOf(
            "Device" to items.take(6),
            "Android" to items.drop(6).take(6),
            "CPU" to items.drop(12).take(3),
            "Memory" to items.drop(15).take(3),
            "Display" to items.drop(18).take(4),
            "Battery" to items.drop(22).take(4),
            "System" to items.drop(26),
        )
    }

    SpectraScaffold(
        title = "Device Info",
        subtitle = "${Build.BRAND.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
        pageKey = "device_info",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = Icons.Rounded.ContentCopy,
                contentDescription = "Copy all",
                onClick = {
                    val text = items.joinToString("\n") { "${it.label}: ${it.value}" }
                    clipService?.setPrimaryClip(ClipData.newPlainText("Device Info", text))
                    Toast.makeText(context, "Copied!", Toast.LENGTH_SHORT).show()
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "${Build.BRAND.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
                    subtitle = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    statusText = "${Runtime.getRuntime().availableProcessors()} cores",
                    icon = Icons.Rounded.PhoneAndroid,
                    statusActive = true,
                )
            }

            sections.forEach { (title, sectionItems) ->
                item(key = "sec_$title") {
                    PetalSettingsSection(title = title) {
                        PetalRowGroup {
                            sectionItems.forEach { item ->
                                stat(icon = item.icon, label = item.label, value = item.value)
                            }
                        }
                    }
                }
            }

            item(key = "sec_shizuku_diag") {
                PetalSettingsSection(title = "Thermal & Wakelock Inspector (Shizuku)") {
                    PetalRowGroup {
                        stat(icon = Icons.Rounded.LocalFireDepartment, label = "Thermal Status", value = thermalSummary)
                        stat(icon = Icons.Rounded.BatteryFull, label = "Active WakeLocks", value = wakelockSummary)
                        action(
                            icon = Icons.Rounded.LocalFireDepartment,
                            title = "Scan Thermal & Wakelocks",
                            subtitle = if (ShizukuManager.isReady()) "Query dumpsys thermalservice & power" else "Requires Shizuku permission",
                            actionLabel = "Scan",
                            enabled = ShizukuManager.isReady(),
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val (_, thermOut) = ShizukuProcessHelper.runCommandWithOutput("dumpsys thermalservice | grep -E 'Current thermal status|mStatus' | head -n 2")
                                    val (_, wakeOut) = ShizukuProcessHelper.runCommandWithOutput("dumpsys power | grep -E 'Wake Locks: size=' | head -n 1")
                                    withContext(Dispatchers.Main) {
                                        thermalSummary = thermOut.ifBlank { "No throttling reported" }.take(60)
                                        wakelockSummary = wakeOut.ifBlank { "None active" }.take(60)
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
