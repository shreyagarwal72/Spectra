// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.LocalToolInfoAction
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.navigation.Screen

/**
 * Gives a tool page its "About" header button, and warns once when a Shizuku-only tool is opened
 * without Shizuku.
 */
@Composable
fun ToolHost(route: String?, onSetUpShizuku: () -> Unit, content: @Composable () -> Unit) {
    val feature = remember(route) { SpectraAllFeatures.firstOrNull { it.route == route } }
    if (feature == null) {
        content()
        return
    }
    val needsShizuku = feature.route in ShizukuOnlyRoutes
    var show by rememberSaveable {
        mutableStateOf(needsShizuku && !ShizukuManager.isReady() && feature.route != Screen.Shizuku.route)
    }
    val open = remember { { show = true } }
    CompositionLocalProvider(LocalToolInfoAction provides open) { content() }
    if (show) {
        PetalBottomSheet(onDismissRequest = { show = false }, title = feature.title) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(feature.subtitle, style = MaterialTheme.typography.bodyLarge)
                if (needsShizuku) {
                    val ready = ShizukuManager.isReady()
                    Text(
                        if (ready) "Needs Shizuku. It is ready." else "Needs Shizuku before its main action works.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!ready) {
                        PetalButton(onClick = { show = false; onSetUpShizuku() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Set up Shizuku")
                        }
                    }
                }
                PetalTonalButton(onClick = { show = false }, modifier = Modifier.fillMaxWidth()) { Text("Close") }
            }
        }
    }
}

/** Short first-run introduction shown once on Home. */
@Composable
fun FirstRunTour(onDone: () -> Unit) {
    val steps = listOf(
        "Home" to "Every tool is grouped by category. Swipe a row to favorite or hide it.",
        "Search" to "Use Search in the bottom bar to find any tool.",
        "Quick panel" to "Pull the Home header down, or tap its handle, for favorites and device status.",
    )
    var step by rememberSaveable { mutableStateOf(0) }
    PetalBottomSheet(onDismissRequest = onDone, title = steps[step].first) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(steps[step].second, style = MaterialTheme.typography.bodyLarge)
            PetalButton(
                onClick = { if (step == steps.lastIndex) onDone() else step++ },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (step == steps.lastIndex) "Done" else "Next (${step + 1}/${steps.size})") }
            if (step < steps.lastIndex) {
                PetalTonalButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Skip") }
            }
        }
    }
}
