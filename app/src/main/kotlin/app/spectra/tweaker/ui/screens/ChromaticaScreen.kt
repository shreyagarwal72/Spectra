// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.utils.SpectraSounds
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.chromatica.*
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ChromaticaScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    val enabled by AppPreferences.get(AppPreferences.CHROMA_ENABLED, false).collectAsState(false)
    val restoreOnBoot by AppPreferences.get(AppPreferences.CHROMA_RESTORE_ON_BOOT, true).collectAsState(true)

    var cfg by remember { mutableStateOf(ChromaConfig()) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    var rootBackend by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { cfg = ChromaticaHelper.load(); loaded = true }
    LaunchedEffect(shizukuReady) {
        rootBackend = withContext(Dispatchers.IO) { ChromaticaHelper.isRootBackend() }
        if (!rootBackend && cfg.mode == ChromaMode.ROOT) cfg = cfg.copy(mode = ChromaMode.NON_ROOT)
    }
    val rootMode = cfg.mode == ChromaMode.ROOT

    fun toast(m: String) = SpectraSounds.toastText(context, m, Toast.LENGTH_LONG).show()

    if (showPicker) {
        SpectraColorPickerDialog(
            initialHex = "#%06X".format(cfg.seedColor and 0xFFFFFF),
            onDismiss = { showPicker = false },
            onColorSelected = { h ->
                runCatching { cfg = cfg.copy(seedColor = android.graphics.Color.parseColor(h) or (0xFF shl 24), source = ChromaSource.CUSTOM) }
                showPicker = false
            },
        )
    }

    SpectraScaffold(
        title = "Chromatica",
        subtitle = "System-wide Monet colour themes",
        pageKey = "chromatica",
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
                    title = if (enabled) cfg.style.label else "Not applied",
                    subtitle = if (rootBackend) "Root backend detected" else "Non-root (Shizuku / ADB) backend",
                    statusText = if (enabled) "Theme active" else "Idle",
                    icon = Icons.Rounded.Palette,
                    statusActive = enabled,
                )
            }
            item(key = "warn") {
                AnimatedVisibility(visible = !shizukuReady) {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Shizuku Required",
                        subtitle = "Changing system colours needs shell access. Start Shizuku (or Sui on rooted devices) and grant permission.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            item(key = "mode") {
                PetalSettingsSection(title = "Mode") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Apply method", style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = ChromaMode.entries.map { ExpressiveSegmentItem(it.id, it.label) },
                                selectedId = cfg.mode.id,
                                onItemSelected = { id ->
                                    val m = ChromaMode.fromId(id)
                                    if (m == ChromaMode.ROOT && !rootBackend) toast("Root mode needs Shizuku running as root or Sui")
                                    else cfg = cfg.copy(mode = m)
                                },
                            )
                            Text(
                                if (rootMode) "Root: full palette control with saturation, lightness and pitch black."
                                else "Non-root: seed colour, style and contrast through system settings.",
                                style = PetalText.rowSubtitle,
                            )
                        }
                    }
                }
            }

            item(key = "color") {
                PetalSettingsSection(title = "Colour source") {
                    PetalGroupContainerCard(position = PetalGroupPosition.TOP) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ExpressiveButtonGroup(
                                items = ChromaSource.entries.map { ExpressiveSegmentItem(it.id, it.label) },
                                selectedId = cfg.source.id,
                                onItemSelected = { cfg = cfg.copy(source = ChromaSource.fromId(it)) },
                            )
                            if (cfg.source == ChromaSource.CUSTOM) {
                                SwatchGrid(cfg.seedColor) { cfg = cfg.copy(seedColor = it) }
                            } else {
                                Text("Colours follow your current wallpaper.", style = PetalText.rowSubtitle)
                            }
                        }
                    }
                    PetalGroupActionRow(
                        icon = Icons.Rounded.Colorize,
                        title = "Pick custom colour",
                        subtitle = "#%06X".format(cfg.seedColor and 0xFFFFFF),
                        onClick = { showPicker = true },
                        position = PetalGroupPosition.BOTTOM,
                    )
                }
            }

            item(key = "style") {
                PetalSettingsSection(title = "Style") {
                    val styles = ChromaStyle.available()
                    styles.forEachIndexed { i, s ->
                        PetalSelectableOptionCard(
                            title = s.label,
                            subtitle = s.description,
                            selected = cfg.style == s,
                            onClick = { cfg = cfg.copy(style = s) },
                            modifier = Modifier.padding(bottom = if (i == styles.lastIndex) 0.dp else 8.dp),
                        )
                    }
                }
            }

            item(key = "tune") {
                PetalSettingsSection(title = if (rootMode) "Palette tuning" else "Palette tuning (root only)") {
                    PetalGroupSliderRow(
                        icon = Icons.Rounded.Contrast, title = "Contrast", valueLabel = "${(cfg.contrast * 100).toInt()}%",
                        value = cfg.contrast, onValueChange = { cfg = cfg.copy(contrast = it) },
                        subtitle = "Android 14+", enabled = android.os.Build.VERSION.SDK_INT >= 34,
                        position = PetalGroupPosition.TOP,
                    )
                    PetalGroupSliderRow(
                        icon = Icons.Rounded.Opacity, title = "Accent saturation", valueLabel = "${cfg.accentSaturation}%",
                        value = cfg.accentSaturation.toFloat(), valueRange = 0f..200f,
                        onValueChange = { cfg = cfg.copy(accentSaturation = it.toInt()) }, enabled = rootMode,
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalGroupSliderRow(
                        icon = Icons.Rounded.InvertColors, title = "Background saturation", valueLabel = "${cfg.backgroundSaturation}%",
                        value = cfg.backgroundSaturation.toFloat(), valueRange = 0f..200f,
                        onValueChange = { cfg = cfg.copy(backgroundSaturation = it.toInt()) }, enabled = rootMode,
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalGroupSliderRow(
                        icon = Icons.Rounded.LightMode, title = "Background lightness", valueLabel = "${cfg.backgroundLightness}",
                        value = cfg.backgroundLightness.toFloat(), valueRange = -20f..20f,
                        onValueChange = { cfg = cfg.copy(backgroundLightness = it.toInt()) }, enabled = rootMode,
                        position = PetalGroupPosition.MIDDLE,
                    )
                    PetalToggleRow(
                        title = "Pitch black", subtitle = "True black dark backgrounds for OLED (root)",
                        icon = Icons.Rounded.DarkMode, checked = cfg.pitchBlack && rootMode,
                        onCheckedChange = { if (rootMode) cfg = cfg.copy(pitchBlack = it) },
                        position = PetalGroupPosition.BOTTOM,
                    )
                }
            }

            item(key = "apply") {
                PetalSettingsSection(title = "Apply") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PetalButton(
                                enabled = shizukuReady && !busy && loaded,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        val r = withContext(Dispatchers.IO) { ChromaticaHelper.apply(context, cfg) }
                                        if (r is ChromaResult.Success) { ChromaticaHelper.save(cfg, true); toast("Theme applied") }
                                        else toast((r as ChromaResult.Failure).reason)
                                        busy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.Check, null); Spacer(Modifier.width(8.dp))
                                Text(if (busy) "Applying…" else "Apply theme")
                            }
                            PetalTonalButton(
                                enabled = shizukuReady && !busy,
                                onClick = {
                                    scope.launch {
                                        busy = true
                                        val r = withContext(Dispatchers.IO) { ChromaticaHelper.reset() }
                                        if (r is ChromaResult.Success) { AppPreferences.set(AppPreferences.CHROMA_ENABLED, false); toast("Reset to wallpaper colours") }
                                        else toast((r as ChromaResult.Failure).reason)
                                        busy = false
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Rounded.RestartAlt, null); Spacer(Modifier.width(8.dp)); Text("Reset to default")
                            }
                        }
                    }
                }
            }

            item(key = "options") {
                PetalSettingsSection(title = "Options") {
                    PetalToggleRow(
                        title = "Apply automatically on boot",
                        subtitle = "Re-apply your theme after every restart, once Shizuku is available",
                        icon = Icons.Rounded.Sync, checked = restoreOnBoot,
                        onCheckedChange = { v -> scope.launch { AppPreferences.set(AppPreferences.CHROMA_RESTORE_ON_BOOT, v) } },
                    )
                }
            }

            item(key = "note") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Good to know",
                    subtitle = "Based on the theming approach of ColorBlendr (GPL-3.0) by Mahmud0808. Non-root mode needs Shizuku via " +
                        "Wireless debugging after each reboot; boot restore waits for it. Root mode needs Shizuku running as root or Sui.",
                )
            }
        }
    }
}

@Composable
private fun SwatchGrid(selected: Int, onPick: (Int) -> Unit) {
    val rows = CHROMA_PRESETS.chunked(6)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { (_, c) ->
                    Box(
                        Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(Color(c))
                            .clickable { onPick(c) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if ((selected and 0xFFFFFF) == (c and 0xFFFFFF)) Icon(Icons.Rounded.Check, null, tint = Color.White)
                    }
                }
            }
        }
    }
}
