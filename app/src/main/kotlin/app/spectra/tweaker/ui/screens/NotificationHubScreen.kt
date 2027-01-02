// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.PetalSnackbarHost
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBox
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.content.Context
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.notifhub.NotifRecord
import app.spectra.tweaker.features.notifhub.NotifRule
import app.spectra.tweaker.features.notifhub.NotifRuleAction
import app.spectra.tweaker.features.notifhub.NotificationHub
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalGroupToggleRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private fun appLabel(context: Context, pkg: String): String = try {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
} catch (_: Exception) { pkg }

@Composable
fun NotificationHubScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    LaunchedEffect(Unit) { NotificationHub.ensureStarted(context) }

    val enabled by AppPreferences.get(AppPreferences.NOTIF_HUB_ENABLED, false).collectAsState(false)
    val logEnabled by AppPreferences.get(AppPreferences.NOTIF_HUB_LOG_ENABLED, true).collectAsState(true)
    val rulesJson by AppPreferences.get(AppPreferences.NOTIF_HUB_RULES_JSON, "").collectAsState("")
    val rules = remember(rulesJson) { NotificationHub.decodeRules(rulesJson) }
    val history by NotificationHub.history.collectAsState()
    var listenerOk by remember { mutableStateOf(PermissionManager.isNotificationListenerEnabled(context)) }
    var showEditor by remember { mutableStateOf(false) }
    var prefill by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    val excludedRaw by AppPreferences.get(AppPreferences.NOTIF_HUB_EXCLUDED, "").collectAsState("")
    val excluded = remember(excludedRaw) { NotificationHub.parseExcluded(excludedRaw) }
    fun saveExcluded(set: Set<String>) {
        scope.launch { AppPreferences.set(AppPreferences.NOTIF_HUB_EXCLUDED, set.joinToString(",")) }
    }
    val exporter = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) scope.launch(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(NotificationHub.exportText(history).toByteArray())
                }
            }
        }
    }
    val timeFmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }

    LaunchedEffect(enabled) { listenerOk = PermissionManager.isNotificationListenerEnabled(context) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        listenerOk = PermissionManager.isNotificationListenerEnabled(context)
    }

    fun saveRules(list: List<NotifRule>) {
        scope.launch { AppPreferences.set(AppPreferences.NOTIF_HUB_RULES_JSON, NotificationHub.encodeRules(list)) }
    }

    SpectraScaffold(
        snackbarHost = { PetalSnackbarHost(snackbar, contentBehindNavBar = true) },
        title = "Notification Hub",
        subtitle = "History, auto-dismiss & snooze rules",
        pageKey = "notification_hub",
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
                    title = if (enabled && listenerOk) "Hub is active" else "Hub is off",
                    subtitle = "${rules.count { it.enabled }} active rules · ${history.size} logged",
                    statusText = if (enabled && listenerOk) "Running" else "Idle",
                    icon = SpectraIcons.Notifications,
                    statusActive = enabled && listenerOk,
                )
            }

            if (!listenerOk) {
                item(key = "perm") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PetalInfoCard(
                            icon = SpectraIcons.Notifications,
                            title = "Notification access needed",
                            subtitle = "Allow Spectra under Notification access. On sideloaded installs, Android 13+ may " +
                                "first need “Allow restricted settings” in App Info.",
                            isError = true,
                            actionLabel = "Open",
                            onAction = { PermissionManager.openNotificationListenerSettings(context) },
                        )
                        PetalGroupRow(
                            icon = SpectraIcons.Tune,
                            title = "Open App Info (Restricted Settings)",
                            subtitle = "Tap ⋮ → Allow restricted settings if Notification access is greyed out",
                            position = PetalGroupPosition.SINGLE,
                            onClick = { PermissionManager.openAppInfoSettings(context) },
                        )
                    }
                }
            }

            item(key = "switches") {
                PetalSettingsSection(title = "Hub") {
                    PetalGroupToggleRow(
                        icon = SpectraIcons.Notifications,
                        title = "Enable Notification Hub",
                        subtitle = "Apply rules and (optionally) log incoming notifications",
                        checked = enabled,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.NOTIF_HUB_ENABLED, it) } },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalGroupToggleRow(
                        icon = SpectraIcons.History,
                        title = "Keep history log",
                        subtitle = "On this device: last 200, 7 days, codes hidden",
                        checked = logEnabled,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.NOTIF_HUB_LOG_ENABLED, it) } },
                        position = PetalGroupPosition.BOTTOM,
                    )
                }
            }

            item(key = "add_rule") {
                PetalButton(onClick = { prefill = ""; showEditor = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(SpectraIcons.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("New rule")
                }
            }

            if (rules.isNotEmpty()) {
                item(key = "rules_header") { PetalSettingsSection(title = "Rules") {} }
                itemsIndexed(rules, key = { _, r -> r.id }) { index, r ->
                    SwipeToDismissBox(
                        state = rememberSwipeToDismissBoxState(),
                        enableDismissFromStartToEnd = false,
                        backgroundContent = {
                            Box(Modifier.fillMaxSize().padding(end = 24.dp), contentAlignment = Alignment.CenterEnd) {
                                Icon(SpectraIcons.Delete, null, tint = MaterialTheme.colorScheme.error)
                            }
                        },
                        onDismiss = {
                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                            val before = rules
                            saveRules(rules.filterNot { it.id == r.id })
                            scope.launch {
                                val result = snackbar.showSnackbar("Rule removed", actionLabel = "Undo", duration = SnackbarDuration.Short)
                                if (result == SnackbarResult.ActionPerformed) saveRules(before)
                            }
                        },
                    ) {
                    PetalGroupRow(
                        icon = SpectraIcons.Block,
                        title = r.action.label + if (r.keyword.isNotBlank()) " · “${r.keyword}”" else "",
                        subtitle = if (r.packageName.isNotBlank()) appLabel(context, r.packageName) else "Any app",
                        position = petalGroupPositionFor(index, rules.size),
                        onClick = { saveRules(rules.map { if (it.id == r.id) it.copy(enabled = !it.enabled) else it }) },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PetalSwitch(
                                    checked = r.enabled,
                                    onCheckedChange = { on -> saveRules(rules.map { if (it.id == r.id) it.copy(enabled = on) else it }) },
                                )
                                IconButton(onClick = { saveRules(rules.filterNot { it.id == r.id }) }) {
                                    Icon(SpectraIcons.Delete, trText("Delete rule"), tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        },
                    )
                    }
                }
            }

            item(key = "history_header") {
                PetalSettingsSection(title = "Recent notifications") {
                    if (history.isNotEmpty()) {
                        PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                            Row(
                                Modifier.fillMaxWidth().padding(8.dp),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                PetalButton(onClick = { NotificationHub.clearHistory() }) {
                                    Icon(SpectraIcons.DeleteSweep, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Clear log")
                                }
                            }
                        }
                    }
                }
            }

            if (excluded.isNotEmpty()) {
                val list = excluded.sorted()
                itemsIndexed(list, key = { _, p -> "excluded-$p" }) { index, pkg ->
                    PetalGroupRow(
                        icon = SpectraIcons.Block,
                        title = appLabel(context, pkg),
                        subtitle = "Not logged · tap to log again",
                        position = petalGroupPositionFor(index, list.size),
                        onClick = { saveExcluded(excluded - pkg) },
                    )
                }
            }

            if (history.isNotEmpty()) item(key = "search_export") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow(
                        icon = SpectraIcons.Search,
                        label = "Search history",
                        value = query,
                        onValueChange = { query = it },
                        position = PetalGroupPosition.SINGLE,
                    )
                    PetalButton(onClick = { exporter.launch("spectra-notifications.txt") }, modifier = Modifier.fillMaxWidth()) {
                        Text("Export history")
                    }
                }
            }

            if (history.isEmpty()) {
                item(key = "empty") {
                    PetalInfoCard(
                        icon = SpectraIcons.History,
                        title = "Nothing logged yet",
                        subtitle = "Turn on the hub and history logging; new notifications will appear here.",
                        isError = false,
                    )
                }
            } else {
                val shown = history.filter {
                    query.isBlank() || "${it.title} ${it.text} ${appLabel(context, it.packageName)}".contains(query, true)
                }.take(50)
                itemsIndexed(shown, key = { i, r -> "${r.key}-${r.time}-$i" }) { index, rec: NotifRecord ->
                    PetalGroupRow(
                        icon = SpectraIcons.Notifications,
                        title = rec.title.ifBlank { appLabel(context, rec.packageName) },
                        subtitle = buildString {
                            append(appLabel(context, rec.packageName))
                            append(" · ").append(timeFmt.format(Date(rec.time)))
                            if (rec.text.isNotBlank()) append("\n").append(rec.text.take(120))
                            rec.handled?.let { append("\n→ ").append(it).append(" by rule") }
                        },
                        position = petalGroupPositionFor(index, shown.size),
                        onClick = {},
                        trailing = {
                            Row {
                            IconButton(onClick = { saveExcluded(excluded + rec.packageName) }) {
                                Icon(SpectraIcons.Delete, trText("Stop logging this app"))
                            }
                            IconButton(onClick = { prefill = rec.packageName; showEditor = true }) {
                                Icon(SpectraIcons.Block, trText("Create rule for this app"))
                            }
                            }
                        },
                    )
                }
            }
        }
    }

    if (showEditor) {
        RuleEditorSheet(
            initialPackage = prefill,
            onDismiss = { showEditor = false },
            onSave = { saveRules(rules + it); showEditor = false },
        )
    }
}

