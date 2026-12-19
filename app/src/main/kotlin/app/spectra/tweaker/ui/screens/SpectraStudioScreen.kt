// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SignalCellularAlt
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.navigation.NavController
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.features.studio.OsHub
import app.spectra.tweaker.features.studio.OsTweakCatalog
import app.spectra.tweaker.features.studio.DeviceOs
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import app.spectra.tweaker.ui.navigation.Screen
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Existing Spectra screens listed under each studio, as label to screen. */
private val studioLinks: List<Pair<String, List<Pair<String, Screen>>>> = listOf(
    "Flagship & Blur Studio" to listOf(
        "Flagship Unlocks" to Screen.FlagshipUnlocks,
        "OS Blur & Glass" to Screen.OsBlur,
        "Display Scaling (DPI)" to Screen.DisplayScaling,
        "GPU Renderer" to Screen.GpuRenderer,
    ),
    "Lock Screen Studio" to listOf("Screensaver" to Screen.Screensaver, "Charging animation" to Screen.ChargingAnimation),
    "Home Screen Studio" to listOf("Widgets" to Screen.Widgets),
    "Quick Panel Studio" to listOf("Quick Settings tiles" to Screen.CustomQSTiles),
    "Notification Studio" to listOf("Notification Hub" to Screen.NotificationHub),
    "Status Bar Studio" to emptyList(),
    "Volume Studio" to listOf(
        "Volume panel styles" to Screen.VolumeStyles,
        "Equalizer" to Screen.Equalizer,
        "Volume booster" to Screen.VolumeBooster,
        "Custom sounds" to Screen.CustomSounds,
        "Haptics" to Screen.Haptics,
    ),
    "Gesture Studio" to listOf("Back tap" to Screen.DoubleTapBack),
    "Theme Studio" to listOf("Theme patcher" to Screen.ThemePatcher),
    "Automation Studio" to listOf("Spectra Flows" to Screen.Flows),
    "Multitasking Studio" to listOf("Universal PiP" to Screen.UniversalPip),
    "Performance Studio" to listOf("GPU renderer" to Screen.GpuRenderer),
)

/** OS-aware customization hub: studios with device-wide options and related Spectra tools. */
@Composable
fun SpectraStudioScreen(navController: NavController) {
    SpectraScaffold(
        title = "Spectra Studio",
        subtitle = "Customization for your phone's OS",
        pageKey = "app_profiles",
        onBack = null,
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
        ) {
            item(key = "studios") { StudioList(navController) }
        }
    }
}

@Composable
private fun StudioList(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val os = remember { DeviceOs.detect(android.os.Build.MANUFACTURER) }
    val tweaks = remember { OsTweakCatalog.forOs(os) }
    var ready by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptyMap<String, String>()) }
    var busy by remember { mutableStateOf(false) }
    var revision by remember { mutableStateOf(0) }
    var open by remember { mutableStateOf("") }

    LaunchedEffect(revision, open) {
        ready = withContext(Dispatchers.IO) { ShizukuManager.isReady() }
        // Read only the open studio, so opening the screen does not start dozens of shell calls.
        if (ready) selected = tweaks.filter { OsHub.studioOf(it) == open }.associate { it.id to OsHub.current(it) }
    }

    fun change(action: suspend () -> Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            if (!action()) Toast.makeText(context, "Could not change the setting", Toast.LENGTH_SHORT).show()
            revision++
            busy = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        PetalInfoCard(
            icon = SpectraIcons.Info,
            title = if (os == DeviceOs.ANY) "Android" else os.label,
            subtitle = if (ready) {
                "Changes apply to the whole phone. Options are experimental and some may need a restart."
            } else {
                "Studio tools open below. Start Shizuku to use the OS options."
            },
            isError = !ready,
        )
        if (ready) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Quick animation scale", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("0" to "0x", "0.5" to "0.5x", "1.0" to "1x", "1.5" to "1.5x").forEach { (scale, label) ->
                        app.spectra.tweaker.ui.m3e.PetalFilterChip(
                            selected = false,
                            onClick = {
                                change {
                                    withContext(Dispatchers.IO) {
                                        app.spectra.tweaker.shizuku.ShizukuProcessHelper.runCommand("settings put global window_animation_scale $scale") &&
                                            app.spectra.tweaker.shizuku.ShizukuProcessHelper.runCommand("settings put global transition_animation_scale $scale") &&
                                            app.spectra.tweaker.shizuku.ShizukuProcessHelper.runCommand("settings put global animator_duration_scale $scale")
                                    }
                                }
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }
        }
        val byStudio = tweaks.groupBy { OsHub.studioOf(it) }
        // Studios with nothing to offer on this OS are left out.
        val studios = studioLinks.filter { (name, links) -> links.isNotEmpty() || name in byStudio }
        studios.forEach { (studio, links) ->
            val options = byStudio[studio].orEmpty()
            val expanded = open == studio
            val studioIcon = when {
                studio.contains("Flagship", true) || studio.contains("Blur", true) -> androidx.compose.material.icons.Icons.Rounded.Palette
                studio.contains("Lock", true) -> androidx.compose.material.icons.Icons.Rounded.Lock
                studio.contains("Home", true) -> androidx.compose.material.icons.Icons.Rounded.Home
                studio.contains("Quick", true) -> androidx.compose.material.icons.Icons.Rounded.Dashboard
                studio.contains("Notification", true) -> androidx.compose.material.icons.Icons.Rounded.Notifications
                studio.contains("Status", true) -> androidx.compose.material.icons.Icons.Rounded.SignalCellularAlt
                studio.contains("Display", true) -> androidx.compose.material.icons.Icons.Rounded.DisplaySettings
                studio.contains("Theme", true) || studio.contains("Color", true) -> androidx.compose.material.icons.Icons.Rounded.Palette
                else -> SpectraIcons.Tune
            }
            val toolWord = if (links.size == 1) "tool" else "tools"
            val optWord = if (options.size == 1) "option" else "options"
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                PetalGroupRow(
                    icon = studioIcon,
                    title = studio,
                    subtitle = "${links.size} $toolWord, ${options.size} $optWord",
                    position = PetalGroupPosition.SINGLE,
                    onClick = { open = if (expanded) "" else studio },
                    trailing = { Icon(if (expanded) SpectraIcons.ExpandLess else SpectraIcons.ExpandMore, null) },
                )
                if (expanded) {
                    links.forEachIndexed { i, (label, screen) ->
                        PetalGroupRow(
                            icon = SpectraIcons.OpenInNew,
                            title = label,
                            position = petalGroupPositionFor(i, links.size),
                            onClick = { navController.navigate(screen.route) },
                        )
                    }
                    if (options.isNotEmpty() && ready) {
                        PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                options.forEach { tweak ->
                                    Text("${tweak.title} (Shizuku)", style = PetalText.rowTitle)
                                    ExpressiveButtonGroup(
                                        items = tweak.options.map { ExpressiveSegmentItem(it.first, it.second) },
                                        selectedId = selected[tweak.id].orEmpty(),
                                        onItemSelected = { value -> change { OsHub.apply(tweak, value) } },
                                    )
                                }
                                PetalButton(
                                    enabled = !busy,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { change { OsHub.reset(options) } },
                                ) { Text("Restore this studio") }
                            }
                        }
                    }
                }
            }
        }
        if (ready) {
            PetalButton(
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                onClick = { change { OsHub.reset(OsTweakCatalog.all) } },
            ) { Text("Restore everything") }
        } else {
            PetalButton(onClick = { revision++ }, modifier = Modifier.fillMaxWidth()) { Text("Check Shizuku again") }
        }
    }
}
