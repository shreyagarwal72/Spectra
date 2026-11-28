// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import com.coolappstore.spectra.features.autoreboot.AutoRebootScheduler
import com.coolappstore.spectra.ui.m3e.PetalButton
import com.coolappstore.spectra.ui.m3e.PetalFilterChip
import com.coolappstore.spectra.ui.m3e.PetalGroupContainerCard
import com.coolappstore.spectra.ui.m3e.PetalGroupPosition
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.utils.PermissionManager
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AutoRebootScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.AUTO_REBOOT_ENABLED, false).collectAsState(false)
    val savedTime by AppPreferences.get(AppPreferences.AUTO_REBOOT_TIME, "03:00").collectAsState("03:00")
    val savedDays by AppPreferences.get(AppPreferences.AUTO_REBOOT_DAYS, "").collectAsState("")
    var hour by remember { mutableIntStateOf(3) }
    var minute by remember { mutableIntStateOf(0) }
    LaunchedEffect(savedTime) {
        savedTime.split(":").let { parts ->
            hour = parts.getOrNull(0)?.toIntOrNull() ?: 3
            minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
        }
    }
    val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val selectedDays = remember { mutableStateListOf(*Array(7) { false }) }
    LaunchedEffect(savedDays) {
        savedDays.split(",").mapNotNull { it.toIntOrNull() }.forEach { if (it in 0..6) selectedDays[it] = true }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    var alarmPerm by remember { mutableStateOf(PermissionManager.hasExactAlarmPermission(context)) }
    val accessibilityEnabled by remember { mutableStateOf(PermissionManager.isAccessibilityEnabled(context)) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) alarmPerm = PermissionManager.hasExactAlarmPermission(context)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val timeFormatted = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
    val adbCmd = "adb shell pm grant ${context.packageName} android.permission.REBOOT"

    SpectraScaffold(
        title = "Auto Reboot",
        subtitle = "Scheduled device restart",
        pageKey = "auto_reboot",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Scheduled Auto Reboot",
                    subtitle = "Automatically reboot at $timeFormatted",
                    statusText = if (enabled) "Scheduled" else "Disabled",
                    icon = Icons.Rounded.RestartAlt,
                    statusActive = enabled,
                )
            }

            if (!alarmPerm) {
                item(key = "alarm_perm") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Exact Alarm Permission Required",
                        subtitle = "Needed for precise reboot scheduling",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { PermissionManager.openExactAlarmSettings(context) },
                    )
                }
            }

            if (!accessibilityEnabled) {
                item(key = "a11y_perm") {
                    PetalInfoCard(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility Service Recommended",
                        subtitle = "Enables graceful reboot via accessibility action",
                        isError = false,
                        actionLabel = "Enable",
                        onAction = { PermissionManager.openAccessibilitySettings(context) },
                    )
                }
            }

            item(key = "schedule") {
                PetalSettingsSection(title = "Schedule") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.RestartAlt,
                            title = "Enable Auto Reboot",
                            subtitle = "Automatically reboot at scheduled time",
                            checked = enabled,
                            onCheckedChange = {
                                scope.launch {
                                    AppPreferences.set(AppPreferences.AUTO_REBOOT_ENABLED, it)
                                    if (!it) AutoRebootScheduler.cancel(context)
                                }
                            },
                        )
                        action(
                            icon = Icons.Rounded.Schedule,
                            title = "Reboot Time",
                            subtitle = "Tap to pick scheduled time",
                            actionLabel = timeFormatted,
                            onClick = {
                                TimePickerDialog(context, { _, h, m ->
                                    hour = h
                                    minute = m
                                }, hour, minute, true).show()
                            },
                        )
                        row { pos, _ ->
                            PetalGroupContainerCard(position = pos) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Repeat Days", style = PetalText.rowTitle)
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        dayNames.forEachIndexed { i, d ->
                                            PetalFilterChip(
                                                selected = selectedDays[i],
                                                onClick = { selectedDays[i] = !selectedDays[i] },
                                                label = { Text(d, style = PetalText.chip) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "save") {
                PetalButton(
                    onClick = {
                        scope.launch {
                            val daysStr = selectedDays.mapIndexedNotNull { i, s -> if (s) i.toString() else null }.joinToString(",")
                            AppPreferences.set(AppPreferences.AUTO_REBOOT_TIME, timeFormatted)
                            AppPreferences.set(AppPreferences.AUTO_REBOOT_DAYS, daysStr)
                        }
                        AutoRebootScheduler.schedule(context, hour, minute, selectedDays.toList())
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = enabled && alarmPerm,
                ) {
                    Text("Save Schedule", style = PetalText.button)
                }
            }

            item(key = "adb") {
                PetalSettingsSection(title = "ADB Permission") {
                    PetalRowGroup {
                        action(
                            icon = Icons.Rounded.ContentCopy,
                            title = "Copy ADB Reboot Command",
                            subtitle = adbCmd,
                            actionLabel = "Copy",
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("adb_cmd", adbCmd))
                                Toast.makeText(context, "ADB command copied!", Toast.LENGTH_SHORT).show()
                            },
                        )
                    }
                }
            }
        }
    }
}
