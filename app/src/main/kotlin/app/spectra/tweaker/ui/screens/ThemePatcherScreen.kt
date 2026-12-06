// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.utils.SpectraSounds
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import app.spectra.tweaker.features.themepatcher.ThemePatcherService
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ThemePatcherScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    var detectedStorePkg by remember { mutableStateOf<String?>(null) }
    var serviceRunning by remember { mutableStateOf(ThemePatcherService.isRunning) }

    LaunchedEffect(shizukuReady) {
        withContext(Dispatchers.IO) {
            if (shizukuReady) {
                ShizukuProcessHelper.runCommand("pm grant ${context.packageName} android.permission.WRITE_SETTINGS")
                ShizukuProcessHelper.runCommand("pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS")
            }
            detectedStorePkg = ThemePatcherService.findThemeStores(context).firstOrNull()?.packageName
        }
    }

    SpectraScaffold(
        title = "Theme Patcher",
        subtitle = "Oppo / Realme / OnePlus Theme Store",
        pageKey = "theme_patcher",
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
                    title = if (serviceRunning) "Patcher Listening" else "Theme Patcher Ready",
                    subtitle = detectedStorePkg?.let { "Detected: $it" } ?: "No ColorOS/OPlus Theme Store detected",
                    statusText = if (serviceRunning) "Active" else if (shizukuReady) "Ready" else "Shizuku Needed",
                    icon = Icons.Rounded.ColorLens,
                    statusActive = shizukuReady && detectedStorePkg != null,
                )
            }

            if (!shizukuReady) {
                item(key = "warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Shizuku Required",
                        subtitle = "Grant Shizuku permission to reset trial system properties and stop Theme Store.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            item(key = "actions") {
                PetalSettingsSection(title = "How to Use") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "1. Tap Launch & Patch below.\n" +
                                    "2. Apply any paid theme, font, or live wallpaper as a free trial.\n" +
                                    "3. Spectra monitors the trial flags for up to 5 minutes, force-stops Theme Store, and clears the trial expiration.",
                                style = PetalText.rowSubtitle,
                            )
                            PetalButton(
                                enabled = shizukuReady && detectedStorePkg != null,
                                onClick = {
                                    context.startForegroundService(Intent(context, ThemePatcherService::class.java))
                                    serviceRunning = true
                                    val launch = detectedStorePkg?.let {
                                        context.packageManager.getLaunchIntentForPackage(it)
                                    }
                                    val launched = launch != null && runCatching {
                                        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(launch)
                                    }.isSuccess
                                    if (!launched) {
                                        SpectraSounds.toastText(context, "Unable to launch Theme Store", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Launch, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Launch Theme Store & Patch")
                            }
                            if (serviceRunning) {
                                PetalTonalButton(
                                    onClick = {
                                        scope.launch {
                                            context.stopService(Intent(context, ThemePatcherService::class.java))
                                            serviceRunning = false
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.Stop, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Stop Patcher Service")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
