// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import android.view.inputmethod.InputMethodManager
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
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.appprofiles.AppProfile
import app.spectra.tweaker.features.appprofiles.AppProfileCodec
import app.spectra.tweaker.features.appprofiles.ProfileOs
import app.spectra.tweaker.features.appprofiles.OsTweakCatalog
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalBottomSheet
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRow
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.petalGroupPositionFor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class LaunchableApp(val pkg: String, val label: String)

@Composable
fun AppProfilesScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val json by AppPreferences.get(AppPreferences.APP_PROFILES_JSON, "").collectAsState("")
    val profiles = remember(json) { AppProfileCodec.decode(json) }
    var showEditor by remember { mutableStateOf(false) }

    fun save(list: List<AppProfile>) {
        scope.launch { AppPreferences.set(AppPreferences.APP_PROFILES_JSON, AppProfileCodec.encode(list)) }
    }

    fun summary(p: AppProfile): String = buildList {
        if (p.refreshRate > 0) add("${p.refreshRate} Hz")
        if (p.mediaVolume >= 0) add("vol ${p.mediaVolume}%")
        if (p.brightness > 0) add("brightness ${p.brightness}%")
        when (p.ringer) {
            AudioManager.RINGER_MODE_NORMAL -> add("ringer on")
            AudioManager.RINGER_MODE_VIBRATE -> add("vibrate")
            AudioManager.RINGER_MODE_SILENT -> add("silent")
        }
        when (p.dnd) { 1 -> add("DND on"); 0 -> add("DND off") }
        if (p.ime.isNotBlank()) add("custom keyboard")
        when (p.grayscale) { 1 -> add("grayscale"); 0 -> add("full colour") }
        when (p.extraDim) { 1 -> add("extra dim"); 0 -> add("dim off") }
        when (p.rotation) {
            AppProfile.ROTATION_AUTO -> add("auto-rotate")
            0 -> add("portrait lock")
            1 -> add("landscape lock")
        }
        if (p.fontScale > 0) add("font ${p.fontScale}%")
        if (p.animSpeed >= 0) add(if (p.animSpeed == 0) "no animations" else "animations ${p.animSpeed}%")
        p.tweaks.keys.forEach { id -> OsTweakCatalog.byId(id)?.let { add(it.title.lowercase()) } }
    }.joinToString(" · ")

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)!!.use {
                        it.write(AppProfileCodec.encode(profiles).toByteArray())
                    }
                }.isSuccess
            }
            Toast.makeText(context, if (ok) "Profiles exported" else "Export failed", Toast.LENGTH_SHORT).show()
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)!!.bufferedReader().use { it.readText() }
                }.map { AppProfileCodec.decode(it) }.getOrDefault(emptyList())
            }
            if (imported.isNotEmpty()) {
                // Imported profiles arrive switched off so they can be reviewed first.
                val names = imported.map { it.packageName }.toSet()
                save(profiles.filterNot { it.packageName in names } + imported.map { it.copy(enabled = false) })
            }
            Toast.makeText(context, "Imported ${imported.size} profiles", Toast.LENGTH_SHORT).show()
        }
    }

    SpectraScaffold(
        title = "App Profiles",
        subtitle = "Per-app settings that revert when you leave",
        pageKey = "app_profiles",
        onBack = null,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                val active = profiles.count { it.enabled }
                PetalStatusHeroCard(
                    title = if (profiles.isEmpty()) "No profiles yet" else "$active of ${profiles.size} profiles active",
                    subtitle = "Pick an app and choose what changes while it is open",
                    statusText = if (active > 0) "Watching" else "Idle",
                    icon = Icons.Rounded.Tune,
                    statusActive = active > 0,
                )
            }
            item(key = "add") {
                PetalButton(onClick = { showEditor = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Add, null)
                    Spacer(Modifier.width(8.dp))
                    Text("New profile")
                }
            }
            item(key = "transfer") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PetalButton(onClick = { importer.launch(arrayOf("application/json")) }, modifier = Modifier.weight(1f)) {
                        Text("Import")
                    }
                    PetalButton(
                        enabled = profiles.isNotEmpty(),
                        onClick = { exporter.launch("spectra-profiles.json") },
                        modifier = Modifier.weight(1f),
                    ) { Text("Export") }
                }
            }
            if (profiles.isNotEmpty()) {
                item(key = "list_header") { PetalSettingsSection(title = "Your profiles") {} }
                itemsIndexed(profiles, key = { _, p -> p.packageName }) { index, p ->
                    PetalGroupRow(
                        icon = Icons.Rounded.Apps,
                        title = p.label,
                        subtitle = summary(p),
                        position = petalGroupPositionFor(index, profiles.size),
                        onClick = {
                            save(profiles.map { if (it.packageName == p.packageName) it.copy(enabled = !it.enabled) else it })
                        },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PetalSwitch(
                                    checked = p.enabled,
                                    onCheckedChange = { on ->
                                        save(profiles.map { if (it.packageName == p.packageName) it.copy(enabled = on) else it })
                                    },
                                )
                                IconButton(onClick = { save(profiles.filterNot { it.packageName == p.packageName }) }) {
                                    Icon(Icons.Rounded.Delete, "Delete profile", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        },
                    )
                }
            }
            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Requirements",
                    subtitle = "Needs the Spectra accessibility service to see which app is open. Refresh rate, keyboard, " +
                        "grayscale, extra dim, rotation, font size and animation speed need Shizuku (support varies by " +
                        "device), brightness needs “Modify system settings”, and Do Not Disturb needs notification-policy access.",
                    isError = false,
                )
            }
        }
    }

    if (showEditor) {
        val existing = profiles.map { it.packageName }.toSet()
        ProfileEditorSheet(
            takenPackages = existing,
            onDismiss = { showEditor = false },
            onSave = { p ->
                save(profiles.filterNot { it.packageName == p.packageName } + p)
                showEditor = false
            },
        )
    }
}

