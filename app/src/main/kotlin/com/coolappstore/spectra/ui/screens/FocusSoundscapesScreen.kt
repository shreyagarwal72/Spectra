// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.features.soundscapes.SoundscapeMode
import com.coolappstore.spectra.features.soundscapes.SoundscapesManager
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold

@Composable
fun FocusSoundscapesScreen(navController: NavController) {
    val isPlaying by SoundscapesManager.isPlaying.collectAsState()
    val currentMode by SoundscapesManager.currentMode.collectAsState()
    val volume by SoundscapesManager.volume.collectAsState()
    val timerMinutes by SoundscapesManager.timerMinutes.collectAsState()

    SpectraScaffold(
        title = "Focus Soundscapes",
        subtitle = "Offline synthesized noise & binaural beats",
        pageKey = "focus_soundscapes",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = currentMode.label,
                    subtitle = currentMode.subtitle,
                    statusText = if (isPlaying) "Playing" else "Stopped",
                    icon = Icons.Rounded.GraphicEq,
                    statusActive = isPlaying,
                    actionLabel = if (isPlaying) "Stop" else "Play",
                    onActionClick = {
                        if (isPlaying) SoundscapesManager.stop()
                        else SoundscapesManager.start(currentMode)
                    },
                )
            }

            item(key = "volume") {
                PetalSettingsSection(title = "Output Level") {
                    PetalRowGroup {
                        slider(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Soundscape Volume",
                            valueLabel = "${(volume * 100).toInt()}%",
                            value = volume,
                            onValueChange = { SoundscapesManager.setVolume(it) },
                        )
                    }
                }
            }

            item(key = "modes") {
                PetalSettingsSection(title = "Soundscape Profile") {
                    PetalRowGroup {
                        SoundscapeMode.entries.forEach { mode ->
                            radio(
                                icon = if (mode.name.contains("HZ")) Icons.Rounded.Headphones else Icons.Rounded.GraphicEq,
                                title = mode.label,
                                subtitle = mode.subtitle,
                                selected = currentMode == mode,
                                onClick = {
                                    if (isPlaying) SoundscapesManager.start(mode)
                                    else SoundscapesManager.start(mode)
                                },
                            )
                        }
                    }
                }
            }

            item(key = "timer") {
                val timers = listOf(0 to "Continuous", 15 to "15 minutes", 30 to "30 minutes", 60 to "60 minutes")
                PetalSettingsSection(title = "Sleep Timer") {
                    PetalRowGroup {
                        timers.forEach { (mins, label) ->
                            radio(
                                icon = Icons.Rounded.Timer,
                                title = label,
                                selected = timerMinutes == mins,
                                onClick = { SoundscapesManager.setTimerMinutes(mins) },
                            )
                        }
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Zero-Asset Audio Synthesis",
                    subtitle = "Generated in real time on-device with zero network or storage overhead. Use stereo headphones for binaural beats.",
                    isError = false,
                )
            }
        }
    }
}
