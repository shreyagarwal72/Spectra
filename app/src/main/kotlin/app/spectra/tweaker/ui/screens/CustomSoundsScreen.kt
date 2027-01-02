// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalSlider
import androidx.compose.material3.Slider
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.spectra.tweaker.services.SpectraForegroundService
import app.spectra.tweaker.utils.*
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.launch

@Composable
fun CustomSoundsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var accessibilityOk by remember { mutableStateOf(PermissionManager.isAccessibilityEnabled(context)) }
    LifecycleResumeEffect(Unit) {
        accessibilityOk = PermissionManager.isAccessibilityEnabled(context)
        onPauseOrDispose { EventSounds.stop() }
    }
    var pickingFor by rememberSaveable { mutableStateOf(EventSound.TAP) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            if (!EventSounds.import(context, pickingFor, uri)) {
                SpectraSounds.toastText(context, "Couldn't import: use an audio file under 5 MB", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    val inSilent by AppPreferences.get(EventSounds.PLAY_IN_SILENT, false).collectAsState(false)

    SpectraScaffold(
        title = "Custom Sounds",
        subtitle = "Lock, tap and power audio",
        pageKey = "custom_sounds",
        onBack = { navController.popBackStack() },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (!accessibilityOk) item {
                PetalInfoCard(
                    icon = Icons.Rounded.AccessibilityNew,
                    title = "Accessibility required",
                    subtitle = "Tap, lock and unlock sounds need the Accessibility Service.",
                    isError = true,
                    actionLabel = "Enable",
                    onAction = { PermissionManager.openAccessibilitySettings(context) },
                )
            }
            item {
                PetalRowGroup {
                    toggle(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        title = "Play in silent and vibrate",
                        subtitle = "Off: event sounds follow your ringer mode",
                        checked = inSilent,
                        onCheckedChange = { scope.launch { AppPreferences.set(EventSounds.PLAY_IN_SILENT, it) } },
                    )
                }
            }
            items(EventSound.entries.size) { i ->
                val event = EventSound.entries[i]
                val needsA11y = event <= EventSound.UNLOCK
                SoundSection(event, available = !needsA11y || accessibilityOk, onBrowse = {
                    pickingFor = event
                    picker.launch(arrayOf("audio/*"))
                })
            }
        }
    }
}

@Composable
private fun SoundSection(event: EventSound, available: Boolean, onBrowse: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(event.enabled, false).collectAsState(false)
    val path by AppPreferences.get(event.file, "").collectAsState("")
    val pack by AppPreferences.get(event.pack, 0).collectAsState(0)
    val saved by AppPreferences.get(event.volume, 0.8f).collectAsState(0.8f)
    var volume by remember(saved) { mutableFloatStateOf(saved) }
    val custom = path.startsWith("/")

    PetalSettingsSection(title = event.title) {
        PetalRowGroup {
            toggle(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                title = event.title,
                subtitle = event.hint,
                checked = enabled && available,
                enabled = available,
                onCheckedChange = {
                    scope.launch {
                        AppPreferences.set(event.enabled, it)
                        if (it && event >= EventSound.CHARGE) SpectraForegroundService.start(context)
                    }
                },
            )
            action(
                icon = Icons.Rounded.FolderOpen,
                title = if (custom) "Your own file" else "Built-in: ${SOUND_PACKS[pack]}",
                subtitle = "Pick an audio file, up to 5 MB",
                actionLabel = "Browse",
                onClick = onBrowse,
            )
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SOUND_PACKS.forEachIndexed { i, name ->
                    PetalFilterChip(
                        selected = !custom && pack == i,
                        onClick = {
                            scope.launch {
                                AppPreferences.set(event.pack, i)
                                AppPreferences.set(event.file, "")
                                EventSounds.play(context, event, preview = true)
                            }
                        },
                        label = { Text(name) },
                    )
                }
            }
            PetalSlider(
                value = volume,
                onValueChange = { volume = it },
                onValueChangeFinished = { scope.launch { AppPreferences.set(event.volume, volume) } },
            )
            TextButton(onClick = { scope.launch { EventSounds.play(context, event, preview = true) } }) { Text("Preview") }
        }
    }
}
