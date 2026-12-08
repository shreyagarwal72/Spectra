// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.systemsettings.STATUS_BAR_ICON_SLOTS
import app.spectra.tweaker.features.systemsettings.SettingControl
import app.spectra.tweaker.features.systemsettings.SettingGroup
import app.spectra.tweaker.features.systemsettings.SettingWriteResult
import app.spectra.tweaker.features.systemsettings.SettingsPersistence
import app.spectra.tweaker.features.systemsettings.SystemSettingSpec
import app.spectra.tweaker.features.systemsettings.SystemSettingsCatalog
import app.spectra.tweaker.features.systemsettings.SystemSettingsRepository
import app.spectra.tweaker.features.systemsettings.PrivilegePath
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupNavigationRow
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalGroupToggleRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalSlider
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.petalDimWhen
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.navigation.Screen
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Set by global search before navigating here, consumed once on open. */
object SystemTunerSearch {
    var pendingQuery: String? = null
}

@Composable
fun SystemTunerScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shellReady by ShizukuManager.readyFlow.collectAsState()
    val backups by SystemSettingsRepository.backups.collectAsState()
    val pinned by SettingsPersistence.pinned.collectAsState()
    val lastReport by SettingsPersistence.lastReport.collectAsState()
    val persistOn by AppPreferences.get(AppPreferences.SYSTEM_TUNER_PERSIST_ENABLED, true).collectAsState(true)
    val showUnsupported by AppPreferences.get(AppPreferences.SYSTEM_TUNER_SHOW_UNSUPPORTED, false).collectAsState(false)

    var query by remember { mutableStateOf(SystemTunerSearch.pendingQuery.orEmpty().also { SystemTunerSearch.pendingQuery = null }) }
    var group by remember { mutableStateOf<SettingGroup?>(null) }
    val values = remember { mutableStateMapOf<String, String?>() }
    val results = remember { mutableStateMapOf<String, SettingWriteResult>() }
    var loaded by remember { mutableStateOf(false) }
    var path by remember { mutableStateOf(PrivilegePath.NONE) }
    var confirmSpec by remember { mutableStateOf<Pair<SystemSettingSpec, String?>?>(null) }
    var dialogSpec by remember { mutableStateOf<SystemSettingSpec?>(null) }
    var confirmRestoreAll by remember { mutableStateOf(false) }

    suspend fun reload() {
        path = SystemSettingsRepository.bestPath(context)
        for (spec in SystemSettingsCatalog.all) {
            values[spec.keyId] = SystemSettingsRepository.read(spec.namespace, spec.key, context)
        }
        loaded = true
    }
    LaunchedEffect(shellReady) { ShizukuManager.refreshState(); reload() }

    fun applySetting(spec: SystemSettingSpec, value: String?, confirmed: Boolean = false) {
        if (spec.dangerous && !confirmed) { confirmSpec = spec to value; return }
        scope.launch {
            val res = SystemSettingsRepository.write(spec.namespace, spec.key, value, context)
            results[spec.keyId] = res
            values[spec.keyId] = SystemSettingsRepository.read(spec.namespace, spec.key, context)
            if (res.ok) SettingsPersistence.updateIfPinned(spec.namespace, spec.key, value)
            val extra = when {
                !res.ok -> ""
                spec.needsReboot -> " - reboot to see it"
                spec.needsSystemUiRestart -> " - may need a SystemUI restart"
                else -> ""
            }
            SpectraSounds.toastText(context, res.message + extra, Toast.LENGTH_SHORT).show()
        }
    }

    val matched = remember(query, group) {
        SystemSettingsCatalog.search(query).filter { group == null || it.group == group }
    }
    val (supported, unsupported) = remember(matched) { matched.partition { it.unsupportedReason() == null } }
    val shown = if (showUnsupported) matched else supported

    SpectraScaffold(
        title = "System Tuner",
        subtitle = "Hidden Android settings with backup & undo",
        pageKey = "system_tuner",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = if (path == PrivilegePath.PUBLIC_API) "Limited access" else path.label,
                    subtitle = when (path) {
                        PrivilegePath.PUBLIC_API, PrivilegePath.NONE ->
                            "Only public settings can change. Start Shizuku, pair wireless ADB or grant root for the rest."
                        PrivilegePath.SECURE_PERMISSION -> "Secure and global keys write directly. Hidden keys still need a shell to read."
                        else -> "Every key can be read and written. Originals are backed up before each change."
                    },
                    statusText = "${backups.size} changed · ${pinned.size} kept",
                    icon = Icons.Rounded.Tune,
                    statusActive = path != PrivilegePath.PUBLIC_API && path != PrivilegePath.NONE,
                )
            }

            if (shellReady && !SystemSettingsRepository.hasSecurePermission(context)) item(key = "grant") {
                PetalInfoCard(
                    icon = Icons.Rounded.Build,
                    title = "Grant WRITE_SECURE_SETTINGS",
                    subtitle = "One tap through the shell. Lets tiles and widgets change settings even when Shizuku is off.",
                    actionLabel = "Grant",
                    onAction = {
                        scope.launch {
                            val ok = SystemSettingsRepository.grantSecurePermission(context)
                            SpectraSounds.toastText(context, if (ok) "Permission granted" else "Grant failed", Toast.LENGTH_SHORT).show()
                            reload()
                        }
                    },
                )
            }

            item(key = "tools") {
                PetalSettingsSection(title = "Tools") {
                    PetalGroupNavigationRow(
                        title = "Raw settings editor", subtitle = "Every system, secure and global key",
                        position = PetalGroupPosition.TOP, icon = Icons.Rounded.DataObject,
                        onClick = { navController.navigate(Screen.RawSettings.route) },
                    )
                    PetalGroupNavigationRow(
                        title = "Demo mode", subtitle = "Clean status bar for screenshots",
                        position = PetalGroupPosition.BOTTOM, icon = Icons.Rounded.Wallpaper,
                        onClick = { navController.navigate(Screen.DemoMode.route) },
                    )
                }
            }

            item(key = "persist") {
                PetalSettingsSection(title = "Keep applied") {
                    PetalGroupToggleRow(
                        icon = Icons.Rounded.PushPin,
                        title = "Re-apply kept settings",
                        subtitle = "After reboot, after a SystemUI restart and every 15 minutes. Pin a setting below to keep it.",
                        checked = persistOn,
                        onCheckedChange = { on -> scope.launch { SettingsPersistence.setEnabled(context, on) } },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalGroupContainerCard(position = PetalGroupPosition.BOTTOM) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (lastReport.isNotBlank()) Text(lastReport, style = PetalText.rowSubtitle)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PetalTonalButton(onClick = {
                                    scope.launch {
                                        val n = SettingsPersistence.reapplyAll(context)
                                        reload()
                                        SpectraSounds.toastText(context, "Re-applied $n settings", Toast.LENGTH_SHORT).show()
                                    }
                                }) { Text("Re-apply now") }
                                PetalButton(enabled = backups.isNotEmpty() || pinned.isNotEmpty(), onClick = { confirmRestoreAll = true }) {
                                    Icon(Icons.Rounded.Restore, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Restore all")
                                }
                            }
                        }
                    }
                }
            }

            item(key = "search") {
                PetalGroupTextFieldRow(
                    icon = Icons.Rounded.Search,
                    label = "Search settings or keys",
                    value = query,
                    onValueChange = { query = it },
                    position = PetalGroupPosition.SINGLE,
                )
            }

            item(key = "groups") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { PetalFilterChip(selected = group == null, onClick = { group = null }, label = { Text("All", style = PetalText.chip) }) }
                    items(SettingGroup.entries.toList(), key = { it.name }) { g ->
                        PetalFilterChip(
                            selected = group == g,
                            onClick = { group = if (group == g) null else g },
                            label = { Text(g.title, style = PetalText.chip) },
                            leadingIcon = if (group == g) {
                                { Icon(Icons.Rounded.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
                            } else null,
                        )
                    }
                }
            }

            if (unsupported.isNotEmpty()) item(key = "unsupported_note") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "${unsupported.size} settings don't apply to this phone",
                    subtitle = if (showUnsupported) "Shown greyed out with the reason." else "Hidden because of your Android version or phone brand.",
                    actionLabel = if (showUnsupported) "Hide" else "Show why",
                    onAction = { scope.launch { AppPreferences.set(AppPreferences.SYSTEM_TUNER_SHOW_UNSUPPORTED, !showUnsupported) } },
                )
            }

            val grouped = shown.groupBy { it.group }
            for ((g, specs) in grouped) {
                item(key = "group_${g.name}") {
                    PetalSettingsSection(title = g.title) {
                        specs.forEachIndexed { i, spec ->
                            TunerSettingCard(
                                spec = spec,
                                value = values[spec.keyId],
                                loaded = loaded,
                                result = results[spec.keyId],
                                hasBackup = backups.containsKey(spec.keyId),
                                isPinned = pinned.containsKey(spec.keyId),
                                position = petalGroupPositionFor(i, specs.size),
                                onWrite = { applySetting(spec, it) },
                                onOpenDialog = { dialogSpec = spec },
                                onUndo = {
                                    scope.launch {
                                        val r = SystemSettingsRepository.undo(spec.namespace, spec.key, context)
                                        results[spec.keyId] = r
                                        values[spec.keyId] = SystemSettingsRepository.read(spec.namespace, spec.key, context)
                                        SpectraSounds.toastText(context, "Undo: ${r.message}", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onTogglePin = {
                                    scope.launch {
                                        if (pinned.containsKey(spec.keyId)) SettingsPersistence.unpin(context, spec.namespace, spec.key)
                                        else SettingsPersistence.pin(context, spec.namespace, spec.key, values[spec.keyId])
                                    }
                                },
                            )
                        }
                    }
                }
                if (g == SettingGroup.APPS) item(key = "immersive_note") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Info,
                        title = "Per-app immersive mode: not available",
                        subtitle = "It relied on the policy_control setting, which Android 11 removed. Spectra needs Android 12+, so it is left out.",
                    )
                }
            }

            if (shown.isEmpty()) item(key = "empty") {
                Text("No settings match \"$query\".", style = PetalText.rowSubtitle, modifier = Modifier.padding(16.dp))
            }
        }
    }

    confirmSpec?.let { (spec, value) ->
        PetalDialog(
            onDismissRequest = { confirmSpec = null },
            title = "Change ${spec.title}?",
            confirmText = "Change",
            onConfirm = { confirmSpec = null; applySetting(spec, value, confirmed = true) },
        ) { Text(spec.summary + ". Spectra may lose its shell access until you turn it back on.", style = PetalText.dialogBody) }
    }

    if (confirmRestoreAll) {
        PetalDialog(
            onDismissRequest = { confirmRestoreAll = false },
            title = "Restore all?",
            confirmText = "Restore",
            onConfirm = {
                confirmRestoreAll = false
                scope.launch {
                    val res = SettingsPersistence.restoreAll(context)
                    val failed = res.count { !it.value.ok }
                    reload()
                    SpectraSounds.toastText(
                        context,
                        if (failed == 0) "Restored ${res.size} settings" else "Restored ${res.size - failed}, $failed failed",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            },
        ) {
            Text("Puts back the original value of ${backups.size} changed settings and stops keeping ${pinned.size} pinned ones.", style = PetalText.dialogBody)
        }
    }

    dialogSpec?.let { spec ->
        val close = { dialogSpec = null }
        when (spec.control) {
            SettingControl.LIST -> TunerListDialog(spec, values[spec.keyId], close) { close(); applySetting(spec, it) }
            SettingControl.TEXT -> TunerTextDialog(spec, values[spec.keyId], close) { close(); applySetting(spec, it) }
            SettingControl.ICON_BLACKLIST -> TunerIconDialog(spec, values[spec.keyId], close) { close(); applySetting(spec, it) }
            SettingControl.QS_TILES -> QsTileEditorDialog(values[spec.keyId], close) { close(); applySetting(spec, it) }
            else -> close()
        }
    }
}

@Composable
private fun TunerSettingCard(
    spec: SystemSettingSpec,
    value: String?,
    loaded: Boolean,
    result: SettingWriteResult?,
    hasBackup: Boolean,
    isPinned: Boolean,
    position: PetalGroupPosition,
    onWrite: (String?) -> Unit,
    onOpenDialog: () -> Unit,
    onUndo: () -> Unit,
    onTogglePin: () -> Unit,
) {
    val reason = spec.unsupportedReason()
    val enabled = reason == null && loaded
    val effective = value ?: spec.default
    PetalGroupContainerCard(position = position, modifier = Modifier.petalDimWhen(reason != null)) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(spec.title, style = PetalText.rowTitle)
                    if (spec.summary.isNotBlank()) Text(spec.summary, style = PetalText.rowSubtitle)
                }
                if (spec.control == SettingControl.TOGGLE) {
                    PetalSwitch(
                        checked = effective?.trim() == spec.onValue,
                        enabled = enabled,
                        onCheckedChange = { onWrite(if (it) spec.onValue else spec.offValue) },
                    )
                }
            }
            when (spec.control) {
                SettingControl.SLIDER -> TunerSlider(spec, effective, enabled, onWrite)
                SettingControl.LIST, SettingControl.TEXT, SettingControl.ICON_BLACKLIST, SettingControl.QS_TILES -> {
                    val label = when (spec.control) {
                        SettingControl.LIST -> spec.options.firstOrNull { it.value == effective?.trim() }?.label ?: (effective ?: "Not set")
                        SettingControl.QS_TILES -> "${effective.orEmpty().split(',').count { it.isNotBlank() }} tiles"
                        SettingControl.ICON_BLACKLIST -> "${effective.orEmpty().split(',').count { it.isNotBlank() }} hidden"
                        else -> effective ?: "Not set"
                    }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 40.dp).clickable(enabled = enabled, onClick = onOpenDialog),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, style = PetalText.value, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f), maxLines = 2)
                        Text(if (enabled) "Change" else "", style = PetalText.chip)
                    }
                }
                else -> Unit
            }
            Text(
                spec.keyId + if (value == null && loaded) " · not set" else "",
                style = PetalText.caption, fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val notes = buildList {
                reason?.let { add(it) }
                spec.oemNote?.let { add(it) }
                if (spec.unverified) add("Not yet verified on a real device by Spectra.")
                if (spec.needsReboot) add("Needs a reboot.")
                if (spec.needsSystemUiRestart) add("May need a SystemUI restart.")
            }
            if (notes.isNotEmpty()) Text(notes.joinToString(" "), style = PetalText.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            result?.let {
                val color = when (it) {
                    is SettingWriteResult.Applied -> MaterialTheme.colorScheme.primary
                    is SettingWriteResult.Ignored -> MaterialTheme.colorScheme.tertiary
                    is SettingWriteResult.Blocked -> MaterialTheme.colorScheme.error
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (it !is SettingWriteResult.Applied) Icon(Icons.Rounded.Warning, null, Modifier.size(14.dp), tint = color)
                    Text(" " + it.message, style = PetalText.caption, color = color)
                }
            }
            if (reason == null && (hasBackup || loaded)) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasBackup) PetalFilterChip(selected = false, onClick = onUndo,
                    label = { Text("Undo", style = PetalText.chip) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, null, Modifier.size(FilterChipDefaults.IconSize)) })
                if (spec.default != null && effective != spec.default) PetalFilterChip(selected = false, onClick = { onWrite(spec.default) },
                    label = { Text("Default", style = PetalText.chip) })
                PetalFilterChip(selected = isPinned, onClick = onTogglePin,
                    label = { Text(if (isPinned) "Kept" else "Keep", style = PetalText.chip) },
                    leadingIcon = { Icon(Icons.Rounded.PushPin, null, Modifier.size(FilterChipDefaults.IconSize)) })
            }
        }
    }
}

