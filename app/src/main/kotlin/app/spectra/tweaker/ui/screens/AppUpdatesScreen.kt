// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SystemUpdateAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.appupdater.ReleaseNote
import app.spectra.tweaker.features.appupdater.SelfUpdateInstaller
import app.spectra.tweaker.features.appupdater.SelfUpdateScheduler
import app.spectra.tweaker.features.appupdater.SelfUpdater
import app.spectra.tweaker.features.appupdater.UpdateInfo
import app.spectra.tweaker.features.appupdater.UpdateState
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalLinearProgress
import app.spectra.tweaker.ui.m3e.PetalLoadingIndicator
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSectionLabel
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Release notes parsing: GitHub body → summary, highlights and grouped sections
// ---------------------------------------------------------------------------

private data class NoteSection(val title: String, val items: List<String>)
private data class ParsedNote(val summary: String, val highlights: List<String>, val sections: List<NoteSection>)

private val BOLD = Regex("""\*\*([^*]+)\*\*""")
private val CODE = Regex("""`([^`]+)`""")

private fun clean(s: String) = s.replace(BOLD, "$1").replace(CODE, "$1").trim()

private fun parseNote(body: String): ParsedNote {
    val summary = StringBuilder()
    val highlights = mutableListOf<String>()
    val sections = mutableListOf<NoteSection>()
    var title: String? = null
    var items = mutableListOf<String>()
    fun flush() {
        val t = title
        if (t != null && items.isNotEmpty()) sections += NoteSection(t, items.toList())
        items = mutableListOf()
    }
    for (raw in body.lines()) {
        val line = raw.trim()
        when {
            line.isEmpty() || line == "---" -> Unit
            line.startsWith("####") -> { flush(); title = line.trimStart('#').trim() }
            line.startsWith("#") -> Unit // "### Spectra vX (N) - Name": already shown as the card title
            line.startsWith("- ") || line.startsWith("* ") -> {
                val text = clean(line.drop(2))
                if (title == null) highlights += text else items += text
            }
            title == null -> { if (summary.isNotEmpty()) summary.append(' '); summary.append(clean(line)) }
            else -> Unit
        }
    }
    flush()
    return ParsedNote(summary.toString(), highlights, sections)
}

private fun mb(bytes: Long) = "%.1f MB".format(bytes / 1_048_576.0)

// ---------------------------------------------------------------------------
// Building blocks
// ---------------------------------------------------------------------------

@Composable
private fun IconBox(icon: ImageVector, container: Color, tint: Color) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(16.dp)).background(container),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp)) }
}

@Composable
private fun Bullet(text: String, color: Color, style: androidx.compose.ui.text.TextStyle) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 8.dp).size(5.dp).clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.55f)))
        Spacer(Modifier.width(10.dp))
        Text(text, style = style, color = color)
    }
}

/** Rounded status banner. Update = secondary container, problems = error container, like Orion's update strip. */
@Composable
private fun Banner(container: Color, onContainer: Color, body: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(28.dp),
        color = container,
        contentColor = onContainer,
    ) { Column(Modifier.padding(20.dp), content = body) }
}

