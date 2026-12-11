// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import app.spectra.tweaker.ui.m3e.PetalLinearProgress
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.debloater.DebloatAppItem
import app.spectra.tweaker.features.debloater.DebloaterHelper
import app.spectra.tweaker.features.debloater.UadEntry
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DebloaterScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    var loading by remember { mutableStateOf(true) }
    var uadMap by remember { mutableStateOf<Map<String, UadEntry>>(emptyMap()) }
    var itemsList by remember { mutableStateOf<List<DebloatAppItem>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var selectedTier by remember { mutableStateOf("Recommended") }
    var activeItem by remember { mutableStateOf<DebloatAppItem?>(null) }
    var selectedPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var stateFilter by remember { mutableStateOf("any") }
    var listFilter by remember { mutableStateOf("All") }
    var pendingAction by remember { mutableStateOf<Pair<DebloaterHelper.Action, List<String>>?>(null) }
    var running by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var summary by remember { mutableStateOf<String?>(null) }
    var undoAvailable by remember { mutableStateOf(DebloaterHelper.hasUndo(context)) }
    val protectedSet = remember { DebloaterHelper.protectedPackages(context) }

    fun reload(forceDb: Boolean = false) {
        scope.launch {
            loading = true
            val (db, apps) = withContext(Dispatchers.IO) {
                val map = if (uadMap.isEmpty() || forceDb) DebloaterHelper.loadDatabase(context, forceDb) else uadMap
                val list = DebloaterHelper.loadPackages(context, map)
                map to list
            }
            uadMap = db
            itemsList = apps
            selectedPkgs = emptySet()
            loading = false
        }
    }

    fun runBatch(action: DebloaterHelper.Action, pkgs: List<String>) {
        scope.launch {
            running = 0 to pkgs.size
            val res = withContext(Dispatchers.IO) {
                DebloaterHelper.applyBatch(context, pkgs, action) { d, t -> running = d to t }
            }
            running = null
            val ok = res.count { it.ok }
            val bad = res.filterNot { it.ok }
            summary = buildString {
                append(if (action == DebloaterHelper.Action.DISABLE) "Disabled" else "Uninstalled")
                append(" $ok of ${res.size}")
                bad.take(5).forEach { append("\n• ${it.packageName}: ${it.message.take(80).ifBlank { "failed" }}") }
                if (bad.size > 5) append("\n…and ${bad.size - 5} more")
            }
            undoAvailable = DebloaterHelper.hasUndo(context)
            reload(false)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val json = DebloaterHelper.exportPackagesJson(itemsList)
            context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            withContext(Dispatchers.Main) {
                SpectraSounds.toastText(context, "Exported debloat profile", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null || !shizukuReady) return@rememberLauncherForActivityResult
        scope.launch {
            val count = withContext(Dispatchers.IO) {
                val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val entries = DebloaterHelper.parseImportedPackages(json)
                entries.forEach { (pkg, state) ->
                    if (pkg in protectedSet) return@forEach
                    if (state == "uninstalled") DebloaterHelper.uninstallForUser(pkg)
                    else DebloaterHelper.setPackageEnabled(pkg, enable = false)
                }
                entries.size
            }
            SpectraSounds.toastText(context, "Applied $count imported entries", Toast.LENGTH_SHORT).show()
            reload(false)
        }
    }

    LaunchedEffect(Unit) { reload(false) }

    val listCategories = remember(uadMap) {
        listOf("All") + uadMap.values.map { it.list }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filtered = remember(itemsList, query, selectedTier, stateFilter, listFilter) {
        itemsList.filter { item ->
            val tierMatch = when (selectedTier) {
                "All" -> true
                else -> item.removalTier.equals(selectedTier, ignoreCase = true)
            }
            val stateMatch = when (stateFilter) {
                "enabled" -> item.isInstalled && !item.isDisabled
                "disabled" -> item.isInstalled && item.isDisabled
                "removed" -> !item.isInstalled
                else -> true
            }
            val listMatch = listFilter == "All" || item.listCategory.equals(listFilter, ignoreCase = true)
            val queryMatch = query.isBlank() ||
                item.appName.contains(query, ignoreCase = true) ||
                item.packageName.contains(query, ignoreCase = true)
            tierMatch && stateMatch && listMatch && queryMatch
        }
    }

    pendingAction?.let { (action, pkgs) ->
        val risky = itemsList.filter { it.packageName in pkgs && it.removalTier in setOf("Expert", "Unsafe") }
        val unsafe = risky.count { it.removalTier == "Unsafe" }
        PetalDialog(
            onDismissRequest = { pendingAction = null },
            title = (if (action == DebloaterHelper.Action.DISABLE) "Disable " else "Uninstall ") + "${pkgs.size} app(s)?",
            confirmText = if (action == DebloaterHelper.Action.DISABLE) "Disable" else "Uninstall",
            onConfirm = { pendingAction = null; runBatch(action, pkgs) },
        ) {
            Text(
                buildString {
                    append("Apps are removed for your user only (pm uninstall -k --user 0) and can be restored with Undo or Restore.")
                    if (risky.isNotEmpty()) append("\n\n${risky.size} are Expert/Unsafe tier — removing them can break calls, boot or the UI.")
                    if (unsafe > 0) append(" $unsafe are marked Unsafe; make sure you have a backup/export first.")
                },
                style = PetalText.rowSubtitle,
            )
        }
    }

    summary?.let { msg ->
        PetalDialog(
            onDismissRequest = { summary = null },
            title = "Done",
            confirmText = "OK",
            onConfirm = { summary = null },
            dismissText = null,
        ) { Text(msg, style = PetalText.rowSubtitle) }
    }

    activeItem?.let { item ->
        PetalBottomSheet(
            onDismissRequest = { activeItem = null },
            title = item.appName,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "${item.packageName} • Tier: ${item.removalTier}" +
                        if (item.listCategory.isNotBlank()) " (${item.listCategory})" else "",
                    style = PetalText.rowSubtitle.copy(fontFamily = FontFamily.Monospace),
                )
                Text(
                    text = item.description.ifBlank { "No UAD description available for this package." },
                    style = PetalText.rowSubtitle,
                )
                item.links.forEach { url ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(SpectraIcons.AutoMirrored.OpenInNew, contentDescription = null)
                        Text(
                            text = url,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.primary,
                            style = PetalText.rowSubtitle,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (item.isInstalled) {
                        PetalTonalButton(
                            enabled = shizukuReady && item.packageName !in protectedSet,
                            onClick = {
                                scope.launch {
                                    val (ok, msg) = withContext(Dispatchers.IO) {
                                        DebloaterHelper.setPackageEnabled(item.packageName, item.isDisabled)
                                    }
                                    SpectraSounds.toastText(context, msg.ifBlank { if (ok) "Done" else "Failed" }, Toast.LENGTH_SHORT).show()
                                    activeItem = null
                                    reload(false)
                                }
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(if (item.isDisabled) SpectraIcons.CheckCircle else SpectraIcons.Block, null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (item.isDisabled) "Enable" else "Disable")
                        }
                        PetalButton(
                            enabled = shizukuReady && item.packageName !in protectedSet,
                            onClick = {
                                pendingAction = DebloaterHelper.Action.UNINSTALL to listOf(item.packageName)
                                activeItem = null
                            },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(SpectraIcons.DeleteSweep, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Uninstall")
                        }
                    } else {
                        PetalButton(
                            enabled = shizukuReady,
                            onClick = {
                                scope.launch {
                                    val (ok, msg) = withContext(Dispatchers.IO) {
                                        DebloaterHelper.reinstallExisting(item.packageName)
                                    }
                                    SpectraSounds.toastText(context, msg.ifBlank { if (ok) "Restored" else "Failed" }, Toast.LENGTH_SHORT).show()
                                    activeItem = null
                                    reload(false)
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(SpectraIcons.RestoreFromTrash, null)
                            Spacer(Modifier.width(8.dp))
                            Text("Restore (install-existing)")
                        }
                    }
                }
            }
        }
    }

    SpectraScaffold(
        title = "Debloater",
        subtitle = "UAD-backed system app manager",
        pageKey = "debloater",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(SpectraIcons.FileUpload, "Export JSON", onClick = {
                exportLauncher.launch("spectra-debloat-backup.json")
            })
            HeaderActionIcon(SpectraIcons.FileDownload, "Import JSON", onClick = {
                importLauncher.launch(arrayOf("application/json", "*/*"))
            })
            HeaderActionIcon(SpectraIcons.Refresh, "Refresh UAD Database", onClick = { reload(true) })
        },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "${itemsList.size} Packages",
                    subtitle = "${uadMap.size} UAD signatures loaded",
                    statusText = if (shizukuReady) "Shizuku Ready" else "Shizuku Needed",
                    icon = SpectraIcons.DeleteSweep,
                    statusActive = shizukuReady,
                )
            }

            if (!shizukuReady) {
                item(key = "warn") {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Shizuku Required",
                        subtitle = "Grant Shizuku permission to disable, uninstall, or restore system apps.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            item(key = "search") {
                PetalGroupTextFieldRow(
                    icon = SpectraIcons.Search,
                    label = "Search apps or packages",
                    value = query,
                    onValueChange = { query = it },
                )
            }

            item(key = "tiers") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("Recommended", "Advanced", "Expert", "Unsafe", "Unlisted", "All").forEach { tier ->
                        PetalFilterChip(
                            selected = selectedTier == tier,
                            onClick = { selectedTier = tier },
                            label = { Text(tier) },
                        )
                    }
                }
            }

            item(key = "state_filters") {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("any" to "Any state", "enabled" to "Enabled", "disabled" to "Disabled", "removed" to "Uninstalled")
                        .forEach { (id, label) ->
                            PetalFilterChip(selected = stateFilter == id, onClick = { stateFilter = id }, label = { Text(label) })
                        }
                }
            }

            if (listCategories.size > 2) {
                item(key = "list_filters") {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listCategories.forEach { cat ->
                            PetalFilterChip(selected = listFilter == cat, onClick = { listFilter = cat }, label = { Text(cat) })
                        }
                    }
                }
            }

            if (undoAvailable) {
                item(key = "undo") {
                    PetalInfoCard(
                        icon = SpectraIcons.RestoreFromTrash,
                        title = "Last batch can be undone",
                        subtitle = "Re-enables or restores the apps from your most recent disable/uninstall.",
                        actionLabel = "Undo",
                        onAction = {
                            if (shizukuReady) scope.launch {
                                val res = withContext(Dispatchers.IO) { DebloaterHelper.undoLastBatch(context) }
                                undoAvailable = DebloaterHelper.hasUndo(context)
                                summary = "Restored ${res.count { it.ok }} of ${res.size}"
                                reload(false)
                            }
                        },
                    )
                }
            }

            running?.let { (d, t) ->
                item(key = "running") {
                    PetalInfoCard(icon = SpectraIcons.DeleteSweep, title = "Working…", subtitle = "$d of $t")
                }
            }

            if (loading) {
                item(key = "loading") { PetalLinearProgress(modifier = Modifier.fillMaxWidth()) }
            }

            item(key = "select_all") {
                val selectable = filtered.filter { it.isInstalled && it.packageName !in protectedSet && it.removalTier != "Unsafe" }
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedPkgs = if (selectedPkgs.size == selectable.size && selectable.isNotEmpty()) emptySet()
                                else selectable.map { it.packageName }.toSet()
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(SpectraIcons.SelectAll, null)
                        Column(Modifier.weight(1f)) {
                            Text("Select all in view (${selectable.size})", style = PetalText.rowTitle)
                            Text("Skips protected apps and the Unsafe tier • ${filtered.size} shown", style = PetalText.rowSubtitle)
                        }
                    }
                }
            }

            if (selectedPkgs.isNotEmpty()) {
                item(key = "batch_bar") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PetalTonalButton(
                                enabled = shizukuReady,
                                onClick = { pendingAction = DebloaterHelper.Action.DISABLE to selectedPkgs.toList() },
                                modifier = Modifier.weight(1f),
                            ) { Text("Disable (${selectedPkgs.size})") }
                            PetalButton(
                                enabled = shizukuReady,
                                onClick = { pendingAction = DebloaterHelper.Action.UNINSTALL to selectedPkgs.toList() },
                                modifier = Modifier.weight(1f),
                            ) { Text("Uninstall (${selectedPkgs.size})") }
                        }
                    }
                }
            }

            itemsIndexed(filtered, key = { _, it -> it.packageName }) { index, item ->
                val badge = buildString {
                    append(item.removalTier)
                    if (item.packageName in protectedSet) append(" • Protected")
                    if (!item.isInstalled) append(" • Uninstalled")
                    else if (item.isDisabled) append(" • Disabled")
                }
                PetalGroupContainerCard(position = petalGroupPositionFor(index, filtered.size)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { activeItem = item }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(item.appName, style = PetalText.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                item.packageName,
                                style = PetalText.rowSubtitle.copy(fontFamily = FontFamily.Monospace),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                badge,
                                style = PetalText.rowSubtitle,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Checkbox(
                            enabled = item.isInstalled && item.packageName !in protectedSet,
                            checked = item.packageName in selectedPkgs,
                            onCheckedChange = { checked ->
                                selectedPkgs = if (checked) selectedPkgs + item.packageName else selectedPkgs - item.packageName
                            },
                        )
                    }
                }
            }
        }
    }
}
