// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import app.spectra.tweaker.features.fps.FpsStatus
import app.spectra.tweaker.features.fps.LiveFpsOverlay
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.shared.setLiveFps

@Composable
fun CouiLiveFpsScreen(navController: NavController) = CouiPageTheme {
    val context = LocalContext.current
    val readyState by ShizukuManager.readyFlow.collectAsState()
    val ready = readyState || ShizukuManager.isReady()
    val running = LiveFpsOverlay.showing

    CouiScreen(title = "Live FPS Monitor", snow = couiSnowEnabled(), onBack = { navController.popBackStack() }) {
        item {
            val status = when {
                !ready -> "Requires Shizuku or ADB"
                running && LiveFpsOverlay.status == FpsStatus.Active -> "${LiveFpsOverlay.currentFps} FPS"
                else -> "Shizuku ready"
            }
            CouiSection("Overlay") {
                CouiToggleRow("Show floating FPS pill", running, { setLiveFps(context, it, ready) }, CouiIcons.Tune, status)
            }
        }
    }
}
