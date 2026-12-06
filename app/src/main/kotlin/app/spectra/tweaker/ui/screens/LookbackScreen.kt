// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.utils.SpectraSounds
import app.spectra.tweaker.ui.m3e.PetalLinearProgress
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.lookback.ApkInfo
import app.spectra.tweaker.features.lookback.LookbackHelper
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun LookbackScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    var selectedApk by remember { mutableStateOf<ApkInfo?>(null) }
    var busy by remember { mutableStateOf(false) }
    var resultLog by remember { mutableStateOf("") }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            resultLog = ""
            val res = withContext(Dispatchers.IO) { LookbackHelper.inspectPickedApk(context, uri) }
            busy = false
            res.onSuccess { selectedApk = it }
                .onFailure {
                    selectedApk = null
                    resultLog = it.message ?: "Failed to read APK"
                    SpectraSounds.toastText(context, resultLog, Toast.LENGTH_LONG).show()
                }
        }
    }

    SpectraScaffold(
        title = "LookBack",
        subtitle = "Downgrade apps without uninstalling",
        pageKey = "lookback",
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
                    title = "APK Downgrader",
                    subtitle = "Install older APK versions via pm install -r -d",
                    statusText = if (shizukuReady) "Shizuku Ready" else "Shizuku Needed",
                    icon = Icons.Rounded.History,
                    statusActive = shizukuReady,
                )
            }

            if (!shizukuReady) {
                item(key = "warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Shizuku Required",
                        subtitle = "Grant Shizuku permission to perform package downgrades.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            item(key = "picker") {
                PetalSettingsSection(title = "Select Target APK") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Choose an APK with matching signing keys. Data is preserved when downgrade succeeds.",
                                style = PetalText.rowSubtitle,
                            )
                            PetalButton(
                                enabled = !busy,
                                onClick = {
                                    picker.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.FolderOpen, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Pick APK File")
                            }
                            if (busy) {
                                PetalLinearProgress(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
            }

            selectedApk?.let { info ->
                item(key = "details") {
                    PetalSettingsSection(title = "Package Summary") {
                        PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(info.appLabel, style = PetalText.rowTitle)
                                Text(
                                    text = "Package: ${info.packageName}\n" +
                                        "Target: ${info.versionName} (${info.versionCode})\n" +
                                        "Installed: ${info.installedVersionName ?: "Not installed"} " +
                                        (info.installedVersionCode?.let { "($it)" } ?: "") + "\n" +
                                        "Size: ${"%.2f".format(info.fileSizeBytes / (1024f * 1024f))} MB",
                                    style = PetalText.rowSubtitle.copy(fontFamily = FontFamily.Monospace),
                                )
                                PetalButton(
                                    enabled = shizukuReady && !busy,
                                    onClick = {
                                        scope.launch {
                                            busy = true
                                            val (ok, msg) = withContext(Dispatchers.IO) {
                                                LookbackHelper.installDowngrade(info)
                                            }
                                            busy = false
                                            selectedApk = null
                                            resultLog = msg
                                            SpectraSounds.toastText(
                                                context,
                                                if (ok) "Installed successfully" else "Install failed",
                                                Toast.LENGTH_LONG
                                            ).show()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Rounded.InstallMobile, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Install / Downgrade")
                                }
                            }
                        }
                    }
                }
            }

            if (resultLog.isNotBlank()) {
                item(key = "result") {
                    PetalInfoCard(
                        icon = Icons.Rounded.History,
                        title = "Install Output",
                        subtitle = resultLog,
                        isError = !resultLog.contains("Success", ignoreCase = true),
                    )
                }
            }
        }
    }
}
