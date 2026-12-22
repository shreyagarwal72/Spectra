// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import app.spectra.tweaker.features.fps.FpsStatus
import app.spectra.tweaker.features.fps.LiveFpsOverlay
import app.spectra.tweaker.features.fps.LiveFpsService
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
    val running = LiveFpsOverlay.showing
    val readyState by ShizukuManager.readyFlow.collectAsState()
    val shizukuReady = readyState || ShizukuManager.isReady()

    SpectraScaffold(
        title = "Live FPS Monitor",
        subtitle = "Foreground app FPS overlay via Shizuku",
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
                    subtitle = when {
                        !shizukuReady -> "Requires Shizuku / ADB"
                        running && LiveFpsOverlay.status == FpsStatus.Active ->
                            "${LiveFpsOverlay.currentFps} FPS • ${LiveFpsOverlay.sourceLabel.ifEmpty { "Screen" }}"
                        else -> "Shizuku ready"
                    },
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
                            if (!enable) {
                                LiveFpsService.stop(context)
                            } else if (!shizukuReady) {
                                ShizukuManager.requestPermission()
                                Toast.makeText(context, "Start Shizuku and allow Spectra first", Toast.LENGTH_LONG).show()
                            } else if (!Settings.canDrawOverlays(context)) {
                                Toast.makeText(context, "Allow \"Display over other apps\" for Spectra first", Toast.LENGTH_LONG).show()
                                context.startActivity(
                                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            } else {
                                LiveFpsService.start(context)
                            }
                        },
                        position = PetalGroupPosition.SINGLE,
                    )
                }
            }
        }
    }
}
