// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Warning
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
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SecurityMotionScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.SECURITY_MOTION_ENABLED, false).collectAsState(false)
    val sensitivity by AppPreferences.get(AppPreferences.SECURITY_MOTION_SENSITIVITY, 0.5f).collectAsState(0.5f)
    val soundEnabled by AppPreferences.get(AppPreferences.SECURITY_MOTION_SOUND_ENABLED, true).collectAsState(true)
    val alarmUri by AppPreferences.get(AppPreferences.SECURITY_MOTION_ALARM_URI, "").collectAsState("")
    var sliderVal by remember { mutableFloatStateOf(0.5f) }
    LaunchedEffect(sensitivity) { sliderVal = sensitivity }
    var alarmActive by remember { mutableStateOf(false) }
    var countdown by remember { mutableIntStateOf(0) }
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }

    DisposableEffect(Unit) { onDispose { mediaPlayer?.release() } }

    fun playAlarm() {
        if (!soundEnabled) return
        try {
            val uri = if (alarmUri.isNotEmpty()) Uri.parse(alarmUri)
            else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: return
            mediaPlayer?.release()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
                )
                setDataSource(context, uri)
                isLooping = true
                prepare()
                start()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun stopAlarm() {
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
            mediaPlayer = null
        } catch (e: Exception) { com.coolappstore.spectra.utils.SpectraLog.w("SecurityMotionScreen", "Handled Exception", e) }
    }

    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.toString()?.let { scope.launch { AppPreferences.set(AppPreferences.SECURITY_MOTION_ALARM_URI, it) } }
    }

    LaunchedEffect(enabled) {
        if (enabled) {
            countdown = 5
            while (countdown > 0) {
                delay(1000)
                countdown--
            }
            alarmActive = true
        } else {
            alarmActive = false
            countdown = 0
            stopAlarm()
        }
    }

    LaunchedEffect(alarmActive) {
        if (alarmActive) playAlarm() else stopAlarm()
    }

    val sensLabel = when {
        sliderVal < 0.3f -> "Low"
        sliderVal < 0.6f -> "Medium"
        sliderVal < 0.8f -> "High"
        else -> "Max"
    }

    SpectraScaffold(
        title = "Security Motion Alert",
        subtitle = "Anti-theft movement alarm",
        pageKey = "security_motion",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = when {
                        countdown > 0 -> "Arming in ${countdown}s"
                        alarmActive -> "ALARM — Device Moved!"
                        else -> "Motion Guard"
                    },
                    subtitle = when {
                        countdown > 0 -> "Place your device on a flat surface"
                        alarmActive -> "Movement detected while armed"
                        else -> "Sound alarm if device is moved"
                    },
                    statusText = when {
                        alarmActive -> "Alarm Triggered"
                        countdown > 0 -> "Arming (${countdown}s)"
                        enabled -> "Armed"
                        else -> "Disarmed"
                    },
                    icon = when {
                        alarmActive -> Icons.Rounded.Warning
                        countdown > 0 -> Icons.Rounded.Timer
                        else -> Icons.Rounded.Security
                    },
                    statusActive = enabled || alarmActive,
                    actionLabel = if (alarmActive) "Stop Alarm" else null,
                    onActionClick = if (alarmActive) {
                        {
                            scope.launch { AppPreferences.set(AppPreferences.SECURITY_MOTION_ENABLED, false) }
                            alarmActive = false
                            stopAlarm()
                        }
                    } else null,
                )
            }

            item(key = "guard") {
                PetalSettingsSection(title = "Motion Guard") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Lock,
                            title = "Enable Motion Guard",
                            subtitle = "Sound alarm if device is moved",
                            checked = enabled,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.SECURITY_MOTION_ENABLED, it) }
                            },
                        )
                        slider(
                            icon = Icons.Rounded.Sensors,
                            title = "Sensitivity",
                            subtitle = "Movement threshold",
                            valueLabel = sensLabel,
                            value = sliderVal,
                            onValueChange = {
                                sliderVal = it
                                scope.launch { AppPreferences.set(AppPreferences.SECURITY_MOTION_SENSITIVITY, it) }
                            },
                            valueRange = 0.1f..1f,
                        )
                    }
                }
            }

            item(key = "alarm") {
                PetalSettingsSection(title = "Alarm Sound") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            title = "Alarm Sound",
                            subtitle = "Play loud alarm when motion detected",
                            checked = soundEnabled,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.SECURITY_MOTION_SOUND_ENABLED, it) }
                            },
                        )
                        if (soundEnabled) {
                            action(
                                icon = Icons.Rounded.FolderOpen,
                                title = "Custom Sound",
                                subtitle = if (alarmUri.isEmpty()) "Default alarm ringtone" else Uri.parse(alarmUri).lastPathSegment ?: "Custom file",
                                actionLabel = "Browse",
                                onClick = { soundPicker.launch("audio/*") },
                            )
                            if (alarmUri.isNotEmpty()) {
                                action(
                                    icon = Icons.Rounded.RestartAlt,
                                    title = "Reset Alarm Sound",
                                    subtitle = "Restore default alarm ringtone",
                                    actionLabel = "Reset",
                                    onClick = { scope.launch { AppPreferences.set(AppPreferences.SECURITY_MOTION_ALARM_URI, "") } },
                                )
                            }
                            action(
                                icon = Icons.Rounded.PlayArrow,
                                title = "Test Alarm Sound",
                                subtitle = "Preview alarm playback",
                                actionLabel = "Test",
                                onClick = { playAlarm() },
                            )
                            if (alarmActive) {
                                action(
                                    icon = Icons.Rounded.Close,
                                    title = "Stop Alarm",
                                    subtitle = "Silence active alarm",
                                    actionLabel = "Stop",
                                    danger = true,
                                    onClick = {
                                        scope.launch { AppPreferences.set(AppPreferences.SECURITY_MOTION_ENABLED, false) }
                                        alarmActive = false
                                        stopAlarm()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "5-Second Arm Delay",
                    subtitle = "After enabling, you have 5 seconds to place the device. The alarm will sound and your screen will alert you if motion is detected.",
                    isError = false,
                )
            }
        }
    }
}
