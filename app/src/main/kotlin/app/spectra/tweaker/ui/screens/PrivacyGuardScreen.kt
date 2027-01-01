// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.utils.SpectraSounds
import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.ApplicationInfo
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentPasteOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Security
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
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
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PrivacyGuardScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady = ShizukuManager.isReady()
    val clipSecs by AppPreferences.get(AppPreferences.CLIPBOARD_AUTO_CLEAR_SECS, 0).collectAsState(0)

    var cameraStatus by remember { mutableStateOf("Tap Scan to inspect") }
    var micStatus by remember { mutableStateOf("Tap Scan to inspect") }
    var showBucketSheet by remember { mutableStateOf(false) }
    var selectedPkg by remember { mutableStateOf<Pair<String, String>?>(null) }

    val userApps = remember {
        val pm = context.packageManager
        runCatching {
            pm.getInstalledApplications(0)
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != context.packageName }
                .map { pm.getApplicationLabel(it).toString() to it.packageName }
                .sortedBy { it.first }
                .take(30)
        }.getOrDefault(emptyList())
    }

    fun clearClipboardNow() {
        val cm = context.getSystemService(ClipboardManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            cm?.clearPrimaryClip()
        } else {
            cm?.setPrimaryClip(ClipData.newPlainText("", ""))
        }
        SpectraSounds.toastText(context, "Clipboard cleared", Toast.LENGTH_SHORT).show()
    }

    if (showBucketSheet && selectedPkg != null) {
        val (appName, pkgName) = selectedPkg!!
        PetalBottomSheet(
            onDismissRequest = { showBucketSheet = false },
            title = "Standby Bucket · $appName",
        ) {
            val buckets = listOf(
                "active" to "Active (unrestricted)",
                "working_set" to "Working Set",
                "frequent" to "Frequent",
                "rare" to "Rare (battery saver)",
                "restricted" to "Restricted (deep sleep)",
            )
            PetalRowGroup {
                buckets.forEach { (bucket, label) ->
                    action(
                        icon = Icons.Rounded.BatterySaver,
                        title = label,
                        subtitle = pkgName,
                        actionLabel = "Set",
                        onClick = {
                            scope.launch(Dispatchers.IO) {
                                val ok = ShizukuProcessHelper.runCommand("am set-standby-bucket $pkgName $bucket")
                                withContext(Dispatchers.Main) {
                                    SpectraSounds.toastText(
                                        context,
                                        if (ok) "$appName → $bucket" else "Failed (Shizuku required)",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                    showBucketSheet = false
                                }
                            }
                        },
                    )
                }
            }
        }
    }

    SpectraScaffold(
        title = "Privacy & Standby Guard",
        subtitle = "Clipboard guard, sensor log & standby buckets",
        pageKey = "privacy_guard",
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
                    title = "Privacy & Standby Guard",
                    subtitle = "Wipe clipboard, audit camera/mic clients, and restrict background standby",
                    statusText = if (clipSecs > 0) "Auto-clear ${clipSecs}s" else "Manual",
                    icon = Icons.Rounded.Security,
                    statusActive = clipSecs > 0 || shizukuReady,
                )
            }

            item(key = "security_health") {
                app.spectra.tweaker.ui.m3e.SecurityHealthCard()
            }

            item(key = "anti_theft") {
                var appLockOn by remember { mutableStateOf(app.spectra.tweaker.features.applock.AppLockManager.isEnabled(context)) }
                var simGuardOn by remember { mutableStateOf(app.spectra.tweaker.features.sos.SimStateReceiver.isEnabled(context)) }
                var chargerGuardOn by remember { mutableStateOf(app.spectra.tweaker.features.securitymotion.ChargerTamperReceiver.isEnabled(context)) }
                var lowBatPingOn by remember { mutableStateOf(app.spectra.tweaker.features.sos.EmergencySosManager.isLowBatteryPingEnabled(context)) }

                PetalSettingsSection(title = "Anti-Theft & SOS") {
                    app.spectra.tweaker.ui.m3e.PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Security,
                            title = "Per-App Lock",
                            subtitle = "Require biometric or device PIN for locked apps",
                            checked = appLockOn,
                            onCheckedChange = {
                                appLockOn = it
                                if (it) app.spectra.tweaker.services.SpectraForegroundService.start(context)
                                app.spectra.tweaker.features.applock.AppLockManager.setEnabled(context, it)
                            },
                        )
                        toggle(
                            icon = Icons.Rounded.Security,
                            title = "SIM-Swap Guard",
                            subtitle = "Trigger SOS alert if SIM card is removed",
                            checked = simGuardOn,
                            onCheckedChange = {
                                simGuardOn = it
                                if (it) app.spectra.tweaker.services.SpectraForegroundService.start(context)
                                app.spectra.tweaker.features.sos.SimStateReceiver.setEnabled(context, it)
                            },
                        )
                        toggle(
                            icon = Icons.Rounded.Security,
                            title = "Charger Tamper Guard",
                            subtitle = "Alert if charger is unplugged while locked",
                            checked = chargerGuardOn,
                            onCheckedChange = {
                                chargerGuardOn = it
                                if (it) app.spectra.tweaker.services.SpectraForegroundService.start(context)
                                app.spectra.tweaker.features.securitymotion.ChargerTamperReceiver.setEnabled(context, it)
                            },
                        )
                        toggle(
                            icon = Icons.Rounded.Security,
                            title = "Low-Battery Location Ping",
                            subtitle = "Text your last location to SOS contacts when battery is critically low",
                            checked = lowBatPingOn,
                            onCheckedChange = {
                                lowBatPingOn = it
                                if (it) app.spectra.tweaker.services.SpectraForegroundService.start(context)
                                app.spectra.tweaker.features.sos.EmergencySosManager.setLowBatteryPingEnabled(context, it)
                            },
                        )
                        action(
                            icon = Icons.Rounded.Security,
                            title = "Fake Shutdown",
                            subtitle = "Configure auto-trigger, PIN, duress SOS, and shutdown look",
                            actionLabel = "Open",
                            onClick = { navController.navigate(app.spectra.tweaker.ui.navigation.Screen.FakeShutdown.route) },
                        )
                        action(
                            icon = Icons.Rounded.Security,
                            title = "Trigger Emergency SOS",
                            subtitle = "Dispatch SOS alert",
                            onClick = {
                                app.spectra.tweaker.features.sos.EmergencySosManager.triggerSos(context)
                            },
                        )
                    }
                }
            }

            item(key = "sos_contacts") {
                var contacts by remember { mutableStateOf(app.spectra.tweaker.features.sos.EmergencySosManager.allContacts(context)) }
                var newContact by remember { mutableStateOf("") }
                val smsPermission = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
                ) { }
                PetalSettingsSection(title = "SOS Contacts") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Who gets the alert", style = PetalText.rowTitle)
                            if (contacts.isEmpty()) {
                                Text(
                                    "No contact yet: SOS can only be copied to the clipboard.",
                                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                                )
                            }
                            contacts.forEach { number ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(number, modifier = Modifier.weight(1f))
                                    TextButton(onClick = {
                                        app.spectra.tweaker.features.sos.EmergencySosManager.removeContact(context, number)
                                        contacts = app.spectra.tweaker.features.sos.EmergencySosManager.allContacts(context)
                                    }) { Text("Remove") }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow(
                                    icon = Icons.Rounded.Security,
                                    label = "Phone number",
                                    value = newContact,
                                    onValueChange = { newContact = it },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                )
                                TextButton(onClick = {
                                    app.spectra.tweaker.features.sos.EmergencySosManager.addContact(context, newContact)
                                    contacts = app.spectra.tweaker.features.sos.EmergencySosManager.allContacts(context)
                                    newContact = ""
                                    // GitHub build can text directly; elsewhere this is denied and SOS opens your SMS app.
                                    if (!app.spectra.tweaker.features.sos.EmergencySosManager.canSendSms(context)) {
                                        smsPermission.launch(android.Manifest.permission.SEND_SMS)
                                    }
                                }) { Text("Add") }
                            }
                        }
                    }
                }
            }

            item(key = "applock_apps") {
                var locked by remember { mutableStateOf(app.spectra.tweaker.features.applock.AppLockManager.getLockedPackages(context)) }
                var lockable by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    lockable = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val pm = context.packageManager
                    runCatching {
                        pm.getInstalledApplications(0)
                            .filter { it.packageName != context.packageName && pm.getLaunchIntentForPackage(it.packageName) != null }
                            .map { pm.getApplicationLabel(it).toString() to it.packageName }
                            .sortedBy { it.first.lowercase() }
                    }.getOrDefault(emptyList())
                    }
                }
                PetalSettingsSection(title = "Locked Apps") {
                    app.spectra.tweaker.ui.m3e.PetalRowGroup {
                        lockable.forEach { (label, pkg) ->
                            toggle(
                                icon = Icons.Rounded.Security,
                                title = label,
                                subtitle = pkg,
                                checked = pkg in locked,
                                onCheckedChange = {
                                    app.spectra.tweaker.features.applock.AppLockManager.togglePackage(context, pkg)
                                    locked = app.spectra.tweaker.features.applock.AppLockManager.getLockedPackages(context)
                                },
                            )
                        }
                    }
                }
            }

            item(key = "clipboard") {
                PetalSettingsSection(title = "Clipboard Guard") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Scheduled Wipe Timer", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("0", "Off"),
                                    ExpressiveSegmentItem("30", "30s"),
                                    ExpressiveSegmentItem("60", "60s"),
                                    ExpressiveSegmentItem("120", "2m"),
                                ),
                                selectedId = clipSecs.toString(),
                                onItemSelected = { id ->
                                    val secs = id.toIntOrNull() ?: 0
                                    scope.launch {
                                        AppPreferences.set(AppPreferences.CLIPBOARD_AUTO_CLEAR_SECS, secs)
                                        if (secs > 0) {
                                            SpectraSounds.toastText(context, "Clearing clipboard in ${secs}s", Toast.LENGTH_SHORT).show()
                                            delay(secs * 1000L)
                                            clearClipboardNow()
                                        }
                                    }
                                },
                            )
                        }
                    }
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.ContentPasteOff,
                            title = "Clear Clipboard Now",
                            subtitle = "Immediately erase sensitive OTPs & passwords",
                            actionLabel = "Wipe",
                            onClick = { clearClipboardNow() },
                        )
                    }
                }
            }

            item(key = "sensor_log") {
                PetalSettingsSection(title = "Camera & Mic Usage Log (Shizuku)") {
                    PetalRowGroup {
                        stat(icon = Icons.Rounded.CameraAlt, label = "Camera Clients", value = cameraStatus)
                        stat(icon = Icons.Rounded.Mic, label = "Audio / Mic Clients", value = micStatus)
                        action(
                            icon = Icons.Rounded.CleaningServices,
                            title = "Scan Recent Sensor Access",
                            subtitle = if (shizukuReady) "Query dumpsys media.camera & audio" else "Requires Shizuku permission",
                            actionLabel = "Scan",
                            enabled = shizukuReady,
                            onClick = {
                                scope.launch(Dispatchers.IO) {
                                    val (_, cam) = ShizukuProcessHelper.runCommandWithOutput("dumpsys media.camera | grep -iE 'Client|package' | head -n 2")
                                    val (_, mic) = ShizukuProcessHelper.runCommandWithOutput("dumpsys audio | grep -iE 'AudioRecord|client' | head -n 2")
                                    withContext(Dispatchers.Main) {
                                        cameraStatus = cam.ifBlank { "No active camera clients" }.take(55)
                                        micStatus = mic.ifBlank { "No active mic clients" }.take(55)
                                    }
                                }
                            },
                        )
                    }
                }
            }

            item(key = "standby") {
                PetalSettingsSection(title = "App Standby Buckets (Shizuku)") {
                    PetalRowGroup {
                        userApps.forEach { (name, pkg) ->
                            action(
                                icon = Icons.Rounded.Android,
                                title = name,
                                subtitle = pkg,
                                actionLabel = "Bucket",
                                enabled = shizukuReady,
                                onClick = {
                                    selectedPkg = name to pkg
                                    showBucketSheet = true
                                },
                            )
                        }
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Granular Battery & Privacy Control",
                    subtitle = "Standby buckets restrict background jobs without disabling or freezing apps.",
                    isError = false,
                )
            }
        }
    }
}
