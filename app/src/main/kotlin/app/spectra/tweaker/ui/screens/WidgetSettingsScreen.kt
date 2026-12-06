// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.utils.SpectraSounds
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme
import app.spectra.tweaker.R
import app.spectra.tweaker.features.widgets.LauncherTools
import app.spectra.tweaker.features.widgets.WidgetColorSource
import app.spectra.tweaker.features.widgets.WidgetConfig
import app.spectra.tweaker.features.widgets.WidgetConfigStore
import app.spectra.tweaker.features.widgets.WidgetDarkMode
import app.spectra.tweaker.features.widgets.WidgetKind
import app.spectra.tweaker.features.widgets.WidgetRefresher
import app.spectra.tweaker.features.widgets.WidgetShape
import app.spectra.tweaker.features.widgets.WidgetToggle
import app.spectra.tweaker.features.widgets.shapeDrawable
import app.spectra.tweaker.features.widgets.widgetSchemes
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.SpectraColorPickerDialog
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalSlider
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Widget customisation. With [widgetId] null it edits the global defaults, otherwise the
 * override for one placed widget ([widgetKind] limits the content options to that widget).
 */
@Composable
fun WidgetSettingsContent(widgetId: Int? = null, widgetKind: WidgetKind? = null, onBack: () -> Unit) {
    val context = LocalContext.current
    var config by remember { mutableStateOf(WidgetConfigStore.load(context, widgetId)) }
    var refresh by remember { mutableStateOf(WidgetConfigStore.refreshMinutes(context)) }
    var picking by remember { mutableStateOf(false) }

    fun update(next: WidgetConfig) {
        config = next
        WidgetConfigStore.save(context, next, widgetId)
        WidgetRefresher.request(context)
    }
    fun <T> List<T>.toggled(item: T) = if (item in this) this - item else this + item
    fun shows(vararg kinds: WidgetKind) = widgetKind == null || widgetKind in kinds

    val apps by produceState(emptyList<Pair<String, String>>()) {
        value = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(main, 0)
                .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
                .filter { it.first != context.packageName }
                .distinctBy { it.first }
                .sortedBy { it.second.lowercase() }
        }
    }

    if (picking) {
        SpectraColorPickerDialog(
            initialHex = config.customHex,
            onDismiss = { picking = false },
            onColorSelected = {
                update(config.copy(colorSource = WidgetColorSource.CUSTOM, customHex = if (it.startsWith("#")) it else "#$it"))
                picking = false
            },
        )
    }

    SpectraScaffold(title = if (widgetId == null) "Widgets" else widgetKind?.title ?: "Widget", onBack = onBack,
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(horizontal = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "preview") { WidgetPreviewCard(config) }

            item(key = "color") {
                PetalSettingsSection(title = "Color") {
                    ChipRow(WidgetColorSource.entries, { it.label }, { it == config.colorSource }) {
                        if (it == WidgetColorSource.CUSTOM) picking = true else update(config.copy(colorSource = it))
                    }
                    ChipRow(WidgetDarkMode.entries, { it.label }, { it == config.darkMode }) { update(config.copy(darkMode = it)) }
                    SwitchLine("AMOLED black", config.amoled) { update(config.copy(amoled = it)) }
                }
            }

            item(key = "shape") {
                PetalSettingsSection(title = "Background & shape") {
                    SliderLine("Opacity ${(config.opacity * 100).toInt()}%", config.opacity, 0f..1f) { update(config.copy(opacity = it)) }
                    SliderLine("Corner radius ${config.cornerRadius}dp", config.cornerRadius.toFloat(), 0f..48f) { update(config.copy(cornerRadius = it.toInt())) }
                    ChipRow(WidgetShape.entries, { it.label }, { it == config.shape }) { update(config.copy(shape = it)) }
                }
            }

            item(key = "layout") {
                PetalSettingsSection(title = "Layout") {
                    SwitchLine("Compact", config.compact) { update(config.copy(compact = it)) }
                    SwitchLine("Show header", config.showHeader) { update(config.copy(showHeader = it)) }
                    SwitchLine("Show button labels", config.showLabels) { update(config.copy(showLabels = it)) }
                    SwitchLine("Open Spectra on background tap", config.openAppOnTap) { update(config.copy(openAppOnTap = it)) }
                    SliderLine("Text size ${(config.textScale * 100).toInt()}%", config.textScale, 0.8f..1.4f) { update(config.copy(textScale = it)) }
                }
            }

            if (shows(WidgetKind.TOGGLES)) item(key = "toggles") {
                PetalSettingsSection(title = "Quick Toggles (tap in the order you want)") {
                    ChipRow(WidgetToggle.entries, { it.label }, { it in config.toggles }) {
                        update(config.copy(toggles = config.toggles.toggled(it)))
                    }
                }
            }

            if (shows(WidgetKind.STATUS, WidgetKind.BATTERY, WidgetKind.TOGGLES)) item(key = "stats") {
                PetalSettingsSection(title = "Stats") {
                    SwitchLine("Temperature", config.showTemperature) { update(config.copy(showTemperature = it)) }
                    SwitchLine("Shizuku status", config.showShizuku) { update(config.copy(showShizuku = it)) }
                    SwitchLine("Charge limit", config.showChargeLimit) { update(config.copy(showChargeLimit = it)) }
                }
            }

            if (shows(WidgetKind.LAUNCHER)) item(key = "launcher") {
                PetalSettingsSection(title = "Tool Launcher (up to 8)") {
                    ChipRow(LauncherTools, { it.label }, { it.route in config.launcherRoutes }) {
                        val next = config.launcherRoutes.toggled(it.route)
                        if (next.size <= 8) update(config.copy(launcherRoutes = next))
                    }
                }
            }

            if (shows(WidgetKind.FREEZER)) {
                item(key = "freezer_header") { Text("Apps for App Freezer", style = MaterialTheme.typography.titleMedium) }
                items(apps.size, key = { apps[it].first }) { index ->
                    val (pkg, label) = apps[index]
                    SwitchLine(label, pkg in config.freezerApps) { update(config.copy(freezerApps = config.freezerApps.toggled(pkg))) }
                }
            }

            if (widgetId == null) {
                item(key = "refresh") {
                    PetalSettingsSection(title = "Background refresh") {
                        ChipRow(listOf(0, 15, 30, 60), { if (it == 0) "Off" else "$it min" }, { it == refresh }) {
                            refresh = it
                            WidgetConfigStore.setRefreshMinutes(context, it)
                            WidgetRefresher.schedule(context)
                        }
                    }
                }
                item(key = "add") {
                    PetalSettingsSection(title = "Add to home screen") {
                        ChipRow(WidgetKind.entries, { "+ ${it.title}" }, { false }) { kind ->
                            val manager = AppWidgetManager.getInstance(context)
                            if (manager.isRequestPinAppWidgetSupported) {
                                manager.requestPinAppWidget(ComponentName(context, kind.receiver), null, null)
                            } else {
                                SpectraSounds.toastText(context, "Add from the launcher widget picker", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            }

            item(key = "reset") {
                PetalTonalButton(onClick = {
                    WidgetConfigStore.reset(context, widgetId)
                    config = WidgetConfigStore.load(context, widgetId)
                    WidgetRefresher.request(context)
                }) { Text(if (widgetId == null) "Reset to default" else "Use global settings") }
            }
        }
    }
}

/** A Compose approximation of the widget, so changes are visible immediately. */
@Composable
private fun WidgetPreviewCard(config: WidgetConfig) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val fallback = MaterialTheme.colorScheme
    val schemes by produceState(fallback to fallback, config) { value = widgetSchemes(context, config) }
    val scheme = if (systemDark) schemes.second else schemes.first
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(config.cornerRadius.dp))
            .background(scheme.surfaceContainer.copy(alpha = config.opacity))
            .padding(if (config.compact) 8.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (config.showHeader) Text("Spectra", color = scheme.onSurface, fontSize = (14 * config.textScale).sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf(
                Triple(R.drawable.widget_ic_torch, "Torch", true),
                Triple(R.drawable.widget_ic_dnd, "Flip DND", false),
                Triple(R.drawable.widget_ic_sound, "Sound", false),
            ).forEach { (icon, label, active) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    val size = if (config.compact) 40.dp else 52.dp
                    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
                        Icon(
                            painterResource(shapeDrawable(if (active) config.shape else WidgetShape.PILL)),
                            contentDescription = null,
                            modifier = Modifier.size(size),
                            tint = if (active) scheme.primary else scheme.secondaryContainer,
                        )
                        Icon(
                            painterResource(icon),
                            contentDescription = label,
                            modifier = Modifier.size(size / 2),
                            tint = if (active) scheme.onPrimary else scheme.onSecondaryContainer,
                        )
                    }
                    if (config.showLabels) Text(label, color = scheme.onSurfaceVariant, fontSize = (11 * config.textScale).sp)
                }
            }
        }
    }
}

@Composable
private fun <T> ChipRow(items: List<T>, label: (T) -> String, selected: (T) -> Boolean, onClick: (T) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { PetalFilterChip(selected = selected(it), onClick = { onClick(it) }, label = { Text(label(it)) }) }
    }
}

@Composable
private fun SwitchLine(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        PetalSwitch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun SliderLine(title: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(title)
        PetalSlider(value = value, onValueChange = onChange, valueRange = range)
    }
}
