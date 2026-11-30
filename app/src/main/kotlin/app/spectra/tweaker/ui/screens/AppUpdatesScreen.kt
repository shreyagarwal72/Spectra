// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.appupdater.AppUpdaterHelper
import app.spectra.tweaker.features.appupdater.AppUpdatesViewModel
import app.spectra.tweaker.features.appupdater.UpdateResult
import app.spectra.tweaker.features.appupdater.domain.ApkInstallerHelper
import app.spectra.tweaker.features.appupdater.domain.InstallResult
import app.spectra.tweaker.ui.m3e.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

// ---------------------------------------------------------------------------
// Changelog markdown parser — converts GitHub release body into typed sections
// ---------------------------------------------------------------------------

private data class ChangelogSection(val emoji: String, val title: String, val items: List<String>)

private fun parseReleaseBody(body: String): List<ChangelogSection> {
    if (body.isBlank()) return emptyList()
    val sections = mutableListOf<ChangelogSection>()
    var currentEmoji = ""
    var currentTitle = ""
    var currentItems = mutableListOf<String>()

    fun flush() {
        if (currentTitle.isNotBlank() && currentItems.isNotEmpty()) {
            sections += ChangelogSection(currentEmoji, currentTitle, currentItems.toList())
        }
    }

    for (rawLine in body.lines()) {
        val line = rawLine.trim()
        when {
            // H3/H4 heading → new section
            line.matches(Regex("#{1,4}\\s+.*")) -> {
                flush()
                val heading = line.replace(Regex("^#{1,4}\\s+"), "")
                // Split leading emoji from title
                val emojiMatch = Regex("^([\\p{So}\\p{Sk}\\p{Sm}✨🐛⚡🎨♻️🔧⚙️📝🧪🗒🔐]+)\\s*(.*)").find(heading)
                currentEmoji = emojiMatch?.groupValues?.get(1)?.trim() ?: ""
                currentTitle  = emojiMatch?.groupValues?.get(2)?.trim() ?: heading
                currentItems  = mutableListOf()
            }
            // Bullet item
            line.matches(Regex("[*\\-]\\s+.*")) -> {
                val text = line.replace(Regex("^[*\\-]\\s+"), "")
                    .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")  // strip bold markers
                    .replace(Regex("`([^`]+)`"), "$1")             // strip code ticks
                currentItems += text
            }
            // Plain non-empty lines (e.g. checksums) — skip
            else -> { /* ignore */ }
        }
    }
    flush()
    // Drop the top-level version heading (usually "### Spectra vX.Y.Z (N)")
    return sections.filter { s ->
        !s.title.matches(Regex("Spectra v[0-9].*"))
    }
}

private fun sectionIcon(emoji: String, title: String): ImageVector = when {
    emoji.contains("✨") || title.contains("feature", true)  -> Icons.Rounded.AutoAwesome
    emoji.contains("🐛") || title.contains("bug", true)      -> Icons.Rounded.BugReport
    emoji.contains("⚡") || title.contains("perf", true)     -> Icons.Rounded.Speed
    emoji.contains("🎨") || title.contains("ui", true) ||
            title.contains("design", true)                    -> Icons.Rounded.Palette
    emoji.contains("🔧") || title.contains("chore", true)    -> Icons.Rounded.Build
    emoji.contains("⚙️") || title.contains("ci", true) ||
            title.contains("build", true)                     -> Icons.Rounded.Settings
    emoji.contains("📝") || title.contains("doc", true)      -> Icons.Rounded.Description
    emoji.contains("🔐") || title.contains("checksum", true) -> Icons.Rounded.Lock
    else                                                      -> Icons.Rounded.NewReleases
}

// ---------------------------------------------------------------------------
// Composables
// ---------------------------------------------------------------------------

