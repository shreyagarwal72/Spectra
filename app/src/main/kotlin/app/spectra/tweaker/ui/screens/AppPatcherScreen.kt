// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import app.spectra.tweaker.features.apppatcher.AppPatcherHelper
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.PetalTooltipBox
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PatchableApp(val pkg: String, val label: String)

@Composable
fun AppPatcherScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady = ShizukuManager.isReady()

    var installedApps by remember { mutableStateOf<List<PatchableApp>>(emptyList()) }
    var selectedApp by remember { mutableStateOf<PatchableApp?>(null) }
    var selectedApkUri by remember { mutableStateOf<Uri?>(null) }
    var selectedApkName by remember { mutableStateOf<String?>(null) }
    var moduleUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    var showAppPicker by remember { mutableStateOf(false) }
    var showConfirmSheet by remember { mutableStateOf(false) }
    var appSearch by remember { mutableStateOf("") }

    var stage by remember { mutableStateOf(AppPatcherHelper.Stage.IDLE) }
    var progressText by remember { mutableStateOf<String?>(null) }
    var outcomeMessage by remember { mutableStateOf<String?>(null) }

    val isBusy = stage == AppPatcherHelper.Stage.PREPARING ||
        stage == AppPatcherHelper.Stage.PACKAGING ||
        stage == AppPatcherHelper.Stage.SIGNING ||
        stage == AppPatcherHelper.Stage.INSTALLING

    val apkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            selectedApkUri = uri
            selectedApkName = resolveDisplayName(context, uri)
            selectedApp = null
            outcomeMessage = null
        }
    }

    val modulePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            moduleUris = (moduleUris + uris).distinct()
        }
    }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            pm.getInstalledApplications(0)
                .asSequence()
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
                .map { info ->
                    val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
                    PatchableApp(info.packageName, label)
                }
                .sortedBy { it.label.lowercase() }
                .toList()
        }
    }

    val targetLabel = selectedApp?.label ?: selectedApkName ?: "No target selected"
    val targetSub = selectedApp?.pkg ?: if (selectedApkUri != null) "External APK file" else "Pick an installed app or APK file"
    val hasTarget = selectedApp != null || selectedApkUri != null

    SpectraScaffold(
        title = "App Patcher",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = spectraNavBarContentPadding(horizontal = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                PetalStatusHeroCard(
                    title = targetLabel,
                    subtitle = targetSub,
                    statusText = when {
                        isBusy -> stage.name
                        shizukuReady -> "READY"
                        else -> "SHIZUKU / ADB NEEDED"
                    },
                    icon = Icons.Rounded.Build,
                    statusActive = hasTarget && shizukuReady,
                )
            }

            item {
                PetalInfoCard(
                    icon = Icons.Rounded.Warning,
                    title = "Non-root Xposed (NPatch)",
                    subtitle = "Patches one app at a time to carry an Xposed loader without root. " +
                        "It cannot hook system processes or provide system-wide hooks. " +
                        "The patched app is re-signed, so it cannot update over the original and must be installed instead of it. " +
                        "Apps with signature or integrity checks (such as banking apps) may break.",
                )
            }

            item {
                PetalSettingsSection(title = "Target App or APK") {
                    PetalGroupRow(
                        icon = Icons.Rounded.Apps,
                        title = "Pick installed app",
                        subtitle = selectedApp?.let { "${it.label} (${it.pkg})" } ?: "Choose from user-installed apps",
                        position = PetalGroupPosition.TOP,
                        onClick = { if (!isBusy) showAppPicker = true },
                    )
                    PetalGroupRow(
                        icon = Icons.Rounded.FolderOpen,
                        title = "Pick APK file",
                        subtitle = selectedApkName ?: "Select an .apk from storage",
                        position = PetalGroupPosition.BOTTOM,
                        onClick = {
                            if (!isBusy) {
                                apkPicker.launch(arrayOf("application/vnd.android.package-archive"))
                            }
                        },
                    )
                }
            }

            item {
                PetalSettingsSection(title = "Xposed Modules (Optional)") {
                    PetalGroupRow(
                        icon = Icons.Rounded.Extension,
                        title = "Add Xposed module APKs",
                        subtitle = if (moduleUris.isEmpty()) {
                            "No modules embedded (local mode)"
                        } else {
                            "${moduleUris.size} module(s) selected for embedding"
                        },
                        position = if (moduleUris.isEmpty()) PetalGroupPosition.SINGLE else PetalGroupPosition.TOP,
                        onClick = {
                            if (!isBusy) {
                                modulePicker.launch(arrayOf("application/vnd.android.package-archive"))
                            }
                        },
                    )
                    moduleUris.forEachIndexed { index, uri ->
                        val name = remember(uri) { resolveDisplayName(context, uri) }
                        PetalGroupRow(
                            icon = Icons.Rounded.Extension,
                            title = name,
                            subtitle = "Embedded module #${index + 1}",
                            position = petalGroupPositionFor(index + 1, moduleUris.size + 1),
                            onClick = {
                                if (!isBusy) {
                                    moduleUris = moduleUris.filterNot { it == uri }
                                }
                            },
                            trailing = {
                                PetalTooltipBox(tooltipText = "Remove embedded module") {
                                    IconButton(
                                        onClick = {
                                            if (!isBusy) {
                                                moduleUris = moduleUris.filterNot { it == uri }
                                            }
                                        },
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove module")
                                    }
                                }
                            },
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PetalButton(
                        onClick = { showConfirmSheet = true },
                        enabled = hasTarget && shizukuReady && !isBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (isBusy) "Patching…" else "Patch & Install", style = PetalText.button)
                    }
                    if (moduleUris.isNotEmpty()) {
                        PetalTonalButton(
                            onClick = { moduleUris = emptyList() },
                            enabled = !isBusy,
                        ) {
                            Text("Clear Modules", style = PetalText.button)
                        }
                    }
                }
            }

            if (progressText != null || outcomeMessage != null) {
                item {
                    PetalInfoCard(
                        icon = if (stage == AppPatcherHelper.Stage.ERROR) Icons.Rounded.Warning else Icons.Rounded.Info,
                        title = if (stage == AppPatcherHelper.Stage.ERROR) "Patching Error" else "Status",
                        subtitle = outcomeMessage ?: progressText.orEmpty(),
                        isError = stage == AppPatcherHelper.Stage.ERROR,
                    )
                }
            }

            if (!shizukuReady) {
                item {
                    PetalInfoCard(
                        icon = Icons.Rounded.Info,
                        title = "Shizuku or ADB Required",
                        subtitle = "App Patcher needs Shizuku or Spectra ADB to install the re-signed APK with pm install.",
                        isError = true,
                        actionLabel = "Grant Shizuku",
                        onAction = {
                            runCatching { ShizukuManager.requestPermission() }
                                .onFailure {
                                    context.packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")?.let {
                                        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(it)
                                    }
                                }
                        },
                    )
                }
            }
        }
    }

    if (showAppPicker) {
        PetalBottomSheet(
            onDismissRequest = { showAppPicker = false },
            title = "Select Target App",
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PetalGroupTextFieldRow(
                    value = appSearch,
                    onValueChange = { appSearch = it },
                    label = "Search apps",
                    icon = Icons.Rounded.Search,
                    position = PetalGroupPosition.SINGLE,
                )
                val filtered = installedApps.filter {
                    appSearch.isBlank() ||
                        it.label.contains(appSearch, ignoreCase = true) ||
                        it.pkg.contains(appSearch, ignoreCase = true)
                }.take(80)
                filtered.forEachIndexed { idx, app ->
                    PetalGroupRow(
                        icon = Icons.Rounded.Apps,
                        title = app.label,
                        subtitle = app.pkg,
                        position = petalGroupPositionFor(idx, filtered.size),
                        onClick = {
                            selectedApp = app
                            selectedApkUri = null
                            selectedApkName = null
                            outcomeMessage = null
                            showAppPicker = false
                        },
                    )
                }
            }
        }
    }

    if (showConfirmSheet) {
        PetalBottomSheet(
            onDismissRequest = { showConfirmSheet = false },
            title = "Confirm Patch & Install",
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Target: $targetLabel ($targetSub)\n\n" +
                        "• The patched APK will be re-signed and cannot update over the original app.\n" +
                        "• Apps with signature or integrity checks (such as banking apps) may break.\n" +
                        "• Your original APK file will not be modified or deleted.",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PetalTonalButton(
                        onClick = { showConfirmSheet = false },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Cancel", style = PetalText.button)
                    }
                    Spacer(Modifier.width(4.dp))
                    PetalButton(
                        onClick = {
                            showConfirmSheet = false
                            outcomeMessage = null
                            scope.launch {
                                val res = AppPatcherHelper.patchAndInstall(
                                    context = context,
                                    targetPackage = selectedApp?.pkg,
                                    targetApkUri = selectedApkUri,
                                    moduleUris = moduleUris,
                                    onProgress = { s, msg ->
                                        stage = s
                                        progressText = msg
                                    },
                                )
                                outcomeMessage = res.message
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Proceed", style = PetalText.button)
                    }
                }
            }
        }
    }
}

private fun resolveDisplayName(context: android.content.Context, uri: Uri): String {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) {
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) return c.getString(idx) ?: uri.lastPathSegment ?: "app.apk"
        }
    }
    return uri.lastPathSegment ?: "app.apk"
}
