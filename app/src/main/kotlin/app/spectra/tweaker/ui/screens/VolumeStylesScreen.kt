// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Intent
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.volume.M3EChevronButton
import app.spectra.tweaker.features.volume.M3EOfficialActions
import app.spectra.tweaker.features.volume.M3EStreamRow
import app.spectra.tweaker.features.volume.M3EVolumeBar
import app.spectra.tweaker.features.powermenu.PowerMenuLauncher
import app.spectra.tweaker.features.volume.VOLUME_STYLE_ANDROID_15
import app.spectra.tweaker.features.volume.VOLUME_STYLE_ANDROID_17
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
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.launch

@Composable
fun VolumeStylesScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val volumeStylesEnabled by AppPreferences.get(AppPreferences.VOLUME_STYLES_ENABLED, false).collectAsState(false)
    val panelStyle by AppPreferences.get(AppPreferences.VOLUME_STYLE, VOLUME_STYLE_ANDROID_17).collectAsState(VOLUME_STYLE_ANDROID_17)
    val edge by AppPreferences.get(AppPreferences.VOLUME_EDGE, "right").collectAsState("right")
    val timeoutMs by AppPreferences.get(AppPreferences.VOLUME_TIMEOUT_MS, 2500L).collectAsState(2500L)
    val useDynamicColor by AppPreferences.get(AppPreferences.VOLUME_USE_DYNAMIC_COLOR, true).collectAsState(true)
    val savedColor by AppPreferences.get(AppPreferences.VOLUME_COLOR, "#D0BCFF").collectAsState("#D0BCFF")
    val hapticsEnabled by AppPreferences.get(AppPreferences.VOLUME_HAPTICS, true).collectAsState(true)
    val moreOptionsDefault by AppPreferences.get(AppPreferences.VOLUME_MORE_OPTIONS, false).collectAsState(false)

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
        subtitle = "Material 3 Expressive",
        pageKey = "volume_styles",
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
                    title = if (panelStyle == VOLUME_STYLE_ANDROID_15) "Android 15 M3E Panel" else "Android 17 M3E Panel",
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

            item(key = "preview") {
                // Interactive preview: mirrors the real collapsed pill, ringer drawer, expanded stream sliders & custom colors.
                var previewMedia by remember { mutableFloatStateOf(0.65f) }
                var previewRing by remember { mutableFloatStateOf(0.5f) }
                var previewNotif by remember { mutableFloatStateOf(0.4f) }
                var previewAlarm by remember { mutableFloatStateOf(0.8f) }
                var previewRinger by remember { mutableIntStateOf(AudioManager.RINGER_MODE_NORMAL) }
                var previewCaption by remember { mutableStateOf(false) }
                var previewExpanded by remember { mutableStateOf(false) }

                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        ExpressiveButtonGroup(
                            items = listOf(
                                ExpressiveSegmentItem("pill", "Side Pill"),
                                ExpressiveSegmentItem("full", "Full Panel"),
                            ),
                            selectedId = if (previewExpanded) "full" else "pill",
                            onItemSelected = { previewExpanded = it == "full" },
                        )

                        SpectraExpressiveTheme(
                            dynamicColor = useDynamicColor,
                            customPrimaryHex = if (useDynamicColor) "" else savedColor,
                        ) {
                            AnimatedContent(
                                targetState = previewExpanded,
                                transitionSpec = { fadeIn().togetherWith(fadeOut()) },
                                label = "volume_preview_mode",
                            ) { expanded ->
                                if (!expanded) {
                                    M3EVolumeBar(
                                        style = panelStyle,
                                        mediaFraction = previewMedia,
                                        ringerMode = previewRinger,
                                        hapticsEnabled = hapticsEnabled,
                                        captionOn = previewCaption,
                                        onCaptionClick = { previewCaption = !previewCaption },
                                        onMediaChange = { previewMedia = it },
                                        onMediaChangeFinished = {},
                                        onInteractionStart = {},
                                        onRingerClick = {
                                            previewRinger = when (previewRinger) {
                                                AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
                                                AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
                                                else -> AudioManager.RINGER_MODE_NORMAL
                                            }
                                        },
                                        onRingerModeSelect = { previewRinger = it },
                                        onExpandClick = { previewExpanded = true },
                                    )
                                } else {
                                    var previewMore by remember { mutableStateOf(false) }
                                    var previewCall by remember { mutableFloatStateOf(0.25f) }
                                    val ringMuted = previewRinger != AudioManager.RINGER_MODE_NORMAL
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(28.dp))
                                            .background(MaterialTheme.colorScheme.surfaceContainer)
                                            .padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        // Pixel "Audio will play on / This phone" header + squircle output chip
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(
                                                    "Audio will play on",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                Text(
                                                    "This phone",
                                                    style = MaterialTheme.typography.titleLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(RoundedCornerShape(18.dp))
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Smartphone,
                                                    contentDescription = "Output device",
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(24.dp),
                                                )
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Bottom,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            M3EStreamRow(
                                                label = "Media",
                                                icon = Icons.Rounded.MusicNote,
                                                fraction = previewMedia,
                                                hapticsEnabled = hapticsEnabled,
                                                style = panelStyle,
                                                modifier = Modifier.weight(1f),
                                                onChange = { previewMedia = it },
                                                onChangeFinished = {},
                                            )
                                            M3EChevronButton(
                                                expanded = previewMore,
                                                hapticsEnabled = hapticsEnabled,
                                                onClick = { previewMore = !previewMore },
                                                modifier = Modifier.padding(bottom = 6.dp),
                                            )
                                        }
                                        M3EStreamRow(
                                            label = "Call",
                                            icon = Icons.Rounded.PhoneInTalk,
                                            fraction = previewCall,
                                            hapticsEnabled = hapticsEnabled,
                                            style = panelStyle,
                                            onChange = { previewCall = it },
                                            onChangeFinished = {},
                                        )
                                        M3EStreamRow(
                                            label = "Ring",
                                            icon = if (ringMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications,
                                            fraction = if (ringMuted) 0f else previewRing,
                                            hapticsEnabled = hapticsEnabled,
                                            style = panelStyle,
                                            onChange = {
                                                previewRinger = AudioManager.RINGER_MODE_NORMAL
                                                previewRing = it
                                            },
                                            onChangeFinished = {},
                                        )
                                        M3EStreamRow(
                                            label = "Notification",
                                            icon = if (ringMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications,
                                            fraction = previewNotif,
                                            hapticsEnabled = hapticsEnabled,
                                            style = panelStyle,
                                            enabled = !ringMuted,
                                            onChange = { previewNotif = it },
                                            onChangeFinished = {},
                                        )
                                        if (ringMuted) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Info,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    "Unavailable because ring is muted",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        M3EStreamRow(
                                            label = "Alarm",
                                            icon = Icons.Rounded.Alarm,
                                            fraction = previewAlarm,
                                            hapticsEnabled = hapticsEnabled,
                                            style = panelStyle,
                                            onChange = { previewAlarm = it },
                                            onChangeFinished = {},
                                        )
                                        M3EOfficialActions(
                                            captionOn = previewCaption,
                                            hapticsEnabled = hapticsEnabled,
                                            onDeviceSettings = {},
                                            onCaption = { previewCaption = !previewCaption },
                                            onSettings = {},
                                            onDone = { previewExpanded = false },
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                                modifier = Modifier.weight(1f).height(52.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                enabled = hasOverlay,
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Test volume", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = { PowerMenuLauncher.showOrToast(context, "test") },
                                modifier = Modifier.weight(1f).height(52.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                enabled = hasOverlay || accessibilityEnabled,
                            ) {
                                Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Power menu", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            item(key = "power_trigger") {
                PowerMenuTriggerSection()
            }

            item(key = "sec_enable") {
                PetalSettingsSection(title = "Overlay Service") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.Tune,
                                title = "Enable M3E Volume Panel",
                                subtitle = "Replaces the system volume panel",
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
                                subtitle = "Tick when dragging or tapping",
                                checked = hapticsEnabled,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.VOLUME_HAPTICS, it) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.UnfoldMore,
                                title = "Open More Options by Default",
                                subtitle = "Off keeps the panel compact; expand it from the panel any time",
                                checked = moreOptionsDefault,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.VOLUME_MORE_OPTIONS, it) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                    }
                }
            }

            item(key = "sec_panel_style") {
                PetalSettingsSection(title = "Slider Style") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem(VOLUME_STYLE_ANDROID_17, "Android 17"),
                                    ExpressiveSegmentItem(VOLUME_STYLE_ANDROID_15, "Android 15"),
                                ),
                                selectedId = if (panelStyle == VOLUME_STYLE_ANDROID_15) VOLUME_STYLE_ANDROID_15 else VOLUME_STYLE_ANDROID_17,
                                onItemSelected = { scope.launch { AppPreferences.set(AppPreferences.VOLUME_STYLE, it) } },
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
                                subtitle = "Follow your wallpaper colors",
                                checked = useDynamicColor,
                                onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.VOLUME_USE_DYNAMIC_COLOR, it) } },
                                position = pos,
                                variant = variant,
                            )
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