@Composable
private fun ChangelogSectionCard(section: ChangelogSection) {
    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            // Section header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = sectionIcon(section.emoji, section.title),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (section.emoji.isNotBlank()) "${section.emoji} ${section.title}"
                           else section.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(10.dp))
            // Bullet items
            section.items.forEach { item ->
                Row(
                    modifier = Modifier.padding(vertical = 3.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = item,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
private fun ReleaseNotesBlock(body: String, versionLabel: String) {
    val sections = remember(body) { parseReleaseBody(body) }
    if (sections.isEmpty()) return

    PetalSectionLabel(text = "What's new in $versionLabel")
    Spacer(Modifier.height(6.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sections.forEach { section ->
            ChangelogSectionCard(section)
        }
    }
}

// ---------------------------------------------------------------------------
// Main screen
// ---------------------------------------------------------------------------

@Composable
fun AppUpdatesScreen(
    navController: NavController,
    viewModel: AppUpdatesViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
) {
    val context = LocalContext.current
    val scope   = rememberCoroutineScope()

    var isChecking      by remember { mutableStateOf(false) }
    var selfUpdate      by remember { mutableStateOf<UpdateResult?>(null) }
    var downloadProgress by remember { mutableStateOf(0f) }
    var isDownloading   by remember { mutableStateOf(false) }
    var statusText      by remember { mutableStateOf<String?>(null) }
    var stableOnly      by remember { mutableStateOf(true) }
    var ignoredApps     by remember { mutableStateOf(setOf<String>()) }

    fun checkUpdates() {
        isChecking = true
        statusText = "Checking latest releases…"
        scope.launch {
            val res = AppUpdaterHelper.checkSelfUpdate(context, stableOnly = stableOnly)
            selfUpdate = res
            isChecking = false
            statusText = when {
                res == null       -> "Could not reach GitHub"
                res.hasUpdate     -> "v${res.latestVersion} available"
                else              -> "Up to date · v${res.installedVersion}"
            }
        }
    }

    LaunchedEffect(Unit) { checkUpdates() }

    SpectraScaffold(
        title    = "App Updates",
        pageKey  = "app_updates",
        onBack   = { navController.popBackStack() },
        headerActions = {
            IconButton(onClick = { if (!isChecking) checkUpdates() }) {
                if (isChecking) {
                    CircularProgressIndicator(
                        modifier  = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector      = Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint             = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier       = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // ── Status hero card ──────────────────────────────────────────
            item(key = "hero") {
                val hasUpdate = selfUpdate?.hasUpdate == true
                PetalStatusHeroCard(
                    title        = "Spectra Update Center",
                    subtitle     = statusText ?: "Checking…",
                    statusText   = if (hasUpdate) "Update available" else "All apps up to date",
                    icon         = Icons.Rounded.SystemUpdateAlt,
                    statusActive = !hasUpdate,
                )
            }

            // ── Download progress (shown while downloading) ───────────────
            if (isDownloading) {
                item(key = "progress") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Downloading update…",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "${(downloadProgress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { downloadProgress },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                            )
                        }
                    }
                }
            }

            // ── Stable releases toggle ────────────────────────────────────
            item(key = "stable_toggle") {
                PetalRowGroup {
                    toggle(
                        title     = "Stable Releases Only",
                        subtitle  = "Hide alpha, beta, and nightly pre-releases",
                        icon      = Icons.Rounded.Verified,
                        checked   = stableOnly,
                        onCheckedChange = {
                            stableOnly = it
                            checkUpdates()
                        }
                    )
                }
            }

            // ── UPDATE AVAILABLE path ─────────────────────────────────────
            val update = selfUpdate
            if (update != null && update.hasUpdate && !ignoredApps.contains(update.packageName)) {

                item(key = "update_banner") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text  = "${update.appName} v${update.latestVersion}",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text  = "Installed: v${update.installedVersion}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text     = "UPDATE",
                                        style    = MaterialTheme.typography.labelSmall,
                                        color    = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PetalButton(
                                    onClick = {
                                        if (isDownloading) return@PetalButton
                                        isDownloading    = true
                                        downloadProgress = 0f
                                        statusText       = "Downloading update…"
                                        scope.launch(Dispatchers.IO) {
                                            try {
                                                val cacheDir = context.externalCacheDir ?: context.cacheDir
                                                val file     = File(cacheDir, "Spectra-update.apk")
                                                val conn = (URL(update.downloadUrl).openConnection() as HttpURLConnection).apply {
                                                    connectTimeout = 15_000
                                                    readTimeout    = 20_000
                                                    setRequestProperty("User-Agent", "Spectra-App/1.0")
                                                }
                                                val total = conn.contentLength
                                                conn.inputStream.use { input ->
                                                    FileOutputStream(file).use { output ->
                                                        val buf = ByteArray(4096)
                                                        var downloaded = 0L
                                                        var count: Int
                                                        while (input.read(buf).also { count = it } != -1) {
                                                            downloaded += count
                                                            if (total > 0) withContext(Dispatchers.Main) {
                                                                downloadProgress = downloaded.toFloat() / total
                                                            }
                                                            output.write(buf, 0, count)
                                                        }
                                                    }
                                                }
                                                // Verify checksum via GitHub asset digest if available
                                                if (!update.sha256Digest.isNullOrBlank()) {
                                                    val valid = AppUpdaterHelper.verifySha256(file, update.sha256Digest)
                                                    if (!valid) {
                                                        file.delete()
                                                        withContext(Dispatchers.Main) {
                                                            Toast.makeText(context, "SHA-256 mismatch — download may be corrupt", Toast.LENGTH_LONG).show()
                                                            isDownloading = false
                                                            statusText    = "Download verification failed"
                                                        }
                                                        return@launch
                                                    }
                                                }
                                                withContext(Dispatchers.Main) { statusText = "Installing…" }
                                                val res = ApkInstallerHelper.install(context, file)
                                                withContext(Dispatchers.Main) {
                                                    isDownloading = false
                                                    statusText    = when (res) {
                                                        is InstallResult.Success                -> "Installation successful!"
                                                        is InstallResult.Failed                 -> "Install failed: ${res.reason}"
                                                        is InstallResult.PendingUserConfirmation -> "Confirm in system prompt"
                                                    }
                                                }
                                            } catch (e: Exception) {
                                                withContext(Dispatchers.Main) {
                                                    isDownloading = false
                                                    statusText    = "Error: ${e.message}"
                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Download & Install") }

                                PetalTonalButton(
                                    onClick = { ignoredApps = ignoredApps + update.packageName }
                                ) { Text("Ignore") }
                            }
                        }
                    }
                }

                // Changelog for the new version
                if (!update.releaseBody.isNullOrBlank()) {
                    item(key = "update_changelog") {
                        ReleaseNotesBlock(
                            body         = update.releaseBody,
                            versionLabel = "v${update.latestVersion}"
                        )
                    }
                }

            } else if (!isChecking) {
                // ── UP TO DATE path ───────────────────────────────────────
                item(key = "up_to_date") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector        = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint               = MaterialTheme.colorScheme.primary,
                                modifier           = Modifier.size(48.dp)
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                text       = "Everything is up to date",
                                style      = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text  = "Spectra v${selfUpdate?.installedVersion ?: "?"} is the latest release",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Show what was in this version anyway
                val body = selfUpdate?.releaseBody
                if (!body.isNullOrBlank()) {
                    item(key = "current_changelog") {
                        val ver = selfUpdate?.installedVersion ?: ""
                        ReleaseNotesBlock(body = body, versionLabel = "v$ver")
                    }
                }
            }
        }
    }
}
