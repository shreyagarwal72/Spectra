// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.pm.ApplicationInfo
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.Text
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
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.shizuku.ShizukuManager
import com.coolappstore.spectra.shizuku.ShizukuProcessHelper
import com.coolappstore.spectra.ui.m3e.ExpressiveButtonGroup
import com.coolappstore.spectra.ui.m3e.ExpressiveSegmentItem
import com.coolappstore.spectra.ui.m3e.PetalBottomSheet
import com.coolappstore.spectra.ui.m3e.PetalGroupContainerCard
import com.coolappstore.spectra.ui.m3e.PetalGroupPosition
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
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
        Toast.makeText(context, "Clipboard cleared", Toast.LENGTH_SHORT).show()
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
                                    Toast.makeText(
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
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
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
                                            Toast.makeText(context, "Clearing clipboard in ${secs}s", Toast.LENGTH_SHORT).show()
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
