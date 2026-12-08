// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.systemsettings.SettingsNamespace
import app.spectra.tweaker.features.systemsettings.SystemSettingsRepository
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Keys import never touches: changing them could cut Spectra's shell, input or accessibility. */
private val RAW_PROTECTED = setOf(
    "adb_enabled", "adb_wifi_enabled", "development_settings_enabled", "accessibility_enabled",
    "enabled_accessibility_services", "enabled_notification_listeners", "default_input_method",
    "enabled_input_methods", "android_id", "device_provisioned", "user_setup_complete", "bluetooth_address",
)

private data class RawEdit(val ns: SettingsNamespace, val key: String, val value: String, val isNew: Boolean)

@Composable
fun RawSettingsEditorScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shellReady by ShizukuManager.readyFlow.collectAsState()
    val favRaw by AppPreferences.get(AppPreferences.SYSTEM_TUNER_RAW_FAVORITES, "").collectAsState("")
    val favorites = remember(favRaw) { favRaw.split(',').filter { it.isNotBlank() }.toSet() }

    var ns by remember { mutableStateOf(SettingsNamespace.GLOBAL) }
    var entries by remember { mutableStateOf<Map<String, String>?>(null) }
    var query by remember { mutableStateOf("") }
    var favOnly by remember { mutableStateOf(false) }
    var edit by remember { mutableStateOf<RawEdit?>(null) }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember { mutableStateOf<List<Triple<SettingsNamespace, String, String?>>?>(null) }
    var loading by remember { mutableStateOf(false) }

    suspend fun reload() {
        loading = true
        entries = SystemSettingsRepository.list(ns)
        loading = false
    }
    LaunchedEffect(ns, shellReady) { reload() }

    fun toggleFav(id: String) = scope.launch {
        val next = if (id in favorites) favorites - id else favorites + id
        AppPreferences.set(AppPreferences.SYSTEM_TUNER_RAW_FAVORITES, next.joinToString(","))
    }

    fun write(n: SettingsNamespace, key: String, value: String?) = scope.launch {
        val res = SystemSettingsRepository.write(n, key, value, context)
        SpectraSounds.toastText(context, "$key: ${res.message}", Toast.LENGTH_SHORT).show()
        reload()
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val root = JSONObject()
                    for (n in SettingsNamespace.entries) {
                        val table = SystemSettingsRepository.list(n) ?: continue
                        root.put(n.shell, JSONObject().apply { table.forEach { (k, v) -> put(k, v) } })
                    }
                    context.contentResolver.openOutputStream(uri)?.use { it.write(root.toString(2).toByteArray()) } != null
                }.getOrDefault(false)
            }
            SpectraSounds.toastText(context, if (ok) "Exported settings" else "Export failed", Toast.LENGTH_SHORT).show()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
                    val root = JSONObject(text)
                    val out = ArrayList<Triple<SettingsNamespace, String, String?>>()
                    for (n in SettingsNamespace.entries) {
                        val table = root.optJSONObject(n.shell) ?: continue
                        val live = SystemSettingsRepository.list(n).orEmpty()
                        for (k in table.keys()) {
                            if (!SystemSettingsRepository.KEY_REGEX.matches(k) || k in RAW_PROTECTED) continue
                            val v = if (table.isNull(k)) null else table.optString(k)
                            if (live[k] != v) out += Triple(n, k, v)
                        }
                    }
                    out
                }.getOrNull()
            }
            if (parsed == null) SpectraSounds.toastText(context, "Not a Spectra settings export", Toast.LENGTH_SHORT).show()
            else pendingImport = parsed
        }
    }

    val filtered = remember(entries, query, favOnly, favorites, ns) {
        entries.orEmpty().filter { (k, v) ->
            (!favOnly || "${ns.shell}/$k" in favorites) &&
                (query.isBlank() || k.contains(query, true) || v.contains(query, true))
        }.toList()
    }

    SpectraScaffold(
        title = "Raw settings",
        subtitle = "Edit any system, secure or global key",
        pageKey = "raw_settings",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (entries == null && !loading) item(key = "noshell") {
                PetalInfoCard(
                    icon = Icons.Rounded.Warning, isError = true,
                    title = "Shell access needed",
                    subtitle = "Listing every key needs Shizuku, wireless ADB or root (Android hides most keys from apps).",
                    actionLabel = "Grant", onAction = { ShizukuManager.requestPermission() },
                )
            }
            item(key = "ns") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 8.dp)) {
                    items(SettingsNamespace.entries.toList()) { n ->
                        PetalFilterChip(selected = ns == n, onClick = { ns = n }, label = { Text(n.shell, style = PetalText.chip) })
                    }
                    item {
                        PetalFilterChip(selected = favOnly, onClick = { favOnly = !favOnly }, label = { Text("Favourites", style = PetalText.chip) },
                            leadingIcon = { Icon(Icons.Rounded.Star, null, Modifier.size(18.dp)) })
                    }
                }
            }
            item(key = "search") {
                PetalGroupTextFieldRow(icon = Icons.Rounded.Search, label = "Search keys or values", value = query, onValueChange = { query = it })
            }
            item(key = "actions") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    PetalTonalButton(onClick = { edit = RawEdit(ns, "", "", isNew = true) }) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Text(" Add")
                    }
                    PetalTonalButton(onClick = { exportLauncher.launch("spectra-settings.json") }) {
                        Icon(Icons.Rounded.Upload, null, Modifier.size(18.dp)); Text(" Export")
                    }
                    PetalTonalButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }) {
                        Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)); Text(" Import")
                    }
                }
            }
            item(key = "count") {
                Text(if (loading) "Loading..." else "${filtered.size} keys", style = PetalText.caption, modifier = Modifier.padding(start = 4.dp))
            }
            items(filtered.size, key = { "${ns.shell}/${filtered[it].first}" }) { i ->
                val (k, v) = filtered[i]
                val id = "${ns.shell}/$k"
                PetalGroupContainerCard(position = petalGroupPositionFor(i, filtered.size)) {
                    Row(
                        Modifier.fillMaxWidth().clickable { edit = RawEdit(ns, k, v, isNew = false) }.padding(start = 16.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(k, style = PetalText.rowTitle, fontFamily = FontFamily.Monospace, maxLines = 1)
                            Text(v, style = PetalText.caption, fontFamily = FontFamily.Monospace, maxLines = 2,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { toggleFav(id) }) {
                            Icon(if (id in favorites) Icons.Rounded.Star else Icons.Rounded.StarBorder, "Favourite $k")
                        }
                    }
                }
            }
        }
    }

    edit?.let { e ->
        var key by remember(e) { mutableStateOf(e.key) }
        var value by remember(e) { mutableStateOf(e.value) }
        PetalDialog(
            onDismissRequest = { edit = null },
            title = if (e.isNew) "Add ${e.ns.shell} key" else e.key,
            confirmText = "Save",
            onConfirm = {
                val k = key.trim()
                if (!SystemSettingsRepository.KEY_REGEX.matches(k)) {
                    SpectraSounds.toastText(context, "Invalid key name", Toast.LENGTH_SHORT).show()
                } else {
                    edit = null
                    write(e.ns, k, value)
                }
            },
        ) {
            if (e.isNew) PetalGroupTextFieldRow(icon = Icons.Rounded.Key, label = "Key", value = key, onValueChange = { key = it },
                position = PetalGroupPosition.TOP)
            Spacer(Modifier.size(8.dp))
            PetalGroupTextFieldRow(icon = Icons.Rounded.Edit, label = "Value", value = value, onValueChange = { value = it },
                singleLine = false, position = if (e.isNew) PetalGroupPosition.BOTTOM else PetalGroupPosition.SINGLE)
            if (!e.isNew) {
                Spacer(Modifier.size(8.dp))
                PetalTonalButton(onClick = { edit = null; confirmDelete = e.key }) { Text("Delete key") }
            }
            if (e.key in RAW_PROTECTED) Text("Changing this key can cut Spectra's shell, input or accessibility access.",
                style = PetalText.caption, color = MaterialTheme.colorScheme.error)
            Text("The old value is backed up; undo or restore it from System Tuner.", style = PetalText.caption)
        }
    }

    confirmDelete?.let { k ->
        PetalDialog(
            onDismissRequest = { confirmDelete = null },
            title = "Delete $k?",
            confirmText = "Delete",
            onConfirm = { confirmDelete = null; write(ns, k, null) },
        ) { Text("Android falls back to its default. The value is backed up first.", style = PetalText.dialogBody) }
    }

    pendingImport?.let { list ->
        PetalDialog(
            onDismissRequest = { pendingImport = null },
            title = "Import ${list.size} changes?",
            confirmText = "Import",
            onConfirm = {
                pendingImport = null
                scope.launch {
                    var ok = 0
                    for ((n, k, v) in list) if (SystemSettingsRepository.write(n, k, v, context).ok) ok++
                    SpectraSounds.toastText(context, "Imported $ok of ${list.size}", Toast.LENGTH_LONG).show()
                    reload()
                }
            },
        ) {
            Text("Only keys that differ are written; protected keys (ADB, accessibility, input) are skipped. Each old value is backed up.",
                style = PetalText.dialogBody)
            list.take(8).forEach { (n, k, _) -> Text("${n.shell}/$k", style = PetalText.caption, fontFamily = FontFamily.Monospace) }
            if (list.size > 8) Text("and ${list.size - 8} more", style = PetalText.caption)
        }
    }
}
