// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.ui.m3e.PetalDialog
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.utils.PermissionManager
import kotlinx.coroutines.launch

@Composable
fun DoubleTapBackScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_ENABLED, false).collectAsState(false)
    val savedAction by AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_ACTION, "torch").collectAsState("torch")
    val savedApp by AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_APP, "").collectAsState("")
    val savedAppName by AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_APP_NAME, "").collectAsState("")
    var selectedAction by remember { mutableStateOf("torch") }
    LaunchedEffect(savedAction) { selectedAction = savedAction }
    var accessibilityEnabled by remember { mutableStateOf(PermissionManager.isAccessibilityEnabled(context)) }

    val installedApps = remember {
        context.packageManager.getInstalledApplications(0)
            .filter { context.packageManager.getLaunchIntentForPackage(it.packageName) != null }
            .sortedBy { context.packageManager.getApplicationLabel(it).toString() }
    }
    var showAppPicker by remember { mutableStateOf(false) }

    if (showAppPicker) {
        PetalDialog(
            onDismissRequest = { showAppPicker = false },
            title = "Pick an App",
            confirmText = "Cancel",
            onConfirm = { showAppPicker = false },
            dismissText = null,
        ) {
            Column(Modifier.heightIn(max = 400.dp).verticalScroll(rememberScrollState())) {
                PetalRowGroup {
                    installedApps.forEach { app ->
                        val label = context.packageManager.getApplicationLabel(app).toString()
                        nav(
                            icon = Icons.Rounded.Apps,
                            title = label,
                            subtitle = app.packageName,
                            onClick = {
                                scope.launch {
                                    AppPreferences.set(AppPreferences.DOUBLE_TAP_BACK_APP, app.packageName)
                                    AppPreferences.set(AppPreferences.DOUBLE_TAP_BACK_APP_NAME, label)
                                }
                                showAppPicker = false
                            },
                        )
                    }
                }
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = PermissionManager.isAccessibilityEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    SpectraScaffold(
        title = "Double Tap Back",
        subtitle = "Back gesture shortcut",
        pageKey = "double_tap_back",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Double Tap Back",
                    subtitle = "Double-tap the back button to trigger an action",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = Icons.Rounded.TouchApp,
                    statusActive = enabled,
                )
            }

            if (!accessibilityEnabled) {
                item(key = "a11y") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "Accessibility Service Required",
                        subtitle = "Double tap back uses the accessibility service to intercept back key events",
                        isError = true,
                        actionLabel = "Enable",
                        onAction = { PermissionManager.openAccessibilitySettings(context) },
                    )
                }
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Double Tap Back") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.TouchApp,
                            title = "Enable Double Tap Back",
                            subtitle = "Double-tap the back button to trigger an action",
                            checked = enabled,
                            onCheckedChange = {
                                if (!accessibilityEnabled) {
                                    PermissionManager.openAccessibilitySettings(context)
                                    return@toggle
                                }
                                scope.launch { AppPreferences.set(AppPreferences.DOUBLE_TAP_BACK_ENABLED, it) }
                            },
                        )
                        radio(
                            icon = Icons.Rounded.FlashOn,
                            title = "Toggle Flashlight",
                            subtitle = "Quickly toggle the torch on/off",
                            selected = selectedAction == "torch",
                            onClick = {
                                selectedAction = "torch"
                                scope.launch { AppPreferences.set(AppPreferences.DOUBLE_TAP_BACK_ACTION, "torch") }
                            },
                        )
                        radio(
                            icon = Icons.Rounded.Launch,
                            title = "Launch App",
                            subtitle = if (savedAppName.isNotEmpty()) "App: $savedAppName" else "No app selected",
                            selected = selectedAction == "app",
                            onClick = {
                                selectedAction = "app"
                                scope.launch { AppPreferences.set(AppPreferences.DOUBLE_TAP_BACK_ACTION, "app") }
                                if (savedApp.isEmpty()) showAppPicker = true
                            },
                        )
                        if (selectedAction == "app") {
                            action(
                                icon = Icons.Rounded.Apps,
                                title = "Choose Target App",
                                subtitle = savedAppName.ifEmpty { "Tap to select an installed app" },
                                actionLabel = "Pick",
                                onClick = { showAppPicker = true },
                            )
                        }
                    }
                }
            }
        }
    }
}
