// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.BatteryManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.pixelgrid.PixelGridService
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private data class DensityOption(val label: String, val mode: Int, val description: String)
private val DENSITY_OPTIONS = listOf(
    DensityOption("Subtle (~11%)", 3, "1 black subpixel per 3x3 block. Virtually invisible."),
    DensityOption("Balanced (25%)", 2, "1 black subpixel per 2x2 block. Recommended daily driver."),
    DensityOption("Extreme (50%)", 4, "Checkerboard grid. Maximum battery reduction for critical battery."),
)

@Composable
fun PixelGridSaverScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermission by remember { mutableStateOf(PixelGridService.hasOverlayPermission(context)) }
    var isEnabled by remember { mutableStateOf(false) }
    var gridMode by remember { mutableIntStateOf(2) }
    var autoBattery by remember { mutableStateOf(false) }
    var batteryThreshold by remember { mutableFloatStateOf(20f) }
    var currentBatteryPct by remember { mutableIntStateOf(-1) }

    // Check overlay permission on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = PixelGridService.hasOverlayPermission(context)
                val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
                currentBatteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        currentBatteryPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        isEnabled = AppPreferences.get(AppPreferences.PIXEL_GRID_ENABLED, false).first()
        gridMode = AppPreferences.get(AppPreferences.PIXEL_GRID_MODE, 2).first()
        autoBattery = AppPreferences.get(AppPreferences.PIXEL_GRID_AUTO_BATTERY, false).first()
        batteryThreshold = AppPreferences.get(AppPreferences.PIXEL_GRID_BATTERY_THRESHOLD, 20).first().toFloat()
    }

    SpectraScaffold(
        title = "OLED Pixel Saver",
        subtitle = "Hardware-level subpixel black grid",
        pageKey = "pixel_grid_saver",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // ── Status hero ───────────────────────────────────────────────────
            item(key = "hero") {
                val savingDesc = when (gridMode) {
                    3 -> "~11% subpixel shutoff"
                    4 -> "50% subpixel shutoff"
                    else -> "25% subpixel shutoff"
                }
                PetalStatusHeroCard(
                    title = if (isEnabled) "Pixel Grid Active" else "OLED Grid Inactive",
                    subtitle = if (isEnabled)
                        "$savingDesc · Battery: ${if (currentBatteryPct >= 0) "$currentBatteryPct%" else "Ready"}"
                    else
                        "Turns completely off physical subpixels on OLED screens",
                    statusText = if (isEnabled) "Active" else "Standby",
                    icon = Icons.Rounded.GridView,
                    statusActive = isEnabled,
                )
            }

            // ── Overlay Permission Warning ────────────────────────────────────
            if (!hasPermission) {
                item(key = "perm_warning") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Shield,
                        title = "Overlay Permission Required",
                        subtitle = "Spectra needs 'Display over other apps' to project the repeating 1px black subpixel mesh.",
                        isError = true,
                    )
                }

                item(key = "grant_perm") {
                    PetalSettingsSection(title = "Permission Setup") {
                        PetalRowGroup {
                            action(
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                title = "Grant Overlay Permission",
                                subtitle = "Open system settings to allow drawing over apps",
                                actionLabel = "Grant",
                                onClick = {
                                    runCatching {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // ── Master Switch ─────────────────────────────────────────────────
            item(key = "master_toggle") {
                PetalSettingsSection(title = "Display Mesh") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.PowerSettingsNew,
                            title = "Enable Pixel Grid",
                            subtitle = if (isEnabled) "Active across system and all apps" else "Tap to activate black subpixel grid",
                            checked = isEnabled,
                            enabled = hasPermission,
                            onCheckedChange = { checked ->
                                isEnabled = checked
                                scope.launch {
                                    AppPreferences.set(AppPreferences.PIXEL_GRID_ENABLED, checked)
                                    if (checked) {
                                        PixelGridService.start(context)
                                    } else {
                                        PixelGridService.stop(context)
                                    }
                                }
                            }
                        )
                    }
                }
            }

            // ── Density Mode Chips ────────────────────────────────────────────
            item(key = "density_section") {
                PetalSettingsSection(title = "Subpixel Density") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(DENSITY_OPTIONS.size) { index ->
                            val opt = DENSITY_OPTIONS[index]
                            PetalFilterChip(
                                selected = gridMode == opt.mode,
                                enabled = hasPermission,
                                onClick = {
                                    gridMode = opt.mode
                                    scope.launch {
                                        AppPreferences.set(AppPreferences.PIXEL_GRID_MODE, opt.mode)
                                        if (isEnabled) {
                                            PixelGridService.update(context)
                                        }
                                    }
                                },
                                label = { Text(opt.label, style = PetalText.chip) },
                            )
                        }
                    }
                }
            }

            // ── Active Mode Explanation ───────────────────────────────────────
            item(key = "density_explanation") {
                val currentDesc = DENSITY_OPTIONS.find { it.mode == gridMode }?.description
                    ?: "Standard subpixel reduction."
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Selected Profile",
                    subtitle = currentDesc,
                    isError = false,
                )
            }

            // ── Auto-Enable on Low Battery ─────────────────────────────────────
            item(key = "battery_automation") {
                PetalSettingsSection(title = "Battery Automation") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "Auto-Enable on Low Battery",
                            subtitle = "Automatically project grid when unplugged and battery is low",
                            checked = autoBattery,
                            enabled = hasPermission,
                            onCheckedChange = { checked ->
                                autoBattery = checked
                                scope.launch {
                                    AppPreferences.set(AppPreferences.PIXEL_GRID_AUTO_BATTERY, checked)
                                    if (checked) {
                                        PixelGridService.start(context)
                                    } else if (!isEnabled) {
                                        PixelGridService.stop(context)
                                    }
                                }
                            }
                        )
                        slider(
                            icon = Icons.Rounded.BatteryAlert,
                            title = "Trigger Battery Level",
                            valueLabel = "${batteryThreshold.toInt()}%",
                            value = batteryThreshold,
                            onValueChange = { batteryThreshold = it },
                            valueRange = 5f..50f,
                            steps = 9,
                            enabled = hasPermission && autoBattery,
                            onValueChangeFinished = {
                                scope.launch {
                                    AppPreferences.set(AppPreferences.PIXEL_GRID_BATTERY_THRESHOLD, batteryThreshold.toInt())
                                }
                            }
                        )
                    }
                }
            }

            // ── Explanatory Details ───────────────────────────────────────────
            item(key = "how_it_works") {
                PetalInfoCard(
                    icon = Icons.Rounded.Check,
                    title = "How OLED Power Saving Works",
                    subtitle = "Unlike LCD panels which use a uniform backlight, AMOLED and OLED displays illuminate every subpixel individually. True black (#000000) pixels are completely unpowered. By blanking 11% to 50% of screen pixels in an un-interpolated repeating mesh, battery drain drops proportionally without degrading touch responsiveness.",
                    isError = false,
                )
            }
        }
    }
}
