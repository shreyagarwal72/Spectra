// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens.flagship

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.features.flagship.HyperOsHelper
import app.spectra.tweaker.features.flagship.HyperOsPhantomLimit
import app.spectra.tweaker.features.flagship.HyperOsPreset
import app.spectra.tweaker.features.flagship.HyperOsState
import app.spectra.tweaker.features.flagship.HyperOsVisualRelease
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** HyperOS section modeled on Enki013/hyperosunfcker. */
fun LazyListScope.hyperOsSection(
    context: Context,
    scope: CoroutineScope,
    shizukuReady: Boolean,
    isBusy: Boolean,
    hyperOsState: HyperOsState,
    showExperimental: Boolean,
    onBusyChange: (Boolean) -> Unit,
    onStateChange: (HyperOsState) -> Unit,
    onToggleExperimental: () -> Unit,
    onRefresh: () -> Unit,
) {
    item(key = "hyperos_presets") {
        PetalSettingsSection(title = "Quick Presets") {
            PetalGroupContainerCard {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        "One-tap profiles from hyperosunfcker. Experimental visual tweaks are excluded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ExpressiveButtonGroup(
                        items = HyperOsPreset.entries.map { ExpressiveSegmentItem(it.name, it.label) },
                        selectedId = "",
                        onItemSelected = { id ->
                            if (!shizukuReady || isBusy) return@ExpressiveButtonGroup
                            val preset = HyperOsPreset.valueOf(id)
                            scope.launch {
                                onBusyChange(true)
                                val msg = HyperOsHelper.applyPreset(preset)
                                onRefresh()
                                onBusyChange(false)
                                SpectraSounds.toastText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                }
            }
        }
    }

    item(key = "hyperos_computility") {
        PetalSettingsSection(title = "Visual Capability Levels") {
            PetalGroupContainerCard {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        "CPU & GPU Computility levels (0 = Stock, 6 = Max). Higher values can increase heat and battery drain. HyperOS 3.1+ blocks persist.sys.* without root.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text("CPU Level: ${hyperOsState.cpuLevel}", style = MaterialTheme.typography.labelLarge)
                    ExpressiveButtonGroup(
                        items = (0..6).map { ExpressiveSegmentItem(it.toString(), it.toString()) },
                        selectedId = hyperOsState.cpuLevel.toString(),
                        onItemSelected = { v ->
                            if (!shizukuReady || isBusy) return@ExpressiveButtonGroup
                            val lvl = v.toInt()
                            scope.launch {
                                onBusyChange(true)
                                val ok = HyperOsHelper.setComputilityLevel(HyperOsHelper.CPU_LEVEL_PROP, lvl)
                                if (ok) onStateChange(hyperOsState.copy(cpuLevel = lvl))
                                SpectraSounds.toastText(
                                    context,
                                    if (ok) "CPU level set to $lvl" else (HyperOsHelper.lastError ?: "Failed"),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                onBusyChange(false)
                            }
                        },
                    )
                    Text("GPU Level: ${hyperOsState.gpuLevel}", style = MaterialTheme.typography.labelLarge)
                    ExpressiveButtonGroup(
                        items = (0..6).map { ExpressiveSegmentItem(it.toString(), it.toString()) },
                        selectedId = hyperOsState.gpuLevel.toString(),
                        onItemSelected = { v ->
                            if (!shizukuReady || isBusy) return@ExpressiveButtonGroup
                            val lvl = v.toInt()
                            scope.launch {
                                onBusyChange(true)
                                val ok = HyperOsHelper.setComputilityLevel(HyperOsHelper.GPU_LEVEL_PROP, lvl)
                                if (ok) onStateChange(hyperOsState.copy(gpuLevel = lvl))
                                SpectraSounds.toastText(
                                    context,
                                    if (ok) "GPU level set to $lvl" else (HyperOsHelper.lastError ?: "Failed"),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                onBusyChange(false)
                            }
                        },
                    )
                }
            }
        }
    }

    item(key = "hyperos_system") {
        PetalSettingsSection(title = "Memory, Battery & Telemetry") {
            PetalRowGroup {
                toggle(
                    icon = Icons.Rounded.Tune,
                    title = "Restrict PowerKeeper (AppOps)",
                    subtitle = "Deny WRITE_SETTINGS, GET_USAGE_STATS & RUN_IN_BACKGROUND for com.miui.powerkeeper",
                    checked = hyperOsState.powerKeeperRestricted,
                    enabled = shizukuReady && !isBusy,
                    onCheckedChange = { v ->
                        scope.launch {
                            onBusyChange(true)
                            val ok = HyperOsHelper.setPowerKeeperRestricted(v)
                            if (ok) onStateChange(hyperOsState.copy(powerKeeperRestricted = v))
                            SpectraSounds.toastText(context, if (ok) "PowerKeeper updated" else "Failed", Toast.LENGTH_SHORT).show()
                            onBusyChange(false)
                        }
                    },
                )
                toggle(
                    icon = Icons.Rounded.Bolt,
                    title = "Optimize Doze Whitelist",
                    subtitle = "Remove Facebook services/appmanager from persistent Doze allowlist",
                    checked = hyperOsState.dozeOptimized,
                    enabled = shizukuReady && !isBusy,
                    onCheckedChange = { v ->
                        scope.launch {
                            onBusyChange(true)
                            val ok = HyperOsHelper.setDozeOptimized(v)
                            if (ok) onStateChange(hyperOsState.copy(dozeOptimized = v))
                            SpectraSounds.toastText(context, if (ok) "Doze whitelist updated" else "Failed", Toast.LENGTH_SHORT).show()
                            onBusyChange(false)
                        }
                    },
                )
                toggle(
                    icon = Icons.Rounded.Power,
                    title = "Restrict GMS Standby",
                    subtitle = "Set GMS/GSF to rare bucket (40) and remove from Doze allowlist. May delay notifications",
                    checked = hyperOsState.gmsRestricted,
                    enabled = shizukuReady && !isBusy,
                    onCheckedChange = { v ->
                        scope.launch {
                            onBusyChange(true)
                            val ok = HyperOsHelper.setGmsRestricted(v)
                            if (ok) onStateChange(hyperOsState.copy(gmsRestricted = v))
                            SpectraSounds.toastText(context, if (ok) "GMS standby updated" else "Failed", Toast.LENGTH_SHORT).show()
                            onBusyChange(false)
                        }
                    },
                )
                toggle(
                    icon = Icons.Rounded.Warning,
                    title = "Freeze Telemetry & Ads",
                    subtitle = "Disable com.miui.msa.global and com.miui.daemon (fallback: user uninstall)",
                    checked = hyperOsState.telemetryFrozen,
                    enabled = shizukuReady && !isBusy,
                    onCheckedChange = { v ->
                        scope.launch {
                            onBusyChange(true)
                            val ok = HyperOsHelper.setTelemetryFrozen(v)
                            if (ok) onStateChange(hyperOsState.copy(telemetryFrozen = v))
                            SpectraSounds.toastText(context, if (ok) "Telemetry updated" else "Failed", Toast.LENGTH_SHORT).show()
                            onBusyChange(false)
                        }
                    },
                )
                action(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Open Hidden Performance Menu",
                    subtitle = "Launch com.android.settings/.fuelgauge.PowerModeSettings",
                    actionLabel = "Open",
                    enabled = shizukuReady && !isBusy,
                    onClick = {
                        scope.launch {
                            val ok = HyperOsHelper.openHiddenPerformanceMenu()
                            if (!ok) SpectraSounds.toastText(context, "Activity not available on this ROM", Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
            PetalGroupContainerCard {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Phantom Process Limit", style = MaterialTheme.typography.titleSmall)
                    ExpressiveButtonGroup(
                        items = HyperOsPhantomLimit.entries.map { ExpressiveSegmentItem(it.name, it.label) },
                        selectedId = hyperOsState.phantomLimit.name,
                        onItemSelected = { id ->
                            if (!shizukuReady || isBusy) return@ExpressiveButtonGroup
                            val limit = HyperOsPhantomLimit.valueOf(id)
                            scope.launch {
                                onBusyChange(true)
                                val ok = HyperOsHelper.setPhantomLimit(limit)
                                if (ok) onStateChange(hyperOsState.copy(phantomLimit = limit))
                                SpectraSounds.toastText(context, if (ok) "Phantom limit: ${limit.label}" else "Failed", Toast.LENGTH_SHORT).show()
                                onBusyChange(false)
                            }
                        },
                    )
                }
            }
        }
    }

    item(key = "hyperos_experimental_toggle") {
        PetalInfoCard(
            icon = Icons.Rounded.Warning,
            title = "Experimental Visual Tweaks",
            subtitle = "Low-level persist.sys.* and system visual flags. Not included in presets; test one at a time.",
            isError = false,
            actionLabel = if (showExperimental) "Hide" else "Show",
            onAction = onToggleExperimental,
        )
    }

    if (showExperimental) {
        item(key = "hyperos_visual_release") {
            PetalGroupContainerCard {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Advanced Visual Release", style = MaterialTheme.typography.titleSmall)
                    ExpressiveButtonGroup(
                        items = HyperOsVisualRelease.entries.map { ExpressiveSegmentItem(it.name, it.label) },
                        selectedId = hyperOsState.visualRelease.name,
                        onItemSelected = { id ->
                            if (!shizukuReady || isBusy) return@ExpressiveButtonGroup
                            val rel = HyperOsVisualRelease.valueOf(id)
                            scope.launch {
                                onBusyChange(true)
                                val ok = HyperOsHelper.setVisualRelease(rel)
                                if (ok) onStateChange(hyperOsState.copy(visualRelease = rel))
                                SpectraSounds.toastText(
                                    context,
                                    if (ok) "Visual release: ${rel.label}" else (HyperOsHelper.lastError ?: "Failed"),
                                    Toast.LENGTH_SHORT,
                                ).show()
                                onBusyChange(false)
                            }
                        },
                    )
                }
            }
        }
    }
}
