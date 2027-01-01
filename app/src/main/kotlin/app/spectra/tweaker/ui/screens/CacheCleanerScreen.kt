// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.ui.m3e.SpectraIcons
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import app.spectra.tweaker.utils.SpectraSounds
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.text.format.Formatter
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.cache.CacheCleanerHelper
import app.spectra.tweaker.features.cache.CacheEntry
import app.spectra.tweaker.features.cache.JunkCategory
import app.spectra.tweaker.features.cache.JunkCleanScheduler
import app.spectra.tweaker.features.cache.JunkCleanerHelper
import app.spectra.tweaker.features.cache.JunkItem
import app.spectra.tweaker.features.cache.JunkRules
import app.spectra.tweaker.features.cache.JunkScanOptions
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupIconBadge
import app.spectra.tweaker.ui.m3e.PetalGroupListRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalLoadingIndicator
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraContainedLoadingIndicator
import app.spectra.tweaker.ui.m3e.SpectraPullToRefreshBox
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.LocalSpectraHeaderHeight
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.SpectraSearchField
import app.spectra.tweaker.ui.m3e.petalBadgeVariantFor
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private const val TAB_CACHE = "cache"
private const val TAB_JUNK = "junk"

private fun JunkCategory.icon() = when (this) {
    JunkCategory.LOGS_TEMP -> Icons.Rounded.Description
    JunkCategory.EMPTY -> Icons.Rounded.Folder
    JunkCategory.ADS -> Icons.Rounded.Block
    JunkCategory.APK -> Icons.Rounded.Android
    JunkCategory.ORPHANS -> Icons.Rounded.Storage
    JunkCategory.CUSTOM -> Icons.Rounded.Shield
}

