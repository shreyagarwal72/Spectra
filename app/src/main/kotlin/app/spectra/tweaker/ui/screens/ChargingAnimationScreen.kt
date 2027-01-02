// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import app.spectra.tweaker.i18n.trText
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.charging.ChargingAnimationManager
import app.spectra.tweaker.features.charging.ChargingBatteryReader
import app.spectra.tweaker.features.charging.ChargingOverlayContent
import app.spectra.tweaker.features.charging.ChargingStyle
import app.spectra.tweaker.features.charging.ChargingUiState
import app.spectra.tweaker.features.charging.parseChargingAccent
import app.spectra.tweaker.ui.m3e.*
import app.spectra.tweaker.ui.navigation.Screen
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.launch

/**
 * In-app preview. It calls the same [ChargingOverlayContent] as the real overlay, so the two can never
 * drift apart. Level, watts and time to full are live; demo values fill in what the device does not report.
 */
@Composable
private fun ChargingPreviewCard(
    style: ChargingStyle,
    accent: Color,
    showPct: Boolean,
    showInfo: Boolean,
) {
    val context = LocalContext.current
    val live by remember(context) { ChargingBatteryReader.flow(context) }
        .collectAsState(initial = ChargingUiState.demo(64))
    val state = remember(live) {
        val demo = ChargingUiState.demo(live.level.coerceAtLeast(1))
        demo.copy(
            plug = live.plug,
            watts = if (live.watts > 0f) live.watts else demo.watts,
            minutesToFull = if (live.minutesToFull > 0) live.minutesToFull else demo.minutesToFull,
            temperatureC = if (live.temperatureC.isNaN()) demo.temperatureC else live.temperatureC,
        )
    }

    Box(
        Modifier
            .fillMaxWidth()
            .height(400.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(Color.Black),
    ) {
        // Restart the entry animation whenever the style changes.
        key(style) {
            ChargingOverlayContent(
                style = style,
                accent = accent,
                state = state,
                showPercent = showPct,
                showInfo = showInfo,
                modifier = if (style.compact) Modifier.align(Alignment.TopCenter).padding(top = 20.dp) else Modifier,
            )
        }
    }
}

@Composable
fun ChargingAnimationScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val enabled by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_ENABLED, false).collectAsState(false)
    val styleKey by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_STYLE, ChargingStyle.Default.key)
        .collectAsState(ChargingStyle.Default.key)
    val colorHex by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_COLOR, "#FFD600").collectAsState("#FFD600")
    val duration by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_DURATION, 4).collectAsState(4)
    val showPct by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_SHOW_PCT, true).collectAsState(true)
    val showInfo by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_SHOW_INFO, true).collectAsState(true)
    val dynamicColor by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_DYNAMIC_COLOR, false).collectAsState(false)
    val tapDismiss by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_TAP_DISMISS, true).collectAsState(true)
    val onlyScreenOn by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_ONLY_SCREEN_ON, true).collectAsState(true)
    val lockscreen by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_LOCKSCREEN, true).collectAsState(true)
    val haptic by AppPreferences.get(AppPreferences.CHARGING_ANIMATION_HAPTIC, true).collectAsState(true)

    val style = ChargingStyle.fromKey(styleKey)
    val themePrimary = MaterialTheme.colorScheme.primary
    val accent = if (dynamicColor) themePrimary else parseChargingAccent(colorHex, themePrimary)

    var sliderVal by remember { mutableFloatStateOf(4f) }
    LaunchedEffect(duration) { sliderVal = duration.toFloat() }

    var hasOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasOverlay = Settings.canDrawOverlays(context)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    SpectraScaffold(
        title = "Charging Animation",
        subtitle = "Expressive plug-in overlay",
        pageKey = "charging_animation",
        onBack = { navController.popBackStack() },
        headerActions = {
            HeaderActionIcon(
                icon = Icons.Rounded.Settings,
                contentDescription = trText("Settings"),
                onClick = { navController.navigate(Screen.Settings.route) },
            )
        },
        contentBehindNavBar = true,
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = spectraNavBarContentPadding(),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Charging Animation",
                    subtitle = "Shows expressive animation when charger connects",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = Icons.Rounded.BatteryChargingFull,
                    statusActive = enabled,
                )
            }

            if (!hasOverlay) {
                item(key = "overlay_perm") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Layers,
                        title = "Overlay Permission Required",
                        subtitle = "Display Over Other Apps must be granted for the animation to appear.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { PermissionManager.openOverlaySettings(context) },
                    )
                }
            }

            item(key = "preview") {
                PetalSettingsSection(title = "Live Preview") {
                    ChargingPreviewCard(style = style, accent = accent, showPct = showPct, showInfo = showInfo)
                    Spacer(Modifier.height(12.dp))
                    PetalTonalButton(
                        onClick = {
                            if (!hasOverlay) {
                                PermissionManager.openOverlaySettings(context)
                            } else {
                                scope.launch { ChargingAnimationManager.showTest(context) }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Test on screen")
                    }
                }
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Animation Controls") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.BatteryChargingFull,
                            title = "Enable Charging Animation",
                            subtitle = "Show animation overlay when charger is connected",
                            checked = enabled,
                            onCheckedChange = {
                                if (!hasOverlay) {
                                    PermissionManager.openOverlaySettings(context)
                                } else {
                                    scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_ENABLED, it) }
                                }
                            },
                        )
                        slider(
                            icon = Icons.Rounded.Timer,
                            title = "Display Duration",
                            subtitle = "0s = Until unplugged",
                            valueLabel = if (sliderVal == 0f) "Until unplugged" else "${sliderVal.toInt()}s",
                            value = sliderVal,
                            onValueChange = {
                                sliderVal = it
                                scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_DURATION, it.toInt()) }
                            },
                            valueRange = 0f..15f,
                        )
                        toggle(
                            icon = Icons.Rounded.Percent,
                            title = "Show Battery Percentage",
                            subtitle = "Display current % inside the animation",
                            checked = showPct,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_SHOW_PCT, it) } },
                        )
                        toggle(
                            icon = Icons.Rounded.Speed,
                            title = "Show Charging Details",
                            subtitle = "Charging speed, watts, time to full and temperature",
                            checked = showInfo,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_SHOW_INFO, it) } },
                        )
                    }
                }
            }

            item(key = "style") {
                PetalSettingsSection(title = "Animation Style") {
                    PetalRowGroup {
                        ChargingStyle.entries.forEach { entry ->
                            radio(
                                icon = entry.icon,
                                title = entry.label,
                                subtitle = entry.description,
                                selected = style == entry,
                                onClick = { scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_STYLE, entry.key) } },
                            )
                        }
                    }
                }
            }

            item(key = "color") {
                PetalSettingsSection(title = "Animation Color") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Palette,
                            title = "Use Dynamic Color",
                            subtitle = "Match your wallpaper colors instead of a custom color",
                            checked = dynamicColor,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_DYNAMIC_COLOR, it) } },
                        )
                        if (!dynamicColor) {
                            row { pos, _ ->
                                PetalGroupContainerCard(position = pos) {
                                    SpectraColorPickerRow("Animation Color", colorHex) { hex ->
                                        scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_COLOR, hex) }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "behavior") {
                PetalSettingsSection(title = "Behavior") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.TouchApp,
                            title = "Tap or Swipe Up to Dismiss",
                            subtitle = "Full-screen styles only. The Pill never blocks touches.",
                            checked = tapDismiss,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_TAP_DISMISS, it) } },
                        )
                        toggle(
                            icon = Icons.Rounded.Visibility,
                            title = "Only When Screen Is On",
                            subtitle = "If you plug in with the screen off, show it when you wake the phone",
                            checked = onlyScreenOn,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_ONLY_SCREEN_ON, it) } },
                        )
                        toggle(
                            icon = Icons.Rounded.Vibration,
                            title = "Haptic Feedback",
                            subtitle = "A short tick when the animation appears",
                            checked = haptic,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_HAPTIC, it) } },
                        )
                        toggle(
                            icon = Icons.Rounded.Lock,
                            title = "Show on Lock Screen",
                            subtitle = "When the phone is locked, shows a full-screen version above the lock screen. It never unlocks the phone.",
                            checked = lockscreen,
                            onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.CHARGING_ANIMATION_LOCKSCREEN, it) } },
                        )
                    }
                }
            }

            item(key = "battery_impact") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Battery Impact",
                    subtitle = "The animation runs briefly (default 4 seconds), stops when you unplug or turn the screen off, and uses minimal battery.",
                    isError = false,
                )
            }
        }
    }
}