@Composable
private fun TunerSlider(spec: SystemSettingSpec, current: String?, enabled: Boolean, onWrite: (String?) -> Unit) {
    val parsed = current?.trim()?.toFloatOrNull() ?: spec.default?.toFloatOrNull() ?: spec.min
    var pos by remember(current) { mutableStateOf(parsed.coerceIn(spec.min, spec.max)) }
    fun fmt(v: Float): String = if (spec.decimal) "%.2f".format(java.util.Locale.US, v).trimEnd('0').trimEnd('.').ifEmpty { "0" }
    else v.roundToInt().toString()
    val steps = if (spec.step > 0f) (((spec.max - spec.min) / spec.step).roundToInt() - 1).let { if (it in 1..100) it else 0 } else 0
    Row(verticalAlignment = Alignment.CenterVertically) {
        PetalSlider(
            value = pos,
            onValueChange = { pos = it },
            onValueChangeFinished = { onWrite(fmt(pos)) },
            valueRange = spec.min..spec.max,
            steps = steps,
            enabled = enabled,
            modifier = Modifier.weight(1f),
        )
        Text(fmt(pos) + spec.unit, style = PetalText.value, modifier = Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun TunerListDialog(spec: SystemSettingSpec, current: String?, onDismiss: () -> Unit, onPick: (String) -> Unit) {
    var sel by remember { mutableStateOf(current?.trim() ?: spec.default) }
    PetalDialog(onDismissRequest = onDismiss, title = spec.title, confirmText = "Apply", onConfirm = { sel?.let(onPick) }) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            spec.options.forEach { opt ->
                Row(
                    Modifier.fillMaxWidth().clickable { sel = opt.value }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = sel == opt.value, onClick = { sel = opt.value })
                    Text(opt.label, style = PetalText.dialogBody)
                }
            }
        }
    }
}

