// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.musicleveler.MusicLevelerOverlayService
import app.spectra.tweaker.ui.m3e.PetalFilterChip
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupIconBadge
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraColorPickerRow
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.launch

@Composable
fun MusicLevelerScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.MUSIC_LEVELER_ENABLED, false).collectAsState(false)
    val colorHex by AppPreferences.get(AppPreferences.MUSIC_LEVELER_COLOR, "#8BCAFF").collectAsState("#8BCAFF")
    val position by AppPreferences.get(AppPreferences.MUSIC_LEVELER_POSITION, "Bottom").collectAsState("Bottom")
    val autoHide by AppPreferences.get(AppPreferences.MUSIC_LEVELER_AUTO_HIDE, true).collectAsState(true)
    val savedH by AppPreferences.get(AppPreferences.MUSIC_LEVELER_HEIGHT, 56f).collectAsState(56f)
    val savedOp by AppPreferences.get(AppPreferences.MUSIC_LEVELER_OPACITY, 1f).collectAsState(1f)
    var barHeight by remember { mutableFloatStateOf(56f) }
    var opacity by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(savedH) { barHeight = savedH }
    LaunchedEffect(savedOp) { opacity = savedOp }

    var hasOverlay by remember { mutableStateOf(PermissionManager.hasOverlayPermission(context)) }
    var hasAudio by remember { mutableStateOf(PermissionManager.hasRecordAudio(context)) }
    val audioLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { hasAudio = it }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlay = PermissionManager.hasOverlayPermission(context)
                hasAudio = PermissionManager.hasRecordAudio(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    SpectraScaffold(
        title = "Music Leveler",
        subtitle = "32-bar audio overlay",
        pageKey = "music_leveler",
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
                    title = "Music Leveler",
                    subtitle = if (enabled) "Active — auto-hides when silent" else "Animated 32-bar equalizer overlay",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = SpectraIcons.MusicNote,
                    statusActive = enabled,
                )
            }

            if (!hasOverlay) {
                item(key = "overlay_perm") {
                    PetalInfoCard(
                        icon = SpectraIcons.Layers,
                        title = "Overlay Permission Required",
                        subtitle = "Display Over Other Apps must be granted first.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { PermissionManager.openOverlaySettings(context) },
                    )
                }
            }

            if (!hasAudio) {
                item(key = "audio_perm") {
                    PetalInfoCard(
                        icon = SpectraIcons.MusicNote,
                        title = "Microphone Permission Required",
                        subtitle = "Android requires Record Audio permission to read live Visualizer waveforms.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { audioLauncher.launch(android.Manifest.permission.RECORD_AUDIO) },
                    )
                }
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Overlay Controls") {
                    PetalRowGroup {
                        toggle(
                            icon = SpectraIcons.BarChart,
                            title = "Show Music Leveler",
                            subtitle = "Animated 32-bar equalizer overlay",
                            checked = enabled,
                            onCheckedChange = {
                                if (!hasOverlay) {
                                    PermissionManager.openOverlaySettings(context)
                                } else {
                                    scope.launch { AppPreferences.set(AppPreferences.MUSIC_LEVELER_ENABLED, it) }
                                    if (it) MusicLevelerOverlayService.start(context) else MusicLevelerOverlayService.stop(context)
                                }
                            },
                        )
                        toggle(
                            icon = SpectraIcons.VisibilityOff,
                            title = "Auto-Hide When Silent",
                            subtitle = "Hides when no audio is playing",
                            checked = autoHide,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.MUSIC_LEVELER_AUTO_HIDE, it) }
                                if (enabled) {
                                    MusicLevelerOverlayService.stop(context)
                                    MusicLevelerOverlayService.start(context)
                                }
                            },
                        )
                        row { pos, variant ->
                            val (bg, fg) = variant.colors()
                            PetalGroupContainerCard(position = pos) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    PetalGroupIconBadge(icon = SpectraIcons.Layers, container = bg, tint = fg)
                                    Column(Modifier.weight(1f)) {
                                        Text("Position", style = PetalText.rowTitle)
                                        Text("Edge of screen", style = PetalText.rowSubtitle)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf("Top", "Bottom").forEach { edge ->
                                            PetalFilterChip(
                                                selected = position == edge,
                                                onClick = {
                                                    scope.launch { AppPreferences.set(AppPreferences.MUSIC_LEVELER_POSITION, edge) }
                                                    if (enabled) {
                                                        MusicLevelerOverlayService.stop(context)
                                                        MusicLevelerOverlayService.start(context)
                                                    }
                                                },
                                                label = { Text(edge, style = PetalText.chip) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "size") {
                PetalSettingsSection(title = "Size & Opacity") {
                    PetalRowGroup {
                        slider(
                            icon = SpectraIcons.Height,
                            title = "Bar Height",
                            valueLabel = "${barHeight.toInt()}dp",
                            value = barHeight,
                            onValueChange = { barHeight = it },
                            onValueChangeFinished = {
                                scope.launch { AppPreferences.set(AppPreferences.MUSIC_LEVELER_HEIGHT, barHeight) }
                                if (enabled) {
                                    MusicLevelerOverlayService.stop(context)
                                    MusicLevelerOverlayService.start(context)
                                }
                            },
                            valueRange = 24f..120f,
                        )
                        slider(
                            icon = SpectraIcons.Opacity,
                            title = "Opacity",
                            valueLabel = "${(opacity * 100).toInt()}%",
                            value = opacity,
                            onValueChange = { opacity = it },
                            onValueChangeFinished = {
                                scope.launch { AppPreferences.set(AppPreferences.MUSIC_LEVELER_OPACITY, opacity) }
                                if (enabled) {
                                    MusicLevelerOverlayService.stop(context)
                                    MusicLevelerOverlayService.start(context)
                                }
                            },
                            valueRange = 0.1f..1f,
                        )
                    }
                }
            }

            item(key = "color") {
                PetalSettingsSection(title = "Bar Color") {
                    PetalRowGroup {
                        row { pos, _ ->
                            PetalGroupContainerCard(position = pos) {
                                SpectraColorPickerRow("Bar Color", colorHex) { hex ->
                                    scope.launch { AppPreferences.set(AppPreferences.MUSIC_LEVELER_COLOR, hex) }
                                    if (enabled) {
                                        MusicLevelerOverlayService.stop(context)
                                        MusicLevelerOverlayService.start(context)
                                    }
                                }
                            }
                        }
                        action(
                            icon = SpectraIcons.Refresh,
                            title = "Apply Changes",
                            subtitle = "Restart overlay with updated settings",
                            actionLabel = "Apply",
                            enabled = enabled,
                            onClick = {
                                if (enabled) {
                                    MusicLevelerOverlayService.stop(context)
                                    MusicLevelerOverlayService.start(context)
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}
