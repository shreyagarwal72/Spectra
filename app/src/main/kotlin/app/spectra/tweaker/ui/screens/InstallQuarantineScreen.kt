// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.utils.SpectraSounds
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.quarantine.InstallQuarantineManager
import app.spectra.tweaker.features.quarantine.QuarantineLog
import app.spectra.tweaker.services.SpectraForegroundService
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupToggleRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

@Composable
fun InstallQuarantineScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ready by ShizukuManager.readyFlow.collectAsState()

    val enabled by AppPreferences.get(AppPreferences.QUARANTINE_ENABLED, false).collectAsState(initial = false)
    val revoke by AppPreferences.get(AppPreferences.QUARANTINE_REVOKE, true).collectAsState(initial = true)
    val background by AppPreferences.get(AppPreferences.QUARANTINE_BACKGROUND, true).collectAsState(initial = true)
    val bucket by AppPreferences.get(AppPreferences.QUARANTINE_BUCKET, true).collectAsState(initial = true)
    val freeze by AppPreferences.get(AppPreferences.QUARANTINE_FREEZE, false).collectAsState(initial = false)
    val logJson by AppPreferences.get(AppPreferences.QUARANTINE_LOG_JSON, "").collectAsState(initial = "")
    val log = QuarantineLog.decode(logJson)

    SpectraScaffold(
        title = "Install Quarantine",
        subtitle = "Lock down new apps the moment they install",
        pageKey = "install_quarantine",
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
                    title = if (enabled) "Quarantine on" else "Quarantine off",
                    subtitle = "Every newly installed app is restricted through Shizuku before it can run in the background",
                    statusText = if (!ready) "Needs Shizuku" else if (enabled) "Watching installs" else "Disabled",
                    icon = Icons.Rounded.Security,
                    statusActive = ready && enabled,
                )
            }

            item(key = "rules") {
                PetalSettingsSection(title = "Quarantine") {
                    PetalGroupToggleRow(
                        icon = Icons.Rounded.Security,
                        title = "Quarantine new installs",
                        subtitle = "Runs while Spectra's background service is active",
                        checked = enabled,
                        enabled = ready,
                        onCheckedChange = { on ->
                            scope.launch {
                                AppPreferences.set(AppPreferences.QUARANTINE_ENABLED, on)
                                if (on) SpectraForegroundService.start(context)
                            }
                        },
                        position = petalGroupPositionFor(0, 5),
                    )
                    PetalGroupToggleRow(
                        icon = Icons.Rounded.VpnKey,
                        title = "Revoke dangerous permissions",
                        subtitle = "Only affects permissions already granted at install",
                        checked = revoke,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.QUARANTINE_REVOKE, it) } },
                        position = petalGroupPositionFor(1, 5),
                    )
                    PetalGroupToggleRow(
                        icon = Icons.Rounded.Block,
                        title = "Block background activity",
                        subtitle = "Sets RUN_ANY_IN_BACKGROUND to ignore",
                        checked = background,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.QUARANTINE_BACKGROUND, it) } },
                        position = petalGroupPositionFor(2, 5),
                    )
                    PetalGroupToggleRow(
                        icon = Icons.Rounded.Speed,
                        title = "Restricted standby bucket",
                        subtitle = "Limits jobs, alarms and network",
                        checked = bucket,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.QUARANTINE_BUCKET, it) } },
                        position = petalGroupPositionFor(3, 5),
                    )
                    PetalGroupToggleRow(
                        icon = Icons.Rounded.StopCircle,
                        title = "Force-stop after install",
                        subtitle = "Kills anything the installer started",
                        checked = freeze,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.QUARANTINE_FREEZE, it) } },
                        position = petalGroupPositionFor(4, 5),
                    )
                }
            }

            if (log.isNotEmpty()) {
                item(key = "log") {
                    PetalSettingsSection(title = "Quarantined apps (${log.size})") {
                        log.forEachIndexed { index, entry ->
                            PetalGroupRow(
                                icon = Icons.Rounded.Block,
                                title = entry.label,
                                subtitle = entry.summary + " · " +
                                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(entry.time)),
                                position = petalGroupPositionFor(index, log.size),
                                onClick = {},
                                trailing = {
                                    IconButton(onClick = {
                                        scope.launch {
                                            val ok = withContext(Dispatchers.IO) { InstallQuarantineManager.release(entry.packageName) }
                                            if (ok) {
                                                AppPreferences.set(
                                                    AppPreferences.QUARANTINE_LOG_JSON,
                                                    QuarantineLog.encode(log.filterNot { it.packageName == entry.packageName }),
                                                )
                                            }
                                            SpectraSounds.toastText(
                                                context,
                                                if (ok) "Released ${entry.label}" else "Could not release (is Shizuku running?)",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }) {
                                        Icon(Icons.Rounded.LockOpen, "Release", tint = MaterialTheme.colorScheme.primary)
                                    }
                                },
                            )
                        }
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "How it works",
                    subtitle = "Updates and system apps are ignored. Release gives an app back normal background " +
                        "access and the active standby bucket. Permissions it asks for later are not affected.",
                    isError = false,
                )
            }
        }
    }
}
