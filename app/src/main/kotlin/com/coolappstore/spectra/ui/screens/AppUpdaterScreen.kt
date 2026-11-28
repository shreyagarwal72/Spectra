// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import android.widget.ImageView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.features.appupdater.AppUpdaterHelper
import com.coolappstore.spectra.features.appupdater.AppUpdaterScheduler
import com.coolappstore.spectra.features.appupdater.AppUpdatesViewModel
import com.coolappstore.spectra.features.appupdater.UpdateResult
import com.coolappstore.spectra.features.appupdater.domain.TrackedRepo
import com.coolappstore.spectra.ui.m3e.PetalBottomSheet
import com.coolappstore.spectra.ui.m3e.PetalButton
import com.coolappstore.spectra.ui.m3e.PetalFilterChip
import com.coolappstore.spectra.ui.m3e.PetalGroupContainerCard
import com.coolappstore.spectra.ui.m3e.PetalGroupPosition
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalLoadingIndicator
import com.coolappstore.spectra.ui.m3e.PetalOutlinedButton
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.PetalSwitch
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.PetalTonalButton
import com.coolappstore.spectra.ui.m3e.SpectraContainedLoadingIndicator
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.ui.m3e.petalGroupPositionFor
import com.coolappstore.spectra.ui.m3e.statusColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun markdownToHtml(md: String, isDark: Boolean = true): String {
    val textColor = if (isDark) "#e0e0e0" else "#212121"
    val headingColor = if (isDark) "#bb86fc" else "#6200ea"
    val codeBg = if (isDark) "#2a2a2a" else "#f0f0f0"
    val codeColor = if (isDark) "#80cbc4" else "#006064"
    val preCodeBg = if (isDark) "#1e1e1e" else "#f5f5f5"
    val preCodeColor = if (isDark) "#e0e0e0" else "#212121"
    val linkColor = if (isDark) "#4db6ac" else "#00796b"
    val blockBorder = if (isDark) "#888" else "#bbb"
    val blockColor = if (isDark) "#aaa" else "#666"

    val codeBlocks = mutableListOf<String>()
    var html = md.replace(Regex("```[\\w]*\\n?([\\s\\S]*?)```")) {
        val idx = codeBlocks.size
        codeBlocks.add("<pre style='background:$preCodeBg;color:$preCodeColor;padding:12px;border-radius:8px;overflow-x:auto;font-size:13px;'><code>${it.groupValues[1].trim()}</code></pre>")
        "\u0000CODE$idx\u0000"
    }
    html = html.replace(Regex("(?m)^### (.+)$")) { "<h3 style='color:$headingColor;'>${it.groupValues[1]}</h3>" }
    html = html.replace(Regex("(?m)^## (.+)$")) { "<h2 style='color:$headingColor;'>${it.groupValues[1]}</h2>" }
    html = html.replace(Regex("(?m)^# (.+)$")) { "<h1 style='color:$headingColor;'>${it.groupValues[1]}</h1>" }
    html = html.replace(Regex("\\*\\*\\*(.+?)\\*\\*\\*")) { "<b><i>${it.groupValues[1]}</i></b>" }
    html = html.replace(Regex("\\*\\*(.+?)\\*\\*")) { "<b>${it.groupValues[1]}</b>" }
    html = html.replace(Regex("`(.+?)`")) { "<code style='background:$codeBg;padding:1px 5px;border-radius:3px;color:$codeColor;'>${it.groupValues[1]}</code>" }
    html = html.replace(Regex("\\[([^\\]]+)]\\(([^)]+)\\)")) { "<a href='${it.groupValues[2]}' style='color:$linkColor;'>${it.groupValues[1]}</a>" }
    html = html.replace(Regex("!\\[([^\\]]*)]\\(([^)]+)\\)")) { "<a href='${it.groupValues[2]}'>[image]</a>" }
    html = html.replace(Regex("(?m)^[-*+] (.+)$")) { "<li>${it.groupValues[1]}</li>" }
    html = html.replace(Regex("(?m)^\\d+\\. (.+)$")) { "<li>${it.groupValues[1]}</li>" }
    html = html.replace(Regex("(<li>[\\s\\S]*?</li>\n?)+")) { "<ul style='padding-left:20px;margin:4px 0;'>${it.value}</ul>" }
    html = html.replace(Regex("(?m)^> (.+)$")) { "<blockquote style='border-left:3px solid $blockBorder;padding-left:12px;color:$blockColor;margin:4px 0;'>${it.groupValues[1]}</blockquote>" }
    html = html.replace(Regex("\n\n+"), "<br><br>").replace("\n", "<br>")
    codeBlocks.forEachIndexed { i, block -> html = html.replace("\u0000CODE$i\u0000", block) }
    return "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'><style>body{font-family:-apple-system,Roboto,sans-serif;font-size:14px;line-height:1.7;color:$textColor;background:transparent;padding:0;margin:0;}h1,h2,h3{margin:8px 0 4px;}a{color:$linkColor;}ul,ol{margin:4px 0;}li{margin:2px 0;}pre{margin:8px 0;}</style></head><body>$html</body></html>"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUpdaterScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val viewModel: AppUpdatesViewModel = viewModel()

    val trackedRepos by viewModel.trackedRepos
    val isLoading by viewModel.isLoading
    val refreshingRepoIds by viewModel.refreshingRepoIds
    val updateProgress by viewModel.updateProgress
    val errorMessage by viewModel.errorMessage
    val installingRepoId by viewModel.installingRepoId
    val installStatus by viewModel.installStatus

    var showAddSheet by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val isSearching by viewModel.isSearching
    val searchResult by viewModel.searchResult
    val latestRelease by viewModel.latestRelease
    val availableApks by viewModel.availableApks
    val selectedApkName by viewModel.selectedApkName
    val allowPreReleases by viewModel.allowPreReleases

    var repoToShowNotes by remember { mutableStateOf<TrackedRepo?>(null) }
    var checking by remember { mutableStateOf(false) }
    var selfUpdate by remember { mutableStateOf<UpdateResult?>(null) }
    val autoCheckMins by AppPreferences.get(AppPreferences.APP_UPDATER_AUTO_CHECK_MINS, 0).collectAsState(0)

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { try { context.contentResolver.openOutputStream(it)?.use { os -> viewModel.exportTrackedRepos(context, os) } } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("AppUpdaterScreen", "Handled Exception", e) } }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { try { context.contentResolver.openInputStream(it)?.use { ins -> viewModel.importTrackedRepos(context, ins) } } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("AppUpdaterScreen", "Handled Exception", e) } }
    }

    LaunchedEffect(Unit) { viewModel.loadTrackedRepos(context) }

    LaunchedEffect(trackedRepos) {
        if (trackedRepos.isNotEmpty() && refreshingRepoIds.isEmpty()) {
            viewModel.checkForUpdates(context)
        }
    }

    LaunchedEffect(errorMessage) { if (errorMessage != null && !showAddSheet) viewModel.clearError() }

    if (showAddSheet) {
        PetalBottomSheet(
            onDismissRequest = { showAddSheet = false; viewModel.clearSearch(); searchQuery = "" },
            title = "Track GitHub App",
        ) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Paste a GitHub URL or owner/repo to search for APK releases.", style = PetalText.rowSubtitle)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it; viewModel.onSearchQueryChanged(it) },
                    label = { Text("github.com/owner/repo or owner/repo") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = { if (isSearching) PetalLoadingIndicator(Modifier.size(20.dp)) },
                )
                PetalButton(
                    onClick = { viewModel.searchRepo(context) },
                    enabled = searchQuery.isNotBlank() && !isSearching,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Search", style = PetalText.button) }

                errorMessage?.let {
                    PetalInfoCard(icon = Icons.Rounded.SystemUpdateAlt, title = "Error", subtitle = it, isError = true)
                }

                val repo = searchResult
                val release = latestRelease
                if (repo != null && release != null) {
                    PetalGroupContainerCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(repo.name, style = PetalText.cardTitle)
                            repo.description?.let { Text(it, style = PetalText.rowSubtitle) }
                            Text("${repo.stars} stars  •  Latest: ${release.tagName}", style = PetalText.badge)
                            if (availableApks.size > 1) {
                                Spacer(Modifier.height(4.dp))
                                Text("Select APK:", style = PetalText.rowTitle)
                                availableApks.forEach { apk ->
                                    Row(
                                        Modifier.fillMaxWidth().clickable { viewModel.setSelectedApk(apk) }.padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        RadioButton(selected = selectedApkName == apk, onClick = { viewModel.setSelectedApk(apk) })
                                        Text(apk, style = PetalText.rowSubtitle)
                                    }
                                }
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Allow pre-releases", style = PetalText.rowSubtitle)
                                PetalSwitch(checked = allowPreReleases, onCheckedChange = { viewModel.setAllowPreReleases(it) })
                            }
                        }
                    }
                    PetalButton(
                        onClick = { viewModel.trackRepo(context); showAddSheet = false; searchQuery = "" },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Track This App", style = PetalText.button)
                    }
                }
            }
        }
    }

    repoToShowNotes?.let { repo ->
        PetalBottomSheet(
            onDismissRequest = { repoToShowNotes = null },
            title = "${repo.name} — ${repo.latestTagName}",
        ) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (repo.latestReleaseBody.isNullOrBlank()) {
                    SpectraContainedLoadingIndicator(Modifier.align(Alignment.CenterHorizontally))
                } else {
                    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                    val htmlContent = remember(repo.latestReleaseBody, isDark) { markdownToHtml(repo.latestReleaseBody, isDark) }
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                settings.javaScriptEnabled = false
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = true
                                settings.setSupportZoom(false)
                                setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            }
                        },
                        update = { wv -> wv.loadDataWithBaseURL(null, htmlContent, "text/html", "UTF-8", null) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp, max = 480.dp),
                    )
                }
                repo.latestReleaseUrl?.let { url ->
                    PetalOutlinedButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Open on GitHub", style = PetalText.button) }
                }
            }
        }
    }

    val pending = trackedRepos.filter { it.isUpdateAvailable }.sortedByDescending { it.publishedAt }
    val upToDate = trackedRepos.filter { !it.isUpdateAvailable }.sortedByDescending { it.publishedAt }

    SpectraScaffold(
        title = "App Updater",
        subtitle = "${trackedRepos.size} tracked · ${pending.size} updates",
        pageKey = "app_updater",
        onBack = { navController.popBackStack() },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true },
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ) { Icon(Icons.Rounded.Add, "Add repo") }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "GitHub App Updater",
                    subtitle = "Track and update sideloaded apps from GitHub releases",
                    statusText = if (pending.isNotEmpty()) "${pending.size} updates" else "All up to date",
                    icon = Icons.Rounded.SystemUpdateAlt,
                    statusActive = pending.isNotEmpty(),
                )
            }

            item(key = "spectra_self") {
                PetalSettingsSection(title = "Spectra") {
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.SystemUpdateAlt,
                            title = "Check for Spectra Updates",
                            subtitle = selfUpdate?.let {
                                if (it.hasUpdate) "Update Available v${it.latestVersion}" else "Up to date (v${it.installedVersion})"
                            } ?: "Check GitHub for latest Spectra release",
                            actionLabel = if (checking) "Checking…" else "Check",
                            enabled = !checking,
                            onClick = {
                                checking = true
                                scope.launch {
                                    selfUpdate = AppUpdaterHelper.checkSelfUpdate(context)
                                    checking = false
                                }
                            },
                        )
                        selfUpdate?.takeIf { it.hasUpdate }?.let { result ->
                            action(
                                icon = Icons.Rounded.Download,
                                title = "Download v${result.latestVersion}",
                                subtitle = "Installed: v${result.installedVersion}",
                                actionLabel = "Download",
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(result.downloadUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                },
                            )
                        }
                        row { pos, _ ->
                            PetalGroupContainerCard(position = pos) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Auto Check Interval", style = PetalText.rowTitle)
                                    val intervalOptions = listOf(0 to "Off", 15 to "15 min", 30 to "30 min", 60 to "1 hr", 360 to "6 hrs", 1440 to "24 hrs")
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(intervalOptions.size) { i ->
                                            val (mins, label) = intervalOptions[i]
                                            PetalFilterChip(
                                                selected = autoCheckMins == mins,
                                                onClick = {
                                                    scope.launch { AppPreferences.set(AppPreferences.APP_UPDATER_AUTO_CHECK_MINS, mins) }
                                                    AppUpdaterScheduler.schedule(context, mins)
                                                },
                                                label = { Text(label, style = PetalText.chip) },
                                                leadingIcon = if (autoCheckMins == mins) ({ Icon(Icons.Rounded.Check, null, Modifier.size(14.dp)) }) else null,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "toolbar") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PetalTonalButton(
                        onClick = { viewModel.checkForUpdates(context) },
                        enabled = refreshingRepoIds.isEmpty() && trackedRepos.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    ) {
                        if (refreshingRepoIds.isNotEmpty()) {
                            PetalLoadingIndicator(Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Checking...", style = PetalText.button)
                        } else {
                            Icon(Icons.Rounded.Refresh, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Check All", style = PetalText.button)
                        }
                    }
                    PetalOutlinedButton(
                        onClick = {
                            val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
                            exportLauncher.launch("spectra_updates_$ts.json")
                        },
                        modifier = Modifier.size(width = 56.dp, height = 44.dp),
                        contentPadding = PaddingValues(0.dp),
                    ) { Icon(Icons.Rounded.Upload, null, Modifier.size(18.dp)) }
                    PetalOutlinedButton(
                        onClick = { importLauncher.launch(arrayOf("application/json")) },
                        modifier = Modifier.size(width = 56.dp, height = 44.dp),
                        contentPadding = PaddingValues(0.dp),
                    ) { Icon(Icons.Rounded.Download, null, Modifier.size(18.dp)) }
                }
            }

            if (isLoading) {
                item(key = "loading") {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        SpectraContainedLoadingIndicator()
                    }
                }
            } else if (trackedRepos.isEmpty()) {
                item(key = "empty") {
                    PetalGroupContainerCard {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    Icons.Rounded.Apps,
                                    null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(56.dp),
                                )
                                Text("No apps tracked yet", style = PetalText.rowTitle)
                                Text("Tap + to add a GitHub repository", style = PetalText.rowSubtitle)
                            }
                        }
                    }
                }
            } else {
                if (pending.isNotEmpty()) {
                    item(key = "pending") {
                        PetalSettingsSection(title = "Updates Available (${pending.size})") {
                            pending.forEachIndexed { idx, repo ->
                                AppUpdaterRepoRow(
                                    repo = repo,
                                    position = petalGroupPositionFor(idx, pending.size),
                                    isRefreshing = refreshingRepoIds.contains(repo.fullName),
                                    isInstalling = installingRepoId == repo.fullName,
                                    installStatus = installStatus,
                                    downloadProgress = updateProgress,
                                    onInstall = { viewModel.downloadAndInstall(context, repo) },
                                    onDelete = { viewModel.untrackRepo(context, repo.fullName) },
                                    onShowNotes = { repoToShowNotes = repo; viewModel.fetchReleaseNotesIfNeeded(context, repo) },
                                )
                            }
                        }
                    }
                }

                if (upToDate.isNotEmpty()) {
                    item(key = "uptodate") {
                        PetalSettingsSection(title = "Up to Date (${upToDate.size})") {
                            upToDate.forEachIndexed { idx, repo ->
                                AppUpdaterRepoRow(
                                    repo = repo,
                                    position = petalGroupPositionFor(idx, upToDate.size),
                                    isRefreshing = refreshingRepoIds.contains(repo.fullName),
                                    isInstalling = installingRepoId == repo.fullName,
                                    installStatus = installStatus,
                                    downloadProgress = updateProgress,
                                    onInstall = { viewModel.downloadAndInstall(context, repo) },
                                    onDelete = { viewModel.untrackRepo(context, repo.fullName) },
                                    onShowNotes = { repoToShowNotes = repo; viewModel.fetchReleaseNotesIfNeeded(context, repo) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppUpdaterRepoRow(
    repo: TrackedRepo,
    position: PetalGroupPosition,
    isRefreshing: Boolean,
    isInstalling: Boolean,
    installStatus: String?,
    downloadProgress: Float,
    onInstall: () -> Unit,
    onDelete: () -> Unit,
    onShowNotes: () -> Unit,
) {
    val context = LocalContext.current
    val statusColors = MaterialTheme.colorScheme.statusColors

    val appIcon = remember(repo.mappedPackageName) {
        repo.mappedPackageName?.let { pkg ->
            try {
                context.packageManager.getApplicationIcon(pkg)
            } catch (_: Exception) {
                null
            }
        }
    }

    val statusDotColor = when {
        isRefreshing -> MaterialTheme.colorScheme.outline
        repo.isUpdateAvailable -> statusColors.danger
        else -> statusColors.success
    }

    PetalGroupContainerCard(position = position) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(52.dp)) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(MaterialTheme.shapes.medium)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (appIcon != null) {
                        AndroidView(
                            factory = { ctx ->
                                ImageView(ctx).apply {
                                    setImageDrawable(appIcon)
                                    scaleType = ImageView.ScaleType.CENTER_CROP
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(Icons.Rounded.Android, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                    }
                }
                Box(
                    Modifier
                        .size(14.dp)
                        .align(Alignment.BottomEnd)
                        .clip(CircleShape)
                        .background(statusDotColor)
                        .border(2.dp, MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                )
            }

            Column(Modifier.weight(1f)) {
                Text(repo.mappedAppName ?: repo.name, style = PetalText.rowTitle)
                Text(repo.fullName, style = PetalText.rowSubtitle)
                Spacer(Modifier.height(3.dp))
                if (repo.isUpdateAvailable && repo.mappedPackageName != null) {
                    Surface(shape = MaterialTheme.shapes.small, color = statusColors.dangerContainer) {
                        Text(
                            "Update available — ${repo.latestTagName}",
                            Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = PetalText.badge,
                            color = statusColors.onDangerContainer,
                        )
                    }
                } else {
                    Surface(shape = MaterialTheme.shapes.small, color = statusColors.successContainer) {
                        Text(
                            repo.latestTagName,
                            Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = PetalText.badge,
                            color = statusColors.onSuccessContainer,
                        )
                    }
                }
                if (isInstalling && installStatus != null) {
                    Spacer(Modifier.height(4.dp))
                    Text(installStatus, style = PetalText.badge, color = MaterialTheme.colorScheme.primary)
                    if (installStatus == "Downloading...") {
                        LinearProgressIndicator(progress = { downloadProgress }, modifier = Modifier.fillMaxWidth().padding(top = 2.dp))
                    }
                }
            }

            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isRefreshing || isInstalling) {
                    PetalLoadingIndicator(Modifier.size(22.dp))
                } else {
                    if (repo.isUpdateAvailable) {
                        PetalButton(
                            onClick = onInstall,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(34.dp),
                        ) { Text("Install", style = PetalText.badge) }
                    }
                    PetalOutlinedButton(
                        onClick = onShowNotes,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.height(34.dp),
                    ) { Text("Notes", style = PetalText.badge) }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
