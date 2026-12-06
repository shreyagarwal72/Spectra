// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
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
import app.spectra.tweaker.features.appcontrols.AppControlsHelper
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class ControlApp(val pkg: String, val label: String)

@Composable
fun AppControlsScreen(navController: NavController) {
    val scope = rememberCoroutineScope()
    val ready by ShizukuManager.readyFlow.collectAsState()

    var showPicker by remember { mutableStateOf(false) }
    var app by remember { mutableStateOf<ControlApp?>(null) }
    var state by remember { mutableStateOf<AppControlsHelper.AppState?>(null) }
    var message by remember { mutableStateOf<AppControlsHelper.Outcome?>(null) }
    var busy by remember { mutableStateOf(false) }
    var tag by remember { mutableStateOf("") }

    LaunchedEffect(app) {
        state = null
        message = null
        val target = app
        if (target != null && ShizukuManager.isReady()) state = AppControlsHelper.read(target.pkg)
    }

    fun act(block: suspend (String) -> AppControlsHelper.Outcome) {
        val target = app ?: return
        scope.launch {
            busy = true
            message = block(target.pkg)
            state = AppControlsHelper.read(target.pkg)
            busy = false
        }
    }

    SpectraScaffold(
        title = "App Controls",
        subtitle = "Background, battery and language per app",
        pageKey = "app_controls",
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
                    subtitle = "Official Android commands. No hooks, no patched apps.",
                    statusText = if (ready) "Ready" else "Needs Shizuku",
                    icon = Icons.Rounded.Tune,
                    statusActive = ready,
                )
            }

            if (!ready) {
                item(key = "warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Shizuku Required",
                        subtitle = "Grant Shizuku permission to change per-app settings.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            item(key = "pick") {
                PetalButton(
                    onClick = { showPicker = true },
                    enabled = ready && !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.Apps, null)
                    Spacer(Modifier.width(8.dp))
                    Text(app?.label ?: "Choose an app", style = PetalText.button)
                }
            }

            val target = app
            if (target != null) {
                val s = state

                item(key = "power") {
                    PetalSettingsSection(title = "Background and battery") {
                        PetalGroupRow(
                            icon = Icons.Rounded.Sync,
                            title = "Allow background activity",
                            subtitle = when (s?.backgroundAllowed) {
                                true -> "Allowed"
                                false -> "Restricted"
                                null -> "Unknown"
                            },
                            position = PetalGroupPosition.TOP,
                            enabled = ready && !busy && s?.backgroundAllowed != null,
                            onClick = { act { pkg -> AppControlsHelper.setBackgroundAllowed(pkg, s?.backgroundAllowed != true) } },
                            trailing = { PetalSwitch(checked = s?.backgroundAllowed == true, onCheckedChange = null) },
                        )
                        PetalGroupRow(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "Skip battery optimisation",
                            subtitle = when (s?.dozeExempt) {
                                true -> "App is exempt"
                                false -> "App follows battery optimisation"
                                null -> "Unknown"
                            },
                            position = PetalGroupPosition.BOTTOM,
                            enabled = ready && !busy && s?.dozeExempt != null,
                            onClick = { act { pkg -> AppControlsHelper.setDozeExempt(pkg, s?.dozeExempt != true) } },
                            trailing = { PetalSwitch(checked = s?.dozeExempt == true, onCheckedChange = null) },
                        )
                    }
                }

                item(key = "language") {
                    PetalSettingsSection(title = "App language") {
                        if (!AppControlsHelper.localeSupported) {
                            PetalInfoCard(
                                icon = Icons.Rounded.Info,
                                title = "Android 13 or newer needed",
                                subtitle = "Per-app language is not available on this version of Android.",
                            )
                        } else {
                            PetalGroupTextFieldRow(
                                icon = Icons.Rounded.Language,
                                label = "Language tag, for example hi-IN",
                                value = tag,
                                onValueChange = { tag = it },
                                supportingText = s?.locales,
                                position = PetalGroupPosition.SINGLE,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PetalButton(
                                    onClick = { act { pkg -> AppControlsHelper.setLocale(pkg, tag) } },
                                    enabled = ready && !busy && AppControlsHelper.isValidLocaleTag(tag),
                                    modifier = Modifier.weight(1f),
                                ) { Text("Apply", style = PetalText.button) }
                                PetalTonalButton(
                                    onClick = { act { pkg -> AppControlsHelper.setLocale(pkg, null) } },
                                    enabled = ready && !busy,
                                    modifier = Modifier.weight(1f),
                                ) { Text("Reset", style = PetalText.button) }
                            }
                        }
                    }
                }
            }

            message?.let { m ->
                item(key = "result") {
                    PetalInfoCard(
                        icon = if (m.ok) Icons.Rounded.Info else Icons.Rounded.Warning,
                        title = if (m.ok) "Done" else "Failed",
                        subtitle = m.message,
                        isError = !m.ok,
                    )
                }
            }
        }
    }

    if (showPicker) {
        ControlAppSheet(
            onDismiss = { showPicker = false },
            onPick = {
                app = it
                tag = ""
                showPicker = false
            },
        )
    }
}

@Composable
private fun ControlAppSheet(onDismiss: () -> Unit, onPick: (ControlApp) -> Unit) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<ControlApp>>(emptyList()) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .map { ControlApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
                .distinctBy { it.pkg }
                .sortedBy { it.label.lowercase() }
        }
    }

    PetalBottomSheet(onDismissRequest = onDismiss, title = "Choose an app") {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            PetalGroupTextFieldRow(
                icon = Icons.Rounded.Search,
                label = "Search apps",
                value = query,
                onValueChange = { query = it },
                position = PetalGroupPosition.SINGLE,
            )
            val shown = apps.filter { query.isBlank() || it.label.contains(query, ignoreCase = true) }.take(60)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                shown.forEachIndexed { i, a ->
                    PetalGroupRow(
                        icon = Icons.Rounded.Apps,
                        title = a.label,
                        subtitle = a.pkg,
                        position = petalGroupPositionFor(i, shown.size),
                        onClick = { onPick(a) },
                    )
                }
            }
            Spacer(Modifier.padding(bottom = 12.dp))
        }
    }
}
