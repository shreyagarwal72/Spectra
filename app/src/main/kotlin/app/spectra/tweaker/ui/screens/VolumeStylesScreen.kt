// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.volume.PerAppVolumeManager
import app.spectra.tweaker.features.volume.PowerMenuOverlayService
import app.spectra.tweaker.features.volume.VolumeOverlayService
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSettingsToggleRow
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraColorPickerRow
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.launch

@Composable
fun VolumeStylesScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val volumeStylesEnabled by AppPreferences.get(AppPreferences.VOLUME_STYLES_ENABLED, false).collectAsState(false)
    val edge by AppPreferences.get(AppPreferences.VOLUME_EDGE, "right").collectAsState("right")
    val timeoutMs by AppPreferences.get(AppPreferences.VOLUME_TIMEOUT_MS, 2500L).collectAsState(2500L)
    val useDynamicColor by AppPreferences.get(AppPreferences.VOLUME_USE_DYNAMIC_COLOR, true).collectAsState(true)
    val savedColor by AppPreferences.get(AppPreferences.VOLUME_COLOR, "#D0BCFF").collectAsState("#D0BCFF")
    val cornerRadius by AppPreferences.get(AppPreferences.VOLUME_CORNER_RADIUS, 28f).collectAsState(28f)
    val opacity by AppPreferences.get(AppPreferences.VOLUME_OPACITY, 0.92f).collectAsState(0.92f)
    val hapticsEnabled by AppPreferences.get(AppPreferences.VOLUME_HAPTICS, true).collectAsState(true)
    val showLiveCaption by AppPreferences.get(AppPreferences.VOLUME_SHOW_LIVE_CAPTION, true).collectAsState(true)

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
        title = "Volume & Power",
        subtitle = "Android 17 Material 3 Expressive",
        pageKey = "volume_styles",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = "Android 17 M3E Panel",
                    subtitle = "Interactive expressive volume bar, multi-stream sheet & 2x2 power menu",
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
                        subtitle = "Needed to render the M3E volume & power overlays.",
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

            if (!PerAppVolumeManager.isShizukuReady()) {
                item(key = "shizuku_perm") {
                    PetalInfoCard(
                        icon = Icons.Rounded.MusicNote,
                        title = "Shizuku for Per-App Volume",
                        subtitle = "Start Shizuku to control individual app volumes in the expanded sheet.",
                        isError = false,
                        actionLabel = "Grant",
                        onAction = { PermissionManager.requestShizukuPermission(context) },
                    )
                }
            }

            item(key = "preview") {
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        // Mini live M3E Volume Bar preview
                        Surface(
                            shape = RoundedCornerShape(cornerRadius.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = opacity),
                            tonalElevation = 4.dp,
                            modifier = Modifier.width(56.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Rounded.Notifications, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                                }
                                Box(
                                    modifier = Modifier.width(34.dp).height(110.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
                                    contentAlignment = Alignment.BottomCenter,
                                ) {
                                    Icon(
                                        Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp).size(16.dp),
                                    )
                                    Box(
                                        modifier = Modifier.fillMaxWidth().fillMaxHeight(0.65f).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                                if (showLiveCaption) {
                                    Icon(Icons.Rounded.ClosedCaption, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                                }
                                Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Button(
                                onClick = {
                                    scope.launch {
                                        if (!volumeStylesEnabled) {
                                            AppPreferences.set(AppPreferences.VOLUME_STYLES_ENABLED, true)
                                        }
                                        context.startService(Intent(context, VolumeOverlayService::class.java))
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                enabled = hasOverlay,
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("  Test Volume", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = {
                                    context.startService(Intent(context, PowerMenuOverlayService::class.java))
                                },
                                modifier = Modifier.weight(1f),
                                enabled = hasOverlay,
                            ) {
                                Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Text("  Power Menu", maxLines = 1)
                            }
                        }
                    }
                }
            }

            item(key = "sec_enable") {
                PetalSettingsSection(title = "Overlay Service") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.Tune,
                                title = "Enable M3E Volume Panel",
                                subtitle = "Replace system volume panel with Android 17 M3E bar",
                                checked = volumeStylesEnabled,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.VOLUME_STYLES_ENABLED, it) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.Vibration,
                                title = "Haptic Feedback",
                                subtitle = "Subtle tick when dragging or tapping controls",
                                checked = hapticsEnabled,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.VOLUME_HAPTICS, it) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.ClosedCaption,
                                title = "Show Live Caption Button",
                                subtitle = "Quick toggle in collapsed bar & expanded sheet",
                                checked = showLiveCaption,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.VOLUME_SHOW_LIVE_CAPTION, it) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                    }
                }
            }

            item(key = "sec_placement") {
                PetalSettingsSection(title = "Placement & Timing") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text("Screen Edge", style = MaterialTheme.typography.labelLarge)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("left", "Left"),
                                    ExpressiveSegmentItem("right", "Right"),
                                ),
                                selectedId = edge,
                                onItemSelected = { scope.launch { AppPreferences.set(AppPreferences.VOLUME_EDGE, it) } },
                            )

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Text("Auto-Dismiss Timeout", style = MaterialTheme.typography.labelLarge)
                            }
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem("1500", "1.5s"),
                                    ExpressiveSegmentItem("2500", "2.5s"),
                                    ExpressiveSegmentItem("4000", "4s"),
                                    ExpressiveSegmentItem("6000", "6s"),
                                ),
                                selectedId = timeoutMs.toString(),
                                onItemSelected = { id ->
                                    scope.launch { AppPreferences.set(AppPreferences.VOLUME_TIMEOUT_MS, id.toLongOrNull() ?: 2500L) }
                                },
                            )
                        }
                    }
                }
            }

            item(key = "sec_style") {
                PetalSettingsSection(title = "Appearance") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.Palette,
                                title = "Dynamic Monet Colors",
                                subtitle = "Match wallpaper & system Material You palette",
                                checked = useDynamicColor,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.VOLUME_USE_DYNAMIC_COLOR, it) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, _ ->
                            PetalGroupContainerCard(position = pos) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Corner Radius: ${cornerRadius.toInt()} dp", style = MaterialTheme.typography.labelLarge)
                                    app.spectra.tweaker.ui.m3e.PetalSlider(
                                        value = cornerRadius,
                                        onValueChange = { scope.launch { AppPreferences.set(AppPreferences.VOLUME_CORNER_RADIUS, it) } },
                                        valueRange = 12f..36f,
                                    )
                                }
                            }
                        }
                        row { pos, _ ->
                            PetalGroupContainerCard(position = pos) {
                                Column(Modifier.padding(16.dp)) {
                                    Text("Panel Opacity: ${(opacity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                                    app.spectra.tweaker.ui.m3e.PetalSlider(
                                        value = opacity,
                                        onValueChange = { scope.launch { AppPreferences.set(AppPreferences.VOLUME_OPACITY, it) } },
                                        valueRange = 0.55f..1f,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!useDynamicColor) {
                item(key = "sec_color") {
                    PetalSettingsSection(title = "Custom Accent Color") {
                        PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                            SpectraColorPickerRow(
                                label = "Accent Color",
                                colorHex = savedColor,
                                onColorChange = { hex -> scope.launch { AppPreferences.set(AppPreferences.VOLUME_COLOR, hex) } },
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
