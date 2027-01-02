// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.FloatingActionButtonMenu
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.features.flows.FlowActionApproval
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryAdd
import androidx.compose.material.icons.rounded.Nfc
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.data.rememberCachedPref
import app.spectra.tweaker.features.flows.FlowAction
import app.spectra.tweaker.features.flows.FlowCodec
import app.spectra.tweaker.features.flows.FlowCondition
import app.spectra.tweaker.features.flows.FlowConditionType
import app.spectra.tweaker.features.flows.FlowEngine
import app.spectra.tweaker.features.flows.FlowRule
import app.spectra.tweaker.features.flows.FlowStep
import app.spectra.tweaker.features.flows.describeErrorSetting
import app.spectra.tweaker.features.flows.hasErrorSetting
import app.spectra.tweaker.features.flows.withNextErrorSetting
import app.spectra.tweaker.features.flows.FlowTemplates
import app.spectra.tweaker.features.flows.FlowTrigger
import app.spectra.tweaker.services.SpectraForegroundService
import androidx.compose.foundation.horizontalScroll
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.launch
import java.util.Date

@Composable
fun FlowsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val json by rememberCachedPref(AppPreferences.FLOWS_JSON, "")
    val rules = remember(json) { FlowCodec.decode(json) }
    val logs by FlowEngine.logs.collectAsState()

    var activeTab by remember { mutableStateOf("Flows") } // Flows, Templates, NFC, Logs
    var editingRule by remember { mutableStateOf<FlowRule?>(null) }
    var creatingNew by remember { mutableStateOf(false) }
    var showVarsSheet by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("All") } // All, Active, Paused
    var templateFilter by remember { mutableStateOf("All") } // All, NFC, Power, Sleep, Sensors

    val nfcAdapter = remember(context) { runCatching { android.nfc.NfcAdapter.getDefaultAdapter(context) }.getOrNull() }
    val nfcSupported = nfcAdapter != null
    val nfcEnabled = nfcAdapter?.isEnabled == true

    var pendingApproval by remember { mutableStateOf<Pair<List<FlowRule>, List<FlowRule>>?>(null) }

    fun commit(newRules: List<FlowRule>) {
        scope.launch {
            AppPreferences.saveFlowsJson(FlowCodec.encode(newRules))
            if (newRules.any { it.enabled }) SpectraForegroundService.start(context)
        }
    }

    fun save(newRules: List<FlowRule>) {
        val old = rules.associateBy { it.id }
        val risky = newRules.filter { rule ->
            val before = old[rule.id]
            rule.enabled && FlowActionApproval.dangerousActionsIn(rule).isNotEmpty() &&
                (before == null || !before.enabled || before.steps != rule.steps || before.blocks != rule.blocks)
        }
        if (risky.isEmpty()) commit(newRules) else pendingApproval = newRules to risky
    }

    pendingApproval?.let { (newRules, risky) ->
        app.spectra.tweaker.ui.m3e.PetalDialog(
            onDismissRequest = { pendingApproval = null },
            title = "Allow risky actions?",
            confirmText = "Allow",
            onConfirm = {
                pendingApproval = null
                commit(newRules)
            },
        ) {
            app.spectra.tweaker.ui.m3e.TrText(
                risky.joinToString("\n") { rule ->
                    rule.name + ": " + FlowActionApproval.dangerousActionsIn(rule).joinToString()
                },
            )
        }
    }

    fun startQuickFlow(name: String, trigger: FlowTrigger, triggerParam: String = "", action: FlowAction = FlowAction.NOTIFY) {
        editingRule = FlowRule(
            name = name,
            trigger = trigger,
            triggerParam = triggerParam,
            steps = listOf(FlowStep(action = action)),
        )
        creatingNew = false
    }

    SpectraScaffold(
        title = "Spectra Flows",
        subtitle = "Automation hub • ${rules.count { it.enabled }}/${rules.size} active",
        pageKey = "flows",
        onBack = null,
        contentBehindNavBar = true,
        floatingActionButton = {
            var fabOpen by remember { mutableStateOf(false) }
            FloatingActionButtonMenu(
                modifier = Modifier.padding(bottom = 96.dp),
                expanded = fabOpen,
                button = {
                    ToggleFloatingActionButton(checked = fabOpen, onCheckedChange = { fabOpen = it }) {
                        Icon(
                            if (checkedProgress > 0.5f) SpectraIcons.Close else SpectraIcons.Add,
                            contentDescription = "Flow actions",
                            modifier = Modifier.animateIcon({ checkedProgress }),
                        )
                    }
                },
            ) {
                FloatingActionButtonMenuItem(onClick = { fabOpen = false; creatingNew = true }, icon = { Icon(SpectraIcons.Add, null) }, text = { Text("New flow") })
                FloatingActionButtonMenuItem(onClick = { fabOpen = false; activeTab = "Templates" }, icon = { Icon(SpectraIcons.Check, null) }, text = { Text("From template") })
                FloatingActionButtonMenuItem(onClick = { fabOpen = false; showImportDialog = true }, icon = { Icon(SpectraIcons.KeyboardArrowDown, null) }, text = { Text("Import") })
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Tabbed Hub Strip
            item(key = "tabs") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(
                        "Flows" to "Flows (${rules.size})",
                        "Templates" to "Templates (${FlowTemplates.all.size})",
                        "NFC" to "NFC",
                        "Logs" to "Logs (${logs.size})",
                    ).forEach { (id, label) ->
                        PetalFilterChip(
                            selected = activeTab == id,
                            onClick = { activeTab = id },
                            label = { Text(label, maxLines = 1) },
                        )
                    }
                }
            }

            // 2. Compact Action Bar (always visible on Flows tab)
            if (activeTab == "Flows") {
                item(key = "action_bar") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PetalButton(
                            onClick = { creatingNew = true },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(SpectraIcons.Add, null)
                            Spacer(Modifier.width(6.dp))
                            Text("New flow", maxLines = 1)
                        }
                        PetalTonalButton(
                            onClick = { showVarsSheet = true },
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(SpectraIcons.Info, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Vars", maxLines = 1)
                        }
                        IconButton(onClick = { importError = null; importJsonText = ""; showImportDialog = true }) {
                            Icon(Icons.Rounded.FileDownload, contentDescription = trText("Import flows from JSON"))
                        }
                        if (rules.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(android.content.Intent.EXTRA_TEXT, FlowCodec.encode(rules))
                                    }
                                    context.startActivity(
                                        android.content.Intent.createChooser(shareIntent, trText("Export Spectra Flows"))
                                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                },
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = trText("Export / share flows"))
                            }
                        }
                    }
                }

                if (rules.isEmpty()) {
                    // 2x2 Quick-Start Grid instead of giant empty card + text wall
                    item(key = "quick_start_header") {
                        PetalSettingsSection(title = "Quick start") {}
                    }
                    item(key = "quick_start_grid") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            PetalGroupRow(
                                icon = Icons.Rounded.Nfc,
                                title = "NFC Tag",
                                subtitle = "Scan any tag by UID or NDEF to run a flow",
                                position = petalGroupPositionFor(0, 4),
                                onClick = { startQuickFlow("NFC Flow", FlowTrigger.NFC_TAG_SCANNED, "", FlowAction.BLUETOOTH_ON) },
                            )
                            PetalGroupRow(
                                icon = SpectraIcons.Bolt,
                                title = "Battery & Power",
                                subtitle = "Automate low battery, charging, or overheat alerts",
                                position = petalGroupPositionFor(1, 4),
                                onClick = { startQuickFlow("Battery Alert", FlowTrigger.BATTERY_LEVEL_BELOW, "20", FlowAction.SAVER_ON) },
                            )
                            PetalGroupRow(
                                icon = Icons.Rounded.Schedule,
                                title = "Bedtime & Freeze",
                                subtitle = "Schedule dark mode, DND, and app freezing",
                                position = petalGroupPositionFor(2, 4),
                                onClick = { startQuickFlow("Bedtime Freeze", FlowTrigger.TIME_TICK, "23:00", FlowAction.DARK_MODE_ON) },
                            )
                            PetalGroupRow(
                                icon = Icons.Rounded.Sensors,
                                title = "Shake & Sensors",
                                subtitle = "Trigger actions by shaking or waving over proximity",
                                position = petalGroupPositionFor(3, 4),
                                onClick = { startQuickFlow("Shake Flashlight", FlowTrigger.SHAKE_DETECTED, "", FlowAction.TORCH_ON) },
                            )
                        }
                    }
                    item(key = "browse_tpl_cta") {
                        PetalInfoCard(
                            icon = SpectraIcons.LibraryAdd,
                            title = "${FlowTemplates.all.size} ready-made templates",
                            subtitle = "Switch to the Templates tab for NFC Car Mode, Nightstand Mode, Bedtime Freeze, and more.",
                            isError = false,
                        )
                    }
                } else {
                    item(key = "search_filter") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PetalGroupTextFieldRow(
                                icon = Icons.Rounded.Search,
                                label = "Search flows",
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = "Name, trigger or action",
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                listOf("All", "Active", "Paused").forEach { tab ->
                                    PetalFilterChip(
                                        selected = statusFilter == tab,
                                        onClick = { statusFilter = tab },
                                        label = { Text(tab) },
                                    )
                                }
                                val anyEnabled = rules.any { it.enabled }
                                PetalFilterChip(
                                    selected = !anyEnabled,
                                    onClick = { save(rules.map { it.copy(enabled = !anyEnabled) }) },
                                    label = { Text(if (anyEnabled) "Pause all" else "Resume all") },
                                )
                            }
                        }
                    }
                    val filteredRules = rules.filter { r ->
                        val statusOk = when (statusFilter) {
                            "Active" -> r.enabled
                            "Paused" -> !r.enabled
                            else -> true
                        }
                        val queryOk = searchQuery.isBlank() ||
                            r.name.contains(searchQuery, ignoreCase = true) ||
                            r.trigger.label.contains(searchQuery, ignoreCase = true) ||
                            r.stepsSummary().contains(searchQuery, ignoreCase = true)
                        statusOk && queryOk
                    }
                    itemsIndexed(filteredRules, key = { _, r -> r.id }) { index, rule ->
                        val condSuffix = if (rule.conditions.isNotEmpty()) " • ${rule.conditions.size} cond" else ""
                        val trigText = rule.trigger.label + if (rule.triggerParam.isNotBlank()) " (${rule.triggerParam})" else ""
                        val rowIcon = when (rule.trigger.category) {
                            "NFC & Tags" -> Icons.Rounded.Nfc
                            "Sensors" -> Icons.Rounded.Sensors
                            "Apps & Time" -> Icons.Rounded.Schedule
                            else -> SpectraIcons.Bolt
                        }
                        PetalGroupRow(
                            icon = rowIcon,
                            title = rule.name,
                            subtitle = "$trigText$condSuffix → ${rule.stepsSummary()}",
                            position = petalGroupPositionFor(index, filteredRules.size),
                            onClick = { editingRule = rule },
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { FlowEngine.runFlowNow(context, rule) }) {
                                        Icon(
                                            SpectraIcons.PlayArrow,
                                            contentDescription = trText("Run flow now"),
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    IconButton(onClick = {
                                        save(rules + rule.copy(id = java.util.UUID.randomUUID().toString(), name = "${rule.name} (Copy)"))
                                    }) {
                                        Icon(
                                            Icons.Rounded.ContentCopy,
                                            contentDescription = trText("Duplicate flow"),
                                        )
                                    }
                                    PetalSwitch(
                                        checked = rule.enabled,
                                        onCheckedChange = { on ->
                                            save(rules.map { if (it.id == rule.id) it.copy(enabled = on) else it })
                                        },
                                    )
                                    IconButton(onClick = { save(rules.filterNot { it.id == rule.id }) }) {
                                        Icon(
                                            SpectraIcons.Delete,
                                            contentDescription = trText("Delete flow"),
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            },
                        )
                    }
                }
            }

            // 3. Templates Tab
            if (activeTab == "Templates") {
                item(key = "tpl_filters") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("All", "NFC", "Power", "Sleep", "Sensors").forEach { cat ->
                            PetalFilterChip(
                                selected = templateFilter == cat,
                                onClick = { templateFilter = cat },
                                label = { Text(cat) },
                            )
                        }
                    }
                }
                val filteredTpls = FlowTemplates.all.filter { tpl ->
                    when (templateFilter) {
                        "NFC" -> tpl.trigger == FlowTrigger.NFC_TAG_SCANNED || tpl.name.contains("NFC", true)
                        "Power" -> tpl.trigger.category == "Power" || tpl.name.contains("Battery", true)
                        "Sleep" -> tpl.name.contains("Bedtime", true) || tpl.name.contains("sleep", true) || tpl.name.contains("Nightstand", true)
                        "Sensors" -> tpl.trigger.category == "Sensors" || tpl.name.contains("Shake", true)
                        else -> true
                    }
                }
                itemsIndexed(filteredTpls, key = { idx, t -> "${t.name}_$idx" }) { index, tpl ->
                    val tplIcon = when {
                        tpl.trigger == FlowTrigger.NFC_TAG_SCANNED -> Icons.Rounded.Nfc
                        tpl.trigger.category == "Sensors" -> Icons.Rounded.Sensors
                        tpl.trigger.category == "Apps & Time" -> Icons.Rounded.Schedule
                        else -> SpectraIcons.AutoAwesome
                    }
                    PetalGroupRow(
                        icon = tplIcon,
                        title = tpl.name,
                        subtitle = "${tpl.trigger.label} → ${tpl.stepsSummary()}",
                        position = petalGroupPositionFor(index, filteredTpls.size),
                        onClick = {
                            save(rules + tpl.copy(id = java.util.UUID.randomUUID().toString()))
                            activeTab = "Flows"
                        },
                        trailing = {
                            PetalTonalButton(
                                onClick = {
                                    save(rules + tpl.copy(id = java.util.UUID.randomUUID().toString()))
                                    activeTab = "Flows"
                                },
                            ) { Text("Add") }
                        },
                    )
                }
            }

            // 4. NFC Tab
            if (activeTab == "NFC") {
                item(key = "nfc_hero") {
                    PetalStatusHeroCard(
                        title = when {
                            !nfcSupported -> "NFC not supported"
                            nfcEnabled -> "NFC is ready"
                            else -> "NFC is turned off"
                        },
                        subtitle = "Scan any tag by UID or NDEF MIME (application/vnd.spectra.flow) to trigger flows silently with zero UI.",
                        statusText = if (nfcEnabled) "Active" else "Off",
                        icon = Icons.Rounded.Nfc,
                        statusActive = nfcEnabled,
                        actionLabel = if (nfcSupported) "NFC settings" else null,
                        onActionClick = if (nfcSupported) {
                            {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(android.provider.Settings.ACTION_NFC_SETTINGS)
                                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            }
                        } else null,
                    )
                }
                item(key = "nfc_new") {
                    PetalButton(
                        onClick = { startQuickFlow("New NFC Tag Flow", FlowTrigger.NFC_TAG_SCANNED, "", FlowAction.BLUETOOTH_ON) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Nfc, null)
                        Spacer(Modifier.width(8.dp))
                        Text("Create NFC tag flow")
                    }
                }
                val nfcRules = rules.filter { it.trigger == FlowTrigger.NFC_TAG_SCANNED }
                if (nfcRules.isEmpty()) {
                    item(key = "nfc_empty") {
                        PetalInfoCard(
                            icon = SpectraIcons.Info,
                            title = "No NFC flows yet",
                            subtitle = "Create an NFC flow above or add NFC Car Dock / Nightstand Mode from the Templates tab.",
                            isError = false,
                        )
                    }
                } else {
                    itemsIndexed(nfcRules, key = { _, r -> r.id }) { index, rule ->
                        PetalGroupRow(
                            icon = Icons.Rounded.Nfc,
                            title = rule.name,
                            subtitle = "Tag: ${rule.triggerParam.ifBlank { "Any tag" }} → ${rule.stepsSummary()}",
                            position = petalGroupPositionFor(index, nfcRules.size),
                            onClick = { editingRule = rule },
                        )
                    }
                }
            }

            // 5. Logs Tab
            if (activeTab == "Logs") {
                if (logs.isEmpty()) {
                    item(key = "logs_empty") {
                        PetalInfoCard(
                            icon = SpectraIcons.History,
                            title = "No runs recorded yet",
                            subtitle = "Run a flow manually or wait for a trigger to see live execution history here.",
                            isError = false,
                        )
                    }
                } else {
                    itemsIndexed(logs.take(30), key = { idx, e -> "${e.timestampMs}_$idx" }) { index, entry ->
                        val timeStr = remember(entry.timestampMs) {
                            DateFormat.getTimeFormat(context).format(Date(entry.timestampMs))
                        }
                        PetalGroupRow(
                            icon = if (entry.ok) SpectraIcons.CheckCircle else SpectraIcons.History,
                            title = "${entry.ruleName} ($timeStr)",
                            subtitle = "${entry.triggerLabel} • ${entry.detail}",
                            position = petalGroupPositionFor(index, logs.take(30).size),
                            onClick = {},
                        )
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        app.spectra.tweaker.ui.m3e.PetalDialog(
            onDismissRequest = { showImportDialog = false },
            title = "Import flows from JSON",
            confirmText = "Import",
            onConfirm = {
                val parsed = FlowCodec.decode(importJsonText.trim())
                if (parsed.isEmpty()) {
                    importError = "Invalid or empty Flows JSON"
                } else {
                    save(rules + parsed.map { it.copy(id = java.util.UUID.randomUUID().toString()) })
                    showImportDialog = false
                }
            },
            dismissText = "Cancel",
        ) {
            PetalGroupTextFieldRow(
                icon = Icons.Rounded.FileDownload,
                label = "Paste exported JSON",
                value = importJsonText,
                onValueChange = { importJsonText = it; importError = null },
                singleLine = false,
            )
            importError?.let { err ->
                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
    }

    if (showVarsSheet) {
        PetalBottomSheet(
            onDismissRequest = { showVarsSheet = false },
            title = "Flow Variables",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PetalInfoCard(
                    icon = SpectraIcons.Info,
                    title = "Built-in Variables",
                    subtitle = "%BATTERY, %CHARGING, %TEMP, %TIME, %DATE, %APP, %WIFI_SSID, %RINGER, %NOTIF_PKG, %NOTIF_TITLE, %NFC_UID, %NFC_PAYLOAD, %HTTP_RESP",
                    isError = false,
                )
                PetalInfoCard(
                    icon = SpectraIcons.Info,
                    title = "Writing variables",
                    subtitle = "Write %NAME or %NAME% (old style) or {{NAME}}. A name that does not exist stays as typed, and %APP never matches inside %APP_NAME.",
                    isError = false,
                )
                PetalInfoCard(
                    icon = SpectraIcons.Bolt,
                    title = "Custom Global Variables",
                    subtitle = "Use SET_GLOBAL_VAR (name=value) in any flow, and gate other flows with VAR_EQUALS or VAR_CONTAINS.",
                    isError = false,
                )
            }
        }
    }

    if (creatingNew || editingRule != null) {
        FlowEditorSheet(
            initial = editingRule,
            onDismiss = {
                creatingNew = false
                editingRule = null
            },
            onSave = { saved ->
                val updated = if (editingRule != null && rules.any { it.id == saved.id }) {
                    rules.map { if (it.id == saved.id) saved else it }
                } else {
                    rules + saved
                }
                save(updated)
                creatingNew = false
                editingRule = null
                activeTab = "Flows"
            },
        )
    }
}

@Composable
private fun FlowTemplatesSheet(onDismiss: () -> Unit, onSelect: (FlowRule) -> Unit) {
    PetalBottomSheet(onDismissRequest = onDismiss, title = "Flow templates") {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FlowTemplates.all.forEachIndexed { idx, tpl ->
                PetalGroupRow(
                    icon = SpectraIcons.AutoAwesome,
                    title = tpl.name,
                    subtitle = "${tpl.trigger.label} → ${tpl.stepsSummary()}",
                    position = petalGroupPositionFor(idx, FlowTemplates.all.size),
                    onClick = { onSelect(tpl) },
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun FlowEditorSheet(
    initial: FlowRule?,
    onDismiss: () -> Unit,
    onSave: (FlowRule) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var trigger by remember(initial) { mutableStateOf(initial?.trigger ?: FlowTrigger.CHARGER_CONNECTED) }
    var triggerParam by remember(initial) { mutableStateOf(initial?.triggerParam ?: "") }
    var cooldownText by remember(initial) { mutableStateOf((initial?.cooldownSec ?: 2).toString()) }

    val conditions = remember(initial) {
        mutableStateListOf<FlowCondition>().apply {
            initial?.conditions?.let { addAll(it) }
        }
    }
    val steps = remember(initial) {
        mutableStateListOf<FlowStep>().apply {
            if (initial != null && initial.steps.isNotEmpty()) addAll(initial.steps)
            else add(FlowStep(action = FlowAction.TORCH_ON))
        }
    }

    var showTriggerPicker by remember { mutableStateOf(false) }
    var showConditionPicker by remember { mutableStateOf(false) }
    var showActionPicker by remember { mutableStateOf(false) }

    PetalBottomSheet(onDismissRequest = onDismiss, title = if (initial == null) "New flow" else "Edit flow") {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Live Flow Summary Strip (non-interactive tonal badges)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    "1 trigger" to true,
                    "${conditions.size} cond" to conditions.isNotEmpty(),
                    "${steps.size} steps" to steps.isNotEmpty(),
                    "${cooldownText.ifBlank { "0" }}s cooldown" to false,
                ).forEach { (badge, active) ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            PetalSettingsSection(title = "Details") {
                PetalGroupTextFieldRow(
                    icon = SpectraIcons.Tune,
                    label = "Flow name (optional)",
                    value = name,
                    onValueChange = { name = it },
                    position = PetalGroupPosition.TOP,
                )
                PetalGroupTextFieldRow(
                    icon = SpectraIcons.History,
                    label = "Cooldown seconds (default 2)",
                    value = cooldownText,
                    onValueChange = { cooldownText = it.filter { ch -> ch.isDigit() } },
                    position = PetalGroupPosition.BOTTOM,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("0", "2", "10", "60", "300").forEach { sec ->
                        PetalFilterChip(
                            selected = cooldownText == sec,
                            onClick = { cooldownText = sec },
                            label = { Text("${sec}s") },
                        )
                    }
                }
            }

            PetalSettingsSection(title = "When (Trigger)") {
                val trigIcon = when (trigger.category) {
                    "NFC & Tags" -> Icons.Rounded.Nfc
                    "Sensors" -> Icons.Rounded.Sensors
                    "Apps & Time" -> Icons.Rounded.Schedule
                    else -> SpectraIcons.Bolt
                }
                PetalGroupRow(
                    icon = trigIcon,
                    title = trigger.label,
                    subtitle = "${trigger.category} • Tap to change",
                    position = if (trigger.paramHint != null) PetalGroupPosition.TOP else PetalGroupPosition.SINGLE,
                    onClick = { showTriggerPicker = true },
                )
                trigger.paramHint?.let { hint ->
                    PetalGroupTextFieldRow(
                        icon = SpectraIcons.Tune,
                        label = hint,
                        value = triggerParam,
                        onValueChange = { triggerParam = it },
                        position = PetalGroupPosition.BOTTOM,
                    )
                }
            }

            PetalSettingsSection(title = "If (Conditions — optional)") {
                conditions.forEachIndexed { idx, cond ->
                    PetalGroupRow(
                        icon = SpectraIcons.FilterAlt,
                        title = cond.type.label,
                        subtitle = cond.param.ifBlank { cond.type.paramHint ?: "Required" },
                        position = petalGroupPositionFor(idx, conditions.size + 1),
                        onClick = {},
                        trailing = {
                            IconButton(onClick = { conditions.removeAt(idx) }) {
                                Icon(SpectraIcons.Delete, trText("Remove condition"), tint = MaterialTheme.colorScheme.error)
                            }
                        },
                    )
                    if (cond.type.paramHint != null) {
                        PetalGroupTextFieldRow(
                            icon = SpectraIcons.Tune,
                            label = cond.type.paramHint,
                            value = cond.param,
                            onValueChange = { conditions[idx] = cond.copy(param = it) },
                            position = PetalGroupPosition.MIDDLE,
                        )
                    }
                }
                PetalGroupRow(
                    icon = SpectraIcons.Add,
                    title = "Add condition",
                    position = if (conditions.isEmpty()) PetalGroupPosition.SINGLE else PetalGroupPosition.BOTTOM,
                    onClick = { showConditionPicker = true },
                )
            }

            PetalSettingsSection(title = "Then (Action steps)") {
                steps.forEachIndexed { idx, step ->
                    PetalGroupRow(
                        icon = SpectraIcons.PlayArrow,
                        title = "${idx + 1}. ${step.action.label}",
                        subtitle = step.action.category,
                        position = PetalGroupPosition.MIDDLE,
                        onClick = {},
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (idx > 0) {
                                    IconButton(onClick = {
                                        val item = steps.removeAt(idx)
                                        steps.add(idx - 1, item)
                                    }) { Icon(SpectraIcons.ArrowUpward, trText("Move up")) }
                                }
                                if (idx < steps.lastIndex) {
                                    IconButton(onClick = {
                                        val item = steps.removeAt(idx)
                                        steps.add(idx + 1, item)
                                    }) { Icon(SpectraIcons.ArrowDownward, trText("Move down")) }
                                }
                                if (steps.size > 1) {
                                    IconButton(onClick = { steps.removeAt(idx) }) {
                                        Icon(SpectraIcons.Delete, trText("Remove step"), tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        },
                    )
                    step.action.paramHint?.let { hint ->
                        PetalGroupTextFieldRow(
                            icon = SpectraIcons.Tune,
                            label = hint,
                            value = step.param,
                            onValueChange = { steps[idx] = step.copy(param = it) },
                            position = PetalGroupPosition.MIDDLE,
                        )
                    }
                    if (step.action.hasErrorSetting()) {
                        PetalGroupRow(
                            icon = SpectraIcons.Tune,
                            title = "If this step fails",
                            subtitle = step.describeErrorSetting(),
                            position = PetalGroupPosition.MIDDLE,
                            onClick = { steps[idx] = step.withNextErrorSetting() },
                        )
                    }
                }
                PetalGroupRow(
                    icon = SpectraIcons.Add,
                    title = "Add action step",
                    position = PetalGroupPosition.SINGLE,
                    onClick = { showActionPicker = true },
                )
            }

            val missingStepParam = steps.any { it.action.paramHint != null && it.param.isBlank() }
            PetalButton(
                enabled = steps.isNotEmpty() && !missingStepParam,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onSave(
                        FlowRule(
                            id = initial?.id ?: java.util.UUID.randomUUID().toString(),
                            name = name.trim().ifBlank { "${trigger.label} → ${steps.first().action.label}" },
                            trigger = trigger,
                            triggerParam = triggerParam.trim(),
                            conditions = conditions.toList(),
                            steps = steps.map { it.copy(param = it.param.trim()) },
                            cooldownSec = cooldownText.toIntOrNull()?.coerceIn(0, 86400) ?: 2,
                            enabled = initial?.enabled ?: true,
                        ),
                    )
                },
            ) { Text("Save flow") }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showTriggerPicker) {
        PetalBottomSheet(onDismissRequest = { showTriggerPicker = false }, title = "Select trigger") {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlowTrigger.entries.groupBy { it.category }.forEach { (cat, list) ->
                    PetalSettingsSection(title = cat) {
                        list.forEachIndexed { i, t ->
                            PetalGroupRow(
                                icon = SpectraIcons.Bolt,
                                title = t.label,
                                position = petalGroupPositionFor(i, list.size),
                                onClick = {
                                    trigger = t
                                    triggerParam = ""
                                    showTriggerPicker = false
                                },
                                trailing = {
                                    if (t == trigger) Icon(SpectraIcons.CheckCircle, trText("Selected"), tint = MaterialTheme.colorScheme.primary)
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showConditionPicker) {
        PetalBottomSheet(onDismissRequest = { showConditionPicker = false }, title = "Add condition") {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                FlowConditionType.entries.forEachIndexed { i, c ->
                    PetalGroupRow(
                        icon = SpectraIcons.FilterAlt,
                        title = c.label,
                        subtitle = c.paramHint ?: "Boolean gate",
                        position = petalGroupPositionFor(i, FlowConditionType.entries.size),
                        onClick = {
                            conditions.add(FlowCondition(c))
                            showConditionPicker = false
                        },
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showActionPicker) {
        PetalBottomSheet(onDismissRequest = { showActionPicker = false }, title = "Add action step") {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                FlowAction.entries.groupBy { it.category }.forEach { (cat, list) ->
                    PetalSettingsSection(title = cat) {
                        list.forEachIndexed { i, a ->
                            PetalGroupRow(
                                icon = SpectraIcons.PlayArrow,
                                title = a.label,
                                subtitle = a.paramHint ?: "Instant action",
                                position = petalGroupPositionFor(i, list.size),
                                onClick = {
                                    steps.add(FlowStep(action = a))
                                    showActionPicker = false
                                },
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