@Composable
private fun RuleEditorSheet(initialPackage: String, onDismiss: () -> Unit, onSave: (NotifRule) -> Unit) {
    var pkg by remember { mutableStateOf(initialPackage) }
    var keyword by remember { mutableStateOf("") }
    var action by remember { mutableStateOf(NotifRuleAction.DISMISS) }

    PetalBottomSheet(onDismissRequest = onDismiss, title = "New rule") {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            PetalSettingsSection(title = "Match (fill at least one)") {
                PetalGroupTextFieldRow(
                    icon = SpectraIcons.Tune,
                    label = "App package, e.g. com.instagram.android",
                    value = pkg,
                    onValueChange = { pkg = it.trim() },
                    position = PetalGroupPosition.TOP,
                )
                PetalGroupTextFieldRow(
                    icon = SpectraIcons.Tune,
                    label = "Keyword in title or text",
                    value = keyword,
                    onValueChange = { keyword = it },
                    position = PetalGroupPosition.BOTTOM,
                )
            }
            PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Then", style = PetalText.rowTitle)
                    ExpressiveButtonGroup(
                        items = NotifRuleAction.entries.map { ExpressiveSegmentItem(it.name, it.label.removePrefix("Snooze ")) },
                        selectedId = action.name,
                        onItemSelected = { action = NotifRuleAction.fromName(it) ?: NotifRuleAction.DISMISS },
                    )
                    Text(action.label, style = PetalText.rowSubtitle)
                }
            }
            PetalButton(
                enabled = pkg.isNotBlank() || keyword.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                onClick = { onSave(NotifRule(packageName = pkg.trim(), keyword = keyword.trim(), action = action)) },
            ) { Text("Save rule") }
            Spacer(Modifier.padding(bottom = 16.dp))
        }
    }
}
