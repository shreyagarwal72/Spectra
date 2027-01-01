// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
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
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.navigation.NavController
import app.spectra.tweaker.R
import app.spectra.tweaker.SpectraApp
import app.spectra.tweaker.features.universalpip.PipHelper
import app.spectra.tweaker.features.universalpip.PipReceiver
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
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
fun UniversalPipScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    var pipActive by remember { mutableStateOf(false) }
    var targetPackage by remember { mutableStateOf("") }

    LaunchedEffect(shizukuReady) {
        if (shizukuReady) {
            pipActive = withContext(Dispatchers.IO) { PipHelper.isPipActive() }
        }
    }

    SpectraScaffold(
        title = "Universal PiP",
        subtitle = "Force Picture-in-Picture for any app",
        pageKey = "universal_pip",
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
                    title = if (pipActive) "Overlay Display Active" else "Universal PiP Ready",
                    subtitle = "Creates a virtual overlay display via Shizuku for any app",
                    statusText = if (pipActive) "Active" else if (shizukuReady) "Ready" else "Shizuku Needed",
                    icon = SpectraIcons.PictureInPictureAlt,
                    statusActive = shizukuReady,
                )
            }

            if (!shizukuReady) {
                item(key = "warn") {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Shizuku Required",
                        subtitle = "Grant Shizuku permission to manage overlay display devices.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            item(key = "controls") {
                PetalSettingsSection(title = "PiP Controls") {
                    PetalGroupTextFieldRow(
                        icon = SpectraIcons.PictureInPictureAlt,
                        label = "Package Name (optional)",
                        placeholder = "e.g. com.google.android.youtube",
                        value = targetPackage,
                        onValueChange = { targetPackage = it },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalGroupContainerCard(position = PetalGroupPosition.BOTTOM) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PetalButton(
                                    enabled = shizukuReady,
                                    onClick = {
                                        scope.launch {
                                            val ok = withContext(Dispatchers.IO) {
                                                PipHelper.enablePip(context, targetPackage.trim().ifBlank { null })
                                            }
                                            pipActive = withContext(Dispatchers.IO) { PipHelper.isPipActive() }
                                            if (!ok) {
                                                SpectraSounds.toastText(context, "Could not start PiP", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(SpectraIcons.PlayArrow, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Start PiP")
                                }
                                PetalTonalButton(
                                    enabled = shizukuReady,
                                    onClick = {
                                        scope.launch {
                                            withContext(Dispatchers.IO) { PipHelper.disablePip() }
                                            pipActive = false
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(SpectraIcons.Close, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Stop PiP")
                                }
                            }
                            PetalTonalButton(
                                enabled = shizukuReady && pipActive,
                                onClick = { PipHelper.launchControlOverlay(context) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(SpectraIcons.Tune, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Open Floating Media Remote")
                            }
                        }
                    }
                }
            }

            item(key = "noti") {
                PetalSettingsSection(title = "Quick Toggle Notification") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = "Post a persistent notification to toggle PiP from anywhere while watching video in another app.",
                                style = PetalText.rowSubtitle,
                            )
                            PetalButton(
                                onClick = {
                                    if (ActivityCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        SpectraSounds.toastText(context, "Notification permission required", Toast.LENGTH_SHORT).show()
                                        return@PetalButton
                                    }
                                    val pi = PendingIntent.getBroadcast(
                                        context,
                                        4104,
                                        Intent(context, PipReceiver::class.java),
                                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                                    )
                                    val noti = NotificationCompat.Builder(context, SpectraApp.CHANNEL_FOREGROUND)
                                        .setSmallIcon(R.drawable.ic_launcher_foreground)
                                        .setContentTitle(trText("Tap to toggle Universal PiP"))
                                        .setContentText(trText("Captures foreground app into overlay PiP"))
                                        .setOngoing(true)
                                        .setContentIntent(pi)
                                        .setPriority(NotificationCompat.PRIORITY_LOW)
                                        .build()
                                    NotificationManagerCompat.from(context).notify(4104, noti)
                                    SpectraSounds.toastText(context, "PiP notification posted", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(SpectraIcons.NotificationsActive, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Show PiP Toggle Notification")
                            }
                        }
                    }
                }
            }
        }
    }
}
