// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DoNotDisturb
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.R
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold

private data class SpectraTileEntry(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val serviceClassName: String,
)

@Composable
fun CustomQSTilesScreen(navController: NavController) {
    val context = LocalContext.current
    val pm = context.packageManager

    val tiles = remember {
        listOf(
            SpectraTileEntry(
                title = "Keep Screen On",
                subtitle = "Wake-lock tile to inhibit display sleep",
                icon = Icons.Rounded.Lightbulb,
                serviceClassName = "app.spectra.tweaker.features.keepon.KeepScreenOnTileService",
            ),
            SpectraTileEntry(
                title = "Flip to DND",
                subtitle = "Toggle face-down Do Not Disturb",
                icon = Icons.Rounded.DoNotDisturb,
                serviceClassName = "app.spectra.tweaker.features.tiles.FlipDndTileService",
            ),
            SpectraTileEntry(
                title = "Volume Boost",
                subtitle = "Toggle media gain booster",
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                serviceClassName = "app.spectra.tweaker.features.tiles.VolumeBoostTileService",
            ),
            SpectraTileEntry(
                title = "Focus Soundscapes",
                subtitle = "Start or stop offline noise & binaural beats",
                icon = Icons.Rounded.GraphicEq,
                serviceClassName = "app.spectra.tweaker.features.tiles.SoundscapesTileService",
            ),
            SpectraTileEntry(
                title = "GPU Renderer",
                subtitle = "Switch Vulkan / OpenGL in one tap (Shizuku)",
                icon = Icons.Rounded.Memory,
                serviceClassName = "app.spectra.tweaker.features.tiles.RendererTileService",
            ),
            SpectraTileEntry(
                title = "Freeze All Apps (Hail)",
                subtitle = "Freeze configured background apps",
                icon = Icons.Rounded.AcUnit,
                serviceClassName = "com.aistra.hail.services.QSTileService",
            ),
            SpectraTileEntry(
                title = "Shake Torch",
                subtitle = "Toggle shake-for-flashlight gesture",
                icon = Icons.Rounded.FlashOn,
                serviceClassName = "app.spectra.tweaker.features.tiles.ShakeTorchTileService",
            ),
            SpectraTileEntry(
                title = "Twist Camera",
                subtitle = "Toggle twist-to-launch camera gesture",
                icon = Icons.Rounded.CameraAlt,
                serviceClassName = "app.spectra.tweaker.features.tiles.TwistCameraTileService",
            ),
            SpectraTileEntry(
                title = "Universal PiP",
                subtitle = "Toggle virtual display PiP via Shizuku",
                icon = Icons.Rounded.PictureInPictureAlt,
                serviceClassName = "app.spectra.tweaker.features.tiles.UniversalPipTileService",
            ),
            SpectraTileEntry(
                title = "Mono Audio",
                subtitle = "Toggle system-wide mono audio via Shizuku",
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                serviceClassName = "app.spectra.tweaker.features.tiles.MonoAudioTileService",
            ),
            SpectraTileEntry(
                title = "Show Taps",
                subtitle = "Toggle touch feedback dots via Shizuku",
                icon = Icons.Rounded.TouchApp,
                serviceClassName = "app.spectra.tweaker.features.tiles.ShowTapsTileService",
            ),
            SpectraTileEntry(
                title = "Clean Caches",
                subtitle = "Trim app caches via Shizuku",
                icon = Icons.Rounded.CleaningServices,
                serviceClassName = "app.spectra.tweaker.features.tiles.CleanCacheTileService",
            ),
            SpectraTileEntry(
                title = "Private DNS",
                subtitle = "Toggle system DNS-over-TLS hostname",
                icon = Icons.Rounded.Dns,
                serviceClassName = "app.spectra.tweaker.features.tiles.PrivateDnsTileService",
            ),
        )
    }

    val enabledStates = remember {
        mutableStateListOf(
            *tiles.map { entry ->
                val cn = ComponentName(context.packageName, entry.serviceClassName)
                pm.getComponentEnabledSetting(cn) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }.toTypedArray()
        )
    }
    val enabledCount = enabledStates.count { it }

    fun tileIconRes(serviceClassName: String): Int = when (serviceClassName.substringAfterLast('.')) {
        "KeepScreenOnTileService" -> R.drawable.ic_tile_bulb
        "FlipDndTileService" -> R.drawable.ic_tile_dnd
        "VolumeBoostTileService" -> R.drawable.ic_tile_volume
        "SoundscapesTileService" -> R.drawable.ic_tile_soundscapes
        "RendererTileService" -> R.drawable.ic_tile_gpu
        "ShakeTorchTileService" -> R.drawable.ic_tile_torch
        "TwistCameraTileService" -> R.drawable.ic_tile_camera
        "UniversalPipTileService" -> R.drawable.ic_tile_pip
        "MonoAudioTileService" -> R.drawable.ic_tile_mono
        "ShowTapsTileService" -> R.drawable.ic_tile_touch
        "CleanCacheTileService" -> R.drawable.ic_tile_clean
        "PrivateDnsTileService" -> R.drawable.ic_tile_dns
        else -> R.drawable.ic_round_frozen
    }

    fun requestAddTile(entry: SpectraTileEntry) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val sbm = context.getSystemService(StatusBarManager::class.java)
            val cn = ComponentName(context.packageName, entry.serviceClassName)
            sbm?.requestAddTileService(
                cn,
                entry.title,
                Icon.createWithResource(context, tileIconRes(entry.serviceClassName)),
                context.mainExecutor,
            ) { resultCode ->
                val msg = when (resultCode) {
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> "${entry.title} added to Quick Settings"
                    StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> "${entry.title} is already in Quick Settings"
                    else -> "Dismissed or not added"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(
                context,
                "Swipe down twice → Edit tiles → drag ${entry.title}",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    SpectraScaffold(
        title = "Custom QS Tiles",
        subtitle = "Spectra Quick Settings controls",
        pageKey = "custom_qs_tiles",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Quick Settings Tiles",
                    subtitle = "Spectra-exclusive tiles for your notification shade",
                    statusText = "$enabledCount of ${tiles.size} active",
                    icon = Icons.Rounded.GridView,
                    statusActive = enabledCount > 0,
                    actionLabel = "QS Settings",
                    onActionClick = {
                        runCatching {
                            context.startActivity(
                                Intent("android.settings.ACTION_QS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }.onFailure {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    },
                )
            }

            item(key = "add_tiles") {
                PetalSettingsSection(title = "Add to Quick Settings") {
                    PetalRowGroup {
                        tiles.forEachIndexed { i, entry ->
                            action(
                                icon = entry.icon,
                                title = entry.title,
                                subtitle = entry.subtitle,
                                actionLabel = "Add",
                                enabled = enabledStates[i],
                                onClick = { requestAddTile(entry) },
                            )
                        }
                    }
                }
            }

            item(key = "toggle_tiles") {
                PetalSettingsSection(title = "Enable / Disable Tile Components") {
                    PetalRowGroup {
                        tiles.forEachIndexed { i, entry ->
                            toggle(
                                icon = entry.icon,
                                title = entry.title,
                                subtitle = if (enabledStates[i]) "Visible in QS editor" else "Hidden from QS editor",
                                checked = enabledStates[i],
                                onCheckedChange = { enable ->
                                    val cn = ComponentName(context.packageName, entry.serviceClassName)
                                    val newState = if (enable) {
                                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                                    } else {
                                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                                    }
                                    pm.setComponentEnabledSetting(cn, newState, PackageManager.DONT_KILL_APP)
                                    enabledStates[i] = enable
                                },
                            )
                        }
                    }
                }
            }

            item(key = "m3e_widgets") {
                val appWidgetManager = remember { AppWidgetManager.getInstance(context) }
                PetalSettingsSection(title = "M3E Home Widgets") {
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.Widgets,
                            title = "Spectra Quick Toggles (4×2)",
                            subtitle = "Dynamic Monet pills for Torch, DND & Soundscapes",
                            actionLabel = "Pin",
                            onClick = {
                                val cn = ComponentName(
                                    context.packageName,
                                    "app.spectra.tweaker.features.widgets.SpectraQuickTogglesWidgetProvider"
                                )
                                if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                    appWidgetManager.requestPinAppWidget(cn, null, null)
                                } else {
                                    Toast.makeText(context, "Add from launcher widget picker", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                        action(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "Spectra Status & Cache (4×1)",
                            subtitle = "Live battery, temperature, Shizuku status & Clean Cache",
                            actionLabel = "Pin",
                            onClick = {
                                val cn = ComponentName(
                                    context.packageName,
                                    "app.spectra.tweaker.features.widgets.SpectraStatusWidgetProvider"
                                )
                                if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                    appWidgetManager.requestPinAppWidget(cn, null, null)
                                } else {
                                    Toast.makeText(context, "Add from launcher widget picker", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                        action(
                            icon = Icons.Rounded.Dns,
                            title = "Spectra Private DNS (2×1)",
                            subtitle = "One-tap DNS-over-TLS toggle pill",
                            actionLabel = "Pin",
                            onClick = {
                                val cn = ComponentName(
                                    context.packageName,
                                    "app.spectra.tweaker.features.widgets.SpectraPrivateDnsWidgetProvider"
                                )
                                if (appWidgetManager.isRequestPinAppWidgetSupported) {
                                    appWidgetManager.requestPinAppWidget(cn, null, null)
                                } else {
                                    Toast.makeText(context, "Add from launcher widget picker", Toast.LENGTH_SHORT).show()
                                }
                            },
                        )
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "One-Tap Add (Android 13+)",
                    subtitle = "Tap Add on any tile to pin it directly to your Quick Settings panel, or toggle components off to keep your QS editor uncluttered.",
                    isError = false,
                )
            }
        }
    }
}
