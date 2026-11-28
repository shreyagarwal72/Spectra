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
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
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
import com.coolappstore.spectra.features.navbar.NavBarOverlayService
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
fun NavBarOverlayScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    val enabled by AppPreferences.get(AppPreferences.NAVBAR_OVERLAY_ENABLED, false).collectAsState(false)
    val useAccessibility by AppPreferences.get(AppPreferences.NAVBAR_USE_ACCESSIBILITY, false).collectAsState(false)
    val savedStyle by AppPreferences.get(AppPreferences.NAVBAR_STYLE, "Minimal Pill").collectAsState("Minimal Pill")
    val savedPillColor by AppPreferences.get(AppPreferences.NAVBAR_PILL_COLOR, "#FFFFFF").collectAsState("#FFFFFF")
    val savedOpacity by AppPreferences.get(AppPreferences.NAVBAR_PILL_OPACITY, 0.8f).collectAsState(0.8f)
    val savedHeight by AppPreferences.get(AppPreferences.NAVBAR_HEIGHT, 48f).collectAsState(48f)
    val savedXPos by AppPreferences.get(AppPreferences.NAVBAR_X_POSITION, 0f).collectAsState(0f)
    val savedYPos by AppPreferences.get(AppPreferences.NAVBAR_Y_POSITION, 0f).collectAsState(0f)

    val styles = listOf(
        "Solid Pill" to "Fully opaque pill — always visible",
        "Minimal Pill" to "Small semi-transparent gesture pill",
        "Blurred Pill" to "Frosted blur effect behind the pill",
        "Colored" to "Solid colored bar across full width",
        "Classic Buttons" to "Back • Home • Recents buttons",
        "Gradient" to "Fades out at the edges",
        "Neon Glow" to "Glowing line effect",
        "Dot Indicators" to "Three dots navigation style",
    )
    var selectedStyle by remember { mutableIntStateOf(0) }
    LaunchedEffect(savedStyle) { selectedStyle = styles.indexOfFirst { it.first == savedStyle }.takeIf { it >= 0 } ?: 0 }
    var opacity by remember { mutableFloatStateOf(0.8f) }
    LaunchedEffect(savedOpacity) { opacity = savedOpacity }
    var height by remember { mutableFloatStateOf(48f) }
    LaunchedEffect(savedHeight) { height = savedHeight }
    var xPos by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(savedXPos) { xPos = savedXPos }
    var yPos by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(savedYPos) { yPos = savedYPos }
    var hasOverlay by remember { mutableStateOf(PermissionManager.hasOverlayPermission(context)) }
    val accessibilityActive by remember { mutableStateOf(PermissionManager.isAccessibilityEnabled(context)) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hasOverlay = PermissionManager.hasOverlayPermission(context)
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    SpectraScaffold(
        title = "Custom Nav Bar",
        subtitle = styles.getOrElse(selectedStyle) { styles[0] }.first,
        pageKey = "navbar_overlay",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Custom Navigation Bar",
                    subtitle = "Draw an expressive custom pill or button bar",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = Icons.Rounded.Navigation,
                    statusActive = enabled,
                )
            }

            if (!hasOverlay) {
                item(key = "overlay_perm") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Layers,
                        title = "Overlay Permission Required",
                        subtitle = "Custom Nav Bar needs the Display Over Other Apps permission.",
                        isError = true,
                        actionLabel = "Grant",
                        onAction = { PermissionManager.openOverlaySettings(context) },
                    )
                }
            }

            item(key = "controls") {
                PetalSettingsSection(title = "Nav Bar Overlay") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Navigation,
                            title = "Enable Nav Bar Overlay",
                            subtitle = "Draw a custom navigation bar overlay",
                            checked = enabled,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.NAVBAR_OVERLAY_ENABLED, it) }
                                if (it) NavBarOverlayService.start(context) else NavBarOverlayService.stop(context)
                            },
                        )
                        toggle(
                            icon = Icons.Rounded.AccessibilityNew,
                            title = "Use Accessibility Mode",
                            subtitle = "No overlay permission needed — uses Accessibility Service",
                            checked = useAccessibility,
                            onCheckedChange = {
                                scope.launch { AppPreferences.set(AppPreferences.NAVBAR_USE_ACCESSIBILITY, it) }
                                if (it && !accessibilityActive) PermissionManager.openAccessibilitySettings(context)
                            },
                        )
                    }
                }
            }

            if (useAccessibility && !accessibilityActive) {
                item(key = "a11y_warn") {
                    PetalInfoCard(
                        icon = Icons.Rounded.AccessibilityNew,
                        title = "Accessibility Required",
                        subtitle = "Enable the Accessibility Service to use this mode.",
                        isError = true,
                        actionLabel = "Enable",
                        onAction = { PermissionManager.openAccessibilitySettings(context) },
                    )
                }
            }

            item(key = "style") {
                PetalSettingsSection(title = "Style") {
                    PetalRowGroup {
                        styles.forEachIndexed { i, (style, desc) ->
                            radio(
                                icon = Icons.Rounded.Palette,
                                title = style,
                                subtitle = desc,
                                selected = selectedStyle == i,
                                onClick = {
                                    selectedStyle = i
                                    scope.launch { AppPreferences.set(AppPreferences.NAVBAR_STYLE, style) }
                                    if (enabled) NavBarOverlayService.start(context)
                                },
                            )
                        }
                    }
                }
            }

            item(key = "color") {
                PetalSettingsSection(title = "Pill / Bar Color") {
                    PetalRowGroup {
                        row { pos, _ ->
                            PetalGroupContainerCard(position = pos) {
                                SpectraColorPickerRow("Color", savedPillColor) {
                                    scope.launch { AppPreferences.set(AppPreferences.NAVBAR_PILL_COLOR, it) }
                                    if (enabled) NavBarOverlayService.start(context)
                                }
                            }
                        }
                    }
                }
            }

            item(key = "size") {
                PetalSettingsSection(title = "Size & Opacity") {
                    PetalRowGroup {
                        slider(
                            icon = Icons.Rounded.Opacity,
                            title = "Opacity",
                            valueLabel = "${(opacity * 100).toInt()}%",
                            value = opacity,
                            onValueChange = {
                                opacity = it
                                scope.launch { AppPreferences.set(AppPreferences.NAVBAR_PILL_OPACITY, it) }
                                if (enabled) NavBarOverlayService.update(context)
                            },
                            valueRange = 0.1f..1f,
                        )
                        slider(
                            icon = Icons.Rounded.Height,
                            title = "Height",
                            valueLabel = "${height.toInt()}dp",
                            value = height,
                            onValueChange = {
                                height = it
                                scope.launch { AppPreferences.set(AppPreferences.NAVBAR_HEIGHT, it) }
                                if (enabled) NavBarOverlayService.update(context)
                            },
                            valueRange = 24f..120f,
                        )
                    }
                }
            }

            item(key = "position") {
                PetalSettingsSection(title = "Position") {
                    PetalRowGroup {
                        slider(
                            icon = Icons.Rounded.SwapHoriz,
                            title = "X Offset",
                            subtitle = "← left  |  right →",
                            valueLabel = "${xPos.toInt()}px",
                            value = xPos,
                            onValueChange = {
                                xPos = it
                                scope.launch { AppPreferences.set(AppPreferences.NAVBAR_X_POSITION, it) }
                                if (enabled) NavBarOverlayService.update(context)
                            },
                            valueRange = -500f..500f,
                        )
                        slider(
                            icon = Icons.Rounded.SwapVert,
                            title = "Y Offset",
                            subtitle = "↑ up  |  down ↓",
                            valueLabel = "${yPos.toInt()}px",
                            value = yPos,
                            onValueChange = {
                                yPos = it
                                scope.launch { AppPreferences.set(AppPreferences.NAVBAR_Y_POSITION, it) }
                                if (enabled) NavBarOverlayService.update(context)
                            },
                            valueRange = -300f..300f,
                        )
                        action(
                            icon = Icons.Rounded.CenterFocusStrong,
                            title = "Reset to Center",
                            subtitle = "Restore X and Y offsets to 0",
                            actionLabel = "Reset",
                            onClick = {
                                xPos = 0f
                                yPos = 0f
                                scope.launch {
                                    AppPreferences.set(AppPreferences.NAVBAR_X_POSITION, 0f)
                                    AppPreferences.set(AppPreferences.NAVBAR_Y_POSITION, 0f)
                                }
                                if (enabled) NavBarOverlayService.update(context)
                            },
                        )
                    }
                }
            }

            item(key = "tip") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "System Navigation Tip",
                    subtitle = "If the system gesture pill overlaps your custom pill, use the 'Solid Pill' style and set Y Offset to positive to push it above the system nav area.",
                    isError = false,
                )
            }
        }
    }
}