@Composable
fun CacheCleanerScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()

    var tab by remember { mutableStateOf(TAB_CACHE) }

    // ---- App cache state
    var entries by remember { mutableStateOf<List<CacheEntry>>(emptyList()) }
    var loadingApps by remember { mutableStateOf(false) }
    var cacheFilter by remember { mutableStateOf("cache") }
    var searchQuery by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var cleaning by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var cacheResult by remember { mutableStateOf<String?>(null) }
    var cacheResultIsError by remember { mutableStateOf(false) }

    // ---- Junk state
    var allFiles by remember { mutableStateOf(JunkCleanerHelper.hasAllFilesAccess()) }
    var scanning by remember { mutableStateOf(false) }
    var scanFound by remember { mutableStateOf(0) }
    var scanned by remember { mutableStateOf(false) }
    var junk by remember { mutableStateOf<List<JunkItem>>(emptyList()) }
    var selectedCats by remember { mutableStateOf(setOf<JunkCategory>()) }
    var junkCleaning by remember { mutableStateOf(false) }
    var junkResult by remember { mutableStateOf<String?>(null) }
    var confirmJunk by remember { mutableStateOf(false) }
    var reviewCat by remember { mutableStateOf<JunkCategory?>(null) }
    var showRules by remember { mutableStateOf(false) }
    var scanJob by remember { mutableStateOf<Job?>(null) }

    val catLogs by AppPreferences.get(AppPreferences.JUNK_CAT_LOGS_TEMP, true).collectAsState(initial = true)
    val catEmpty by AppPreferences.get(AppPreferences.JUNK_CAT_EMPTY, true).collectAsState(initial = true)
    val catAds by AppPreferences.get(AppPreferences.JUNK_CAT_ADS, true).collectAsState(initial = true)
    val catApk by AppPreferences.get(AppPreferences.JUNK_CAT_APK, false).collectAsState(initial = false)
    val catOrphans by AppPreferences.get(AppPreferences.JUNK_CAT_ORPHANS, false).collectAsState(initial = false)
    val whitelistRaw by AppPreferences.get(AppPreferences.JUNK_WHITELIST, "").collectAsState(initial = "")
    val customRaw by AppPreferences.get(AppPreferences.JUNK_CUSTOM_RULES, "").collectAsState(initial = "")
    val clearClipboard by AppPreferences.get(AppPreferences.JUNK_CLEAR_CLIPBOARD, false).collectAsState(initial = false)
    val scheduleHours by AppPreferences.get(AppPreferences.JUNK_SCHEDULE_HOURS, 0).collectAsState(initial = 0)
    val scheduleTrim by AppPreferences.get(AppPreferences.JUNK_SCHEDULE_TRIM_CACHES, false).collectAsState(initial = false)

    fun loadApps() {
        scope.launch {
            loadingApps = true
            entries = CacheCleanerHelper.listCacheEntries(context)
            loadingApps = false
        }
    }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ShizukuManager.refreshState()
                allFiles = JunkCleanerHelper.hasAllFilesAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(shizukuReady) { loadApps() }

    fun currentOptions(): JunkScanOptions {
        val cats = buildSet {
            if (catLogs) add(JunkCategory.LOGS_TEMP)
            if (catEmpty) add(JunkCategory.EMPTY)
            if (catAds) add(JunkCategory.ADS)
            if (catApk) add(JunkCategory.APK)
            if (catOrphans) add(JunkCategory.ORPHANS)
        }
        return JunkScanOptions(
            cats,
            whitelistRaw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
            JunkRules.parseCustomRules(customRaw),
        )
    }

    fun startScan() {
        scanJob?.cancel()
        scanJob = scope.launch {
            scanning = true; scanFound = 0; junkResult = null
            try {
                junk = JunkCleanerHelper.scan(context, currentOptions()) { scanFound = it }
                selectedCats = junk.map { it.category }.filter { it != JunkCategory.ORPHANS }.toSet()
                scanned = true
            } finally {
                scanning = false
            }
        }
    }

    val displayed = remember(entries, cacheFilter, searchQuery) {
        entries.filter { e ->
            val f = when (cacheFilter) {
                "cache" -> e.cacheSizeBytes > 0L
                "user" -> !e.isSystem
                "system" -> e.isSystem
                else -> true
            }
            f && (searchQuery.isBlank() ||
                e.appName.contains(searchQuery, true) || e.packageName.contains(searchQuery, true))
        }
    }
    val totalCache = entries.sumOf { it.cacheSizeBytes }
    val selectedJunkItems = junk.filter { it.category in selectedCats }
    val selectedJunkBytes = selectedJunkItems.sumOf { it.sizeBytes }
    fun fmt(b: Long): String = Formatter.formatShortFileSize(context, b)

    // ---------------------------------------------------------------- dialogs / sheets
    if (confirmJunk) {
        val hasOrphans = JunkCategory.ORPHANS in selectedCats
        PetalDialog(
            onDismissRequest = { confirmJunk = false },
            title = "Delete ${selectedJunkItems.size} items?",
            confirmText = "Delete",
            onConfirm = {
                confirmJunk = false
                scope.launch {
                    junkCleaning = true
                    val res = JunkCleanerHelper.delete(selectedJunkItems, currentOptions().whitelist)
                    if (clearClipboard) JunkCleanerHelper.clearClipboard(context)
                    junkResult = "Freed ${fmt(res.freedBytes)} from ${res.deleted} items" +
                        if (res.failed > 0) " (${res.failed} could not be removed)" else ""
                    junkCleaning = false
                    startScan()
                }
            },
        ) {
            Text(
                "This permanently removes ${fmt(selectedJunkBytes)} of files. Review each group first if unsure; " +
                    "anything on your whitelist is skipped." +
                    if (hasOrphans) "\n\nOrphaned app folders can hold saves or downloads of apps you removed earlier." else "",
                style = PetalText.rowSubtitle,
            )
        }
    }

    reviewCat?.let { cat ->
        val items = junk.filter { it.category == cat }
        PetalBottomSheet(onDismissRequest = { reviewCat = null }, title = cat.title) {
            Text("${items.size} items • ${fmt(items.sumOf { it.sizeBytes })}", style = PetalText.rowSubtitle)
            Spacer(Modifier.size(8.dp))
            LazyColumn(Modifier.heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                itemsIndexed(items.take(300), key = { _, it -> it.path }) { idx, item ->
                    val (bg, fg) = petalBadgeVariantFor(idx).colors()
                    PetalGroupListRow(
                        position = petalGroupPositionFor(idx, minOf(items.size, 300)),
                        selected = false,
                        onClick = {},
                        leading = { PetalGroupIconBadge(icon = cat.icon(), container = bg, tint = fg) },
                        content = {
                            Text(
                                item.path.substringAfterLast('/'),
                                style = PetalText.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${fmt(item.sizeBytes)} • ${item.path.removePrefix("/storage/emulated/0/")}",
                                style = PetalText.rowSubtitle, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailing = {
                            PetalTonalButton(onClick = {
                                scope.launch {
                                    AppPreferences.set(
                                        AppPreferences.JUNK_WHITELIST,
                                        (whitelistRaw.trimEnd() + "\n" + item.path).trim(),
                                    )
                                }
                                junk = junk.filterNot { it.path == item.path }
                            }) { Text("Keep", style = PetalText.button) }
                        },
                    )
                }
            }
        }
    }

    if (showRules) {
        var newWhite by remember { mutableStateOf("") }
        var newRule by remember { mutableStateOf("") }
        val whiteList = whitelistRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val ruleList = customRaw.lines().map { it.trim() }.filter { it.isNotEmpty() }
        PetalBottomSheet(onDismissRequest = { showRules = false }, title = "Whitelist & custom rules") {
            Column(
                Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PetalRowGroup {
                    textField(
                        icon = Icons.Rounded.Lock, label = "Protect a path or folder name",
                        value = newWhite, onValueChange = { newWhite = it },
                        placeholder = "/storage/emulated/0/DCIM or Backups",
                    )
                    whiteList.forEach { w ->
                        action(
                            icon = Icons.Rounded.Lock, title = w, actionLabel = "Remove",
                            onClick = {
                                scope.launch { AppPreferences.set(AppPreferences.JUNK_WHITELIST, whiteList.filter { it != w }.joinToString("\n")) }
                            },
                        )
                    }
                }
                PetalTonalButton(
                    onClick = {
                        if (newWhite.isNotBlank()) scope.launch {
                            AppPreferences.set(AppPreferences.JUNK_WHITELIST, (whiteList + newWhite.trim()).distinct().joinToString("\n"))
                            newWhite = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add to whitelist", style = PetalText.button) }

                PetalRowGroup {
                    textField(
                        icon = Icons.Rounded.Shield, label = "Custom delete rule (regex)",
                        value = newRule, onValueChange = { newRule = it },
                        placeholder = "Download/.*\\.torrent",
                        supportingText = "Matched against the path inside shared storage",
                    )
                    ruleList.forEach { r ->
                        action(
                            icon = Icons.Rounded.Shield, title = r, actionLabel = "Remove",
                            onClick = {
                                scope.launch { AppPreferences.set(AppPreferences.JUNK_CUSTOM_RULES, ruleList.filter { it != r }.joinToString("\n")) }
                            },
                        )
                    }
                }
                PetalTonalButton(
                    onClick = {
                        val rule = newRule.trim()
                        if (rule.isEmpty()) return@PetalTonalButton
                        if (runCatching { Regex(rule) }.isFailure) {
                            SpectraSounds.toastText(context, "Invalid regex", Toast.LENGTH_SHORT).show()
                        } else scope.launch {
                            AppPreferences.set(AppPreferences.JUNK_CUSTOM_RULES, (ruleList + rule).distinct().joinToString("\n"))
                            newRule = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Add rule", style = PetalText.button) }
            }
        }
    }

    // ------------------------------------------------------------------- screen
    SpectraScaffold(
        title = "Cache Cleaner",
        subtitle = if (tab == TAB_CACHE) "Clear app caches via Shizuku" else "Logs, temp files & leftovers",
        pageKey = "cache_cleaner",
        onBack = { navController.popBackStack() },
        headerBottomContent = if (tab == TAB_CACHE && entries.isNotEmpty()) {
            {
                SpectraSearchField(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search apps…",
                )
            }
        } else null, contentBehindNavBar = true) { padding ->
        SpectraPullToRefreshBox(
            isRefreshing = if (tab == TAB_CACHE) loadingApps else scanning,
            onRefresh = { if (tab == TAB_CACHE) loadApps() else if (allFiles) startScan() },
            modifier = Modifier.fillMaxSize().padding(padding).padding(top = LocalSpectraHeaderHeight.current),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = spectraNavBarContentPadding(includeHeader = false),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(key = "tabs") {
                    ExpressiveButtonGroup(
                        items = listOf(
                            ExpressiveSegmentItem(TAB_CACHE, "App cache", Icons.Rounded.Apps),
                            ExpressiveSegmentItem(TAB_JUNK, "Junk files", Icons.Rounded.CleaningServices),
                        ),
                        selectedId = tab,
                        onItemSelected = { tab = it },
                    )
                }

                if (tab == TAB_CACHE) {
                    appCacheSection(
                        shizukuReady = shizukuReady,
                        totalCache = totalCache,
                        storage = CacheCleanerHelper.getStorageInfo(context),
                        fmt = ::fmt,
                        loading = loadingApps,
                        displayed = displayed,
                        hasEntries = entries.isNotEmpty(),
                        cacheFilter = cacheFilter,
                        onFilter = { cacheFilter = it },
                        selected = selected,
                        onSelected = { selected = it },
                        cleaning = cleaning,
                        progress = progress,
                        result = cacheResult,
                        resultIsError = cacheResultIsError,
                        onClean = {
                            scope.launch {
                                cleaning = true; cacheResult = null; progress = null
                                val picked = entries.filter { it.packageName in selected }
                                val res = if (picked.isNotEmpty()) {
                                    CacheCleanerHelper.clearCacheForPackages(context, picked) { d, t -> progress = d to t }
                                } else {
                                    CacheCleanerHelper.clearAllCaches(context, entries) { d, t -> progress = d to t }
                                }
                                cacheResultIsError = res.succeeded == 0
                                cacheResult = if (res.succeeded > 0) {
                                    "Freed ${fmt(res.freedBytes)}" +
                                        if (res.errors.isNotEmpty()) " • ${res.errors.size} failed" else ""
                                } else res.errors.firstOrNull() ?: "Nothing was cleared"
                                selected = emptySet(); cleaning = false; progress = null
                                loadApps()
                            }
                        },
                        onGetShizuku = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=moe.shizuku.privileged.api"))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                        onGrant = { ShizukuManager.requestPermission() },
                    )
                } else {
                    junkSection(
                        context = context,
                        allFiles = allFiles,
                        shizukuReady = shizukuReady,
                        scanning = scanning,
                        scanFound = scanFound,
                        scanned = scanned,
                        junk = junk,
                        selectedCats = selectedCats,
                        onToggleCat = { c, on -> selectedCats = if (on) selectedCats + c else selectedCats - c },
                        onReview = { reviewCat = it },
                        junkCleaning = junkCleaning,
                        result = junkResult,
                        selectedBytes = selectedJunkBytes,
                        fmt = ::fmt,
                        onScan = { startScan() },
                        onClean = { confirmJunk = true },
                        catLogs = catLogs, catEmpty = catEmpty, catAds = catAds, catApk = catApk, catOrphans = catOrphans,
                        setPref = { key, v -> scope.launch { AppPreferences.set(key, v) } },
                        clearClipboard = clearClipboard,
                        scheduleHours = scheduleHours,
                        scheduleTrim = scheduleTrim,
                        onSchedule = { h ->
                            scope.launch { AppPreferences.set(AppPreferences.JUNK_SCHEDULE_HOURS, h) }
                            JunkCleanScheduler.schedule(context, h)
                        },
                        onRules = { showRules = true },
                    )
                }
            }
        }
    }
}

// ------------------------------------------------------------------------- App cache tab

private fun LazyListScope.appCacheSection(
    shizukuReady: Boolean,
    totalCache: Long,
    storage: CacheCleanerHelper.StorageInfo,
    fmt: (Long) -> String,
    loading: Boolean,
    displayed: List<CacheEntry>,
    hasEntries: Boolean,
    cacheFilter: String,
    onFilter: (String) -> Unit,
    selected: Set<String>,
    onSelected: (Set<String>) -> Unit,
    cleaning: Boolean,
    progress: Pair<Int, Int>?,
    result: String?,
    resultIsError: Boolean,
    onClean: () -> Unit,
    onGetShizuku: () -> Unit,
    onGrant: () -> Unit,
) {
    item(key = "hero") {
        PetalStatusHeroCard(
            title = if (hasEntries) "${fmt(totalCache)} of cache" else "App cache",
            subtitle = "${fmt(storage.freeBytes)} free of ${fmt(storage.totalBytes)}",
            statusText = if (shizukuReady) "Shizuku Ready" else "Shizuku Needed",
            icon = Icons.Rounded.CleaningServices,
            statusActive = shizukuReady,
            actionLabel = if (shizukuReady) null else "Get Shizuku",
            onActionClick = if (shizukuReady) null else onGetShizuku,
        )
    }

    if (!shizukuReady) {
        item(key = "need_shizuku") {
            PetalInfoCard(
                icon = Icons.Rounded.Warning,
                title = "Shizuku required to clean",
                subtitle = "Start Shizuku and grant Spectra permission. Sizes may be incomplete until Usage Access or Shizuku is available.",
                isError = true,
                actionLabel = "Grant",
                onAction = onGrant,
            )
        }
    }

    item(key = "actions") {
        val label: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
            Icon(Icons.Rounded.CleaningServices, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                when {
                    cleaning && progress != null -> "Clearing ${progress.first}/${progress.second}…"
                    cleaning -> "Clearing…"
                    selected.isNotEmpty() -> "Clear ${selected.size} selected"
                    else -> "Hold to clean all caches"
                },
                style = PetalText.button,
            )
        }
        val canClean = shizukuReady && !cleaning
        if (selected.isEmpty() && !cleaning) {
            // Clearing everything needs a deliberate hold.
            app.spectra.tweaker.ui.m3e.PetalHoldButton(onClean, Modifier.fillMaxWidth(), canClean, content = label)
        } else {
            PetalButton(onClick = onClean, modifier = Modifier.fillMaxWidth(), enabled = canClean, isLoading = cleaning, content = label)
        }
    }

    if (result != null) {
        item(key = "result") {
            PetalInfoCard(
                icon = if (resultIsError) Icons.Rounded.Warning else Icons.Rounded.CleaningServices,
                title = if (resultIsError) "Clean status" else "Clean finished",
                subtitle = result,
                isError = resultIsError,
            )
        }
    }

    item(key = "filters") {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("cache" to "With cache", "user" to "User apps", "system" to "System apps", "all" to "All").forEach { (id, label) ->
                PetalFilterChip(selected = cacheFilter == id, onClick = { onFilter(id) }, label = { Text(label) })
            }
        }
    }

    if (displayed.isNotEmpty()) {
        item(key = "select_all") {
            PetalSettingsSection(title = "Selection") {
                PetalRowGroup {
                    checkbox(
                        icon = Icons.Rounded.SelectAll,
                        title = "Select all (${displayed.size} apps)",
                        subtitle = "${selected.size} selected • leave empty to clean everything",
                        checked = displayed.all { it.packageName in selected },
                        onCheckedChange = { on -> onSelected(if (on) displayed.map { it.packageName }.toSet() else emptySet()) },
                    )
                }
            }
        }
    }

    if (loading && displayed.isEmpty()) {
        item(key = "loading") {
            Box(Modifier.fillMaxWidth().padding(36.dp), contentAlignment = Alignment.Center) { SpectraContainedLoadingIndicator() }
        }
    }

    itemsIndexed(displayed, key = { _, e -> e.packageName }) { idx, entry ->
        val checked = entry.packageName in selected
        val (bg, fg) = petalBadgeVariantFor(idx).colors()
        PetalGroupListRow(
            position = petalGroupPositionFor(idx, displayed.size),
            selected = checked,
            onClick = { onSelected(if (checked) selected - entry.packageName else selected + entry.packageName) },
            leading = { PetalGroupIconBadge(icon = Icons.Rounded.Apps, container = bg, tint = fg) },
            content = {
                Text(entry.appName, style = PetalText.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(entry.packageName, style = PetalText.rowSubtitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fmt(entry.cacheSizeBytes), style = PetalText.rowSubtitle)
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { onSelected(if (it) selected + entry.packageName else selected - entry.packageName) },
                    )
                }
            },
        )
    }
}

// ------------------------------------------------------------------------- Junk tab

private fun LazyListScope.junkSection(
    context: android.content.Context,
    allFiles: Boolean,
    shizukuReady: Boolean,
    scanning: Boolean,
    scanFound: Int,
    scanned: Boolean,
    junk: List<JunkItem>,
    selectedCats: Set<JunkCategory>,
    onToggleCat: (JunkCategory, Boolean) -> Unit,
    onReview: (JunkCategory) -> Unit,
    junkCleaning: Boolean,
    result: String?,
    selectedBytes: Long,
    fmt: (Long) -> String,
    onScan: () -> Unit,
    onClean: () -> Unit,
    catLogs: Boolean, catEmpty: Boolean, catAds: Boolean, catApk: Boolean, catOrphans: Boolean,
    setPref: (androidx.datastore.preferences.core.Preferences.Key<Boolean>, Boolean) -> Unit,
    clearClipboard: Boolean,
    scheduleHours: Int,
    scheduleTrim: Boolean,
    onSchedule: (Int) -> Unit,
    onRules: () -> Unit,
) {
    val grouped = junk.groupBy { it.category }
    val totalBytes = junk.sumOf { it.sizeBytes }

    item(key = "junk_hero") {
        PetalStatusHeroCard(
            title = when {
                scanning -> "Scanning… $scanFound found"
                scanned -> "${fmt(totalBytes)} of junk"
                else -> "Junk files"
            },
            subtitle = if (scanned) "${junk.size} items in ${grouped.size} groups" else "Logs, temp files, ad leftovers and empty folders",
            statusText = if (allFiles) "Ready" else "Access needed",
            icon = Icons.Rounded.CleaningServices,
            statusActive = allFiles,
        )
    }

    if (!allFiles) {
        item(key = "perm") {
            PetalInfoCard(
                icon = Icons.Rounded.Lock,
                title = "All files access",
                subtitle = "Spectra needs it to find and remove junk on shared storage. Nothing is deleted until you confirm.",
                isError = true,
                actionLabel = "Grant",
                onAction = {
                    val pkgUri = Uri.parse("package:${context.packageName}")
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, pkgUri)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }.onFailure {
                        runCatching {
                            context.startActivity(
                                Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                    }
                },
            )
        }
    }

    item(key = "junk_actions") {
        val busy = scanning || junkCleaning
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (busy) { PetalLoadingIndicator(Modifier.size(24.dp)); Spacer(Modifier.width(8.dp)) }
            val canClean = !busy && junk.any { it.category in selectedCats }
            var menu by remember { mutableStateOf(false) }
            Box {
                app.spectra.tweaker.ui.m3e.PetalSplitButton(
                    primaryLabel = if (canClean) "Clean ${fmt(selectedBytes)}" else if (scanned) "Rescan" else "Scan",
                    primaryIcon = SpectraIcons.Refresh,
                    onPrimaryClick = { if (canClean) onClean() else onScan() },
                    onSecondaryClick = { menu = true },
                    enabled = allFiles && !busy,
                )
                app.spectra.tweaker.ui.m3e.PetalDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(if (scanned) "Rescan" else "Scan") }, onClick = { menu = false; onScan() })
                }
            }
        }
    }

    if (result != null) {
        item(key = "junk_result") {
            PetalInfoCard(icon = Icons.Rounded.CleaningServices, title = "Junk cleaned", subtitle = result)
        }
    }

    if (scanned && grouped.isEmpty() && !scanning) {
        item(key = "clean_already") {
            PetalInfoCard(icon = Icons.Rounded.Shield, title = "Nothing to clean", subtitle = "No junk matched your current rules.")
        }
    }

    if (grouped.isNotEmpty()) {
        val cats = grouped.keys.sortedBy { it.ordinal }
        itemsIndexed(cats, key = { _, c -> "cat_${c.name}" }) { idx, cat ->
            val list = grouped.getValue(cat)
            val on = cat in selectedCats
            val (bg, fg) = petalBadgeVariantFor(idx).colors()
            PetalGroupListRow(
                position = petalGroupPositionFor(idx, cats.size),
                selected = on,
                onClick = { onReview(cat) },
                leading = { PetalGroupIconBadge(icon = cat.icon(), container = bg, tint = fg) },
                content = {
                    Text(cat.title, style = PetalText.rowTitle, maxLines = 1)
                    Text("${list.size} items • ${fmt(list.sumOf { it.sizeBytes })} • tap to review", style = PetalText.rowSubtitle, maxLines = 2)
                },
                trailing = { Checkbox(checked = on, onCheckedChange = { onToggleCat(cat, it) }) },
            )
        }
    }

    item(key = "what_to_scan") {
        PetalSettingsSection(title = "What to scan") {
            PetalRowGroup {
                toggle(Icons.Rounded.Description, "Logs & temp files", JunkCategory.LOGS_TEMP.description, catLogs) { setPref(AppPreferences.JUNK_CAT_LOGS_TEMP, it) }
                toggle(Icons.Rounded.Folder, "Empty files & folders", JunkCategory.EMPTY.description, catEmpty) { setPref(AppPreferences.JUNK_CAT_EMPTY, it) }
                toggle(Icons.Rounded.Block, "Ad & tracker leftovers", JunkCategory.ADS.description, catAds) { setPref(AppPreferences.JUNK_CAT_ADS, it) }
                toggle(Icons.Rounded.Android, "Installer files", JunkCategory.APK.description, catApk) { setPref(AppPreferences.JUNK_CAT_APK, it) }
                toggle(Icons.Rounded.Storage, "Orphaned app folders", JunkCategory.ORPHANS.description, catOrphans, enabled = shizukuReady) { setPref(AppPreferences.JUNK_CAT_ORPHANS, it) }
                nav(Icons.Rounded.Lock, "Whitelist & custom rules", "Protect paths, add your own regex rules", onClick = onRules)
            }
        }
    }

    item(key = "automation") {
        PetalSettingsSection(title = "Automation") {
            PetalRowGroup {
                radio(Icons.Rounded.Schedule, "Manual only", null, scheduleHours == 0) { onSchedule(0) }
                radio(Icons.Rounded.Schedule, "Clean daily", "While idle and battery not low", scheduleHours == 24) { onSchedule(24) }
                radio(Icons.Rounded.Schedule, "Clean weekly", "While idle and battery not low", scheduleHours == 168) { onSchedule(168) }
                toggle(
                    Icons.Rounded.CleaningServices, "Also trim app caches", "Scheduled runs call trim-caches when Shizuku is on",
                    scheduleTrim, enabled = scheduleHours > 0,
                ) { setPref(AppPreferences.JUNK_SCHEDULE_TRIM_CACHES, it) }
                toggle(
                    Icons.Rounded.ContentPaste, "Clear clipboard after cleaning", "Android may ignore this while Spectra is in the background",
                    clearClipboard,
                ) { setPref(AppPreferences.JUNK_CLEAR_CLIPBOARD, it) }
            }
        }
    }
}
