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
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DoNotDisturb
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.PhonelinkLock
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
fun ScreenOffActionsScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val enabled by AppPreferences.get(AppPreferences.SCREEN_OFF_ACTIONS_ENABLED, false).collectAsState(false)
    val powerLongAction by AppPreferences.get(AppPreferences.SCREEN_OFF_POWER_LONG, "flashlight").collectAsState("flashlight")
    val volUpLongAction by AppPreferences.get(AppPreferences.SCREEN_OFF_VOL_UP_LONG, "none").collectAsState("none")
    val volDownLongAction by AppPreferences.get(AppPreferences.SCREEN_OFF_VOL_DOWN_LONG, "none").collectAsState("none")
    val powerLongApp by AppPreferences.get(AppPreferences.SCREEN_OFF_POWER_LONG_APP, "").collectAsState("")
    val volUpLongApp by AppPreferences.get(AppPreferences.SCREEN_OFF_VOL_UP_LONG_APP, "").collectAsState("")
    val volDownLongApp by AppPreferences.get(AppPreferences.SCREEN_OFF_VOL_DOWN_LONG_APP, "").collectAsState("")

    val accessibilityActive = PermissionManager.isAccessibilityEnabled(context)

    val actionOptions = listOf(
        "none" to "Disabled",
        "flashlight" to "Toggle Flashlight",
        "dnd" to "Toggle Do Not Disturb",
        "app" to "Launch App…",
    )

    var pickingFor by remember { mutableStateOf("") }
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
                                scope.launch {
                                    when (pickingFor) {
                                        "power" -> AppPreferences.set(AppPreferences.SCREEN_OFF_POWER_LONG_APP, app.packageName)
                                        "vol_up" -> AppPreferences.set(AppPreferences.SCREEN_OFF_VOL_UP_LONG_APP, app.packageName)
                                        "vol_dn" -> AppPreferences.set(AppPreferences.SCREEN_OFF_VOL_DOWN_LONG_APP, app.packageName)
                                    }
                                }
                                showAppPicker = false
                            },
                        )
                    }
                }
            }
        }
    }

    @Composable
    fun buttonActionSection(
        title: String,
        currentAction: String,
        currentApp: String,
        prefKey: String,
        onPickApp: () -> Unit,
    ) {
        PetalSettingsSection(title = title) {
            PetalRowGroup {
                actionOptions.forEach { (key, label) ->
                    val icon = when (key) {
                        "flashlight" -> Icons.Rounded.FlashOn
                        "dnd" -> Icons.Rounded.DoNotDisturb
                        "app" -> Icons.Rounded.Launch
                        else -> Icons.Rounded.Block
                    }
                    radio(
                        icon = icon,
                        title = label,
                        selected = currentAction == key,
                        onClick = {
                            scope.launch {
                                AppPreferences.set(
                                    when (prefKey) {
                                        "power" -> AppPreferences.SCREEN_OFF_POWER_LONG
                                        "vol_up" -> AppPreferences.SCREEN_OFF_VOL_UP_LONG
                                        else -> AppPreferences.SCREEN_OFF_VOL_DOWN_LONG
                                    },
                                    key,
                                )
                            }
                        },
                    )
                }
                if (currentAction == "app") {
                    val appLabel = if (currentApp.isNotEmpty()) {
                        try {
                            context.packageManager.getApplicationLabel(
                                context.packageManager.getApplicationInfo(currentApp, 0),
                            ).toString()
                        } catch (_: Exception) {
                            currentApp
                        }
                    } else {
                        "No app selected"
                    }
                    action(
                        icon = Icons.Rounded.Apps,
                        title = "Target App",
                        subtitle = appLabel,
                        actionLabel = "Pick",
                        onClick = onPickApp,
                    )
                }
            }
        }
    }

    SpectraScaffold(
        title = "Screen-Off Actions",
        subtitle = "Long-press hardware buttons",
        pageKey = "screen_off_actions",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Screen-Off Actions",
                    subtitle = "Long-press physical buttons while the screen is off",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = Icons.Rounded.PhonelinkLock,
                    statusActive = enabled,
                )
            }

            if (!accessibilityActive) {
                item(key = "a11y_warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility Service Required",
                        subtitle = "Enable the Spectra accessibility service to intercept button events when the screen is off.",
                        isError = true,
                        actionLabel = "Enable",
                        onAction = { PermissionManager.openAccessibilitySettings(context) },
                    )
                }
            }

            item(key = "toggle") {
                PetalSettingsSection(title = "Screen-Off Actions") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.PhonelinkLock,
                            title = "Enable Screen-Off Actions",
                            subtitle = "Long-press buttons (800ms) when screen is off",
                            checked = enabled,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SCREEN_OFF_ACTIONS_ENABLED, it) } },
                        )
                    }
                }
            }

            if (enabled) {
                item(key = "power") {
                    buttonActionSection("Power Button (long press)", powerLongAction, powerLongApp, "power") {
                        pickingFor = "power"
                        showAppPicker = true
                    }
                }
                item(key = "vol_up") {
                    buttonActionSection("Volume Up (long press)", volUpLongAction, volUpLongApp, "vol_up") {
                        pickingFor = "vol_up"
                        showAppPicker = true
                    }
                }
                item(key = "vol_dn") {
                    buttonActionSection("Volume Down (long press)", volDownLongAction, volDownLongApp, "vol_dn") {
                        pickingFor = "vol_dn"
                        showAppPicker = true
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "How it works",
                    subtitle = "Accessibility keeps running when the screen is off. A long hold (≥800ms) on the configured button fires the action without waking the screen (except for app launch).",
                    isError = false,
                )
            }
        }
    }
}
