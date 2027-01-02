@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import app.spectra.tweaker.i18n.trText
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.PetalSnackbarHost
import androidx.compose.material3.SnackbarHostState
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.navigation.NavController
import app.spectra.tweaker.R
import app.spectra.tweaker.features.freezer.FreezeMode
import app.spectra.tweaker.features.freezer.FreezerCodec
import app.spectra.tweaker.features.freezer.FreezerGroup
import app.spectra.tweaker.features.freezer.FreezerManager
import app.spectra.tweaker.features.freezer.FreezerShortcuts
import app.spectra.tweaker.features.freezer.FreezerStore
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalLinearProgress
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.navigation.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class FreezerAppItem(
    val pkg: String,
    val label: String,
    val isSystem: Boolean,
    val isFrozen: Boolean,
    val refusal: String?,
)

private enum class FreezerFilter { ALL, FROZEN, UNFROZEN, USER, SYSTEM }
private enum class FreezerSort { NAME, FROZEN_FIRST }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FreezerScreen(navController: NavController) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    val storeState by FreezerStore.state.collectAsState(initial = app.spectra.tweaker.features.freezer.FreezerState())
    val settings = storeState.settings
    val ready = ShizukuManager.isReady()

    var apps by remember { mutableStateOf<List<FreezerAppItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(FreezerFilter.ALL) }
    var sort by remember { mutableStateOf(FreezerSort.NAME) }
    var selectedGroupId by remember { mutableStateOf<String?>(null) }

    var multiSelect by remember { mutableStateOf(false) }
    var selectedPkgs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var batchProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var lastBatchUndo by remember { mutableStateOf<Pair<Boolean, List<String>>?>(null) } // (wasFreeze, pkgs)

    var showSettings by remember { mutableStateOf(false) }
    var showNewGroup by remember { mutableStateOf(false) }
    var newGroupName by remember { mutableStateOf("") }
    var confirmBatchFreeze by remember { mutableStateOf<List<String>?>(null) }
    var sheetApp by remember { mutableStateOf<FreezerAppItem?>(null) }

    val iconCache = remember { mutableStateMapOf<String, Bitmap?>() }

    suspend fun reloadApps() {
        loading = true
        if (ready) FreezerManager.reconcile(context)
        val loaded = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            pm.getInstalledApplications(PackageManager.GET_META_DATA)
                .map { info ->
                    val isSys = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(info.packageName)
                    FreezerAppItem(
                        pkg = info.packageName,
                        label = label,
                        isSystem = isSys,
                        isFrozen = FreezerManager.isFrozen(context, info.packageName),
                        refusal = FreezerManager.refusal(context, info.packageName),
                    )
                }
        }
        apps = loaded
        loading = false
    }

    LaunchedEffect(ready) { reloadApps() }

    val visibleApps = remember(apps, search, filter, sort, selectedGroupId, storeState.groups, settings.showSystemApps) {
        val groupPkgs = selectedGroupId?.let { id -> storeState.groups.firstOrNull { it.id == id }?.packages?.toSet() }
        apps.filter { item ->
            if (!settings.showSystemApps && item.isSystem && filter != FreezerFilter.SYSTEM) return@filter false
            if (groupPkgs != null && item.pkg !in groupPkgs) return@filter false
            when (filter) {
                FreezerFilter.ALL -> true
                FreezerFilter.FROZEN -> item.isFrozen
                FreezerFilter.UNFROZEN -> !item.isFrozen
                FreezerFilter.USER -> !item.isSystem
                FreezerFilter.SYSTEM -> item.isSystem
            }
        }.filter { item ->
            search.isBlank() || item.label.contains(search, ignoreCase = true) || item.pkg.contains(search, ignoreCase = true)
        }.let { list ->
            when (sort) {
                FreezerSort.NAME -> list.sortedBy { it.label.lowercase() }
                FreezerSort.FROZEN_FIRST -> list.sortedWith(compareByDescending<FreezerAppItem> { it.isFrozen }.thenBy { it.label.lowercase() })
            }
        }
    }

    fun runBatch(pkgs: List<String>, freeze: Boolean) {
        scope.launch {
            batchProgress = 0 to pkgs.size
            val results = if (freeze) {
                FreezerManager.freezeBatch(context, pkgs, settings.mode, settings.forceStop) { d, t -> batchProgress = d to t }
            } else {
                FreezerManager.unfreezeBatch(context, pkgs) { d, t -> batchProgress = d to t }
            }
            batchProgress = null
            val okPkgs = results.filter { it.ok }.map { it.pkg }
            val skipped = results.count { it.skipped }
            val failed = results.count { !it.ok && !it.skipped }
            if (okPkgs.isNotEmpty()) lastBatchUndo = freeze to okPkgs
            multiSelect = false
            selectedPkgs = emptySet()
            reloadApps()
            val verb = if (freeze) "frozen" else "unfrozen"
            val summary = buildString {
                append("${okPkgs.size} $verb")
                if (skipped > 0) append(", $skipped skipped")
                if (failed > 0) append(", $failed failed")
            }
            snackbar.showSnackbar(trText(summary))
        }
    }

    SpectraScaffold(
        title = stringResource(R.string.freezer_title),
        pageKey = "freezer",
        onBack = { navController.popBackStack() },
        snackbarHost = { PetalSnackbarHost(snackbar, contentBehindNavBar = true) },
        headerActions = {
            if (lastBatchUndo != null && ready) {
                HeaderActionIcon(Icons.Rounded.Undo, stringResource(R.string.freezer_undo), onClick = {
                    val (wasFreeze, pkgs) = lastBatchUndo!!
                    lastBatchUndo = null
                    runBatch(pkgs, freeze = !wasFreeze)
                })
            }
            HeaderActionIcon(Icons.Rounded.SelectAll, stringResource(R.string.freezer_multi_select), onClick = {
                multiSelect = !multiSelect
                if (!multiSelect) selectedPkgs = emptySet()
            })
            HeaderActionIcon(Icons.Rounded.Refresh, stringResource(R.string.freezer_refresh), onClick = {
                scope.launch { reloadApps() }
            })
            HeaderActionIcon(Icons.Rounded.Settings, stringResource(R.string.freezer_settings), onClick = {
                showSettings = true
            })
        },
    ) { padding ->
        Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(
                start = 16.dp, end = 16.dp, top = 8.dp,
                bottom = spectraNavBarContentPadding().calculateBottomPadding() +
                    if (multiSelect && selectedPkgs.isNotEmpty()) 88.dp else 16.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "header") { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!ready) {
                PetalStatusHeroCard(
                    title = stringResource(R.string.freezer_not_ready_title),
                    subtitle = stringResource(R.string.freezer_not_ready_desc),
                    statusText = "Not ready",
                    icon = Icons.Rounded.Warning,
                    statusActive = false,
                    actionLabel = stringResource(R.string.freezer_open_shizuku),
                    onActionClick = { navController.navigate(Screen.Shizuku.route) },
                    
                )
            } else {
                PetalInfoCard(
                    title = stringResource(R.string.freezer_ready_title, ShizukuManager.backendName()),
                    subtitle = stringResource(R.string.freezer_mode_summary, settings.mode.name, storeState.frozen.size),
                    icon = Icons.Rounded.CheckCircle,
                    
                )
            }

            batchProgress?.let { (done, total) ->
                PetalLinearProgress(
                    progress = { if (total == 0) 0f else done.toFloat() / total },
                    modifier = Modifier
                        .fillMaxWidth()
                        ,
                )
            }

            PetalGroupTextFieldRow(
                icon = Icons.Rounded.Search,
                label = stringResource(R.string.freezer_search_hint),
                value = search,
                onValueChange = { search = it },
                placeholder = stringResource(R.string.freezer_search_hint),
                
            )

            // Filter & sort chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    ,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FreezerFilter.values().forEach { f ->
                    PetalFilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.name.lowercase().replaceFirstChar { it.uppercase() }) },
                    )
                }
                PetalFilterChip(
                    selected = sort == FreezerSort.FROZEN_FIRST,
                    onClick = { sort = if (sort == FreezerSort.NAME) FreezerSort.FROZEN_FIRST else FreezerSort.NAME },
                    label = { Text(stringResource(R.string.freezer_sort_frozen_first)) },
                )
            }

            // Group chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    ,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PetalFilterChip(
                    selected = selectedGroupId == null,
                    onClick = { selectedGroupId = null },
                    label = { Text(stringResource(R.string.freezer_all_groups)) },
                )
                storeState.groups.forEach { g ->
                    PetalFilterChip(
                        selected = selectedGroupId == g.id,
                        onClick = { selectedGroupId = if (selectedGroupId == g.id) null else g.id },
                        label = { Text("${g.name} (${g.packages.size})") },
                    )
                }
                PetalFilterChip(
                    selected = false,
                    onClick = { showNewGroup = true },
                    label = { Text(stringResource(R.string.freezer_new_group)) },
                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                )
            }



            } }
            if (loading) {
                item(key = "loading") { PetalLinearProgress(modifier = Modifier.fillMaxWidth()) }
            } else if (visibleApps.isEmpty()) {
                item(key = "empty") {
                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.freezer_empty), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            } else {
                    itemsIndexed(visibleApps, key = { _, item -> item.pkg }) { index, item ->
                        LaunchedEffect(item.pkg) {
                            if (!iconCache.containsKey(item.pkg)) {
                                iconCache[item.pkg] = withContext(Dispatchers.IO) {
                                    runCatching {
                                        context.packageManager.getApplicationIcon(item.pkg).toBitmap(96, 96)
                                    }.getOrNull()
                                }
                            }
                        }
                        PetalGroupContainerCard(
                            position = petalGroupPositionFor(index, visibleApps.size),
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (item.isFrozen) 0.55f else 1f)
                                .combinedClickable(
                                    enabled = ready || multiSelect,
                                    onClick = {
                                        if (multiSelect) {
                                            selectedPkgs = if (item.pkg in selectedPkgs) selectedPkgs - item.pkg else selectedPkgs + item.pkg
                                        } else if (ready) {
                                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                            scope.launch {
                                                val res = if (item.isFrozen) {
                                                    FreezerManager.unfreeze(context, item.pkg)
                                                } else {
                                                    FreezerManager.freeze(context, item.pkg, settings.mode, settings.forceStop)
                                                }
                                                reloadApps()
                                                snackbar.showSnackbar(trText("${item.label}: ${res.message}"))
                                            }
                                        }
                                    },
                                    onLongClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        sheetApp = item
                                    },
                                ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (multiSelect) {
                                    Checkbox(
                                        checked = item.pkg in selectedPkgs,
                                        onCheckedChange = { checked ->
                                            selectedPkgs = if (checked) selectedPkgs + item.pkg else selectedPkgs - item.pkg
                                        },
                                    )
                                    Spacer(Modifier.width(8.dp))
                                }
                                val bmp = iconCache[item.pkg]
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = item.label,
                                        modifier = Modifier.size(40.dp),
                                    )
                                } else {
                                    Box(modifier = Modifier.size(40.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.pkg,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (item.refusal != null) {
                                        Text(
                                            text = item.refusal,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                                if (item.isFrozen) {
                                    Icon(
                                        imageVector = Icons.Rounded.AcUnit,
                                        contentDescription = stringResource(R.string.freezer_frozen_badge),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
            }
        }
        AnimatedVisibility(
            visible = multiSelect && selectedPkgs.isNotEmpty() && ready,
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp)
                .padding(bottom = spectraNavBarContentPadding().calculateBottomPadding() + 8.dp),
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
        ) {
            HorizontalFloatingToolbar(expanded = true) {
                Row(
                    Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PetalButton(onClick = {
                        val list = selectedPkgs.toList()
                        if (settings.confirmBatch && list.size > 1) confirmBatchFreeze = list
                        else runBatch(list, freeze = true)
                    }) { Text(stringResource(R.string.freezer_freeze_selected, selectedPkgs.size)) }
                    PetalTonalButton(onClick = { runBatch(selectedPkgs.toList(), freeze = false) }) {
                        Text(stringResource(R.string.freezer_unfreeze_selected, selectedPkgs.size))
                    }
                }
            }
        }
        }
    }

    // Batch freeze confirmation dialog
    confirmBatchFreeze?.let { pkgs ->
        PetalDialog(
            title = stringResource(R.string.freezer_confirm_batch_title, pkgs.size),
            onDismissRequest = { confirmBatchFreeze = null },
            confirmText = stringResource(R.string.freezer_freeze_action),
            onConfirm = {
                confirmBatchFreeze = null
                runBatch(pkgs, freeze = true)
            },
            dismissText = stringResource(android.R.string.cancel),
        ) {
            Text(pkgs.joinToString("\n"), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
        }
    }

    // New group dialog
    if (showNewGroup) {
        PetalDialog(
            title = stringResource(R.string.freezer_new_group),
            onDismissRequest = { showNewGroup = false },
            confirmText = stringResource(R.string.freezer_create),
            onConfirm = {
                val name = newGroupName.trim()
                if (name.isNotEmpty()) {
                    scope.launch {
                        val id = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").ifBlank { "group_${System.currentTimeMillis()}" }
                        FreezerStore.update { s ->
                            s.copy(groups = s.groups + FreezerGroup(id = id, name = name))
                        }
                    }
                }
                newGroupName = ""
                showNewGroup = false
            },
            dismissText = stringResource(android.R.string.cancel),
        ) {
            PetalGroupTextFieldRow(
                icon = Icons.Rounded.Add,
                label = stringResource(R.string.freezer_group_name_hint),
                value = newGroupName,
                onValueChange = { newGroupName = it },
                placeholder = stringResource(R.string.freezer_group_name_hint),
            )
        }
    }

    // Long-press app action sheet
    sheetApp?.let { item ->
        PetalBottomSheet(
            title = item.label,
            onDismissRequest = { sheetApp = null },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (ready) {
                    PetalButton(
                        onClick = {
                            sheetApp = null
                            scope.launch {
                                val res = if (item.isFrozen) FreezerManager.unfreeze(context, item.pkg)
                                else FreezerManager.freeze(context, item.pkg, settings.mode, settings.forceStop)
                                reloadApps()
                                snackbar.showSnackbar(trText("${item.label}: ${res.message}"))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (item.isFrozen) stringResource(R.string.freezer_unfreeze_action) else stringResource(R.string.freezer_freeze_action)) }
                }
                val inAuto = item.pkg in settings.autoFreezePackages
                PetalTonalButton(
                    onClick = {
                        sheetApp = null
                        scope.launch {
                            FreezerStore.update { s ->
                                val next = if (inAuto) s.settings.autoFreezePackages - item.pkg else s.settings.autoFreezePackages + item.pkg
                                s.copy(settings = s.settings.copy(autoFreezePackages = next))
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (inAuto) stringResource(R.string.freezer_remove_autofreeze) else stringResource(R.string.freezer_add_autofreeze)) }
                if (storeState.groups.isNotEmpty()) {
                    storeState.groups.forEach { g ->
                        val inGroup = item.pkg in g.packages
                        PetalTonalButton(
                            onClick = {
                                sheetApp = null
                                scope.launch {
                                    FreezerStore.update { s ->
                                        s.copy(groups = s.groups.map {
                                            if (it.id == g.id) it.copy(packages = if (inGroup) it.packages - item.pkg else it.packages + item.pkg)
                                            else it
                                        })
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(if (inGroup) "Remove from ${g.name}" else "Add to ${g.name}") }
                    }
                }
                PetalTonalButton(
                    onClick = {
                        sheetApp = null
                        FreezerShortcuts.pinUnfreezeShortcut(context, item.pkg, item.label)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.freezer_create_shortcut)) }
                PetalTonalButton(
                    onClick = {
                        sheetApp = null
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${item.pkg}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.freezer_app_info)) }
            }
        }
    }

    // Settings sheet
    if (showSettings) {
        PetalBottomSheet(
            title = stringResource(R.string.freezer_settings),
            onDismissRequest = { showSettings = false },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.freezer_mode_label), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FreezeMode.values().forEach { m ->
                        PetalFilterChip(
                            selected = settings.mode == m,
                            onClick = { scope.launch { FreezerStore.update { it.copy(settings = it.settings.copy(mode = m)) } } },
                            label = { Text(m.name) },
                        )
                    }
                }
                SettingToggleRow(
                    label = stringResource(R.string.freezer_force_stop),
                    checked = settings.forceStop,
                    onCheckedChange = { v -> scope.launch { FreezerStore.update { it.copy(settings = it.settings.copy(forceStop = v)) } } },
                )
                SettingToggleRow(
                    label = stringResource(R.string.freezer_auto_freeze),
                    checked = settings.autoFreeze,
                    onCheckedChange = { v ->
                        if (v) app.spectra.tweaker.services.SpectraForegroundService.start(context)
                        scope.launch { FreezerStore.update { it.copy(settings = it.settings.copy(autoFreeze = v)) } }
                    },
                )
                if (settings.autoFreeze) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        FreezerCodec.AUTO_DELAYS.forEach { min ->
                            PetalFilterChip(
                                selected = settings.autoFreezeDelayMin == min,
                                onClick = { scope.launch { FreezerStore.update { it.copy(settings = it.settings.copy(autoFreezeDelayMin = min)) } } },
                                label = { Text("${min}m") },
                            )
                        }
                    }
                    SettingToggleRow(
                        label = stringResource(R.string.freezer_skip_active),
                        checked = settings.skipActive,
                        onCheckedChange = { v -> scope.launch { FreezerStore.update { it.copy(settings = it.settings.copy(skipActive = v)) } } },
                    )
                }
                SettingToggleRow(
                    label = stringResource(R.string.freezer_show_system),
                    checked = settings.showSystemApps,
                    onCheckedChange = { v -> scope.launch { FreezerStore.update { it.copy(settings = it.settings.copy(showSystemApps = v)) } } },
                )
                SettingToggleRow(
                    label = stringResource(R.string.freezer_confirm_batch),
                    checked = settings.confirmBatch,
                    onCheckedChange = { v -> scope.launch { FreezerStore.update { it.copy(settings = it.settings.copy(confirmBatch = v)) } } },
                )
                Spacer(Modifier.height(4.dp))
            }
        }
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        PetalSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
