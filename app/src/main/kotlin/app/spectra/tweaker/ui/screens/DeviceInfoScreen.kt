// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlin.math.hypot
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeviceInfoScreen(navController: NavController) {
    val context = LocalContext.current
    val dm = context.resources.displayMetrics
    val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    @Suppress("DEPRECATION")
    val display = wm.defaultDisplay
    @Suppress("DEPRECATION")
    val refreshRate = display?.refreshRate?.roundToInt() ?: 60
    val widthInches = dm.widthPixels / dm.xdpi
    val heightInches = dm.heightPixels / dm.ydpi
    val screenInches = ((hypot(widthInches.toDouble(), heightInches.toDouble())) * 100.0).roundToInt() / 100.0

    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memInfo = remember { ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) } }
    val totalRamGb = ((memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)) * 10.0).roundToInt() / 10.0
    val availRamGb = ((memInfo.availMem / (1024.0 * 1024.0 * 1024.0)) * 10.0).roundToInt() / 10.0

    val batteryIntent = remember {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }
    val batteryLevel = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val batteryTemp = (batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0

    SpectraScaffold(
        title = "Device Info",
        pageKey = "device_info",
        subtitle = "${Build.MANUFACTURER} ${Build.MODEL}",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "device") {
                RvMonitorCard(
                    icon = Icons.Rounded.PhoneAndroid,
                    watermarkIcon = Icons.Rounded.PhoneAndroid,
                    title = "Device",
                    headline = Build.MODEL,
                    subtitle = "by ${Build.MANUFACTURER}",
                    chips = listOf(Build.DEVICE, Build.BOARD),
                )
            }
            item(key = "os") {
                RvMonitorCard(
                    icon = Icons.Rounded.Android,
                    watermarkIcon = Icons.Rounded.Android,
                    title = "Operating System",
                    headline = "Android ${Build.VERSION.RELEASE}",
                    subtitle = Build.VERSION.CODENAME.takeIf { it != "REL" } ?: Build.DISPLAY,
                    chips = buildList {
                        add("API ${Build.VERSION.SDK_INT}")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            add("Patch: ${Build.VERSION.SECURITY_PATCH}")
                        }
                    },
                )
            }
            item(key = "display") {
                RvMonitorCard(
                    icon = Icons.Rounded.Smartphone,
                    watermarkIcon = Icons.Rounded.Smartphone,
                    title = "Display",
                    headline = "${dm.widthPixels}x${dm.heightPixels}",
                    subtitle = "$screenInches\" Screen Size",
                    chips = listOf("${refreshRate}Hz", "${dm.densityDpi} dpi"),
                )
            }
            item(key = "soc_ram") {
                RvMonitorCard(
                    icon = Icons.Rounded.Memory,
                    watermarkIcon = Icons.Rounded.Memory,
                    title = "SoC & Memory",
                    headline = "$totalRamGb GB RAM",
                    subtitle = "$availRamGb GB available",
                    chips = listOf(Build.HARDWARE, Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"),
                )
            }
            item(key = "battery") {
                RvMonitorCard(
                    icon = Icons.Rounded.BatteryChargingFull,
                    watermarkIcon = Icons.Rounded.BatteryChargingFull,
                    title = "Battery",
                    headline = if (batteryLevel >= 0) "$batteryLevel%" else "Unknown",
                    subtitle = "Temperature: $batteryTemp°C",
                    chips = listOf("Li-ion"),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RvMonitorCard(
    icon: ImageVector,
    watermarkIcon: ImageVector,
    title: String,
    headline: String,
    subtitle: String,
    chips: List<String>,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = scheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Icon(
                imageVector = watermarkIcon,
                contentDescription = null,
                tint = scheme.primary.copy(alpha = 0.14f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(120.dp)
                    .offset(x = 12.dp, y = 18.dp),
            )
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(scheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = scheme.onPrimaryContainer,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.primary,
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = headline,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = PetalText.rowSubtitle,
                    color = scheme.onSurfaceVariant,
                )
                if (chips.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        chips.forEachIndexed { idx, label ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (idx % 2 == 0) scheme.primaryContainer else scheme.tertiaryContainer,
                            ) {
                                Text(
                                    text = label,
                                    style = PetalText.caption.copy(fontWeight = FontWeight.Medium),
                                    color = if (idx % 2 == 0) scheme.onPrimaryContainer else scheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