@Composable
private fun ProfileEditorSheet(
    takenPackages: Set<String>,
    onDismiss: () -> Unit,
    onSave: (AppProfile) -> Unit,
) {
    val context = LocalContext.current
    var apps by remember { mutableStateOf<List<LaunchableApp>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<LaunchableApp?>(null) }
    var hz by remember { mutableStateOf("-1") }
    var ringer by remember { mutableStateOf("-1") }
    var dnd by remember { mutableStateOf("-1") }
    var volume by remember { mutableStateOf("") }
    var brightness by remember { mutableStateOf("") }
    var gray by remember { mutableStateOf("-1") }
    var dim by remember { mutableStateOf("-1") }
    var rot by remember { mutableStateOf("-1") }
    var fontPct by remember { mutableStateOf("-1") }
    var animPct by remember { mutableStateOf("-1") }
    var ime by remember { mutableStateOf("") }
    var tweaks by remember { mutableStateOf(emptyMap<String, String>()) }
    val os = remember { ProfileOs.detect(android.os.Build.MANUFACTURER) }
    val imes = remember {
        runCatching {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.enabledInputMethodList.map { it.id to it.loadLabel(context.packageManager).toString() }
        }.getOrDefault(emptyList())
    }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .map { LaunchableApp(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
                .distinctBy { it.pkg }
                .sortedBy { it.label.lowercase() }
        }
    }

    PetalBottomSheet(onDismissRequest = onDismiss, title = if (selected == null) "Choose an app" else selected!!.label) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (selected == null) {
                PetalGroupTextFieldRow(
                    icon = Icons.Rounded.Search,
                    label = "Search apps",
                    value = query,
                    onValueChange = { query = it },
                    position = PetalGroupPosition.SINGLE,
                )
                val shown = apps.filter {
                    it.pkg !in takenPackages && (query.isBlank() || it.label.contains(query, ignoreCase = true))
                }.take(60)
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    shown.forEachIndexed { i, app ->
                        PetalGroupRow(
                            icon = Icons.Rounded.Apps,
                            title = app.label,
                            subtitle = app.pkg,
                            position = petalGroupPositionFor(i, shown.size),
                            onClick = { selected = app },
                        )
                    }
                }
            } else {
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Refresh rate (Shizuku)", style = PetalText.rowTitle)
                        ExpressiveButtonGroup(
                            items = listOf(
                                ExpressiveSegmentItem("-1", "Keep"),
                                ExpressiveSegmentItem("60", "60"),
                                ExpressiveSegmentItem("90", "90"),
                                ExpressiveSegmentItem("120", "120"),
                            ),
                            selectedId = hz,
                            onItemSelected = { hz = it },
                        )
                        Text("Ringer", style = PetalText.rowTitle)
                        ExpressiveButtonGroup(
                            items = listOf(
                                ExpressiveSegmentItem("-1", "Keep"),
                                ExpressiveSegmentItem("${AudioManager.RINGER_MODE_NORMAL}", "Sound"),
                                ExpressiveSegmentItem("${AudioManager.RINGER_MODE_VIBRATE}", "Vibrate"),
                                ExpressiveSegmentItem("${AudioManager.RINGER_MODE_SILENT}", "Silent"),
                            ),
                            selectedId = ringer,
                            onItemSelected = { ringer = it },
                        )
                        Text("Do Not Disturb", style = PetalText.rowTitle)
                        ExpressiveButtonGroup(
                            items = listOf(
                                ExpressiveSegmentItem("-1", "Keep"),
                                ExpressiveSegmentItem("1", "On"),
                                ExpressiveSegmentItem("0", "Off"),
                            ),
                            selectedId = dnd,
                            onItemSelected = { dnd = it },
                        )
                        Text("Grayscale (Shizuku)", style = PetalText.rowTitle)
                        ExpressiveButtonGroup(
                            items = listOf(
                                ExpressiveSegmentItem("-1", "Keep"),
                                ExpressiveSegmentItem("1", "On"),
                                ExpressiveSegmentItem("0", "Off"),
                            ),
                            selectedId = gray,
                            onItemSelected = { gray = it },
                        )
                        Text("Extra dim (Shizuku)", style = PetalText.rowTitle)
                        ExpressiveButtonGroup(
                            items = listOf(
                                ExpressiveSegmentItem("-1", "Keep"),
                                ExpressiveSegmentItem("1", "On"),
                                ExpressiveSegmentItem("0", "Off"),
                            ),
                            selectedId = dim,
                            onItemSelected = { dim = it },
                        )
                        Text("Rotation (Shizuku)", style = PetalText.rowTitle)
                        ExpressiveButtonGroup(
                            items = listOf(
                                ExpressiveSegmentItem("-1", "Keep"),
                                ExpressiveSegmentItem("${AppProfile.ROTATION_AUTO}", "Auto"),
                                ExpressiveSegmentItem("0", "Portrait"),
                                ExpressiveSegmentItem("1", "Landscape"),
                            ),
                            selectedId = rot,
                            onItemSelected = { rot = it },
                        )
                        Text("Font size (Shizuku)", style = PetalText.rowTitle)
                        ExpressiveButtonGroup(
                            items = listOf(
                                ExpressiveSegmentItem("-1", "Keep"),
                                ExpressiveSegmentItem("85", "85%"),
                                ExpressiveSegmentItem("100", "100%"),
                                ExpressiveSegmentItem("130", "130%"),
                                ExpressiveSegmentItem("150", "150%"),
                            ),
                            selectedId = fontPct,
                            onItemSelected = { fontPct = it },
                        )
                        Text("Animation speed (Shizuku)", style = PetalText.rowTitle)
                        ExpressiveButtonGroup(
                            items = listOf(
                                ExpressiveSegmentItem("-1", "Keep"),
                                ExpressiveSegmentItem("0", "Off"),
                                ExpressiveSegmentItem("50", "0.5x"),
                                ExpressiveSegmentItem("100", "1x"),
                            ),
                            selectedId = animPct,
                            onItemSelected = { animPct = it },
                        )
                    }
                }
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("${os.label} options (Shizuku, experimental)", style = PetalText.rowTitle)
                        OsTweakCatalog.forOs(os).forEach { tweak ->
                            Text(tweak.title, style = PetalText.rowTitle)
                            ExpressiveButtonGroup(
                                items = listOf(ExpressiveSegmentItem("", "Keep")) +
                                    tweak.options.map { ExpressiveSegmentItem(it.first, it.second) },
                                selectedId = tweaks[tweak.id].orEmpty(),
                                onItemSelected = { v ->
                                    tweaks = if (v.isEmpty()) tweaks - tweak.id else tweaks + (tweak.id to v)
                                },
                            )
                        }
                    }
                }
                PetalSettingsSection(title = "Levels (leave blank to keep)") {
                    PetalGroupTextFieldRow(
                        icon = Icons.Rounded.Tune,
                        label = "Media volume %, 0-100",
                        value = volume,
                        onValueChange = { volume = it.filter(Char::isDigit).take(3) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        position = PetalGroupPosition.TOP,
                    )
                    PetalGroupTextFieldRow(
                        icon = Icons.Rounded.Tune,
                        label = "Brightness %, 1-100",
                        value = brightness,
                        onValueChange = { brightness = it.filter(Char::isDigit).take(3) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        position = PetalGroupPosition.BOTTOM,
                    )
                }
                if (imes.isNotEmpty()) {
                    PetalSettingsSection(title = "Keyboard (Shizuku)") {
                        PetalRowGroup {
                            radio(
                                icon = Icons.Rounded.Keyboard,
                                title = "Keep current keyboard",
                                selected = ime.isBlank(),
                                onClick = { ime = "" },
                            )
                            imes.forEach { (id, name) ->
                                radio(
                                    icon = Icons.Rounded.Keyboard,
                                    title = name,
                                    subtitle = id,
                                    selected = ime == id,
                                    onClick = { ime = id },
                                )
                            }
                        }
                    }
                }
                val profile = AppProfile(
                    packageName = selected!!.pkg,
                    label = selected!!.label,
                    refreshRate = hz.toInt(),
                    mediaVolume = volume.toIntOrNull()?.coerceIn(0, 100) ?: AppProfile.UNCHANGED,
                    brightness = brightness.toIntOrNull()?.coerceIn(1, 100) ?: AppProfile.UNCHANGED,
                    ringer = ringer.toInt(),
                    dnd = dnd.toInt(),
                    ime = ime,
                    grayscale = gray.toInt(),
                    extraDim = dim.toInt(),
                    rotation = rot.toInt(),
                    fontScale = fontPct.toInt(),
                    animSpeed = animPct.toInt(),
                    tweaks = tweaks,
                )
                PetalButton(
                    enabled = profile.hasEffect,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onSave(profile) },
                ) { Text("Save profile") }
                Spacer(Modifier.padding(bottom = 16.dp))
            }
        }
    }
}
