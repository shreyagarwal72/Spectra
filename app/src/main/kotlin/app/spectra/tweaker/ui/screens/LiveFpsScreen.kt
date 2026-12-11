// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.fps.LiveFpsOverlay
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSettingsToggleRow
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraIcons
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding

@Composable
fun LiveFpsScreen(navController: NavController) {
    val context = LocalContext.current
    var running by remember { mutableStateOf(LiveFpsOverlay.isShowing()) }
    val shizukuReady = ShizukuManager.isReady()

    SpectraScaffold(
        title = "Live FPS Monitor",
        subtitle = "SurfaceFlinger latency overlay via Shizuku",
        pageKey = "live_fps",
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
                    title = "Live FPS Overlay",
                    subtitle = if (shizukuReady) "Shizuku ready • ${LiveFpsOverlay.currentFps} FPS" else "Requires Shizuku / ADB",
                    statusText = if (running) "Active" else "Off",
                    icon = SpectraIcons.Speed,
                    statusActive = running,
                )
            }
            item(key = "controls") {
                PetalSettingsSection(title = "Overlay") {
                    PetalSettingsToggleRow(
                        icon = SpectraIcons.Speed,
                        title = "Show Floating FPS Pill",
                        subtitle = "Draggable real-time FPS & frame time sparkline",
                        checked = running,
                        onCheckedChange = { enable ->
                            if (enable) LiveFpsOverlay.start(context) else LiveFpsOverlay.stop(context)
                            running = LiveFpsOverlay.isShowing()
                        },
                        position = PetalGroupPosition.SINGLE,
                    )
                }
            }
        }
    }
}
