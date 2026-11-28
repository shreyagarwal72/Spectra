// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.Tune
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
import com.coolappstore.spectra.ui.m3e.PetalGroupContainerCard
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraColorPickerRow
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.utils.PermissionManager
import kotlinx.coroutines.launch

@Composable
fun VolumeStylesScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val volumeStylesEnabled by AppPreferences.get(AppPreferences.VOLUME_STYLES_ENABLED, false).collectAsState(false)
    val savedStyle by AppPreferences.get(AppPreferences.VOLUME_STYLE, "Default").collectAsState("Default")
    val savedColor by AppPreferences.get(AppPreferences.VOLUME_COLOR, "#1C1C1E").collectAsState("#1C1C1E")
    val savedCorner by AppPreferences.get(AppPreferences.VOLUME_CORNER_RADIUS, 24f).collectAsState(24f)
    val savedOpacity by AppPreferences.get(AppPreferences.VOLUME_OPACITY, 0.92f).collectAsState(0.92f)
    val styles = listOf("Default", "Compact", "Pill", "Circular", "Minimal", "Expanded")
    var selected by remember { mutableIntStateOf(0) }
    LaunchedEffect(savedStyle) { selected = styles.indexOf(savedStyle).takeIf { it >= 0 } ?: 0 }
    var cornerRadius by remember { mutableFloatStateOf(24f) }
    LaunchedEffect(savedCorner) { cornerRadius = savedCorner }
    var opacity by remember { mutableFloatStateOf(0.92f) }
    LaunchedEffect(savedOpacity) { opacity = savedOpacity }

    var hasOverlay by remember { mutableStateOf(PermissionManager.hasOverlayPermission(context)) }
    var accessibilityEnabled by remember { mutableStateOf(PermissionManager.isAccessibilityEnabled(context)) }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlay = PermissionManager.hasOverlayPermission(context)
                accessibilityEnabled = PermissionManager.isAccessibilityEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    SpectraScaffold(
        title = "Volume Styles",
        subtitle = styles.getOrElse(selected) { "Default" },
        pageKey = "volume_styles",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Custom Volume Panel",
                    subtitle = "Override Android's default volume panel",
                    statusText = if (volumeStylesEnabled) "Active" else "Disabled",
                    icon = Icons.Rounded.Tune,
                    statusActive = volumeStylesEnabled,
                )
            }

            if (!hasOverlay) {
                item(key = "overlay_perm") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Layers,
                        title = "Display Over Other Apps Required",
                        subtitle = "Needed to render the custom volume panel overlay.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { PermissionManager.openOverlaySettings(context) },
                    )
                }
            }

            if (!accessibilityEnabled) {
                item(key = "a11y_perm") {
                    PetalInfoCard(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility Service Required",
                        subtitle = "Needed to intercept hardware volume key presses.",
                        isError = true,
                        actionLabel = "Enable",
                        onAction = { PermissionManager.openAccessibilitySettings(context) },
                    )
                }
            }

            item(key = "override") {
                PetalSettingsSection(title = "Volume Panel Override") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Tune,
                            title = "Enable Custom Volume Styles",
                            subtitle = "Override Android's default volume panel",
                            checked = volumeStylesEnabled,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.VOLUME_STYLES_ENABLED, it) }
                            },
                        )
                    }
                }
            }

            item(key = "style") {
                PetalSettingsSection(title = "Style") {
                    PetalRowGroup {
                        styles.forEachIndexed { i, style ->
                            val desc = when (style) {
                                "Default" -> "Uses Android's built-in volume panel"
                                "Compact" -> "Slim vertical bar on the right edge"
                                "Pill" -> "Rounded pill with smooth fill animation"
                                "Circular" -> "Compact circular indicator"
                                "Minimal" -> "Ultra-minimal bar, icon only"
                                "Expanded" -> "Full-width bar with seek slider"
                                else -> ""
                            }
                            radio(
                                icon = Icons.Rounded.Tune,
                                title = style,
                                subtitle = desc,
                                selected = selected == i,
                                onClick = {
                                    selected = i
                                    scope.launch { AppPreferences.set(AppPreferences.VOLUME_STYLE, style) }
                                },
                            )
                        }
                    }
                }
            }

            item(key = "appearance") {
                PetalSettingsSection(title = "Appearance") {
                    PetalRowGroup {
                        row { pos, _ ->
                            PetalGroupContainerCard(position = pos) {
                                SpectraColorPickerRow("Panel Background Color", savedColor) {
                                    scope.launch { AppPreferences.set(AppPreferences.VOLUME_COLOR, it) }
                                }
                            }
                        }
                        slider(
                            icon = Icons.Rounded.RoundedCorner,
                            title = "Corner Radius",
                            valueLabel = "${cornerRadius.toInt()}dp",
                            value = cornerRadius,
                            onValueChange = {
                                cornerRadius = it
                                scope.launch { AppPreferences.set(AppPreferences.VOLUME_CORNER_RADIUS, it) }
                            },
                            valueRange = 0f..64f,
                        )
                        slider(
                            icon = Icons.Rounded.Opacity,
                            title = "Opacity",
                            valueLabel = "${(opacity * 100).toInt()}%",
                            value = opacity,
                            onValueChange = {
                                opacity = it
                                scope.launch { AppPreferences.set(AppPreferences.VOLUME_OPACITY, it) }
                            },
                            valueRange = 0.2f..1f,
                        )
                    }
                }
            }
        }
    }
}
