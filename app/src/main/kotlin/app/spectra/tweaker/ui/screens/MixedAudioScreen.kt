// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import app.spectra.tweaker.ui.m3e.PetalLinearProgress
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.mixedaudio.AudioFocusMode
import app.spectra.tweaker.features.mixedaudio.MixedAudioAppState
import app.spectra.tweaker.features.mixedaudio.MixedAudioHelper
import app.spectra.tweaker.features.soundmaster.SoundMasterService
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.HeaderActionIcon
import app.spectra.tweaker.ui.m3e.PetalBadgeVariant
import app.spectra.tweaker.ui.m3e.PetalConnectedButtonGroup
import app.spectra.tweaker.ui.m3e.PetalConnectedButtonItem
import app.spectra.tweaker.ui.m3e.PetalGroupIconBadge
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupTextFieldRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.PetalSwitch
import app.spectra.tweaker.ui.m3e.PetalText
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MixedAudioScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    var loading by remember { mutableStateOf(true) }
    var states by remember { mutableStateOf<List<MixedAudioAppState>>(emptyList()) }
    var query by remember { mutableStateOf("") }

    fun reload() {
        scope.launch {
            loading = true
            states = withContext(Dispatchers.IO) { MixedAudioHelper.loadAppStates(context) }
            loading = false
        }
    }

    LaunchedEffect(shizukuReady) {
        if (shizukuReady) reload() else loading = false
    }

    val filtered = remember(states, query) {
        if (query.isBlank()) states
        else states.filter {
            it.appName.contains(query, ignoreCase = true) ||
                it.packageName.contains(query, ignoreCase = true)
        }
    }

    SpectraScaffold(
        title = "Mixed Audio",
        subtitle = "Simultaneous media & per-app mute",
        pageKey = "mixed_audio",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(SpectraIcons.Restore, "Restore All", onClick = {
                if (!shizukuReady) return@HeaderActionIcon
                scope.launch {
                    withContext(Dispatchers.IO) { MixedAudioHelper.restoreAll(states) }
                    SpectraSounds.toastText(context, "Restored all audio appops", Toast.LENGTH_SHORT).show()
                    reload()
                }
            })
        },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Multi-Stream Audio",
                    subtitle = "Set TAKE_AUDIO_FOCUS to Ignore so apps play together, or mute PLAY_AUDIO",
                    statusText = if (shizukuReady) "Shizuku Ready" else "Shizuku Needed",
                    icon = SpectraIcons.LibraryMusic,
                    statusActive = shizukuReady,
                )
            }

            if (!shizukuReady) {
                item(key = "warn") {
                    PetalInfoCard(
                        icon = SpectraIcons.Warning,
                        title = "Shizuku Required",
                        subtitle = "Grant Shizuku permission to modify app audio focus and mute appops.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { ShizukuManager.requestPermission() },
                    )
                }
            }

            if (SoundMasterService.running) {
                item(key = "sm_warn") {
                    PetalInfoCard(
                        icon = SpectraIcons.AutoMirrored.VolumeOff,
                        title = "SoundMaster Active",
                        subtitle = "Do not unmute apps currently captured by SoundMaster.",
                        isError = false,
                    )
                }
            }

            item(key = "search") {
                PetalGroupTextFieldRow(
                    icon = SpectraIcons.Search,
                    label = "Filter apps",
                    value = query,
                    onValueChange = { query = it },
                )
            }

            if (loading) {
                item(key = "loading") { PetalLinearProgress(modifier = Modifier.fillMaxWidth()) }
            }

            itemsIndexed(filtered, key = { _, it -> it.packageName }) { index, item ->
                val variants = listOf(
                    PetalBadgeVariant.PRIMARY,
                    PetalBadgeVariant.SECONDARY,
                    PetalBadgeVariant.TERTIARY,
                    PetalBadgeVariant.SURFACE_TONAL,
                )
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PetalGroupIconBadge(
                                icon = if (item.isMuted) SpectraIcons.AutoMirrored.VolumeOff else SpectraIcons.GraphicEq,
                                variant = variants[index % variants.size],
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(item.appName, style = PetalText.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    item.packageName,
                                    style = PetalText.rowSubtitle.copy(fontFamily = FontFamily.Monospace),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            PetalSwitch(
                                checked = item.isMuted,
                                enabled = shizukuReady,
                                onCheckedChange = { mute ->
                                    scope.launch {
                                        withContext(Dispatchers.IO) { MixedAudioHelper.setMuted(item.packageName, mute) }
                                        states = states.map {
                                            if (it.packageName == item.packageName) it.copy(isMuted = mute) else it
                                        }
                                    }
                                },
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (item.isMuted) "Muted" else "Audio focus",
                                style = PetalText.rowSubtitle,
                            )
                            val modes = AudioFocusMode.entries
                            PetalConnectedButtonGroup(
                                items = modes.map { PetalConnectedButtonItem(it.label) },
                                selectedIndex = modes.indexOf(item.focusMode),
                                onSelect = { i ->
                                    if (!shizukuReady) return@PetalConnectedButtonGroup
                                    val mode = modes[i]
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            MixedAudioHelper.setFocusMode(item.packageName, mode)
                                        }
                                        states = states.map {
                                            if (it.packageName == item.packageName) it.copy(focusMode = mode) else it
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
