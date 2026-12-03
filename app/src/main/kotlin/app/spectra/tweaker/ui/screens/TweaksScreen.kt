// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.ui.m3e.PetalGroupStatRow
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.navigation.Screen

@Composable
fun TweaksScreen(navController: NavController) {
    SpectraScaffold(
        title = "Tweaks",
        subtitle = "Visual, audio & system tools",
        pageKey = "tweaks",
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "visual_audio") {
                PetalSettingsSection(title = "Visual & Audio") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.VolumeUp,
                                label = "Volume & Power Panel",
                                subtitle = "M3E volume bar & 3-button power menu",
                                value = "Open",
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.VolumeStyles.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.Palette,
                                label = "Chromatica",
                                subtitle = "System Monet theming & boot restore",
                                value = "Open",
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.Chromatica.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.AspectRatio,
                                label = "Display Scaling",
                                subtitle = "Custom resolution & DPI",
                                value = "Open",
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.DisplayScaling.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.BlurOn,
                                label = "OS Blur",
                                subtitle = "System window blur & transparency",
                                value = "Open",
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.OsBlur.route) },
                            )
                        }
                    }
                }
            }

            item(key = "system_tools") {
                PetalSettingsSection(title = "System & Shizuku Tools") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.Widgets,
                                label = "Quick Settings Tiles",
                                subtitle = "Manage & add Spectra QS tiles",
                                value = "Open",
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.CustomQSTiles.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.AcUnit,
                                label = "App Freezer",
                                subtitle = "Freeze & unfreeze apps",
                                value = "Open",
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.AppFreezer.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.Memory,
                                label = "Task Manager",
                                subtitle = "Monitor & stop background processes",
                                value = "Open",
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.TaskManager.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.CleaningServices,
                                label = "Cache Cleaner",
                                subtitle = "Trim app caches via Shizuku",
                                value = "Open",
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.CacheCleaner.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.Dns,
                                label = "Private DNS",
                                subtitle = "Quick-switch DoT providers",
                                value = "Open",
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.PrivateDns.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.Tune,
                                label = "Shizuku Hub",
                                subtitle = "Status, Deep Doze & animation scales",
                                value = "Open",
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.Shizuku.route) },
                            )
                        }
                    }
                }
            }
        }
    }
}