@Composable
private fun WhatsNewCard(note: ReleaseNote, isUpdate: Boolean, startOpen: Boolean) {
    val cs = MaterialTheme.colorScheme
    var open by rememberSaveable(note.tag) { mutableStateOf(startOpen) }
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    val container = if (isUpdate) cs.secondaryContainer else cs.surfaceContainer
    val onContainer = if (isUpdate) cs.onSecondaryContainer else cs.onSurface
    val sub = if (isUpdate) cs.onSecondaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant
    val parsed = remember(note.body) { parseNote(note.body) }

    Surface(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(24.dp),
        color = container,
        contentColor = onContainer,
    ) {
        Column {
            Row(
                Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconBox(
                    Icons.Rounded.NewReleases,
                    container = if (isUpdate) cs.secondary.copy(alpha = 0.18f) else cs.primaryContainer,
                    tint = if (isUpdate) cs.onSecondaryContainer else cs.onPrimaryContainer,
                )
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        note.title.ifBlank { "Spectra v${note.version}" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                    )
                    Text(
                        listOfNotNull("v${note.version}", note.date.ifBlank { null }, if (note.isPre) "Beta" else null).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = sub,
                        maxLines = 1,
                    )
                }
                Icon(Icons.Rounded.ExpandMore, contentDescription = if (open) "Hide changelog" else "Show changelog", modifier = Modifier.graphicsLayer { rotationZ = turn })
            }
            if (open) {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 18.dp)) {
                    if (parsed.summary.isBlank() && parsed.highlights.isEmpty() && parsed.sections.isEmpty()) {
                        Text("This release came without notes.", style = MaterialTheme.typography.bodyMedium, color = sub)
                    }
                    if (parsed.summary.isNotBlank()) {
                        Text(parsed.summary, style = MaterialTheme.typography.bodyMedium, color = onContainer)
                        Spacer(Modifier.height(6.dp))
                    }
                    parsed.highlights.forEach { Bullet(it, onContainer, MaterialTheme.typography.bodyMedium) }
                    parsed.sections.forEach { sec ->
                        Spacer(Modifier.height(12.dp))
                        Text(sec.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = if (isUpdate) onContainer else cs.primary)
                        Spacer(Modifier.height(4.dp))
                        sec.items.forEach { Bullet(it, sub.copy(alpha = 1f), MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Screen
// ---------------------------------------------------------------------------

@Composable
fun AppUpdatesScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val state by SelfUpdater.state.collectAsState()

    val autoCheck by AppPreferences.get(AppPreferences.UPDATER_AUTO_CHECK, true).collectAsState(true)
    val autoInstall by AppPreferences.get(AppPreferences.UPDATER_AUTO_INSTALL, true).collectAsState(true)
    val wifiOnly by AppPreferences.get(AppPreferences.UPDATER_WIFI_ONLY, true).collectAsState(true)
    val includePre by AppPreferences.get(AppPreferences.UPDATER_INCLUDE_PRE, false).collectAsState(false)
    var showBetaConfirm by remember { mutableStateOf(false) }
    val hours by AppPreferences.get(AppPreferences.UPDATER_INTERVAL_HOURS, 12).collectAsState(12)

    var canInstall by remember { mutableStateOf(context.packageManager.canRequestPackageInstalls()) }
    val silent = SelfUpdateInstaller.hasSilentRoute()

    LaunchedEffect(includePre) { SelfUpdater.check(context, includePre) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canInstall = context.packageManager.canRequestPackageInstalls()
        val s = SelfUpdater.state.value
        // Back from the "install unknown apps" screen with the permission granted: finish what was started
        if (s is UpdateState.NeedsPermission && canInstall) SelfUpdater.update(context, s.info, interactive = true)
    }

    fun openInstallPermission() {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun setPref(block: suspend () -> Unit) {
        scope.launch {
            block()
            SelfUpdateScheduler.sync(context)
        }
    }

    val info: UpdateInfo? = when (val s = state) {
        is UpdateState.UpToDate -> s.info
        is UpdateState.Available -> s.info
        is UpdateState.Downloading -> s.info
        is UpdateState.Installing -> s.info
        is UpdateState.NeedsPermission -> s.info
        is UpdateState.Failed -> s.info
        else -> null
    }
    val installed = SelfUpdater.installedVersionName(context)
    val checking = state is UpdateState.Checking || state is UpdateState.Idle

    SpectraScaffold(
        title = "App updates",
        pageKey = "app_updates",
        onBack = { navController.popBackStack() },
        headerActions = {
            IconButton(onClick = { SelfUpdater.check(context, includePre) }, enabled = !checking) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Check for updates", tint = cs.primary)
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── Current version ───────────────────────────────────────────
            item(key = "current") {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = cs.surfaceContainer) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconBox(Icons.Rounded.SystemUpdateAlt, cs.primaryContainer, cs.onPrimaryContainer)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Spectra", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                when (state) {
                                    is UpdateState.Available -> "v$installed · update available"
                                    is UpdateState.UpToDate -> "v$installed · up to date"
                                    is UpdateState.Downloading -> "v$installed · downloading"
                                    is UpdateState.Installing -> "v$installed · installing"
                                    is UpdateState.NeedsPermission -> "v$installed · permission needed"
                                    is UpdateState.Failed -> "v$installed · couldn't update"
                                    else -> "v$installed · checking…"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                            )
                        }
                        if (checking) PetalLoadingIndicator(Modifier.size(40.dp))
                    }
                }
            }

            // ── State banner ──────────────────────────────────────────────
            when (val s = state) {
                is UpdateState.Available -> item(key = "banner") {
                    Banner(cs.secondaryContainer, cs.onSecondaryContainer) {
                        Text("Update to v${s.info.version}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        if (s.info.title.isNotBlank()) Text(s.info.title, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            listOfNotNull(if (s.info.apkSize > 0) mb(s.info.apkSize) else null, s.info.date.ifBlank { null }).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSecondaryContainer.copy(alpha = 0.8f),
                        )
                        Spacer(Modifier.height(16.dp))
                        PetalButton(onClick = { SelfUpdater.update(context, s.info, interactive = true) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Update now")
                        }
                    }
                }

                is UpdateState.Downloading -> item(key = "banner") {
                    val frac = if (s.total > 0) (s.downloaded.toFloat() / s.total).coerceIn(0f, 1f) else 0f
                    Banner(cs.secondaryContainer, cs.onSecondaryContainer) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Downloading v${s.info.version}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("${(frac * 100).roundToInt()}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(14.dp))
                        PetalLinearProgress(
                            modifier = Modifier.fillMaxWidth(),
                            progress = { frac },
                            color = cs.primary,
                            trackColor = cs.surfaceContainerHighest,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            listOfNotNull(
                                if (s.total > 0) "${mb(s.downloaded)} of ${mb(s.total)}" else mb(s.downloaded),
                                if (s.bytesPerSec > 0) "${mb(s.bytesPerSec)}/s" else null,
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSecondaryContainer.copy(alpha = 0.8f),
                        )
                        Spacer(Modifier.height(12.dp))
                        PetalTonalButton(onClick = { SelfUpdater.cancel() }) { Text("Cancel") }
                    }
                }

                is UpdateState.Installing -> item(key = "banner") {
                    Banner(cs.secondaryContainer, cs.onSecondaryContainer) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            PetalLoadingIndicator(Modifier.size(44.dp))
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text("Installing v${s.info.version}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(s.message, style = MaterialTheme.typography.bodyMedium, color = cs.onSecondaryContainer.copy(alpha = 0.8f))
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Spectra will close and reopen when the update is done.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSecondaryContainer.copy(alpha = 0.8f),
                        )
                    }
                }

                is UpdateState.NeedsPermission -> item(key = "banner") {
                    Banner(cs.tertiaryContainer, cs.onTertiaryContainer) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Allow Spectra to install updates", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "v${s.info.version} is downloaded and checked. Android needs your OK once before an app can install its own updates.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Spacer(Modifier.height(14.dp))
                        PetalButton(onClick = ::openInstallPermission, modifier = Modifier.fillMaxWidth()) { Text("Open settings") }
                    }
                }

                is UpdateState.Failed -> item(key = "banner") {
                    Banner(cs.errorContainer, cs.onErrorContainer) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Error, contentDescription = null, modifier = Modifier.size(28.dp))
                            Spacer(Modifier.width(12.dp))
                            Text("Update didn't finish", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(s.message, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(14.dp))
                        PetalButton(
                            onClick = {
                                val i = s.info
                                if (i != null && i.hasUpdate) SelfUpdater.update(context, i, interactive = true)
                                else SelfUpdater.check(context, includePre)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Try again") }
                    }
                }

                is UpdateState.UpToDate -> item(key = "banner") {
                    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = cs.surfaceContainer) {
                        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = cs.primary, modifier = Modifier.size(32.dp))
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text("You're on the latest version", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("Spectra v$installed", style = MaterialTheme.typography.bodyMedium, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }

                else -> Unit
            }

            // ── What's new ────────────────────────────────────────────────
            val notes = info?.notes.orEmpty()
            if (notes.isNotEmpty()) {
                item(key = "notes_label") {
                    PetalSectionLabel(text = if (info?.hasUpdate == true) "What's new" else "What's in this version")
                }
                itemsIndexed(notes, key = { _, n -> n.tag }) { index, note ->
                    WhatsNewCard(note, isUpdate = info?.hasUpdate == true && index == 0, startOpen = index == 0)
                }
            }

            // ── Settings ──────────────────────────────────────────────────
            item(key = "settings_label") { PetalSectionLabel(text = "Automatic updates") }
            item(key = "settings") {
                PetalRowGroup {
                    toggle(
                        icon = Icons.Rounded.Autorenew,
                        title = "Check automatically",
                        subtitle = "Look for new Spectra releases in the background",
                        checked = autoCheck,
                        onCheckedChange = { v -> setPref { AppPreferences.set(AppPreferences.UPDATER_AUTO_CHECK, v) } },
                    )
                    toggle(
                        icon = Icons.Rounded.Download,
                        title = "Install automatically",
                        subtitle = if (silent) "Downloads and installs new versions silently with Shizuku"
                        else "Downloads new versions and installs them without opening a page",
                        checked = autoInstall,
                        enabled = autoCheck,
                        onCheckedChange = { v ->
                            setPref { AppPreferences.set(AppPreferences.UPDATER_AUTO_INSTALL, v) }
                            if (v) SelfUpdateScheduler.runOnce(context)
                        },
                    )
                    toggle(
                        icon = Icons.Rounded.Wifi,
                        title = "Wi-Fi only",
                        subtitle = "Don't download updates on mobile data",
                        checked = wifiOnly,
                        enabled = autoCheck,
                        onCheckedChange = { v -> setPref { AppPreferences.set(AppPreferences.UPDATER_WIFI_ONLY, v) } },
                    )
                    if (app.spectra.tweaker.BuildConfig.ALLOW_SELF_UPDATE) {
                        toggle(
                            icon = Icons.Rounded.Science,
                            title = "Join beta program",
                            subtitle = "Receive early beta builds before stable release",
                            checked = includePre,
                            onCheckedChange = { v ->
                                if (v) {
                                    showBetaConfirm = true
                                } else {
                                    scope.launch { AppPreferences.set(AppPreferences.UPDATER_INCLUDE_PRE, false) }
                                    SelfUpdater.check(context, false)
                                }
                            },
                        )
                    }
                    slider(
                        icon = Icons.Rounded.Schedule,
                        title = "Check every",
                        subtitle = "How often Spectra looks for updates",
                        valueLabel = "${hours}h",
                        value = hours.toFloat(),
                        valueRange = 6f..48f,
                        steps = 6,
                        enabled = autoCheck,
                        onValueChange = { v ->
                            val snapped = ((v / 6f).roundToInt() * 6).coerceIn(6, 48)
                            scope.launch { AppPreferences.set(AppPreferences.UPDATER_INTERVAL_HOURS, snapped) }
                        },
                        onValueChangeFinished = { SelfUpdateScheduler.sync(context) },
                    )
                    if (!silent && !canInstall) {
                        action(
                            icon = Icons.Rounded.Lock,
                            title = "Allow installing updates",
                            subtitle = "Needed once so Spectra can replace itself",
                            actionLabel = "Allow",
                            onClick = ::openInstallPermission,
                        )
                    }
                }
            }
        }
    }

    if (showBetaConfirm) {
        ModalBottomSheet(onDismissRequest = { showBetaConfirm = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Join beta program?",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Beta builds include unfinished features and may be unstable. " +
                        "If you leave the beta program later, Android cannot downgrade to an older stable version without uninstalling Spectra and losing your data.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                ) {
                    TextButton(onClick = { showBetaConfirm = false }) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            showBetaConfirm = false
                            scope.launch { AppPreferences.set(AppPreferences.UPDATER_INCLUDE_PRE, true) }
                            SelfUpdater.check(context, true)
                        },
                    ) {
                        Text("Join beta")
                    }
                }
            }
        }
    }
}
