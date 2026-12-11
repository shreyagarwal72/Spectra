// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.timemachine.SettingChange
import app.spectra.tweaker.features.timemachine.SettingsTimeMachine
import app.spectra.tweaker.features.timemachine.SnapshotMeta
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

private const val MAX_ROWS = 150

@Composable
fun SettingsTimeMachineScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ready by ShizukuManager.readyFlow.collectAsState()

    var snapshots by remember { mutableStateOf<List<SnapshotMeta>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    var comparing by remember { mutableStateOf<SnapshotMeta?>(null) }
    var changes by remember { mutableStateOf<List<SettingChange>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var confirmRevertAll by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch {
            snapshots = withContext(Dispatchers.IO) { SettingsTimeMachine.list(context) }
        }
    }

    fun compare(meta: SnapshotMeta) {
        scope.launch {
            busy = true
            val result = withContext(Dispatchers.IO) {
                val old = SettingsTimeMachine.load(context, meta.id)
                val live = SettingsTimeMachine.readLive()
                if (old == null || live == null) null else SettingsTimeMachine.diff(old, live)
            }
            if (result == null) {
                SpectraSounds.toastText(context, "Could not read settings (is Shizuku running?)", Toast.LENGTH_SHORT).show()
            } else {
                comparing = meta
                changes = result
                query = ""
            }
            busy = false
        }
    }

    fun takeSnapshot() {
        scope.launch {
            busy = true
            val label = "Snapshot " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date())
            val meta = withContext(Dispatchers.IO) { SettingsTimeMachine.snapshot(context, label) }
            SpectraSounds.toastText(
                context,
                if (meta != null) "Saved ${meta.keyCount} settings" else "Snapshot failed (is Shizuku running?)",
                Toast.LENGTH_SHORT,
            ).show()
            snapshots = withContext(Dispatchers.IO) { SettingsTimeMachine.list(context) }
            busy = false
        }
    }

    fun revertOne(change: SettingChange) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) { SettingsTimeMachine.revert(change) }
            if (ok) changes = changes.filterNot { it.id == change.id }
            SpectraSounds.toastText(context, if (ok) "Reverted ${change.key}" else "Could not revert ${change.key}", Toast.LENGTH_SHORT).show()
        }
    }

    fun revertAll() {
        val targets = changes.filterNot { SettingsTimeMachine.isProtected(it) }
        scope.launch {
            busy = true
            val reverted = withContext(Dispatchers.IO) {
                targets.filter { SettingsTimeMachine.revert(it) }.map { it.id }.toSet()
            }
            changes = changes.filterNot { it.id in reverted }
            SpectraSounds.toastText(context, "Reverted ${reverted.size} of ${targets.size}", Toast.LENGTH_SHORT).show()
            busy = false
        }
    }

    LaunchedEffect(Unit) { reload() }

    val shown = remember(changes, query) {
        val q = query.trim()
        changes.filter { q.isBlank() || it.key.contains(q, ignoreCase = true) || it.namespace.contains(q, ignoreCase = true) }
    }
    val revertable = changes.count { !SettingsTimeMachine.isProtected(it) }

    SpectraScaffold(
        title = "Settings Time Machine",
        subtitle = "Snapshot, diff and revert system settings",
        pageKey = "settings_time_machine",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = if (ready) "Shizuku active" else "Shizuku required",
                    subtitle = "Capture every system, secure and global setting, then see exactly what changed",
                    statusText = if (ready) "${snapshots.size} snapshots" else "Needs Shizuku",
                    icon = SpectraIcons.History,
                    statusActive = ready,
                )
            }

            item(key = "take") {
                PetalButton(
                    onClick = { takeSnapshot() },
                    enabled = ready && !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(SpectraIcons.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (busy) "Working…" else "Take snapshot now", style = PetalText.button)
                }
            }

            if (snapshots.isNotEmpty()) {
                item(key = "snapshots") {
                    PetalSettingsSection(title = "Snapshots") {
                        snapshots.forEachIndexed { index, meta ->
                            PetalGroupRow(
                                icon = SpectraIcons.History,
                                title = meta.label,
                                subtitle = "${meta.keyCount} settings · tap to compare with now",
                                position = petalGroupPositionFor(index, snapshots.size),
                                enabled = ready && !busy,
                                onClick = { compare(meta) },
                                trailing = {
                                    IconButton(onClick = {
                                        scope.launch {
                                            withContext(Dispatchers.IO) { SettingsTimeMachine.delete(context, meta.id) }
                                            if (comparing?.id == meta.id) {
                                                comparing = null
                                                changes = emptyList()
                                            }
                                            reload()
                                        }
                                    }) {
                                        Icon(SpectraIcons.Delete, "Delete snapshot", tint = MaterialTheme.colorScheme.error)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            val base = comparing
            if (base != null) {
                item(key = "summary") {
                    PetalInfoCard(
                        icon = SpectraIcons.Info,
                        title = if (changes.isEmpty()) "Nothing changed" else "${changes.size} settings differ",
                        subtitle = "Compared with “${base.label}”. Values that change on their own (clocks, counters) " +
                            "show up too, so revert only what you recognise.",
                        isError = false,
                    )
                }

                if (changes.isNotEmpty()) {
                    item(key = "revert_all") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PetalTonalButton(
                                onClick = { confirmRevertAll = true },
                                enabled = revertable > 0 && !busy,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(SpectraIcons.Restore, null)
                                Spacer(Modifier.width(8.dp))
                                Text("Revert all ($revertable)", style = PetalText.button)
                            }
                        }
                    }

                    item(key = "search") {
                        PetalGroupTextFieldRow(
                            icon = SpectraIcons.Search,
                            label = "Filter by key or namespace",
                            value = query,
                            onValueChange = { query = it },
                            position = PetalGroupPosition.SINGLE,
                        )
                    }

                    item(key = "changes") {
                        PetalSettingsSection(title = "Changes (${shown.size})") {
                            val rows = shown.take(MAX_ROWS)
                            rows.forEachIndexed { index, change ->
                                val locked = SettingsTimeMachine.isProtected(change)
                                PetalGroupRow(
                                    icon = if (locked) SpectraIcons.Lock else SpectraIcons.Restore,
                                    title = "${change.namespace} · ${change.key}",
                                    subtitle = "${(change.before ?: "(missing)").take(40)} → ${(change.after ?: "(removed)").take(40)}",
                                    position = petalGroupPositionFor(index, rows.size),
                                    enabled = !locked && !busy,
                                    onClick = { revertOne(change) },
                                    trailing = {
                                        Text(if (locked) "Protected" else "Revert", style = PetalText.value)
                                    },
                                )
                            }
                            if (shown.size > MAX_ROWS) {
                                Text(
                                    "Showing the first $MAX_ROWS. Use the filter to narrow it down.",
                                    style = PetalText.caption,
                                    modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = SpectraIcons.Info,
                    title = "Safety net",
                    subtitle = "Keys that control USB debugging, accessibility, notification access and keyboards are " +
                        "protected and can never be reverted from here. Snapshots stay on this device.",
                    isError = false,
                )
            }
        }
    }

    if (confirmRevertAll) {
        PetalDialog(
            onDismissRequest = { confirmRevertAll = false },
            title = "Revert $revertable settings?",
            confirmText = "Revert",
            onConfirm = {
                confirmRevertAll = false
                revertAll()
            },
        ) {
            Text(
                "Every changed setting that is not protected goes back to its snapshot value.",
                style = PetalText.dialogBody,
            )
        }
    }
}
