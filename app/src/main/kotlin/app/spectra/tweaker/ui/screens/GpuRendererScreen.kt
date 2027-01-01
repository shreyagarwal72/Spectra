// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import app.spectra.tweaker.ui.m3e.TrText as Text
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
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.renderer.GpuRenderer
import app.spectra.tweaker.features.renderer.RendererApplyResult
import app.spectra.tweaker.features.renderer.RendererHelper
import app.spectra.tweaker.features.renderer.RendererSnapshot
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalToggleRow
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun GpuRendererScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    val restartSystemUi by AppPreferences.get(AppPreferences.RENDERER_RESTART_SYSTEMUI, true).collectAsState(true)
    val restoreOnBoot by AppPreferences.get(AppPreferences.RENDERER_RESTORE_ON_BOOT, true).collectAsState(true)

    var snapshot by remember { mutableStateOf<RendererSnapshot?>(null) }
    var selected by remember { mutableStateOf(GpuRenderer.OPENGL) }
    var busy by remember { mutableStateOf(false) }

    suspend fun refresh() {
        val read = withContext(Dispatchers.IO) { RendererHelper.readSnapshot() }
        snapshot = read
        read.active?.let { selected = it }
    }

    LaunchedEffect(shizukuReady) { refresh() }

    val active = snapshot?.active
    val heroTitle = when {
        snapshot == null -> "Unknown"
        active != null -> active.label
        else -> "System default"
    }
    val heroStatus = when {
        snapshot == null -> "Shizuku needed"
        active != null -> "Override active"
        else -> "No override"
    }

    SpectraScaffold(
        title = "GPU Renderer",
        subtitle = "Switch the system graphics API",
        pageKey = "gpu_renderer",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = heroTitle,
                    subtitle = "Hardware-accelerated UI rendering backend (debug.hwui.renderer)",
                    statusText = heroStatus,
                    icon = SpectraIcons.DeveloperBoard,
                    statusActive = active != null,
                )
            }

            item(key = "warn") {
                AnimatedVisibility(visible = !shizukuReady) {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Shizuku Required",
                        subtitle = "Changing the renderer needs shell access. Start Shizuku and grant permission.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            item(key = "renderer") {
                PetalSettingsSection(title = "Renderer") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text("Graphics API", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = GpuRenderer.entries.map { ExpressiveSegmentItem(it.id, it.label) },
                                selectedId = selected.id,
                                onItemSelected = { id -> GpuRenderer.fromId(id)?.let { selected = it } },
                            )
                            Text(
                                if (selected == GpuRenderer.VULKAN) {
                                    "Vulkan can lower temperatures and improve battery life on supported GPU drivers."
                                } else {
                                    "OpenGL is the most compatible choice and the safe fallback."
                                },
                                style = PetalText.rowSubtitle,
                            )
                        }
                    }
                    PetalGroupContainerCard(position = PetalGroupPosition.BOTTOM) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            PetalButton(
                                enabled = shizukuReady && !busy,
                                onClick = {
                                    val target = selected
                                    scope.launch {
                                        busy = true
                                        val result = withContext(Dispatchers.IO) {
                                            RendererHelper.apply(target, restartSystemUi)
                                        }
                                        when (result) {
                                            is RendererApplyResult.Success -> {
                                                RendererHelper.saveChoice(target)
                                                SpectraSounds.toastText(
                                                    context,
                                                    "${target.label} applied",
                                                    Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                            is RendererApplyResult.Failure -> SpectraSounds.toastText(
                                                context,
                                                result.reason,
                                                Toast.LENGTH_LONG,
                                            ).show()
                                        }
                                        refresh()
                                        busy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(SpectraIcons.Sync, null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (busy) "Applying…" else "Apply ${selected.label}")
                            }
                        }
                    }
                }
            }

            item(key = "options") {
                PetalSettingsSection(title = "Options") {
                    PetalToggleRow(
                        title = "Restart SystemUI after switching",
                        subtitle = "Soft-restarts the status bar and shade so they use the new renderer",
                        icon = SpectraIcons.RestartAlt,
                        checked = restartSystemUi,
                        onCheckedChange = { value ->
                            scope.launch { AppPreferences.set(AppPreferences.RENDERER_RESTART_SYSTEMUI, value) }
                        },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalToggleRow(
                        title = "Restore on boot",
                        subtitle = "Re-apply your choice after a reboot, once Shizuku is available",
                        icon = SpectraIcons.Sync,
                        checked = restoreOnBoot,
                        onCheckedChange = { value ->
                            scope.launch { AppPreferences.set(AppPreferences.RENDERER_RESTORE_ON_BOOT, value) }
                        },
                        position = PetalGroupPosition.BOTTOM,
                    )
                }
            }

            item(key = "reset") {
                PetalSettingsSection(title = "Apply & Reset") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PetalTonalButton(
                                enabled = shizukuReady && !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        val count = withContext(Dispatchers.IO) {
                                            RendererHelper.forceStopUserApps(context.packageName)
                                        }
                                        SpectraSounds.toastText(
                                            context,
                                            "Restarted $count user apps so they pick up the new renderer",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        busy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(SpectraIcons.RestartAlt, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Force-stop user apps (Gama apply)")
                            }
                            PetalButton(
                                enabled = shizukuReady && !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        val ok = withContext(Dispatchers.IO) { RendererHelper.resetToDefault(restartSystemUi) }
                                        if (ok) RendererHelper.clearChoice()
                                        SpectraSounds.toastText(
                                            context,
                                            if (ok) "Renderer override cleared" else "Could not clear the override",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                        refresh()
                                        busy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(SpectraIcons.RestartAlt, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Reset to system default")
                            }
                        }
                    }
                }
            }

            item(key = "note") {
                PetalInfoCard(
                    icon = SpectraIcons.Info,
                    title = "Good to know",
                    subtitle = "The setting is runtime-only and resets on reboot unless Restore on boot is on. " +
                        "Running apps keep their old renderer until relaunched. Vulkan support depends on your " +
                        "GPU driver and ROM — if the UI misbehaves, switch back to OpenGL or reboot.",
                )
            }
        }
    }
}
