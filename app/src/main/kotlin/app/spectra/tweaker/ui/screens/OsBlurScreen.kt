// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.osblur.OsBlurHelper
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupSwitchRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.launch

@Composable
fun OsBlurScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<OsBlurHelper.Status?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun refresh() {
        scope.launch {
            status = OsBlurHelper.getStatus(context)
        }
    }

    LaunchedEffect(Unit) { refresh() }

    SpectraScaffold(
        title = "OS Level Blur",
        subtitle = "System-wide window & compositor blur",
        onBack = { navController.popBackStack() },
    ) { innerPadding ->
        val current = status
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                val active = current?.isEffectivelyEnabled == true
                val supported = current?.isSupported != false
                PetalStatusHeroCard(
                    title = when {
                        current == null -> "Checking..."
                        !supported -> "Not Supported"
                        active -> "OS Blur Enabled"
                        else -> "OS Blur Disabled"
                    },
                    subtitle = when {
                        current == null -> "Inspecting SurfaceFlinger & WindowManager"
                        !current.apiSupported -> "Requires Android 12 (API 31) or higher"
                        current.surfaceFlingerSupported == false -> "SurfaceFlinger background blur is disabled on this ROM"
                        active -> "Cross-window and system UI blurs are active"
                        else -> "Window blurs are currently turned off"
                    },
                    icon = if (active) Icons.Rounded.BlurOn else Icons.Rounded.BlurOff,
                    isActive = active,
                    accentColor = if (supported) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }

            if (message != null) {
                item {
                    PetalInfoCard(
                        title = "Status",
                        body = message!!,
                        icon = Icons.Rounded.Info,
                    )
                }
            }

            if (current != null && !current.canToggle && current.isSupported) {
                item {
                    PetalInfoCard(
                        title = "Privilege Required",
                        body = "Grant Shizuku, Root, or WRITE_SECURE_SETTINGS to toggle global window blurs.",
                        icon = Icons.Rounded.Warning,
                    )
                }
            }

            item {
                PetalSettingsSection(title = "Controls") {
                    PetalGroupSwitchRow(
                        title = "Enable OS Level Blur",
                        subtitle = "Toggles global disable_window_blurs setting",
                        checked = current?.settingEnabled == true,
                        enabled = !busy && current?.isSupported == true && current.canToggle,
                        position = petalGroupPositionFor(0, 2),
                        leadingContent = {
                            Icon(Icons.Rounded.BlurOn, contentDescription = null)
                        },
                        onCheckedChange = { enable ->
                            busy = true
                            message = null
                            scope.launch {
                                val res = OsBlurHelper.setBlurEnabled(context, enable)
                                res.onSuccess {
                                    message = if (enable) "OS level blur enabled." else "OS level blur disabled."
                                }.onFailure { err ->
                                    message = err.message ?: "Failed to toggle OS blur."
                                }
                                status = OsBlurHelper.getStatus(context)
                                busy = false
                            }
                        },
                    )
                    PetalGroupRow(
                        title = "Refresh Status",
                        subtitle = "Re-check WindowManager & SurfaceFlinger state",
                        position = petalGroupPositionFor(1, 2),
                        leadingContent = {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                        },
                        onClick = { refresh() },
                    )
                }
            }

            if (current != null) {
                item {
                    val sfText = when (current.surfaceFlingerSupported) {
                        true -> "Supported"
                        false -> "Unsupported"
                        null -> "Unknown (default)"
                    }
                    val wmText = when (current.crossWindowBlurEnabled) {
                        true -> "Active"
                        false -> "Inactive"
                        null -> "Unavailable"
                    }
                    PetalInfoCard(
                        title = "Diagnostics",
                        body = "SurfaceFlinger: $sfText • WindowManager: $wmText • Global setting: ${if (current.settingEnabled) "Enabled (0)" else "Disabled (1)"}",
                        icon = Icons.Rounded.Info,
                    )
                }
            }
        }
    }
}
