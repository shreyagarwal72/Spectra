// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.material3.HorizontalFloatingToolbar
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.DateUtils
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import app.spectra.tweaker.features.debloater.AppIconCache
import app.spectra.tweaker.features.debloater.BatchRecord
import app.spectra.tweaker.features.debloater.DebloatAction
import app.spectra.tweaker.features.debloater.DebloaterViewModel
import app.spectra.tweaker.features.debloater.PackageEntry
import app.spectra.tweaker.features.debloater.RemovalTier
import app.spectra.tweaker.features.debloater.StateFilter
import app.spectra.tweaker.features.debloater.UadSource
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalConnectedButtonGroup
import app.spectra.tweaker.ui.m3e.PetalConnectedButtonItem
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalLinearProgress
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraIcons
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DebloaterScreen(navController: NavController, vm: DebloaterViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by vm.state.collectAsStateWithLifecycle()

    var sheetPackage by remember { mutableStateOf<String?>(null) }
    var showHistory by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { ShizukuManager.refreshState() }
    LaunchedEffect(Unit) {
        vm.messages.collect { SpectraSounds.toastText(context, it, Toast.LENGTH_SHORT).show() }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(vm.exportJson().toByteArray()) } != null
            }.getOrDefault(false)
            withContext(Dispatchers.Main) {
                SpectraSounds.toastText(context, if (ok) "Exported debloat backup" else "Could not write the file", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val text = runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } }.getOrNull()
            if (text.isNullOrBlank()) {
                withContext(Dispatchers.Main) { SpectraSounds.toastText(context, "Could not read that file", Toast.LENGTH_SHORT).show() }
            } else {
                vm.prepareImport(text)
            }
        }
    }

    val labels = remember(state.items) { state.items.associate { it.packageName to it.label } }
    val sheetItem = sheetPackage?.let { pkg -> state.items.firstOrNull { it.packageName == pkg } }

    // ---- dialogs -----------------------------------------------------------------------------

    state.pending?.let { p ->
        var reset by remember(p) { mutableStateOf(true) }
        val count = p.packages.size
        PetalDialog(
            onDismissRequest = vm::dismissPending,
            title = "${p.action.verb} $count ${if (count == 1) "app" else "apps"}?",
            confirmText = if (p.unsafeCount > 0) "${p.action.verb} anyway" else p.action.verb,
            onConfirm = { vm.confirmPending(reset) },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (p.action == DebloatAction.DISABLE) {
                        "Disabled apps stay on the device and can be switched back on at any time."
                    } else {
                        "Apps are removed for your user only. System apps stay on the device and can be restored; " +
                            "user-installed apps lose their data."
                    },
                    style = PetalText.rowSubtitle,
                )
                if (p.riskyCount > 0) {
                    Text(
                        "${p.riskyCount} ${if (p.riskyCount == 1) "is" else "are"} Expert or Unsafe: removing them can break calls, boot or the UI." +
                            if (p.unsafeCount > 0) " ${p.unsafeCount} could stop the phone from booting. Export a backup first." else "",
                        style = PetalText.rowSubtitle,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (p.dependencyWarnings.isNotEmpty()) {
                    Text("Other active apps rely on some of these:", style = PetalText.rowTitle)
                    p.dependencyWarnings.take(4).forEach { w ->
                        Text(
                            "• ${labels[w.packageName] ?: w.packageName} is needed by " +
                                w.neededBy.take(3).joinToString { labels[it] ?: it } +
                                if (w.neededBy.size > 3) " and ${w.neededBy.size - 3} more" else "",
                            style = PetalText.rowSubtitle,
                        )
                    }
                    if (p.dependencyWarnings.size > 4) Text("…and ${p.dependencyWarnings.size - 4} more", style = PetalText.rowSubtitle)
                }
                if (p.skippedProtected > 0) {
                    Text("${p.skippedProtected} protected ${if (p.skippedProtected == 1) "app is" else "apps are"} left out.", style = PetalText.rowSubtitle)
                }
                if (p.canResetToFactory) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { reset = !reset },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = reset, onCheckedChange = { reset = it })
                        Text("Remove updates of system apps first (reset to factory)", style = PetalText.rowSubtitle, modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }

    state.progress?.let { pr ->
        PetalDialog(
            onDismissRequest = {},
            title = "Working…",
            confirmText = "Stop",
            onConfirm = vm::cancelBatch,
            dismissText = null,
        ) {
            PetalLinearProgress(
                modifier = Modifier.fillMaxWidth(),
                progress = { if (pr.total == 0) 0f else pr.done.toFloat() / pr.total },
            )
            Spacer(Modifier.height(10.dp))
            Text(
                "${pr.done} of ${pr.total}" + if (pr.current.isNotBlank()) " · ${pr.current}" else "",
                style = PetalText.rowSubtitle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }

    state.summary?.let { s ->
        PetalDialog(
            onDismissRequest = vm::dismissSummary,
            title = s.title.ifBlank { "Done" },
            confirmText = "OK",
            onConfirm = vm::dismissSummary,
            dismissText = null,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    buildString {
                        append("${s.succeeded} of ${s.total} done")
                        if (s.stopped) append(" (stopped early)")
                    },
                    style = PetalText.rowTitle,
                )
                s.failed.take(6).forEach {
                    Text(
                        "• ${labels[it.packageName] ?: it.packageName}: ${it.message.take(90).ifBlank { "failed" }}",
                        style = PetalText.rowSubtitle,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (s.failed.size > 6) Text("…and ${s.failed.size - 6} more", style = PetalText.rowSubtitle)
                if (s.succeeded > 0) Text("You can undo this from the history.", style = PetalText.rowSubtitle)
            }
        }
    }

    state.importPreview?.let { p ->
        PetalDialog(
            onDismissRequest = vm::dismissImport,
            title = "Import: ${p.format}",
            confirmText = if (p.ops.isEmpty()) "OK" else "Apply ${p.ops.size}",
            onConfirm = { if (p.ops.isEmpty()) vm.dismissImport() else vm.confirmImport() },
            dismissText = if (p.ops.isEmpty()) null else "Cancel",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("To apply: ${p.ops.size}", style = PetalText.rowTitle)
                if (p.alreadyDone > 0) Text("Already in that state: ${p.alreadyDone}", style = PetalText.rowSubtitle)
                if (p.notOnDevice > 0) Text("Not on this device: ${p.notOnDevice}", style = PetalText.rowSubtitle)
                if (p.skippedProtected > 0) Text("Protected, skipped: ${p.skippedProtected}", style = PetalText.rowSubtitle)
                if (p.ops.isNotEmpty()) Text("It runs as one batch you can undo.", style = PetalText.rowSubtitle)
            }
        }
    }

    if (showHistory) {
        PetalBottomSheet(onDismissRequest = { showHistory = false }, title = "History") {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (state.history.isEmpty()) {
                    Text("Batches you disable or uninstall show up here so you can undo them.", style = PetalText.rowSubtitle)
                }
                state.history.forEachIndexed { index, record ->
                    PetalGroupRow(
                        icon = SpectraIcons.History,
                        title = record.title,
                        subtitle = historySubtitle(record),
                        position = petalGroupPositionFor(index, state.history.size),
                        onClick = {},
                        trailing = {
                            PetalTonalButton(onClick = { showHistory = false; vm.undo(record.id) }, enabled = state.ready && state.progress == null) {
                                Text("Undo")
                            }
                        },
                    )
                }
            }
        }
    }

    sheetItem?.let { item ->
        AppDetailSheet(
            item = item,
            labels = labels,
            isProtected = item.packageName in state.protectedSet,
            ready = state.ready,
            onDismiss = { sheetPackage = null },
            onAction = { action -> sheetPackage = null; vm.request(action, listOf(item.packageName)) },
        )
    }

    // ---- page --------------------------------------------------------------------------------

    SpectraScaffold(
        title = "Debloater",
        subtitle = "UAD-rated app remover with undo",
        pageKey = "debloater",
        onBack = { navController.popBackStack() },
        headerActions = {
            if (state.history.isNotEmpty()) HeaderActionIcon(SpectraIcons.History, "History", onClick = { showHistory = true })
            HeaderActionIcon(SpectraIcons.FileUpload, "Export backup", onClick = { exportLauncher.launch("spectra-debloat-backup.json") })
            HeaderActionIcon(SpectraIcons.FileDownload, "Import backup or Canta preset", onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) })
            HeaderActionIcon(SpectraIcons.Refresh, "Refresh list", onClick = { vm.refresh(forceUad = true) })
        },
        contentBehindNavBar = true,
    ) { padding ->
        val selectedItems = remember(state.items, state.selected) { state.items.filter { it.packageName in state.selected } }
        val tierCounts = remember(state.items) { state.items.groupingBy { it.tier }.eachCount() }
        val navBottom = spectraNavBarContentPadding().calculateBottomPadding()
        val listPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = navBottom + 16.dp + if (selectedItems.isNotEmpty()) 128.dp else 0.dp,
        )

        Box(Modifier.fillMaxSize().padding(padding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = listPadding,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "hero") {
                    PetalStatusHeroCard(
                        title = "${state.installedCount} apps",
                        subtitle = "${state.removedCount} removed · ${state.disabledCount} disabled · ${state.uadCount} UAD ratings",
                        statusText = if (state.ready) state.backend else "Shizuku needed",
                        icon = SpectraIcons.DeleteSweep,
                        statusActive = state.ready,
                        busy = state.loading,
                    )
                }

                if (!state.ready) {
                    item(key = "warn") {
                        PetalInfoCard(
                            icon = SpectraIcons.Warning,
                            title = "Shizuku required",
                            subtitle = "Connect Shizuku (or Spectra's ADB) to disable, uninstall or restore apps. You can still browse and search.",
                            isError = true,
                            actionLabel = "Grant",
                            onAction = { ShizukuManager.requestPermission() },
                        )
                    }
                }

                if (state.uadError != null && !state.loading) {
                    item(key = "uad_error") {
                        val noList = state.uadSource == UadSource.NONE
                        PetalInfoCard(
                            icon = SpectraIcons.Info,
                            title = if (noList) "No debloat list" else "Using the saved list",
                            subtitle = (if (noList) "Apps show without UAD ratings. " else "Saved ${relativeTime(state.uadFetchedAt)}. ") + state.uadError,
                            isError = noList,
                            actionLabel = "Retry",
                            onAction = { vm.refresh(forceUad = true) },
                        )
                    }
                }

                state.history.firstOrNull()?.let { last ->
                    item(key = "undo") {
                        PetalInfoCard(
                            icon = SpectraIcons.RestoreFromTrash,
                            title = last.title,
                            subtitle = historySubtitle(last),
                            actionLabel = "Undo",
                            onAction = { vm.undo(last.id) },
                        )
                    }
                }

                item(key = "search") {
                    PetalGroupTextFieldRow(
                        icon = SpectraIcons.Search,
                        label = "Search apps or packages",
                        value = state.filter.query,
                        onValueChange = vm::setQuery,
                    )
                }

                item(key = "filters") {
                    var showFilters by remember { mutableStateOf(false) }
                    val f = state.filter
                    val active = listOf(f.tier != null, f.state != StateFilter.ANY, f.listName != null).count { it }
                    app.spectra.tweaker.ui.m3e.PetalButton(onClick = { showFilters = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (active > 0) "Filters ($active)" else "Filters")
                    }
                    if (showFilters) {
                        PetalBottomSheet(onDismissRequest = { showFilters = false }, title = "Filters") {
                            Column(
                                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                    app.spectra.tweaker.ui.m3e.PetalButton(
                        onClick = { vm.setTier(null); vm.setStateFilter(StateFilter.ANY); vm.setListFilter(null) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = active > 0,
                    ) { Text("Reset filters (${state.visible.size} apps shown)") }
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PetalFilterChip(
                            selected = state.filter.tier == null,
                            onClick = { vm.setTier(null) },
                            label = { Text("All ${state.items.size}") },
                        )
                        RemovalTier.entries.forEach { tier ->
                            PetalFilterChip(
                                selected = state.filter.tier == tier,
                                onClick = { vm.setTier(tier) },
                                label = { Text("${tier.label} ${tierCounts[tier] ?: 0}") },
                            )
                        }
                    }

                    PetalConnectedButtonGroup(
                        items = StateFilter.entries.map { PetalConnectedButtonItem(it.label) },
                        selectedIndex = StateFilter.entries.indexOf(state.filter.state),
                        onSelect = { vm.setStateFilter(StateFilter.entries[it]) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                if (state.listCategories.size > 1) {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PetalFilterChip(selected = state.filter.listName == null, onClick = { vm.setListFilter(null) }, label = { Text("All lists") })
                            state.listCategories.forEach { cat ->
                                PetalFilterChip(
                                    selected = state.filter.listName.equals(cat, ignoreCase = true),
                                    onClick = { vm.setListFilter(cat) },
                                    label = { Text(cat) },
                                )
                            }
                        }
                    }
                            }
                        }
                    }
                }

                if (state.loading) {
                    item(key = "loading") { PetalLinearProgress(modifier = Modifier.fillMaxWidth()) }
                }

                if (!state.loading && state.visible.isEmpty()) {
                    item(key = "empty") {
                        PetalInfoCard(
                            icon = SpectraIcons.Search,
                            title = "No apps match",
                            subtitle = "Your search or filters are hiding every app.",
                            actionLabel = "Reset",
                            onAction = {
                                vm.setQuery(""); vm.setTier(null)
                                vm.setStateFilter(StateFilter.ANY); vm.setListFilter(null)
                            },
                        )
                    }
                }

                item(key = "select_all") {
                    val selectable = state.visible.count { it.packageName !in state.protectedSet && it.tier != RemovalTier.UNSAFE }
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = vm::selectAllVisible)
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(SpectraIcons.SelectAll, null)
                            Column(Modifier.weight(1f)) {
                                Text("Select all in view ($selectable)", style = PetalText.rowTitle)
                                Text("Skips protected apps and the Unsafe tier · ${state.visible.size} shown", style = PetalText.rowSubtitle)
                            }
                        }
                    }
                }

                if (!state.loading && state.visible.isEmpty()) {
                    item(key = "empty") {
                        PetalInfoCard(
                            icon = SpectraIcons.Search,
                            title = "No apps match",
                            subtitle = "Try another tier, state or search.",
                        )
                    }
                }

                itemsIndexed(state.visible, key = { _, it -> it.packageName }) { index, item ->
                    PackageRow(
                        item = item,
                        position = petalGroupPositionFor(index, state.visible.size),
                        selected = item.packageName in state.selected,
                        isProtected = item.packageName in state.protectedSet,
                        selecting = state.selected.isNotEmpty(),
                        onOpen = { sheetPackage = item.packageName },
                        onToggle = { vm.toggle(item.packageName) },
                    )
                }
            }

            AnimatedVisibility(
                visible = selectedItems.isNotEmpty(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp).padding(bottom = navBottom + 8.dp),
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
            ) {
                HorizontalFloatingToolbar(expanded = true) {
                    Row(
                        Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PetalTonalButton(onClick = vm::clearSelection) { Text("Clear ${selectedItems.size}") }
                        listOf(DebloatAction.DISABLE, DebloatAction.ENABLE, DebloatAction.UNINSTALL, DebloatAction.RESTORE).forEach { action ->
                            val n = selectedItems.count { it.isEligibleFor(action) }
                            if (n > 0) {
                                val click = { vm.request(action) }
                                if (action == DebloatAction.UNINSTALL) {
                                    PetalButton(onClick = click, enabled = state.ready) { Text("${action.verb} ($n)") }
                                } else {
                                    PetalTonalButton(onClick = click, enabled = state.ready) { Text("${action.verb} ($n)") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PackageRow(
    item: PackageEntry,
    position: PetalGroupPosition,
    selected: Boolean,
    isProtected: Boolean,
    selecting: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
) {
    PetalGroupContainerCard(position = position) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (item.installed) 1f else 0.55f)
                .combinedClickable(
                    onClick = if (selecting && !isProtected) onToggle else onOpen,
                    onLongClick = { if (!isProtected) onToggle() },
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AppIcon(item.packageName, 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.label, style = PetalText.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    item.packageName,
                    style = PetalText.rowSubtitle.copy(fontFamily = FontFamily.Monospace),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    TierBadge(item.tier)
                    val status = when {
                        isProtected -> "Protected"
                        !item.installed -> "Removed"
                        item.disabled -> "Disabled"
                        item.isSystem -> "System"
                        else -> "User app"
                    }
                    Text(status, style = PetalText.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Checkbox(checked = selected, onCheckedChange = { onToggle() }, enabled = !isProtected)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppDetailSheet(
    item: PackageEntry,
    labels: Map<String, String>,
    isProtected: Boolean,
    ready: Boolean,
    onDismiss: () -> Unit,
    onAction: (DebloatAction) -> Unit,
) {
    val context = LocalContext.current
    PetalBottomSheet(onDismissRequest = onDismiss, title = item.label) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AppIcon(item.packageName, 56.dp)
                Column(Modifier.weight(1f)) {
                    Text(item.packageName, style = PetalText.rowSubtitle.copy(fontFamily = FontFamily.Monospace))
                    Text(
                        listOfNotNull(
                            item.versionName.takeIf { it.isNotBlank() }?.let { "v$it" },
                            item.apkSize.takeIf { it > 0 }?.let(::formatSize),
                        ).joinToString(" · ").ifBlank { "No version information" },
                        style = PetalText.rowSubtitle,
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TierBadge(item.tier)
                if (item.listCategory.isNotBlank()) SmallTag(item.listCategory)
                SmallTag(if (item.isSystem) "System app" else "User app")
                if (item.hasSystemUpdate) SmallTag("Updated")
                if (item.disabled) SmallTag("Disabled")
                if (!item.installed) SmallTag("Removed")
                if (isProtected) SmallTag("Protected")
            }
            Text(
                item.description.ifBlank { "No UAD description for this package." },
                style = PetalText.rowSubtitle,
            )
            if (item.neededBy.isNotEmpty()) {
                Text("Needed by: " + item.neededBy.joinToString { labels[it] ?: it }, style = PetalText.rowSubtitle)
            }
            if (item.dependencies.isNotEmpty()) {
                Text("Depends on: " + item.dependencies.joinToString { labels[it] ?: it }, style = PetalText.rowSubtitle)
            }
            item.links.forEach { url ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(SpectraIcons.OpenInNew, contentDescription = null)
                    Text(url, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.primary, style = PetalText.rowSubtitle)
                }
            }
            if (isProtected) {
                Text(
                    "Core system, launcher, keyboard, Shizuku and Spectra are protected and can't be disabled or removed here.",
                    style = PetalText.rowSubtitle,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.installed) {
                    PetalTonalButton(
                        onClick = { onAction(if (item.disabled) DebloatAction.ENABLE else DebloatAction.DISABLE) },
                        enabled = ready && (item.disabled || !isProtected),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(if (item.disabled) SpectraIcons.CheckCircle else SpectraIcons.Block, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (item.disabled) "Enable" else "Disable")
                    }
                    PetalButton(
                        onClick = { onAction(DebloatAction.UNINSTALL) },
                        enabled = ready && !isProtected,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(SpectraIcons.DeleteSweep, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Uninstall")
                    }
                } else {
                    PetalButton(onClick = { onAction(DebloatAction.RESTORE) }, enabled = ready, modifier = Modifier.fillMaxWidth()) {
                        Icon(SpectraIcons.RestoreFromTrash, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Restore")
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.installed) {
                    PetalTonalButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${item.packageName}"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("App info") }
                }
                PetalTonalButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("package", item.packageName))
                        SpectraSounds.toastText(context, "Package name copied", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Copy package") }
            }
        }
    }
}

@Composable
private fun AppIcon(packageName: String, size: Dp) {
    val context = LocalContext.current
    val bitmap by produceState(AppIconCache.peek(packageName), packageName) {
        if (value == null) value = AppIconCache.load(context, packageName)
    }
    Box(
        modifier = Modifier.size(size).clip(RoundedCornerShape(size / 3.5f)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        val b = bitmap
        if (b != null) {
            Image(bitmap = b, contentDescription = null, modifier = Modifier.fillMaxSize())
        } else {
            Icon(SpectraIcons.Android, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(size / 2))
        }
    }
}

@Composable
private fun TierBadge(tier: RemovalTier) {
    val c = MaterialTheme.colorScheme
    val (bg, fg) = when (tier) {
        RemovalTier.RECOMMENDED -> c.primaryContainer to c.onPrimaryContainer
        RemovalTier.ADVANCED -> c.tertiaryContainer to c.onTertiaryContainer
        RemovalTier.EXPERT -> c.errorContainer to c.onErrorContainer
        RemovalTier.UNSAFE -> c.error to c.onError
        RemovalTier.UNLISTED -> c.surfaceContainerHighest to c.onSurfaceVariant
    }
    Tag(tier.label, bg, fg)
}

@Composable
private fun SmallTag(text: String) =
    Tag(text, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
private fun Tag(text: String, background: Color, content: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = background, contentColor = content) {
        Text(text, style = PetalText.badge, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

private fun historySubtitle(record: BatchRecord): String =
    "${relativeTime(record.time)} · ${record.items.size} ${if (record.items.size == 1) "app" else "apps"}"

private fun relativeTime(time: Long): String =
    if (time <= 0L) "never"
    else DateUtils.getRelativeTimeSpanString(time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString()

private fun formatSize(bytes: Long): String = when {
    bytes >= 1L shl 30 -> String.format(Locale.US, "%.1f GB", bytes / (1L shl 30).toDouble())
    bytes >= 1L shl 20 -> String.format(Locale.US, "%.1f MB", bytes / (1L shl 20).toDouble())
    else -> String.format(Locale.US, "%d KB", maxOf(1L, bytes / 1024))
}
