// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.i18n.trText
import androidx.compose.foundation.layout.fillMaxWidth
import app.spectra.tweaker.utils.SpectraSounds
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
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
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import app.spectra.tweaker.adb.AdbPairingService
import app.spectra.tweaker.adb.SpectraAdb
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalSettingsToggleRow
import app.spectra.tweaker.utils.PermissionManager
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalGroupStatRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.statusColors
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
    val scope = rememberCoroutineScope()

    var isRunning by remember { mutableStateOf(ShizukuManager.isRunning()) }
    var hasPermission by remember { mutableStateOf(ShizukuManager.hasPermission()) }
    var guideExpanded by remember { mutableStateOf(false) }
    val adbState by SpectraAdb.state.collectAsState()
    val adbOn = adbState == SpectraAdb.State.CONNECTED
    val autoAdb by AppPreferences.get(AppPreferences.ADB_AUTO_CONNECT, false).collectAsState(false)
    val autoShizuku by AppPreferences.get(AppPreferences.ADB_START_SHIZUKU, false).collectAsState(false)
    var adbBusy by remember { mutableStateOf(false) }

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

    val shizukuReady = isRunning && hasPermission
    val isReady = shizukuReady || adbOn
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
                    title = when {
                        adbOn && !shizukuReady -> "ADB is Connected"
                        isReady -> "Shizuku is Active"
                        isRunning -> "Shizuku Running"
                        else -> "Shizuku Not Running"
                    },
                    subtitle = when {
                        adbOn && !shizukuReady -> "Features run through Spectra's built-in ADB connection. Shizuku is not required."
                        isReady -> "All Shizuku-powered features are unlocked and ready to use."
                        isRunning -> "Shizuku service is running. Tap Grant Permission to unlock all features."
                        else -> "Start the Shizuku service via ADB or root to unlock advanced features."
                    },
                    statusText = when {
                        adbOn && !shizukuReady -> "ADB Connected"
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

            item(key = "adb") {
                PetalSettingsSection(title = "Built-in ADB") {
                    PetalRowGroup {
                        stat(
                            icon = Icons.Rounded.Terminal,
                            label = "ADB connection",
                            subtitle = "Spectra's own ADB client. No PC and no Shizuku app needed.",
                            value = when (adbState) {
                                SpectraAdb.State.CONNECTED -> "Connected"
                                SpectraAdb.State.CONNECTING -> "Connecting…"
                                else -> "Not connected"
                            },
                            valueColor = if (adbOn) statusColors.success else statusColors.warning,
                        )
                        if (!adbOn) {
                            action(
                                icon = Icons.Rounded.VpnKey,
                                title = "Pair with Wireless debugging",
                                subtitle = "Needs Wi-Fi (internet not required). A notification lets you type the pairing code.",
                                actionLabel = "Pair",
                                onClick = { startAdbPairing(context) },
                            )
                            action(
                                icon = Icons.Rounded.Wifi,
                                title = "Connect (Wireless debugging)",
                                subtitle = "After pairing, with Wireless debugging switched on.",
                                actionLabel = if (adbBusy) "…" else "Connect",
                                onClick = {
                                    if (!adbBusy) scope.launch {
                                        adbBusy = true
                                        val ok = SpectraAdb.connectWireless()
                                        adbBusy = false
                                        SpectraSounds.toastText(context, if (ok) "ADB connected" else "Could not connect. Pair first and keep Wi-Fi on", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                            action(
                                icon = Icons.Rounded.Usb,
                                title = "Connect with no Wi-Fi",
                                subtitle = "Run `adb tcpip 5555` once from a PC over USB. Spectra then connects locally until the next reboot.",
                                actionLabel = if (adbBusy) "…" else "Connect",
                                onClick = {
                                    if (!adbBusy) scope.launch {
                                        adbBusy = true
                                        val ok = SpectraAdb.connectLoopback()
                                        adbBusy = false
                                        SpectraSounds.toastText(context, if (ok) "ADB connected" else "Could not connect. Run adb tcpip 5555 first", android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                },
                            )
                        } else {
                            if (!isRunning) {
                                action(
                                    icon = Icons.Rounded.PowerSettingsNew,
                                    title = "Start Shizuku via ADB",
                                    subtitle = "Optional. Uses the start script the Shizuku app creates.",
                                    actionLabel = if (adbBusy) "…" else "Start",
                                    onClick = {
                                        if (!adbBusy) scope.launch {
                                            adbBusy = true
                                            val (_, msg) = SpectraAdb.startShizuku()
                                            adbBusy = false
                                            isRunning = ShizukuManager.isRunning()
                                            hasPermission = ShizukuManager.hasPermission()
                                            SpectraSounds.toastText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                )
                            }
                            action(
                                icon = Icons.Rounded.LinkOff,
                                title = "Disconnect",
                                subtitle = "Close Spectra's ADB connection",
                                actionLabel = "Disconnect",
                                onClick = { SpectraAdb.disconnect() },
                            )
                        }
                    }
                }
            }

            item(key = "adb_boot") {
                val hasSecure = PermissionManager.hasPermission(context, "android.permission.WRITE_SECURE_SETTINGS")
                PetalSettingsSection(title = "After Reboot") {
                    PetalSettingsToggleRow(
                        title = "Reconnect after reboot",
                        subtitle = "ADB sessions end on reboot. Needs Wi-Fi on, or an earlier adb tcpip 5555.",
                        icon = Icons.Rounded.Wifi,
                        checked = autoAdb,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.ADB_AUTO_CONNECT, it) } },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalSettingsToggleRow(
                        title = "Start Shizuku after reconnecting",
                        subtitle = "Only if the Shizuku app is installed",
                        icon = Icons.Rounded.PowerSettingsNew,
                        checked = autoShizuku,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.ADB_START_SHIZUKU, it) } },
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalRowGroup {
                        stat(
                            icon = Icons.Rounded.VpnKey,
                            label = "Turn on debugging at boot",
                            subtitle = if (hasSecure) "WRITE_SECURE_SETTINGS is granted once, so Spectra can switch debugging on itself."
                            else "Grant once from ADB: pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS",
                            value = if (hasSecure) "Granted" else "Needs grant",
                            valueColor = if (hasSecure) statusColors.success else statusColors.warning,
                        )
                    }
                }
            }

            item(key = "one_tap_setup") {
                PetalSettingsSection(title = "One-tap setup") {
                    val grant: (Boolean) -> Unit = { withAccessibility ->
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                ShizukuProcessHelper.runCommand(
                                    app.spectra.tweaker.utils.PermissionManager.buildGrantAllShellScript(
                                        context.packageName, withAccessibility,
                                    ),
                                )
                            }
                            android.widget.Toast.makeText(
                                context,
                                trText(if (ok) "Done. Check each feature's status." else "Some grants may have failed"),
                                android.widget.Toast.LENGTH_LONG,
                            ).show()
                        }
                    }
                    app.spectra.tweaker.ui.m3e.PetalTonalButton(
                        onClick = { grant(false) },
                        enabled = isReady,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Grant permissions") }
                    app.spectra.tweaker.ui.m3e.PetalTonalButton(
                        onClick = { grant(true) },
                        enabled = isReady,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Grant and enable accessibility") }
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

            item(key = "quick_tools") {
                PetalSettingsSection(title = "Quick Shizuku Tools") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.BatterySaver,
                                label = "Force Deep Doze",
                                subtitle = "Put device into idle mode immediately",
                                value = if (isReady) "Run" else "Locked",
                                valueColor = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                position = pos,
                                variant = variant,
                                onClick = if (isReady) {
                                    {
                                        scope.launch {
                                            val ok = withContext(Dispatchers.IO) { ShizukuProcessHelper.runCommand("dumpsys deviceidle force-idle") }
                                            SpectraSounds.toastText(context, if (ok) "Deep Doze enabled" else "Failed", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } else null,
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.Speed,
                                label = "0.5x Animation Scales",
                                subtitle = "Set window, transition & animator to 0.5x",
                                value = if (isReady) "Apply" else "Locked",
                                valueColor = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                position = pos,
                                variant = variant,
                                onClick = if (isReady) {
                                    {
                                        scope.launch {
                                            val ok = withContext(Dispatchers.IO) {
                                                ShizukuProcessHelper.runCommand(
                                                    "settings put global window_animation_scale 0.5 && " +
                                                        "settings put global transition_animation_scale 0.5 && " +
                                                        "settings put global animator_duration_scale 0.5",
                                                )
                                            }
                                            SpectraSounds.toastText(context, if (ok) "Animations set to 0.5x" else "Failed", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } else null,
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.Wifi,
                                label = "Disable Captive Portal",
                                subtitle = "Bypass restrictive Wi-Fi login checks",
                                value = if (isReady) "Apply" else "Locked",
                                valueColor = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                position = pos,
                                variant = variant,
                                onClick = if (isReady) {
                                    {
                                        scope.launch {
                                            val ok = withContext(Dispatchers.IO) { ShizukuProcessHelper.runCommand("settings put global captive_portal_mode 0") }
                                            SpectraSounds.toastText(context, if (ok) "Captive portal disabled" else "Failed", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } else null,
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = Icons.Rounded.TouchApp,
                                label = "Toggle Show Touches",
                                subtitle = "Show visual feedback for taps",
                                value = if (isReady) "Toggle" else "Locked",
                                valueColor = if (isReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                position = pos,
                                variant = variant,
                                onClick = if (isReady) {
                                    {
                                        scope.launch {
                                            val ok = withContext(Dispatchers.IO) {
                                                ShizukuProcessHelper.runCommand(
                                                    "cur=\$(settings get system show_touches); [ \"\$cur\" = \"1\" ] && settings put system show_touches 0 || settings put system show_touches 1",
                                                )
                                            }
                                            SpectraSounds.toastText(context, if (ok) "Toggled show touches" else "Failed", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } else null,
                            )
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
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

private fun openShizukuApp(context: Context) {
    val pkg = "moe.shizuku.privileged.api"
    context.packageManager.getLaunchIntentForPackage(pkg)
        ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ?.let { runCatching { context.startActivity(it) } }
        ?: openShizukuPlayStore(context)
}

private fun startAdbPairing(context: Context) {
    if (!PermissionManager.hasPostNotifications(context)) {
        SpectraSounds.toastText(context, "Allow notifications so Spectra can ask for the pairing code", android.widget.Toast.LENGTH_LONG).show()
        runCatching {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        return
    }
    runCatching { AdbPairingService.start(context) }
    SpectraSounds.toastText(context, "Turn on Wireless debugging, tap Pair device with pairing code, then answer the notification", android.widget.Toast.LENGTH_LONG).show()
    runCatching {
        context.startActivity(
            Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }
}
