// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.displayscaling.DisplayScalingManager
import app.spectra.tweaker.features.displayscaling.WidthPreset
import app.spectra.tweaker.services.SpectraAccessibilityService
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class InstalledAppEntry(
    val packageName: String,
    val label: String,
)

@Composable
fun DisplayScalingScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    val canApply = remember(shizukuReady) { DisplayScalingManager.canApply(context) }
    val backendLabel = remember(shizukuReady) { DisplayScalingManager.backendLabel(context) }
    val a11yActive = SpectraAccessibilityService.instance != null

    var activeDpi by remember { mutableIntStateOf(DisplayScalingManager.getDensityDpi(context)) }
    var activeWidthDp by remember { mutableIntStateOf(DisplayScalingManager.getSmallestWidth(context)) }
    var previousDensityBeforeChange by remember { mutableStateOf<Int?>(null) }

    var widthInput by remember { mutableStateOf(activeWidthDp.toString()) }
    var dpiInput by remember { mutableStateOf(activeDpi.toString()) }

    var confirmSheetVisible by remember { mutableStateOf(false) }
    var revertCountdown by remember { mutableIntStateOf(15) }
    var pendingConfirmLabel by remember { mutableStateOf("") }

    var presets by remember { mutableStateOf(DisplayScalingManager.getPresets(context)) }
    var showAddPresetSheet by remember { mutableStateOf(false) }

    var perAppOverrides by remember { mutableStateOf(DisplayScalingManager.getPerAppOverrides(context)) }
    var showAppPickerSheet by remember { mutableStateOf(false) }
    var editingApp by remember { mutableStateOf<InstalledAppEntry?>(null) }
    var installedApps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }

    LaunchedEffect(Unit) {
        installedApps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(mainIntent, 0)
                .mapNotNull { it.activityInfo?.packageName }
                .distinct()
                .filter { it != context.packageName }
                .map { pkg ->
                    val label = runCatching {
                        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                    }.getOrDefault(pkg)
                    InstalledAppEntry(pkg, label)
                }
                .sortedBy { it.label.lowercase() }
        }
    }

    fun revertGlobalChange() {
        confirmSheetVisible = false
        val prev = previousDensityBeforeChange
        scope.launch(Dispatchers.IO) {
            DisplayScalingManager.applyDensity(context, prev)
            withContext(Dispatchers.Main) {
                activeDpi = DisplayScalingManager.getDensityDpi(context)
                activeWidthDp = DisplayScalingManager.getSmallestWidth(context)
                widthInput = activeWidthDp.toString()
                dpiInput = activeDpi.toString()
                SpectraSounds.toastText(context, "Reverted display scaling", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(confirmSheetVisible) {
        if (!confirmSheetVisible) return@LaunchedEffect
        revertCountdown = 15
        while (revertCountdown > 0 && confirmSheetVisible) {
            delay(1000L)
            revertCountdown--
        }
        if (confirmSheetVisible) revertGlobalChange()
    }

    fun applyGlobalWidth(widthDp: Int, label: String = "$widthDp dp") {
        if (!canApply) {
            SpectraSounds.toastText(context, "Grant Shizuku or WRITE_SECURE_SETTINGS first", Toast.LENGTH_SHORT).show()
            return
        }
        val prev = DisplayScalingManager.getForcedDensity(context)
        scope.launch(Dispatchers.IO) {
            val res = DisplayScalingManager.setSmallestWidth(context, widthDp)
            val newDpi = DisplayScalingManager.densityForSmallestWidth(context, widthDp)
            withContext(Dispatchers.Main) {
                if (res.success) {
                    previousDensityBeforeChange = prev
                    activeWidthDp = widthDp
                    activeDpi = newDpi
                    widthInput = widthDp.toString()
                    dpiInput = newDpi.toString()
                    pendingConfirmLabel = label
                    if (!res.usedWriteSecureFallback) {
                        confirmSheetVisible = true
                    } else {
                        SpectraSounds.toastText(context, "Applied $label ($newDpi DPI)", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    SpectraSounds.toastText(context, "Failed to apply display scaling", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun applyGlobalDpi(dpi: Int) {
        if (!canApply) {
            SpectraSounds.toastText(context, "Grant Shizuku or WRITE_SECURE_SETTINGS first", Toast.LENGTH_SHORT).show()
            return
        }
        val prev = DisplayScalingManager.getForcedDensity(context)
        scope.launch(Dispatchers.IO) {
            val res = DisplayScalingManager.applyDensity(context, dpi)
            val newWidth = DisplayScalingManager.smallestWidthForDensity(context, dpi)
            withContext(Dispatchers.Main) {
                if (res.success) {
                    previousDensityBeforeChange = prev
                    activeDpi = dpi
                    activeWidthDp = newWidth
                    dpiInput = dpi.toString()
                    widthInput = newWidth.toString()
                    pendingConfirmLabel = "$dpi DPI ($newWidth dp)"
                    if (!res.usedWriteSecureFallback) {
                        confirmSheetVisible = true
                    } else {
                        SpectraSounds.toastText(context, "Applied $dpi DPI", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    SpectraSounds.toastText(context, "Failed to set DPI", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun resetToStock() {
        if (!canApply) return
        scope.launch(Dispatchers.IO) {
            val res = DisplayScalingManager.applyDensity(context, null)
            withContext(Dispatchers.Main) {
                if (res.success) {
                    activeDpi = DisplayScalingManager.getDensityDpi(context)
                    activeWidthDp = DisplayScalingManager.getSmallestWidth(context)
                    widthInput = activeWidthDp.toString()
                    dpiInput = activeDpi.toString()
                    SpectraSounds.toastText(context, "Display scaling reset to stock", Toast.LENGTH_SHORT).show()
                } else {
                    SpectraSounds.toastText(context, "Failed to reset display scaling", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    if (confirmSheetVisible) {
        PetalBottomSheet(
            onDismissRequest = { revertGlobalChange() },
            title = "Keep $pendingConfirmLabel?",
        ) {
            Text(
                "Display scaling changed to $pendingConfirmLabel. Auto-reverting in ${revertCountdown}s if you don't confirm.",
                style = PetalText.dialogBody,
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PetalTonalButton(
                    onClick = { revertGlobalChange() },
                    modifier = Modifier.weight(1f),
                ) { Text("Revert", style = PetalText.button) }
                PetalButton(
                    onClick = { confirmSheetVisible = false },
                    modifier = Modifier.weight(1f),
                ) { Text("Keep (${revertCountdown}s)", style = PetalText.button) }
            }
        }
    }

    if (showAddPresetSheet) {
        AddWidthPresetSheet(
            initialWidth = activeWidthDp,
            onDismiss = { showAddPresetSheet = false },
            onSave = { name, widthDp ->
                presets = DisplayScalingManager.savePreset(context, name, widthDp)
                showAddPresetSheet = false
                SpectraSounds.toastText(context, "Saved preset \"$name\"", Toast.LENGTH_SHORT).show()
            },
        )
    }

    if (showAppPickerSheet) {
        PerAppPickerSheet(
            apps = installedApps,
            overrides = perAppOverrides,
            onDismiss = { showAppPickerSheet = false },
            onSelect = { entry ->
                showAppPickerSheet = false
                editingApp = entry
            },
        )
    }

    editingApp?.let { app ->
        PerAppWidthEditSheet(
            app = app,
            currentWidth = perAppOverrides[app.packageName],
            deviceWidth = activeWidthDp,
            onDismiss = { editingApp = null },
            onSave = { widthDp ->
                perAppOverrides = DisplayScalingManager.setPerAppWidth(context, app.packageName, widthDp)
                editingApp = null
                scope.launch(Dispatchers.IO) { DisplayScalingManager.syncResizeOverrides(context) }
            },
        )
    }

    val parsedWidth = widthInput.toIntOrNull()
    val widthValid = parsedWidth != null &&
        parsedWidth in DisplayScalingManager.MIN_SMALLEST_WIDTH..DisplayScalingManager.MAX_SMALLEST_WIDTH
    val widthPreviewDpi = if (widthValid) DisplayScalingManager.densityForSmallestWidth(context, parsedWidth!!) else null

    val parsedDpi = dpiInput.toIntOrNull()
    val dpiValid = parsedDpi != null &&
        parsedDpi in DisplayScalingManager.MIN_DENSITY..DisplayScalingManager.MAX_DENSITY
    val dpiPreviewWidth = if (dpiValid) DisplayScalingManager.smallestWidthForDensity(context, parsedDpi!!) else null

    SpectraScaffold(
        title = "Display Scaling",
        subtitle = "Smallest width (dp), DPI, presets & per-app scaling",
        pageKey = "display_scaling",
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
                    title = "$activeWidthDp dp · $activeDpi DPI",
                    subtitle = "Global & per-app display density scaling",
                    statusText = backendLabel,
                    icon = SpectraIcons.AspectRatio,
                    statusActive = canApply,
                )
            }

            if (!canApply) {
                item(key = "warn") {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Permission Required",
                        subtitle = "Grant Shizuku, Root, or WRITE_SECURE_SETTINGS to adjust display scaling.",
                        isError = true,
                        actionLabel = "Grant Shizuku",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            item(key = "quick_scale") {
                PetalSettingsSection(title = "Quick Scale Presets") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Smallest Width Mode", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("360", "Compact\n360 dp"),
                                    ExpressiveSegmentItem("411", "Default\n411 dp"),
                                    ExpressiveSegmentItem("480", "Crisp\n480 dp"),
                                    ExpressiveSegmentItem("540", "Tablet\n540 dp"),
                                ),
                                selectedId = activeWidthDp.toString(),
                                onItemSelected = { id ->
                                    id.toIntOrNull()?.let { applyGlobalWidth(it, "$it dp") }
                                },
                            )
                        }
                    }
                    PetalRowGroup {
                        action(
                            icon = SpectraIcons.RestartAlt,
                            title = "Reset to Stock Scaling",
                            subtitle = "Restore OEM default display density",
                            actionLabel = "Reset",
                            enabled = canApply,
                            onClick = { resetToStock() },
                        )
                    }
                }
            }

            item(key = "custom_width") {
                PetalSettingsSection(title = "Custom Smallest Width & DPI") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PetalGroupTextFieldRow(
                                icon = SpectraIcons.AspectRatio,
                                label = "Smallest Width (${DisplayScalingManager.MIN_SMALLEST_WIDTH}–${DisplayScalingManager.MAX_SMALLEST_WIDTH} dp)",
                                value = widthInput,
                                onValueChange = { widthInput = it.filter { ch -> ch.isDigit() } },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                            Text(
                                text = widthPreviewDpi?.let { "Equivalent density: $it DPI" }
                                    ?: "Enter a value between ${DisplayScalingManager.MIN_SMALLEST_WIDTH} and ${DisplayScalingManager.MAX_SMALLEST_WIDTH} dp",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            PetalButton(
                                onClick = { parsedWidth?.let { applyGlobalWidth(it, "$it dp") } },
                                enabled = canApply && widthValid,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Apply Width", style = PetalText.button) }
                        }
                    }
                    PetalGroupContainerCard(position = PetalGroupPosition.BOTTOM) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PetalGroupTextFieldRow(
                                icon = SpectraIcons.Tune,
                                label = "Display Density (${DisplayScalingManager.MIN_DENSITY}–${DisplayScalingManager.MAX_DENSITY} DPI)",
                                value = dpiInput,
                                onValueChange = { dpiInput = it.filter { ch -> ch.isDigit() } },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            )
                            Text(
                                text = dpiPreviewWidth?.let { "Equivalent smallest width: $it dp" }
                                    ?: "Enter a value between ${DisplayScalingManager.MIN_DENSITY} and ${DisplayScalingManager.MAX_DENSITY} DPI",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            PetalTonalButton(
                                onClick = { parsedDpi?.let { applyGlobalDpi(it) } },
                                enabled = canApply && dpiValid,
                                modifier = Modifier.fillMaxWidth(),
                            ) { Text("Apply DPI", style = PetalText.button) }
                        }
                    }
                }
            }

            item(key = "saved_presets") {
                PetalSettingsSection(title = "Saved Width Presets") {
                    PetalRowGroup {
                        action(
                            icon = SpectraIcons.Add,
                            title = "Create Width Preset",
                            subtitle = "Save custom dp presets for one-tap & Quick Settings tile cycling",
                            actionLabel = "Add",
                            onClick = { showAddPresetSheet = true },
                        )
                        presets.forEach { preset ->
                            val eqDpi = DisplayScalingManager.densityForSmallestWidth(context, preset.widthDp)
                            action(
                                icon = SpectraIcons.Bookmark,
                                title = preset.name,
                                subtitle = "${preset.widthDp} dp (~$eqDpi DPI)",
                                actionLabel = "Apply",
                                enabled = canApply,
                                onClick = { applyGlobalWidth(preset.widthDp, "${preset.name} (${preset.widthDp} dp)") },
                            )
                            action(
                                icon = SpectraIcons.Delete,
                                title = "Delete ${preset.name}",
                                subtitle = "Remove saved preset",
                                actionLabel = "Delete",
                                danger = true,
                                onClick = { presets = DisplayScalingManager.deletePreset(context, preset.id) },
                            )
                        }
                    }
                }
            }

            item(key = "per_app") {
                PetalSettingsSection(title = "Per-App Display Scaling") {
                    if (!a11yActive && perAppOverrides.isNotEmpty()) {
                        PetalInfoCard(
                            icon = SpectraIcons.AccessibilityNew,
                            title = "Accessibility Service Inactive",
                            subtitle = "Enable Spectra Accessibility Service so per-app scaling activates automatically when switching apps.",
                            isError = true,
                            actionLabel = "Enable",
                            onAction = {
                                context.startActivity(
                                    Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            },
                        )
                    }
                    PetalRowGroup {
                        action(
                            icon = SpectraIcons.Apps,
                            title = "Configure Per-App Width",
                            subtitle = if (perAppOverrides.isEmpty()) {
                                "Set a custom smallest width (dp) for individual apps"
                            } else {
                                "${perAppOverrides.size} app override(s) active"
                            },
                            actionLabel = "Choose App",
                            onClick = { showAppPickerSheet = true },
                        )
                        perAppOverrides.forEach { (pkg, widthDp) ->
                            val appLabel = installedApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
                            val eqDpi = DisplayScalingManager.densityForSmallestWidth(context, widthDp)
                            action(
                                icon = SpectraIcons.Tune,
                                title = appLabel,
                                subtitle = "$widthDp dp (~$eqDpi DPI) · $pkg",
                                actionLabel = "Edit",
                                onClick = { editingApp = InstalledAppEntry(pkg, appLabel) },
                            )
                        }
                        if (perAppOverrides.isNotEmpty()) {
                            action(
                                icon = SpectraIcons.RestartAlt,
                                title = "Clear All Per-App Overrides",
                                subtitle = "Remove all per-app width rules and compat overrides",
                                actionLabel = "Clear",
                                danger = true,
                                onClick = {
                                    perAppOverrides = DisplayScalingManager.clearAllPerApp(context)
                                    scope.launch(Dispatchers.IO) { DisplayScalingManager.syncResizeOverrides(context) }
                                },
                            )
                        }
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = SpectraIcons.Info,
                    title = "15-Second Safety Auto-Revert & QS Tile",
                    subtitle = "Global scaling via Shizuku/Root opens a 15-second confirmation sheet. You can also add Spectra's \"Display Scale\" tile to Quick Settings to cycle saved presets.",
                    isError = false,
                )
            }
        }
    }
}

@Composable
private fun AddWidthPresetSheet(
    initialWidth: Int,
    onDismiss: () -> Unit,
    onSave: (String, Int) -> Unit,
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var widthText by remember { mutableStateOf(initialWidth.toString()) }
    val parsed = widthText.toIntOrNull()
    val valid = name.isNotBlank() && parsed != null &&
        parsed in DisplayScalingManager.MIN_SMALLEST_WIDTH..DisplayScalingManager.MAX_SMALLEST_WIDTH
    val previewDpi = if (parsed != null && parsed in DisplayScalingManager.MIN_SMALLEST_WIDTH..DisplayScalingManager.MAX_SMALLEST_WIDTH) {
        DisplayScalingManager.densityForSmallestWidth(context, parsed)
    } else null

    PetalBottomSheet(onDismissRequest = onDismiss, title = "New Width Preset") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PetalGroupTextFieldRow(
                icon = SpectraIcons.Bookmark,
                label = "Preset Name (e.g. Gaming, Reading)",
                value = name,
                onValueChange = { name = it },
            )
            PetalGroupTextFieldRow(
                icon = SpectraIcons.AspectRatio,
                label = "Smallest Width (${DisplayScalingManager.MIN_SMALLEST_WIDTH}–${DisplayScalingManager.MAX_SMALLEST_WIDTH} dp)",
                value = widthText,
                onValueChange = { widthText = it.filter { ch -> ch.isDigit() } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            previewDpi?.let {
                Text("Equivalent density: $it DPI", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PetalTonalButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel", style = PetalText.button)
                }
                PetalButton(
                    onClick = { if (valid) onSave(name, parsed!!) },
                    enabled = valid,
                    modifier = Modifier.weight(1f),
                ) { Text("Save", style = PetalText.button) }
            }
        }
    }
}

@Composable
private fun PerAppPickerSheet(
    apps: List<InstalledAppEntry>,
    overrides: Map<String, Int>,
    onDismiss: () -> Unit,
    onSelect: (InstalledAppEntry) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(apps, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) apps else apps.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }

    PetalBottomSheet(onDismissRequest = onDismiss, title = "Choose App") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PetalGroupTextFieldRow(
                icon = SpectraIcons.Search,
                label = "Search apps",
                value = query,
                onValueChange = { query = it },
            )
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val current = overrides[app.packageName]
                    PetalRowGroup {
                        action(
                            icon = SpectraIcons.Apps,
                            title = app.label,
                            subtitle = if (current != null) "$current dp · ${app.packageName}" else app.packageName,
                            actionLabel = if (current != null) "Edit" else "Set",
                            onClick = { onSelect(app) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PerAppWidthEditSheet(
    app: InstalledAppEntry,
    currentWidth: Int?,
    deviceWidth: Int,
    onDismiss: () -> Unit,
    onSave: (Int?) -> Unit,
) {
    val context = LocalContext.current
    var widthText by remember { mutableStateOf((currentWidth ?: deviceWidth).toString()) }
    val parsed = widthText.toIntOrNull()
    val valid = parsed != null && parsed in DisplayScalingManager.MIN_SMALLEST_WIDTH..DisplayScalingManager.PER_APP_MAX_WIDTH
    val previewDpi = if (valid) DisplayScalingManager.densityForSmallestWidth(context, parsed!!) else null

    PetalBottomSheet(onDismissRequest = onDismiss, title = app.label) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Current device width is $deviceWidth dp. Set a custom smallest width (${DisplayScalingManager.MIN_SMALLEST_WIDTH}–${DisplayScalingManager.PER_APP_MAX_WIDTH} dp) for ${app.packageName}.",
                style = PetalText.dialogBody,
            )
            PetalGroupTextFieldRow(
                icon = SpectraIcons.AspectRatio,
                label = "Smallest Width (dp)",
                value = widthText,
                onValueChange = { widthText = it.filter { ch -> ch.isDigit() } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            )
            previewDpi?.let {
                Text("Equivalent density: $it DPI", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (currentWidth != null) {
                    PetalTonalButton(onClick = { onSave(null) }, modifier = Modifier.weight(1f)) {
                        Text("Remove", style = PetalText.button)
                    }
                } else {
                    PetalTonalButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancel", style = PetalText.button)
                    }
                }
                PetalButton(
                    onClick = { if (valid) onSave(parsed) },
                    enabled = valid,
                    modifier = Modifier.weight(1f),
                ) { Text("Save", style = PetalText.button) }
            }
        }
    }
}
