// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.ui.m3e.PetalFilterChip
import com.coolappstore.spectra.ui.m3e.PetalGroupContainerCard
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import kotlinx.coroutines.launch

data class VibPatternData(val name: String, val emoji: String, val desc: String, val waveform: LongArray)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VibrationPatternsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val callPattern by AppPreferences.get(AppPreferences.CALL_VIBRATION_PATTERN, "Classic Ring").collectAsState("Classic Ring")
    val alarmPattern by AppPreferences.get(AppPreferences.ALARM_VIBRATION_PATTERN, "Urgent").collectAsState("Urgent")
    val notifPattern by AppPreferences.get(AppPreferences.NOTIF_VIBRATION_PATTERN, "Gentle Pulse").collectAsState("Gentle Pulse")
    val callEnabled by AppPreferences.get(AppPreferences.CALL_VIBRATION_ENABLED, false).collectAsState(false)
    val alarmEnabled by AppPreferences.get(AppPreferences.ALARM_VIBRATION_ENABLED, false).collectAsState(false)
    val notifEnabled by AppPreferences.get(AppPreferences.NOTIF_VIBRATION_ENABLED, false).collectAsState(false)

    val allPatterns = listOf(
        VibPatternData("Short Tap", "·", "Single quick tap", longArrayOf(0, 60)),
        VibPatternData("Long Press", "—", "Long single buzz", longArrayOf(0, 600)),
        VibPatternData("Double Tap", "··", "Two quick taps", longArrayOf(0, 80, 80, 80)),
        VibPatternData("Triple Tap", "···", "Three quick taps", longArrayOf(0, 70, 60, 70, 60, 70)),
        VibPatternData("Classic Ring", "∿", "Old-school phone ring", longArrayOf(0, 300, 200, 300, 200, 300)),
        VibPatternData("Heartbeat", "HB", "Ba-dum heartbeat", longArrayOf(0, 80, 60, 120, 500)),
        VibPatternData("Double Heart", "2H", "Double heartbeat rhythm", longArrayOf(0, 80, 60, 120, 120, 80, 60, 120, 500)),
        VibPatternData("SOS", "···—···", "Morse code SOS", longArrayOf(0, 100, 100, 100, 100, 100, 300, 300, 100, 300, 100, 300, 300, 100, 100, 100, 100, 100)),
        VibPatternData("Rapid Fire", "≡", "Quick rapid bursts", longArrayOf(0, 40, 40, 40, 40, 40, 40, 40, 40, 40, 40)),
        VibPatternData("Slow Pulse", "○", "Slow rhythmic pulse", longArrayOf(0, 400, 400, 400, 400)),
        VibPatternData("Escalating", "↑", "Gets stronger over time", longArrayOf(0, 50, 100, 100, 200, 150, 300)),
        VibPatternData("Descending", "↓", "Gets weaker over time", longArrayOf(0, 300, 150, 200, 100, 100, 50)),
        VibPatternData("Drumroll", "⊕", "Fast drumroll effect", longArrayOf(0, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30)),
        VibPatternData("Gentle Pulse", "~", "Soft gentle notification", longArrayOf(0, 150, 300, 150)),
        VibPatternData("Urgent", "!!", "Strong urgent alert", longArrayOf(0, 500, 100, 500)),
        VibPatternData("Tick Tock", "TT", "Clock-like tick pattern", longArrayOf(0, 80, 920, 80, 920)),
        VibPatternData("Knock Knock", "KK", "Two knocks like a door", longArrayOf(0, 200, 150, 200)),
        VibPatternData("Buzz Buzz", "BZ", "Electric buzz feeling", longArrayOf(0, 120, 80, 120, 80, 120)),
        VibPatternData("Wave", "≈", "Smooth wave motion", longArrayOf(0, 100, 50, 200, 50, 300, 50, 200, 50, 100)),
        VibPatternData("Syncopated", "SY", "Off-beat musical rhythm", longArrayOf(0, 100, 200, 50, 150, 200, 100)),
        VibPatternData("Alarm Clock", "AL", "Traditional alarm pattern", longArrayOf(0, 200, 100, 200, 100, 200, 400, 200, 100, 200, 100, 200)),
        VibPatternData("Incoming Call", "CL", "Traditional phone ring", longArrayOf(0, 500, 500, 500, 500, 500, 500)),
        VibPatternData("Military", "▣", "Three sharp bursts", longArrayOf(0, 200, 150, 200, 150, 200)),
        VibPatternData("Morse Hi", "—·", "Dash-dot Morse", longArrayOf(0, 300, 100, 100)),
        VibPatternData("Silent", "∅", "No vibration", longArrayOf(0)),
    )

    val vibrator = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
    }

    fun testPattern(patternName: String) {
        if (patternName == "Silent") {
            vibrator.cancel()
            return
        }
        val pat = allPatterns.find { it.name == patternName }?.waveform ?: return
        if (pat.all { it == 0L }) {
            vibrator.cancel()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                vibrator.cancel()
                vibrator.vibrate(VibrationEffect.createWaveform(pat, -1))
            } catch (e: Exception) {
                Log.w("VibrationPatterns", "Waveform rejected: ${e.message}")
            }
        }
    }

    @Composable
    fun patternSection(
        title: String,
        icon: ImageVector,
        current: String,
        isEnabled: Boolean,
        onToggle: (Boolean) -> Unit,
        onSelect: (String) -> Unit,
    ) {
        val selected = allPatterns.find { it.name == current }
        PetalSettingsSection(title = title) {
            PetalRowGroup {
                toggle(
                    icon = icon,
                    title = "Enable $title Pattern",
                    subtitle = selected?.let { "${it.name} — ${it.desc}" } ?: current,
                    checked = isEnabled,
                    onCheckedChange = onToggle,
                )
                action(
                    icon = Icons.Rounded.Vibration,
                    title = "Test Pattern",
                    subtitle = "Preview $current",
                    actionLabel = "Vibrate",
                    onClick = { testPattern(current) },
                )
                row { pos, _ ->
                    PetalGroupContainerCard(position = pos) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            allPatterns.forEach { p ->
                                PetalFilterChip(
                                    selected = current == p.name,
                                    onClick = {
                                        onSelect(p.name)
                                        testPattern(p.name)
                                    },
                                    label = { Text(p.name, style = PetalText.chip) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val activeCount = listOf(callEnabled, alarmEnabled, notifEnabled).count { it }

    SpectraScaffold(
        title = "Vibration Patterns",
        subtitle = "${allPatterns.size} custom waveforms",
        pageKey = "vibration_patterns",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Custom Vibration Patterns",
                    subtitle = "${allPatterns.size} unique waveforms · Tap any chip to test live",
                    statusText = "$activeCount of 3 active",
                    icon = Icons.Rounded.Vibration,
                    statusActive = activeCount > 0,
                )
            }

            item(key = "calls") {
                patternSection(
                    title = "Incoming Calls",
                    icon = Icons.Rounded.Call,
                    current = callPattern,
                    isEnabled = callEnabled,
                    onToggle = { scope.launch { AppPreferences.set(AppPreferences.CALL_VIBRATION_ENABLED, it) } },
                    onSelect = { scope.launch { AppPreferences.set(AppPreferences.CALL_VIBRATION_PATTERN, it) } },
                )
            }

            item(key = "alarms") {
                patternSection(
                    title = "Alarms",
                    icon = Icons.Rounded.Alarm,
                    current = alarmPattern,
                    isEnabled = alarmEnabled,
                    onToggle = { scope.launch { AppPreferences.set(AppPreferences.ALARM_VIBRATION_ENABLED, it) } },
                    onSelect = { scope.launch { AppPreferences.set(AppPreferences.ALARM_VIBRATION_PATTERN, it) } },
                )
            }

            item(key = "notifs") {
                patternSection(
                    title = "Notifications",
                    icon = Icons.Rounded.Notifications,
                    current = notifPattern,
                    isEnabled = notifEnabled,
                    onToggle = { scope.launch { AppPreferences.set(AppPreferences.NOTIF_VIBRATION_ENABLED, it) } },
                    onSelect = { scope.launch { AppPreferences.set(AppPreferences.NOTIF_VIBRATION_PATTERN, it) } },
                )
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Tap to Preview",
                    subtitle = "Selecting a pattern immediately triggers a test vibration so you can feel it.",
                    isError = false,
                )
            }
        }
    }
}
