// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.i18n.trText
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.VibrationEffect
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationCompat
import androidx.navigation.NavController
import app.spectra.tweaker.SpectraApp
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.launch

@Composable
fun ChargeLimitScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.CHARGE_LIMIT_ENABLED, false).collectAsState(false)
    val limit by AppPreferences.get(AppPreferences.CHARGE_LIMIT_PERCENT, 80).collectAsState(80)
    val ringtoneUri by AppPreferences.get(AppPreferences.CHARGE_RINGTONE_URI, "").collectAsState("")
    val repeat by AppPreferences.get(AppPreferences.CHARGE_REPEAT_ENABLED, true).collectAsState(true)
    var sliderVal by remember { mutableFloatStateOf(80f) }
    LaunchedEffect(limit) { sliderVal = limit.toFloat() }

    val battLevel = remember {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val lev = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scl = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (lev >= 0 && scl > 0) lev * 100 / scl else 0
    }

    val ringtonePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.toString()?.let { scope.launch { AppPreferences.set(AppPreferences.CHARGE_RINGTONE_URI, it) } }
    }

    val ringing by app.spectra.tweaker.features.chargelimit.ChargeLimitManager.ringing.collectAsState()
    val hitLimit = battLevel >= sliderVal.toInt()

    SpectraScaffold(
        title = "Charge Alarm",
        subtitle = "Now: $battLevel% · Limit: ${sliderVal.toInt()}%",
        pageKey = "charge_limit",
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
                    title = "Battery Health Guard",
                    subtitle = if (hitLimit) "UNPLUG NOW — Target ${sliderVal.toInt()}% reached" else "Now: $battLevel% · Limit: ${sliderVal.toInt()}%",
                    statusText = if (enabled) "Armed at ${sliderVal.toInt()}%" else "Disabled",
                    icon = Icons.Rounded.BatteryChargingFull,
                    statusActive = enabled,
                )
            }

            if (ringing) item(key = "stop_alarm") {
                app.spectra.tweaker.ui.m3e.PetalTonalButton(
                    onClick = { app.spectra.tweaker.features.chargelimit.ChargeLimitManager.silence() },
                    modifier = Modifier.fillMaxWidth(),
                ) { app.spectra.tweaker.ui.m3e.TrText("Stop alarm") }
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Charge Alarm") {
                    PetalRowGroup {
                        progress(
                            icon = Icons.Rounded.BatteryFull,
                            title = "Current Battery Level",
                            subtitle = if (hitLimit) "Limit reached — unplug charger" else "Charging toward ${sliderVal.toInt()}%",
                            progress = battLevel / 100f,
                            valueLabel = "$battLevel%",
                        )
                        toggle(
                            icon = Icons.Rounded.BatteryAlert,
                            title = "Enable Charge Limit Alarm",
                            subtitle = "Alarm + notification at set %",
                            checked = enabled,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.CHARGE_LIMIT_ENABLED, it) } },
                        )
                        slider(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "Charge Alarm",
                            subtitle = "50% – 100% (80% ideal)",
                            valueLabel = "${sliderVal.toInt()}%",
                            value = sliderVal,
                            onValueChange = {
                                sliderVal = it
                                scope.launch { AppPreferences.set(AppPreferences.CHARGE_LIMIT_PERCENT, it.toInt()) }
                            },
                            valueRange = 50f..100f,
                        )
                        toggle(
                            icon = Icons.Rounded.Repeat,
                            title = "Repeat Alarm",
                            subtitle = "Keep playing until phone is unplugged",
                            checked = repeat,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.CHARGE_REPEAT_ENABLED, it) } },
                        )
                    }
                }
            }

            item(key = "sound") {
                PetalSettingsSection(title = "Alarm Sound") {
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.FolderOpen,
                            title = "Custom Ringtone",
                            subtitle = if (ringtoneUri.isEmpty()) "Default alarm ringtone" else Uri.parse(ringtoneUri).lastPathSegment ?: "Custom file",
                            actionLabel = "Browse",
                            onClick = { ringtonePicker.launch("audio/*") },
                        )
                        if (ringtoneUri.isNotEmpty()) {
                            action(
                                icon = Icons.Rounded.RestartAlt,
                                title = "Reset Ringtone",
                                subtitle = "Use system default alarm",
                                actionLabel = "Reset",
                                onClick = { scope.launch { AppPreferences.set(AppPreferences.CHARGE_RINGTONE_URI, "") } },
                            )
                        }
                        action(
                            icon = Icons.Rounded.Notifications,
                            title = "Preview Alarm",
                            subtitle = "Send test notification and vibration",
                            actionLabel = "Preview",
                            onClick = {
                                scope.launch {
                                    val nm = context.getSystemService(NotificationManager::class.java)
                                    nm?.notify(
                                        3001,
                                        NotificationCompat.Builder(context, SpectraApp.CHANNEL_ALERTS)
                                            .setContentTitle(trText("Charge Alarm Test"))
                                            .setContentText(trText("This is how the alarm looks when battery hits the limit."))
                                            .setSmallIcon(android.R.drawable.ic_dialog_alert)
                                            .setPriority(NotificationCompat.PRIORITY_HIGH)
                                            .setAutoCancel(true)
                                            .build(),
                                    )
                                    try {
                                        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                                        vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 150, 300), -1))
                                    } catch (e: Exception) { app.spectra.tweaker.utils.SpectraLog.w("ChargeLimitScreen", "Handled Exception", e) }
                                }
                            },
                        )
                    }
                }
            }

            item(key = "tip") {
                PetalInfoCard(
                    icon = Icons.Rounded.BatteryFull,
                    title = "Battery Health Tip",
                    subtitle = "Keeping battery between 20–80% can almost double total battery lifespan. Charging to 100% regularly degrades capacity faster.",
                    isError = false,
                )
            }
        }
    }
}