@Composable
private fun TunerTextDialog(spec: SystemSettingSpec, current: String?, onDismiss: () -> Unit, onSave: (String?) -> Unit) {
    var text by remember { mutableStateOf(current ?: spec.default.orEmpty()) }
    PetalDialog(onDismissRequest = onDismiss, title = spec.title, confirmText = "Apply", onConfirm = { onSave(text.trim().ifEmpty { null }) }) {
        Text(spec.summary + "\nLeave empty to delete the key.", style = PetalText.dialogBody)
        Spacer(Modifier.size(8.dp))
        PetalGroupTextFieldRow(icon = Icons.Rounded.Edit, label = "Value", value = text, onValueChange = { text = it }, singleLine = false)
    }
}

@Composable
private fun TunerIconDialog(spec: SystemSettingSpec, current: String?, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    val initial = remember(current) { (current ?: spec.default).orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet() }
    var hidden by remember { mutableStateOf(initial) }
    // Keep unknown slots the phone already had so we never drop OEM entries.
    val known = STATUS_BAR_ICON_SLOTS.map { it.value }.toSet()
    PetalDialog(onDismissRequest = onDismiss, title = "Hide status bar icons", confirmText = "Apply",
        onConfirm = { onSave((hidden.filter { it in known } + hidden.filter { it !in known }).joinToString(",")) }) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            STATUS_BAR_ICON_SLOTS.forEach { slot ->
                val on = slot.value in hidden
                Row(
                    Modifier.fillMaxWidth().clickable { hidden = if (on) hidden - slot.value else hidden + slot.value },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = on, onCheckedChange = { hidden = if (on) hidden - slot.value else hidden + slot.value })
                    Text(slot.label, style = PetalText.dialogBody, modifier = Modifier.weight(1f))
                    Text(slot.value, style = PetalText.caption, fontFamily = FontFamily.Monospace)
                }
            }
            val extra = hidden.filter { it !in known }
            if (extra.isNotEmpty()) Text("Also kept: ${extra.joinToString()}", style = PetalText.caption)
        }
    }
}
