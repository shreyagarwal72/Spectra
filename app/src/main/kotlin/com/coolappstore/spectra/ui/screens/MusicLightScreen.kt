// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.Manifest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.utils.PermissionManager
import kotlinx.coroutines.launch

@Composable
fun MusicLightScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val lightEnabled by AppPreferences.get(AppPreferences.MUSIC_LIGHT_ENABLED, false).collectAsState(false)
    val vibrateEnabled by AppPreferences.get(AppPreferences.MUSIC_VIBRATE_ENABLED, false).collectAsState(false)
    val vibIntensity by AppPreferences.get(AppPreferences.MUSIC_VIBRATION_INTENSITY, 160).collectAsState(160)
    val savedSensitivity by AppPreferences.get(AppPreferences.MUSIC_LIGHT_SENSITIVITY, 0.35f).collectAsState(0.35f)
    val savedSpeed by AppPreferences.get(AppPreferences.MUSIC_SPEED_SENSITIVITY, 1.0f).collectAsState(1.0f)
    val savedBlinkDur by AppPreferences.get(AppPreferences.MUSIC_BLINK_DURATION_MS, 80).collectAsState(80)
    var sensitivity by remember { mutableFloatStateOf(0.35f) }
    var speed by remember { mutableFloatStateOf(1.0f) }
    var blinkDur by remember { mutableIntStateOf(80) }
    LaunchedEffect(savedSensitivity) { sensitivity = savedSensitivity }
    LaunchedEffect(savedSpeed) { speed = savedSpeed }
    LaunchedEffect(savedBlinkDur) { blinkDur = savedBlinkDur }

    var hasAudioPerm by remember { mutableStateOf(PermissionManager.hasRecordAudio(context)) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasAudioPerm = PermissionManager.hasRecordAudio(context)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    var showPermDialog by remember { mutableStateOf(false) }
    if (showPermDialog) {
        PermissionRequiredDialog(
            "Microphone Access Required",
            "Music Reactive Light uses the microphone to detect audio. Tap Grant to allow.",
            isSpecial = false,
            runtimePermissions = listOf(Manifest.permission.RECORD_AUDIO),
            onDismiss = { showPermDialog = false },
            onGranted = { hasAudioPerm = true },
        )
    }

    val isActive = lightEnabled || vibrateEnabled

    SpectraScaffold(
        title = "Music Reactive Light",
        subtitle = "Beat-synced torch & haptics",
        pageKey = "music_light",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Glyph-Style Reactive Light",
                    subtitle = "Flashlight and vibration pulses in sync with music",
                    statusText = if (isActive) "Active" else "Disabled",
                    icon = Icons.Rounded.MusicNote,
                    statusActive = isActive,
                )
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Controls") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.FlashOn,
                            title = "Flash with Music",
                            subtitle = "Pulse torch to the music beat",
                            checked = lightEnabled,
                            onCheckedChange = {
                                if (!hasAudioPerm) {
                                    showPermDialog = true
                                    return@toggle
                                }
                                scope.launch { AppPreferences.set(AppPreferences.MUSIC_LIGHT_ENABLED, it) }
                            },
                        )
                        toggle(
                            icon = Icons.Rounded.Vibration,
                            title = "Vibrate with Music",
                            subtitle = "Vibration pulses match the music rhythm",
                            checked = vibrateEnabled,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.MUSIC_VIBRATE_ENABLED, it) }
                            },
                        )
                    }
                }
            }

            item(key = "tuning") {
                val pct = ((1f - sensitivity) * 100).toInt()
                val sensDesc = when {
                    pct > 70 -> "Very Reactive"
                    pct > 40 -> "Balanced"
                    else -> "Only Loud Beats"
                }
                val speedLabel = when {
                    speed < 0.5f -> "Very Slow"
                    speed < 0.9f -> "Slow"
                    speed < 1.3f -> "Normal"
                    speed < 1.7f -> "Fast"
                    else -> "Very Fast"
                }
                val durLabel = when {
                    blinkDur < 40 -> "Very Short"
                    blinkDur < 80 -> "Short"
                    blinkDur < 140 -> "Medium"
                    blinkDur < 220 -> "Long"
                    else -> "Very Long"
                }
                PetalSettingsSection(title = "Beat Tuning") {
                    PetalRowGroup {
                        slider(
                            icon = Icons.Rounded.GraphicEq,
                            title = "Sensitivity ($sensDesc)",
                            subtitle = "Low = quiet audio · High = loud beats",
                            valueLabel = "$pct%",
                            value = 1f - sensitivity,
                            onValueChange = {
                                sensitivity = 1f - it
                                scope.launch { AppPreferences.set(AppPreferences.MUSIC_LIGHT_SENSITIVITY, 1f - it) }
                            },
                            valueRange = 0f..0.9f,
                        )
                        slider(
                            icon = Icons.Rounded.Speed,
                            title = "Flash/Vibrate Speed ($speedLabel)",
                            subtitle = "Low = slow blink · High = rapid flash",
                            valueLabel = "${String.format("%.1f", speed)}×",
                            value = speed,
                            onValueChange = {
                                speed = it
                                scope.launch { AppPreferences.set(AppPreferences.MUSIC_SPEED_SENSITIVITY, it) }
                            },
                            valueRange = 0.2f..2.0f,
                        )
                        slider(
                            icon = Icons.Rounded.Timer,
                            title = "Blink Duration ($durLabel)",
                            subtitle = "Short = sharp strobe · Long = sustained glow",
                            valueLabel = "${blinkDur}ms",
                            value = blinkDur.toFloat(),
                            onValueChange = {
                                blinkDur = it.toInt()
                                scope.launch { AppPreferences.set(AppPreferences.MUSIC_BLINK_DURATION_MS, it.toInt()) }
                            },
                            valueRange = 20f..300f,
                        )
                        slider(
                            icon = Icons.Rounded.Vibration,
                            title = "Vibration Intensity",
                            subtitle = "Beat vibration amplitude",
                            valueLabel = "$vibIntensity/255",
                            value = vibIntensity.toFloat(),
                            onValueChange = {
                                scope.launch { AppPreferences.set(AppPreferences.MUSIC_VIBRATION_INTENSITY, it.toInt()) }
                            },
                            valueRange = 10f..255f,
                        )
                    }
                }
            }
        }
    }
}
