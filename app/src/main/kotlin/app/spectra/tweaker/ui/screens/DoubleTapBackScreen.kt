// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.ui.m3e.SpectraIcons

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalGroupRadioRow
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSettingsToggleRow
import app.spectra.tweaker.ui.m3e.PetalSlider
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.launch

@Composable
fun DoubleTapBackScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val enabled by AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_ENABLED, false).collectAsState(false)
    val savedAction by AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_ACTION, "torch").collectAsState("torch")
    val tripleAction by AppPreferences.get(AppPreferences.TRIPLE_TAP_BACK_ACTION, "none").collectAsState("none")
    val savedApp by AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_APP, "").collectAsState("")
    val savedAppName by AppPreferences.get(AppPreferences.DOUBLE_TAP_BACK_APP_NAME, "").collectAsState("")
    val sensitivity by AppPreferences.get(AppPreferences.BACK_TAP_SENSITIVITY, 0.5f).collectAsState(0.5f)
    val gateScreenOff by AppPreferences.get(AppPreferences.BACK_TAP_GATE_SCREEN_OFF, true).collectAsState(true)
    val gateCall by AppPreferences.get(AppPreferences.BACK_TAP_GATE_CALL, true).collectAsState(true)
    val gatePocket by AppPreferences.get(AppPreferences.BACK_TAP_GATE_POCKET, true).collectAsState(true)

    var a11yEnabled by remember { mutableStateOf(PermissionManager.isAccessibilityEnabled(context)) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                a11yEnabled = PermissionManager.isAccessibilityEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val actionOptions = listOf(
        Triple("torch", "Toggle Flashlight", SpectraIcons.FlashlightOn),
        Triple("screenshot", "Take Screenshot", SpectraIcons.Screenshot),
        Triple("notifications", "Expand Notifications", SpectraIcons.Notifications),
        Triple("quick_settings", "Quick Settings", SpectraIcons.Settings),
        Triple("media_play_pause", "Play / Pause Media", SpectraIcons.PlayArrow),
        Triple("volume_panel", "Open Volume Panel", SpectraIcons.Tune),
        Triple("home", "Go Home", SpectraIcons.Home),
        Triple("recents", "Recents", SpectraIcons.Apps),
        Triple("app", if (savedAppName.isNotEmpty()) "Launch: $savedAppName" else "Launch App", SpectraIcons.Apps),
    )

    SpectraScaffold(
        title = "Back Tap",
        subtitle = "Double & Triple Tap with Gates",
        pageKey = "double_tap_back",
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
                    title = "Back Tap Gestures",
                    subtitle = "Tap the back of your phone to trigger actions",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = SpectraIcons.TouchApp,
                    statusActive = enabled,
                )
            }

            if (!a11yEnabled) {
                item(key = "a11y") {
                    PetalInfoCard(
                        icon = SpectraIcons.AccessibilityNew,
                        title = "Accessibility Service Required",
                        subtitle = "Enable Spectra Accessibility to run back-tap actions.",
                        isError = true,
                        actionLabel = "Enable",
                        onAction = { PermissionManager.openAccessibilitySettings(context) },
                    )
                }
            }

            item(key = "enable") {
                PetalSettingsSection(title = "Gesture Engine") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = SpectraIcons.TouchApp,
                                title = "Enable Back Tap",
                                subtitle = "Detect double & triple taps on the back of your device",
                                checked = enabled,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.DOUBLE_TAP_BACK_ENABLED, it) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, _ ->
                            PetalGroupContainerCard(position = pos) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Tap Sensitivity: ${(sensitivity * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                    PetalSlider(
                                        value = sensitivity,
                                        onValueChange = { scope.launch { AppPreferences.set(AppPreferences.BACK_TAP_SENSITIVITY, it) } },
                                        valueRange = 0.2f..1.0f,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "double_action") {
                PetalSettingsSection(title = "Double Tap Action") {
                    PetalRowGroup {
                        actionOptions.forEach { (key, label, icon) ->
                            row { pos, variant ->
                                PetalGroupRadioRow(
                                    icon = icon,
                                    title = label,
                                    selected = savedAction == key,
                                    onClick = {
                                        scope.launch { AppPreferences.set(AppPreferences.DOUBLE_TAP_BACK_ACTION, key) }
                                    },
                                    position = pos,
                                    variant = variant,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "triple_action") {
                PetalSettingsSection(title = "Triple Tap Action") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalGroupRadioRow(
                                icon = SpectraIcons.TouchApp,
                                title = "Disabled",
                                selected = tripleAction == "none",
                                onClick = { scope.launch { AppPreferences.set(AppPreferences.TRIPLE_TAP_BACK_ACTION, "none") } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        actionOptions.forEach { (key, label, icon) ->
                            row { pos, variant ->
                                PetalGroupRadioRow(
                                    icon = icon,
                                    title = label,
                                    selected = tripleAction == key,
                                    onClick = {
                                        scope.launch { AppPreferences.set(AppPreferences.TRIPLE_TAP_BACK_ACTION, key) }
                                    },
                                    position = pos,
                                    variant = variant,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "gates") {
                PetalSettingsSection(title = "Contextual Gates") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = SpectraIcons.ScreenLockPortrait,
                                title = "Block When Screen Is Off",
                                subtitle = "Prevent accidental taps while locked",
                                checked = gateScreenOff,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.BACK_TAP_GATE_SCREEN_OFF, it) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = SpectraIcons.Call,
                                title = "Block During Phone Call",
                                subtitle = "Ignore taps while in an active call",
                                checked = gateCall,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.BACK_TAP_GATE_CALL, it) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = SpectraIcons.PhoneAndroid,
                                title = "Block In Pocket",
                                subtitle = "Use proximity sensor to block pocket triggers",
                                checked = gatePocket,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.BACK_TAP_GATE_POCKET, it) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                    }
                }
            }
        }
    }
}
