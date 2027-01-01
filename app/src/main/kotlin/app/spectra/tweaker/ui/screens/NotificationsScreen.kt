// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.PetalEmptyState
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.navigation.NavController
import app.spectra.tweaker.BuildConfig
import app.spectra.tweaker.features.welcome.ChangeType
import app.spectra.tweaker.features.welcome.ReleaseNote
import app.spectra.tweaker.features.welcome.ReleaseNotes
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupStatRow
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.SpectraSearchField
import app.spectra.tweaker.ui.m3e.statusColors
import app.spectra.tweaker.ui.navigation.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val FILTERS: List<Pair<String, ChangeType?>> = listOf(
    "All" to null,
    "New" to ChangeType.NEW,
    "Fixed" to ChangeType.FIXED,
    "Improved" to ChangeType.IMPROVED,
    "Other" to ChangeType.OTHER,
)

@Composable
fun NotificationsScreen(navController: NavController) {
    val context = LocalContext.current
    val statusColors = MaterialTheme.colorScheme.statusColors

    var shizukuReady by remember { mutableStateOf(ShizukuManager.isReady()) }
    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    // Re-check after the user comes back from Shizuku or system settings.
    LifecycleResumeEffect(Unit) {
        shizukuReady = ShizukuManager.isReady()
        hasOverlay = Settings.canDrawOverlays(context)
        onPauseOrDispose {}
    }

    val notes by produceState<List<ReleaseNote>?>(null) {
        value = withContext(Dispatchers.IO) { ReleaseNotes.loadAll(context, BuildConfig.VERSION_NAME) }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var filterIndex by rememberSaveable { mutableStateOf(0) }
    val filter = FILTERS[filterIndex].second
    val filtering = query.isNotBlank() || filter != null
    val visibleNotes = remember(notes, query, filter) { filterNotes(notes.orEmpty(), query.trim(), filter) }
    // Versions the user opened or closed by hand; otherwise only the newest is open.
    val toggled = remember { mutableStateMapOf<String, Boolean>() }

    SpectraScaffold(
        title = "Updates",
        subtitle = "What's new in v${BuildConfig.VERSION_NAME}",
        pageKey = "notifications",
        onBack = null,
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = spectraNavBarContentPadding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "service_alerts") {
                PetalSettingsSection(title = "System & Service Alerts") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = if (shizukuReady) SpectraIcons.CheckCircle else SpectraIcons.Warning,
                                label = "Shizuku Service",
                                subtitle = if (shizukuReady) "Running & authorized" else "Tap to set up Shizuku",
                                value = if (shizukuReady) "Ready" else "Setup",
                                valueColor = if (shizukuReady) statusColors.success else MaterialTheme.colorScheme.error,
                                position = pos,
                                variant = variant,
                                onClick = { navController.navigate(Screen.Shizuku.route) },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = if (hasOverlay) SpectraIcons.Security else SpectraIcons.Build,
                                label = "Overlay Permission",
                                subtitle = if (hasOverlay) "Granted for Volume & Power overlays" else "Required for Volume Panel & overlays",
                                value = if (hasOverlay) "OK" else "Fix",
                                valueColor = if (hasOverlay) statusColors.success else MaterialTheme.colorScheme.error,
                                position = pos,
                                variant = variant,
                                onClick = { openOverlaySettings(context) },
                            )
                        }
                    }
                }
            }

            item(key = "community") {
                PetalSettingsSection(title = "Community & Support") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = SpectraIcons.Campaign,
                                label = "Telegram Channel",
                                subtitle = "Announcements & releases",
                                value = "Join",
                                position = pos,
                                variant = variant,
                                onClick = {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/unknown_labs")),
                                    )
                                },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = SpectraIcons.Groups,
                                label = "Telegram Support Group",
                                subtitle = "Get help & chat",
                                value = "Join",
                                position = pos,
                                variant = variant,
                                onClick = {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/championworkspace")),
                                    )
                                },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = SpectraIcons.Forum,
                                label = "GitHub Discussions",
                                subtitle = "Share feedback, ideas & questions",
                                value = "Open",
                                position = pos,
                                variant = variant,
                                onClick = {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/shreyagarwal72/Spectra/discussions")),
                                    )
                                },
                            )
                        }
                        row { pos, variant ->
                            PetalGroupStatRow(
                                icon = SpectraIcons.Coffee,
                                label = "Buy Me a Coffee",
                                subtitle = "Support Spectra development",
                                value = "Support",
                                position = pos,
                                variant = variant,
                                onClick = {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://buymeacoffee.com/hereyourchampion")),
                                    )
                                },
                            )
                        }
                    }
                }
            }

            item(key = "search") {
                SpectraSearchField(query = query, onQueryChange = { query = it }, placeholder = "Search changelogs")
            }

            item(key = "filters") {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FILTERS.forEachIndexed { index, (label, _) ->
                        PetalFilterChip(
                            selected = filterIndex == index,
                            onClick = { filterIndex = index },
                            label = { Text(label, style = PetalText.button) },
                        )
                    }
                }
            }

            if (notes != null && visibleNotes.isEmpty()) {
                item(key = "empty") { PetalEmptyState("No matching changes") }
            }

            itemsIndexed(visibleNotes, key = { _, note -> note.version }) { index, note ->
                val expanded = filtering || (toggled[note.version] ?: (note.version == notes?.firstOrNull()?.version))
                // Cards further down appear without a queueing delay.
                StaggeredItem(if (index < 6) index else 0) {
                    VersionCard(
                        note = note,
                        expanded = expanded,
                        onToggle = if (filtering) null else ({ toggled[note.version] = !expanded }),
                    )
                }
            }

        }
    }
}

/**
 * Keeps notes matching [query] and [type]. A query that matches a version's name or summary keeps all of
 * its changes of that type; otherwise only the matching changes stay.
 */
private fun filterNotes(notes: List<ReleaseNote>, query: String, type: ChangeType?): List<ReleaseNote> =
    notes.mapNotNull { note ->
        val headerMatches = listOf("v${note.version}", note.name.orEmpty(), note.summary)
            .any { it.contains(query, ignoreCase = true) }
        val changes = note.changes.filter {
            (type == null || it.type == type) && (headerMatches || it.text.contains(query, ignoreCase = true))
        }
        val keep = changes.isNotEmpty() || (type == null && headerMatches)
        if (keep) note.copy(changes = changes) else null
    }

private fun openOverlaySettings(context: Context) {
    val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
    runCatching { context.startActivity(intent) }
        .onFailure { SpectraSounds.toastText(context, "Could not open overlay settings", Toast.LENGTH_SHORT).show() }
}
