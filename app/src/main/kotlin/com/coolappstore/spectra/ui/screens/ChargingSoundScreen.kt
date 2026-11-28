// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import kotlinx.coroutines.launch

@Composable
fun ChargingSoundScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.CHARGING_SOUND_ENABLED, false).collectAsState(false)
    val soundUri by AppPreferences.get(AppPreferences.CHARGING_SOUND_URI, "").collectAsState("")

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.toString()?.let { scope.launch { AppPreferences.set(AppPreferences.CHARGING_SOUND_URI, it) } }
    }

    SpectraScaffold(
        title = "Charging Sound",
        subtitle = "Custom plug-in audio",
        pageKey = "charging_sound",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Custom Charging Sound",
                    subtitle = "Play a custom audio file whenever your phone is plugged in",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = Icons.Rounded.BatteryChargingFull,
                    statusActive = enabled,
                )
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Charging Sound") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "Enable Charging Sound",
                            subtitle = "Play sound when charger is connected",
                            checked = enabled,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.CHARGING_SOUND_ENABLED, it) } },
                        )
                        action(
                            icon = Icons.Rounded.FolderOpen,
                            title = "Sound File",
                            subtitle = if (soundUri.isEmpty()) "No file selected — tap Browse to pick audio" else Uri.parse(soundUri).lastPathSegment ?: "File selected",
                            actionLabel = "Browse",
                            onClick = { audioPicker.launch("audio/*") },
                        )
                        action(
                            icon = Icons.Rounded.PlayArrow,
                            title = "Preview Charging Sound",
                            subtitle = "Test selected audio at notification volume",
                            actionLabel = "Play",
                            enabled = soundUri.isNotEmpty(),
                            onClick = {
                                scope.launch {
                                    val uri = if (soundUri.isNotEmpty()) Uri.parse(soundUri) else return@launch
                                    try {
                                        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                                        val vol = am.getStreamVolume(AudioManager.STREAM_NOTIFICATION).toFloat() /
                                            am.getStreamMaxVolume(AudioManager.STREAM_NOTIFICATION)
                                        MediaPlayer().apply {
                                            setAudioAttributes(
                                                AudioAttributes.Builder()
                                                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                                                    .build(),
                                            )
                                            setDataSource(context, uri)
                                            setVolume(vol, vol)
                                            prepare()
                                            setOnCompletionListener { release() }
                                            start()
                                        }
                                    } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("ChargingSoundScreen", "Handled Exception", e) }
                                }
                            },
                        )
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "System Volume",
                    subtitle = "The charging sound plays at your current notification volume level.",
                    isError = false,
                )
            }
        }
    }
}
