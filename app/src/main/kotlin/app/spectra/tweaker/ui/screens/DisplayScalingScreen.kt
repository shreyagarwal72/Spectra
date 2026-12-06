// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.utils.SpectraSounds
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DisplayScalingScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }
    val currentDpi = remember { context.resources.displayMetrics.densityDpi }

    var activeDpi by remember { mutableIntStateOf(currentDpi) }
    var targetDpi by remember { mutableIntStateOf(currentDpi) }
    var confirmSheetVisible by remember { mutableStateOf(false) }
    var revertCountdown by remember { mutableIntStateOf(15) }

    LaunchedEffect(confirmSheetVisible) {
        if (!confirmSheetVisible) return@LaunchedEffect
        revertCountdown = 15
        while (revertCountdown > 0 && confirmSheetVisible) {
            delay(1000L)
            revertCountdown--
        }
        if (confirmSheetVisible) {
            confirmSheetVisible = false
            withContext(Dispatchers.IO) {
                ShizukuProcessHelper.runCommand("wm density reset")
            }
            activeDpi = currentDpi
            SpectraSounds.toastText(context, "Reverted to stock DPI", Toast.LENGTH_SHORT).show()
        }
    }

    if (confirmSheetVisible) {
        PetalBottomSheet(
            onDismissRequest = {
                confirmSheetVisible = false
                scope.launch(Dispatchers.IO) { ShizukuProcessHelper.runCommand("wm density reset") }
                activeDpi = currentDpi
            },
            title = "Keep ${targetDpi} DPI?",
        ) {
            Text(
                "Display density changed to $targetDpi DPI. Auto-reverting to stock in ${revertCountdown}s if you don't confirm.",
                style = PetalText.dialogBody,
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PetalTonalButton(
                    onClick = {
                        confirmSheetVisible = false
                        scope.launch(Dispatchers.IO) { ShizukuProcessHelper.runCommand("wm density reset") }
                        activeDpi = currentDpi
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Revert", style = PetalText.button)
                }
                PetalButton(
                    onClick = { confirmSheetVisible = false },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Keep (${revertCountdown}s)", style = PetalText.button)
                }
            }
        }
    }

    fun applyDpi(dpi: Int) {
        if (!shizukuReady) return
        targetDpi = dpi
        scope.launch(Dispatchers.IO) {
            val ok = ShizukuProcessHelper.runCommand("wm density $dpi")
            withContext(Dispatchers.Main) {
                if (ok) {
                    activeDpi = dpi
                    confirmSheetVisible = true
                } else {
                    SpectraSounds.toastText(context, "Failed to set DPI", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    SpectraScaffold(
        title = "Display Scaling (DPI)",
        subtitle = "Safe density presets with auto-revert",
        pageKey = "display_scaling",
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
                    title = "$activeDpi DPI",
                    subtitle = "Physical screen density scaling via Shizuku",
                    statusText = if (shizukuReady) "Shizuku Ready" else "Shizuku Needed",
                    icon = Icons.Rounded.AspectRatio,
                    statusActive = shizukuReady,
                )
            }

            if (!shizukuReady) {
                item(key = "warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Shizuku Required",
                        subtitle = "Grant Shizuku permission to adjust display density safely.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            item(key = "presets") {
                PetalSettingsSection(title = "Quick Density Presets") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Scale Mode", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("360", "Compact"),
                                    ExpressiveSegmentItem("420", "Balanced"),
                                    ExpressiveSegmentItem("480", "Crisp"),
                                    ExpressiveSegmentItem("540", "Large"),
                                ),
                                selectedId = activeDpi.toString(),
                                onItemSelected = { id ->
                                    id.toIntOrNull()?.let { applyDpi(it) }
                                },
                            )
                        }
                    }
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.RestartAlt,
                            title = "Reset to Stock DPI",
                            subtitle = "Restore OEM default display density (wm density reset)",
                            actionLabel = "Reset",
                            enabled = shizukuReady,
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    ShizukuProcessHelper.runCommand("wm density reset")
                                    withContext(Dispatchers.Main) {
                                        SpectraSounds.toastText(context, "DPI reset to stock", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                        )
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "15-Second Safety Auto-Revert",
                    subtitle = "Any DPI change opens a 15-second confirmation sheet and automatically reverts to stock if you don't tap Keep.",
                    isError = false,
                )
            }
        }
    }
}
