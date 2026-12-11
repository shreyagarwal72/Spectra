// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Environment
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Text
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
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.SpectraSearchField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private data class AuditedApp(
    val name: String,
    val packageName: String,
    val versionName: String,
    val sourceDir: String,
    val sizeMb: Float,
    val requestedPerms: List<String>,
    val dangerousCount: Int,
)

@Composable
fun ApkAuditorScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var apps by remember { mutableStateOf<List<AuditedApp>>(emptyList()) }
    var selectedApp by remember { mutableStateOf<AuditedApp?>(null) }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val flags = PackageManager.GET_PERMISSIONS
            val installed = runCatching { pm.getInstalledPackages(flags) }.getOrDefault(emptyList())
            val dangerousKeywords = listOf("CAMERA", "RECORD_AUDIO", "LOCATION", "CONTACTS", "READ_SMS", "CALL_LOG", "READ_PHONE_STATE", "STORAGE", "MEDIA")
            val parsed = installed.mapNotNull { pkg: PackageInfo ->
                val ai = pkg.applicationInfo ?: return@mapNotNull null
                if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0) return@mapNotNull null
                val label = runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(pkg.packageName)
                val perms = pkg.requestedPermissions?.toList() ?: emptyList()
                val dangerous = perms.count { p -> dangerousKeywords.any { k -> p.contains(k) } }
                val fileSize = runCatching { File(ai.sourceDir).length() / (1024f * 1024f) }.getOrDefault(0f)
                AuditedApp(
                    name = label,
                    packageName = pkg.packageName,
                    versionName = pkg.versionName ?: "—",
                    sourceDir = ai.sourceDir,
                    sizeMb = fileSize,
                    requestedPerms = perms,
                    dangerousCount = dangerous,
                )
            }.sortedByDescending { it.dangerousCount }
            withContext(Dispatchers.Main) { apps = parsed }
        }
    }

    val filtered = remember(apps, query) {
        if (query.isBlank()) apps
        else apps.filter { it.name.contains(query, true) || it.packageName.contains(query, true) }
    }

    selectedApp?.let { app ->
        PetalBottomSheet(
            onDismissRequest = { selectedApp = null },
            title = app.name,
        ) {
            val topPerms = app.requestedPerms
                .map { it.substringAfterLast('.') }
                .take(12)
                .joinToString(", ")
            Text(
                "${app.packageName} · v${app.versionName} (${"%.1f".format(app.sizeMb)} MB)\n\n" +
                    "Permissions (${app.requestedPerms.size}, ${app.dangerousCount} sensitive):\n" +
                    topPerms.ifEmpty { "None declared" },
                style = PetalText.dialogBody,
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PetalTonalButton(
                    onClick = { selectedApp = null },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Close", style = PetalText.button)
                }
                PetalButton(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            val ok = runCatching {
                                val outDir = File(
                                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                                    "Spectra"
                                ).also { it.mkdirs() }
                                val outFile = File(outDir, "${app.packageName}_${app.versionName}.apk")
                                File(app.sourceDir).copyTo(outFile, overwrite = true)
                            }.isSuccess
                            withContext(Dispatchers.Main) {
                                SpectraSounds.toastText(
                                    context,
                                    if (ok) "Saved to Downloads/Spectra/" else "Failed to extract APK",
                                    Toast.LENGTH_LONG,
                                ).show()
                                selectedApp = null
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Extract APK", style = PetalText.button)
                }
            }
        }
    }

    SpectraScaffold(
        title = "APK & Permission Auditor",
        subtitle = "${apps.size} user apps scanned",
        pageKey = "apk_auditor",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "APK Extractor & Auditor",
                    subtitle = "Audit sensitive permissions and export clean base APKs to Downloads/Spectra",
                    statusText = "${apps.size} apps",
                    icon = SpectraIcons.Security,
                    statusActive = apps.isNotEmpty(),
                )
            }

            item(key = "search") {
                SpectraSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Filter apps by name or package…",
                )
            }

            item(key = "apps") {
                PetalSettingsSection(title = "Installed Apps (${filtered.size})") {
                    PetalRowGroup {
                        filtered.take(80).forEach { app ->
                            action(
                                icon = if (app.dangerousCount >= 4) SpectraIcons.Security else SpectraIcons.Android,
                                title = app.name,
                                subtitle = "${app.dangerousCount} sensitive perms · ${"%.1f".format(app.sizeMb)} MB · v${app.versionName}",
                                actionLabel = "Inspect",
                                onClick = { selectedApp = app },
                            )
                        }
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = SpectraIcons.Info,
                    title = "Local Privacy Audit",
                    subtitle = "Apps are sorted by sensitive permission count (Camera, Mic, Location, Contacts, SMS). Tap Inspect to view permissions or export the APK.",
                    isError = false,
                )
            }
        }
    }
}
