// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.coolappstore.spectra.shizuku.ShizukuManager
import com.coolappstore.spectra.ui.m3e.PetalGroupStatRow
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.ui.m3e.statusColors
import rikka.shizuku.Shizuku

private data class ShizukuFeatureInfo(
    val name: String,
    val description: String,
    val icon: ImageVector,
)

private val SHIZUKU_POWERED_FEATURES = listOf(
    ShizukuFeatureInfo("App Freezer", "Force-stop any app instantly via shell", Icons.Rounded.AcUnit),
    ShizukuFeatureInfo("Cache Cleaner", "Clear app caches with elevated access", Icons.Rounded.CleaningServices),
    ShizukuFeatureInfo("Maps Power Saving", "Launch Maps MinMode via privileged am start", Icons.Rounded.Map),
    ShizukuFeatureInfo("Task Manager", "Kill background processes with am kill", Icons.Rounded.Memory),
    ShizukuFeatureInfo("Terminal", "Run any shell command at adb privilege level", Icons.Rounded.Terminal),
)

@Composable
fun ShizukuScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isRunning by remember { mutableStateOf(ShizukuManager.isRunning()) }
    var hasPermission by remember { mutableStateOf(ShizukuManager.hasPermission()) }
    var guideExpanded by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isRunning = ShizukuManager.isRunning()
                hasPermission = ShizukuManager.hasPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(Unit) {
        val binderReceived = Shizuku.OnBinderReceivedListener {
            isRunning = true
            hasPermission = ShizukuManager.hasPermission()
        }
        val binderDead = Shizuku.OnBinderDeadListener {
            isRunning = false
            hasPermission = false
        }
        val permResult = Shizuku.OnRequestPermissionResultListener { _, result ->
            hasPermission = result == PackageManager.PERMISSION_GRANTED
        }
        Shizuku.addBinderReceivedListenerSticky(binderReceived)
        Shizuku.addBinderDeadListener(binderDead)
        Shizuku.addRequestPermissionResultListener(permResult)
        onDispose {
            Shizuku.removeBinderReceivedListener(binderReceived)
            Shizuku.removeBinderDeadListener(binderDead)
            Shizuku.removeRequestPermissionResultListener(permResult)
        }
    }

    val isReady = isRunning && hasPermission
    val statusColors = MaterialTheme.colorScheme.statusColors

    SpectraScaffold(
        title = "Shizuku",
        subtitle = when {
            isReady -> "Active & ready"
            isRunning -> "Running — permission needed"
            else -> "Not running"
        },
        pageKey = "shizuku",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = when {
                        isReady -> "Shizuku is Active"
                        isRunning -> "Shizuku Running"
                        else -> "Shizuku Not Running"
                    },
                    subtitle = when {
                        isReady -> "All Shizuku-powered features are unlocked and ready to use."
                        isRunning -> "Shizuku service is running. Tap Grant Permission to unlock all features."
                        else -> "Start the Shizuku service via ADB or root to unlock advanced features."
                    },
                    statusText = when {
                        isReady -> "Active & Granted"
                        isRunning -> "Permission Needed"
                        else -> "Stopped"
                    },
                    icon = Icons.Rounded.Terminal,
                    statusActive = isReady,
                    actionLabel = when {
                        isRunning && !hasPermission -> "Grant"
                        !isRunning -> "Get App"
                        else -> "Open App"
                    },
                    onActionClick = {
                        when {
                            isRunning && !hasPermission -> ShizukuManager.requestPermission()
                            !isRunning -> openShizukuPlayStore(context)
                            else -> openShizukuApp(context)
                        }
                    },
                )
            }

            item(key = "status") {
                PetalSettingsSection(title = "Bridge Status") {
                    PetalRowGroup {
                        stat(
                            icon = Icons.Rounded.Settings,
                            label = "Service",
                            value = if (isRunning) "Running" else "Stopped",
                            valueColor = if (isRunning) statusColors.success else statusColors.danger,
                        )
                        stat(
                            icon = Icons.Rounded.VpnKey,
                            label = "Permission",
                            value = if (hasPermission) "Granted" else "Not granted",
                            valueColor = if (hasPermission) statusColors.success else statusColors.warning,
                        )
                    }
                }
            }

            item(key = "actions") {
                PetalSettingsSection(title = "Actions") {
                    PetalRowGroup {
                        if (!isRunning) {
                            action(
                                icon = Icons.Rounded.Download,
                                title = "Install / Open Shizuku App",
                                subtitle = "Download or launch Shizuku from Play Store",
                                actionLabel = "Open",
                                onClick = { openShizukuPlayStore(context) },
                            )
                        }
                        if (isRunning && !hasPermission) {
                            action(
                                icon = Icons.Rounded.VpnKey,
                                title = "Grant Permission",
                                subtitle = "Allow Spectra to use Shizuku privileged APIs",
                                actionLabel = "Grant",
                                onClick = { ShizukuManager.requestPermission() },
                            )
                        }
                        if (isRunning) {
                            action(
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                title = "Open Shizuku App",
                                subtitle = "Manage authorized apps and service status",
                                actionLabel = "Launch",
                                onClick = { openShizukuApp(context) },
                            )
                        }
                    }
                }
            }

            if (!isRunning) {
                item(key = "how_to_start") {
                    PetalSettingsSection(
                        title = "How to Start Shizuku",
                        collapsible = true,
                        expanded = guideExpanded,
                        onToggleExpand = { guideExpanded = !guideExpanded },
                    ) {
                        PetalRowGroup {
                            action(
                                icon = Icons.Rounded.Download,
                                title = "1. Install Shizuku",
                                subtitle = "Download from Google Play or GitHub and open once.",
                                actionLabel = "Get",
                                onClick = { openShizukuPlayStore(context) },
                            )
                            stat(
                                icon = Icons.Rounded.Terminal,
                                label = "2a. Start via ADB",
                                subtitle = "adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh",
                                value = "PC",
                            )
                            stat(
                                icon = Icons.Rounded.PhoneAndroid,
                                label = "2b. Wireless ADB (Android 11+)",
                                subtitle = "Developer Options → Wireless Debugging → Pair in Shizuku.",
                                value = "Wireless",
                            )
                            stat(
                                icon = Icons.Rounded.VpnKey,
                                label = "3. Grant Permission",
                                subtitle = "Tap Grant Permission above and allow in Shizuku.",
                                value = "Allow",
                            )
                        }
                    }
                }
            }

            item(key = "features") {
                PetalSettingsSection(title = "Shizuku-Powered Features") {
                    PetalRowGroup {
                        SHIZUKU_POWERED_FEATURES.forEach { feat ->
                            row { pos, variant ->
                                PetalGroupStatRow(
                                    icon = feat.icon,
                                    label = feat.name,
                                    subtitle = feat.description,
                                    value = if (isReady) "Ready" else "Locked",
                                    valueColor = if (isReady) statusColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                                    position = pos,
                                    variant = variant,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "about") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "About Shizuku",
                    subtitle = "Shizuku by RikkaApps lets apps use system APIs with shell (ADB) privileges without root. API 13.1.5.",
                )
            }
        }
    }
}

private fun openShizukuPlayStore(context: Context) {
    val pkg = "moe.shizuku.privileged.api"
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}

private fun openShizukuApp(context: Context) {
    val pkg = "moe.shizuku.privileged.api"
    context.packageManager.getLaunchIntentForPackage(pkg)
        ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ?.let { context.startActivity(it) }
        ?: openShizukuPlayStore(context)
}
