// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import app.spectra.tweaker.features.osblur.OsBlurHelper
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupToggleRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.launch

@Composable
fun OsBlurScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    var status by remember { mutableStateOf<OsBlurHelper.Status?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun refresh() {
        scope.launch {
            status = OsBlurHelper.getStatus(context)
        }
    }

    LaunchedEffect(Unit) { ShizukuManager.refreshState() }
    LaunchedEffect(shizukuReady) { refresh() }

    DisposableEffect(context) {
        val wm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(WindowManager::class.java)
        } else null
        val listener = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wm != null) {
            java.util.function.Consumer<Boolean> { refresh() }.also {
                runCatching { wm.addCrossWindowBlurEnabledListener(it) }
            }
        } else null
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wm != null && listener != null) {
                runCatching { wm.removeCrossWindowBlurEnabledListener(listener) }
            }
        }
    }

    SpectraScaffold(
        title = "OS Level Blur",
        subtitle = "System-wide window & compositor blur",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { innerPadding ->
        val current = status
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = spectraNavBarContentPadding(top = 12.dp, bottom = 12.dp),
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
                        current.settingEnabled && current.crossWindowBlurEnabled == false ->
                            "Global blur is enabled, but Battery Saver or Reduced Transparency is suppressing it"
                        else -> "Window blurs are currently turned off"
                    },
                    statusText = when {
                        current == null -> "Checking"
                        !supported -> "Unsupported"
                        active -> "Enabled"
                        else -> "Disabled"
                    },
                    icon = if (active) SpectraIcons.BlurOn else SpectraIcons.BlurOff,
                    statusActive = supported && active,
                )
            }

            if (message != null) {
                item {
                    PetalInfoCard(
                        icon = SpectraIcons.Info,
                        title = "Status",
                        subtitle = message!!,
                    )
                }
            }

            if (current != null && !current.canToggle && current.isSupported) {
                item {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Privilege Required",
                        subtitle = "Grant Shizuku or WRITE_SECURE_SETTINGS to toggle global window blurs.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            item {
                PetalSettingsSection(title = "Controls") {
                    PetalGroupToggleRow(
                        icon = SpectraIcons.BlurOn,
                        title = "Enable OS Level Blur",
                        subtitle = "Toggles global disable_window_blurs setting",
                        checked = current?.settingEnabled == true,
                        enabled = !busy && current?.isSupported == true && current.canToggle,
                        position = petalGroupPositionFor(0, 2),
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
                        icon = SpectraIcons.Refresh,
                        title = "Refresh Status",
                        subtitle = "Re-check WindowManager & SurfaceFlinger state",
                        position = petalGroupPositionFor(1, 2),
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
                        icon = SpectraIcons.Info,
                        title = "Diagnostics",
                        subtitle = "SurfaceFlinger: $sfText • WindowManager: $wmText • Global setting: ${if (current.settingEnabled) "Enabled (0)" else "Disabled (1)"}",
                    )
                }
            }
        }
    }
}
