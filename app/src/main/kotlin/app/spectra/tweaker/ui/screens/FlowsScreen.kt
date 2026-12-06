// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.flows.FlowAction
import app.spectra.tweaker.features.flows.FlowCodec
import app.spectra.tweaker.features.flows.FlowRule
import app.spectra.tweaker.features.flows.FlowTrigger
import app.spectra.tweaker.services.SpectraForegroundService
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.launch

@Composable
fun FlowsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val json by AppPreferences.get(AppPreferences.FLOWS_JSON, "").collectAsState("")
    val rules = remember(json) { FlowCodec.decode(json) }
    var showEditor by remember { mutableStateOf(false) }

    fun save(newRules: List<FlowRule>) {
        scope.launch {
            AppPreferences.set(AppPreferences.FLOWS_JSON, FlowCodec.encode(newRules))
            if (newRules.any { it.enabled }) SpectraForegroundService.start(context)
        }
    }

    SpectraScaffold(
        title = "Spectra Flows",
        subtitle = "Trigger → action automations",
        pageKey = "flows",
        onBack = null,
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                val active = rules.count { it.enabled }
                PetalStatusHeroCard(
                    title = if (rules.isEmpty()) "No flows yet" else "$active of ${rules.size} flows active",
                    subtitle = "Run Spectra actions automatically when something happens on your phone",
                    statusText = if (active > 0) "Running" else "Idle",
                    icon = Icons.Rounded.AutoAwesome,
                    statusActive = active > 0,
                )
            }

            item(key = "add") {
                PetalButton(onClick = { showEditor = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("New flow")
                }
            }

            if (rules.isNotEmpty()) {
                item(key = "list_header") {
                    PetalSettingsSection(title = "Your flows") {}
                }
                itemsIndexed(rules, key = { _, r -> r.id }) { index, rule ->
                    PetalGroupRow(
                        icon = Icons.Rounded.Bolt,
                        title = rule.name,
                        subtitle = "${rule.trigger.label} → ${rule.action.label}" +
                            if (rule.param.isNotBlank()) " (${rule.param})" else "",
                        position = petalGroupPositionFor(index, rules.size),
                        onClick = {
                            save(rules.map { if (it.id == rule.id) it.copy(enabled = !it.enabled) else it })
                        },
                        trailing = {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                PetalSwitch(
                                    checked = rule.enabled,
                                    onCheckedChange = { on ->
                                        save(rules.map { if (it.id == rule.id) it.copy(enabled = on) else it })
                                    },
                                )
                                IconButton(onClick = { save(rules.filterNot { it.id == rule.id }) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Delete flow",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        },
                    )
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Permissions per action",
                    subtitle = "Do Not Disturb needs notification-policy access, shell commands need Shizuku, " +
                        "and launching apps from the background needs “Display over other apps”.",
                    isError = false,
                )
            }
        }
    }

    if (showEditor) {
        FlowEditorSheet(
            onDismiss = { showEditor = false },
            onSave = { rule ->
                save(rules + rule)
                showEditor = false
            },
        )
    }
}

@Composable
private fun FlowEditorSheet(onDismiss: () -> Unit, onSave: (FlowRule) -> Unit) {
    var name by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf(FlowTrigger.CHARGER_CONNECTED) }
    var action by remember { mutableStateOf(FlowAction.TORCH_ON) }
    var param by remember { mutableStateOf("") }

    PetalBottomSheet(onDismissRequest = onDismiss, title = "New flow") {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            PetalSettingsSection(title = "Name") {
                PetalGroupTextFieldRow(
                    icon = Icons.Rounded.Tune,
                    label = "Flow name (optional)",
                    value = name,
                    onValueChange = { name = it },
                    position = PetalGroupPosition.SINGLE,
                )
            }

            PetalSettingsSection(title = "When…") {
                val all = FlowTrigger.entries
                all.forEachIndexed { i, t ->
                    PetalGroupRow(
                        icon = Icons.Rounded.Bolt,
                        title = t.label,
                        position = petalGroupPositionFor(i, all.size),
                        onClick = { trigger = t },
                        trailing = {
                            if (t == trigger) Icon(Icons.Rounded.CheckCircle, "Selected", tint = MaterialTheme.colorScheme.primary)
                        },
                    )
                }
            }

            PetalSettingsSection(title = "Then…") {
                val all = FlowAction.entries
                all.forEachIndexed { i, a ->
                    PetalGroupRow(
                        icon = Icons.Rounded.PlayArrow,
                        title = a.label,
                        position = petalGroupPositionFor(i, all.size),
                        onClick = { action = a; param = "" },
                        trailing = {
                            if (a == action) Icon(Icons.Rounded.CheckCircle, "Selected", tint = MaterialTheme.colorScheme.primary)
                        },
                    )
                }
            }

            action.paramHint?.let { hint ->
                PetalSettingsSection(title = "Action value") {
                    PetalGroupTextFieldRow(
                        icon = Icons.Rounded.Tune,
                        label = hint,
                        value = param,
                        onValueChange = { param = it },
                        position = PetalGroupPosition.SINGLE,
                    )
                }
            }

            val needsParam = action.paramHint != null && param.isBlank()
            PetalButton(
                enabled = !needsParam,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onSave(
                        FlowRule(
                            name = name.trim().ifBlank { "${trigger.label} → ${action.label}" },
                            trigger = trigger,
                            action = action,
                            param = param.trim(),
                        )
                    )
                },
            ) { Text("Save flow") }
            Spacer(Modifier.padding(bottom = 16.dp))
        }
    }
}
