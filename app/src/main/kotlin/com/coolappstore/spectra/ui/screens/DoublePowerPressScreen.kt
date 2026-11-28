// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DoNotDisturb
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.ui.m3e.PetalDialog
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.utils.PermissionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DoublePowerPressScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val enabled by AppPreferences.get(AppPreferences.DOUBLE_POWER_ENABLED, false).collectAsState(false)
    val savedAction by AppPreferences.get(AppPreferences.DOUBLE_POWER_ACTION, "flashlight").collectAsState("flashlight")
    val savedApp by AppPreferences.get(AppPreferences.DOUBLE_POWER_APP, "").collectAsState("")

    val accessibilityActive = PermissionManager.isAccessibilityEnabled(context)

    var showAppPicker by remember { mutableStateOf(false) }
    var installedApps by remember { mutableStateOf(listOf<ApplicationInfo>()) }

    LaunchedEffect(showAppPicker) {
        if (showAppPicker) {
            withContext(Dispatchers.IO) {
                installedApps = context.packageManager
                    .getInstalledApplications(PackageManager.GET_META_DATA)
                    .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
                    .sortedBy { context.packageManager.getApplicationLabel(it).toString() }
            }
        }
    }

    if (showAppPicker) {
        PetalDialog(
            onDismissRequest = { showAppPicker = false },
            title = "Pick an App",
            confirmText = "Cancel",
            onConfirm = { showAppPicker = false },
            dismissText = null,
        ) {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                PetalRowGroup {
                    installedApps.forEach { app ->
                        val label = context.packageManager.getApplicationLabel(app).toString()
                        nav(
                            icon = Icons.Rounded.Apps,
                            title = label,
                            subtitle = app.packageName,
                            onClick = {
                                scope.launch { AppPreferences.set(AppPreferences.DOUBLE_POWER_APP, app.packageName) }
                                showAppPicker = false
                            },
                        )
                    }
                }
            }
        }
    }

    val actionOptions = listOf(
        "flashlight" to "Toggle Flashlight",
        "dnd" to "Toggle Do Not Disturb",
        "app" to "Launch App…",
    )

    val actionDesc = when (savedAction) {
        "flashlight" -> "Toggle the flashlight"
        "dnd" -> "Toggle Do Not Disturb"
        "app" -> if (savedApp.isNotEmpty()) {
            try {
                "Launch " + context.packageManager.getApplicationLabel(
                    context.packageManager.getApplicationInfo(savedApp, 0),
                )
            } catch (_: Exception) {
                "Launch selected app"
            }
        } else {
            "Launch app (none selected)"
        }
        else -> ""
    }

    SpectraScaffold(
        title = "Double Power Press",
        subtitle = actionDesc,
        pageKey = "double_power_press",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Double Power Press",
                    subtitle = if (enabled) "Will: $actionDesc" else "Press the power button twice quickly to trigger an action",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = Icons.Rounded.Bolt,
                    statusActive = enabled,
                )
            }

            if (!accessibilityActive) {
                item(key = "a11y_warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility Service Required",
                        subtitle = "Enable the Spectra accessibility service to intercept double power button presses.",
                        isError = true,
                        actionLabel = "Enable",
                        onAction = { PermissionManager.openAccessibilitySettings(context) },
                    )
                }
            }

            item(key = "toggle") {
                PetalSettingsSection(title = "Double Power Press") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Bolt,
                            title = "Enable Double Power Press",
                            subtitle = "Two quick power button taps (≤600ms) trigger the selected action",
                            checked = enabled,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.DOUBLE_POWER_ENABLED, it) } },
                        )
                    }
                }
            }

            item(key = "action") {
                PetalSettingsSection(title = "Action") {
                    PetalRowGroup {
                        actionOptions.forEach { (key, label) ->
                            val icon = when (key) {
                                "flashlight" -> Icons.Rounded.FlashOn
                                "dnd" -> Icons.Rounded.DoNotDisturb
                                else -> Icons.Rounded.Launch
                            }
                            radio(
                                icon = icon,
                                title = label,
                                selected = savedAction == key,
                                onClick = { scope.launch { AppPreferences.set(AppPreferences.DOUBLE_POWER_ACTION, key) } },
                            )
                        }
                        if (savedAction == "app") {
                            val appName = if (savedApp.isNotEmpty()) {
                                try {
                                    context.packageManager.getApplicationLabel(
                                        context.packageManager.getApplicationInfo(savedApp, 0),
                                    ).toString()
                                } catch (_: Exception) {
                                    savedApp
                                }
                            } else {
                                "No app selected"
                            }
                            action(
                                icon = Icons.Rounded.Apps,
                                title = "Selected App",
                                subtitle = appName,
                                actionLabel = "Pick",
                                onClick = { showAppPicker = true },
                            )
                        }
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Note",
                    subtitle = "The first power press still locks the screen normally. The second press within 600ms intercepts and triggers the action instead.",
                    isError = false,
                )
            }
        }
    }
}
