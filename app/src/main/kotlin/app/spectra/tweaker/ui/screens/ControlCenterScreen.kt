// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens
import app.spectra.tweaker.i18n.trText
import app.spectra.tweaker.ui.m3e.PetalButton
import app.spectra.tweaker.ui.m3e.PetalTonalButton
import app.spectra.tweaker.ui.m3e.SpectraIcons

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.WindowManager
import android.widget.Toast
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.features.controlcenter.CC_STYLE_15
import app.spectra.tweaker.features.controlcenter.CC_STYLE_17
import app.spectra.tweaker.features.controlcenter.CcActions
import app.spectra.tweaker.features.controlcenter.CcDebugState
import app.spectra.tweaker.features.controlcenter.CcPrefs
import app.spectra.tweaker.features.controlcenter.CcTiles
import app.spectra.tweaker.features.systemsettings.SettingsNamespace
import app.spectra.tweaker.features.systemsettings.SystemSettingsRepository
import app.spectra.tweaker.features.volume.M3EStreamRow
import app.spectra.tweaker.features.volume.VOLUME_STYLE_ANDROID_15
import app.spectra.tweaker.features.volume.VOLUME_STYLE_ANDROID_17
import app.spectra.tweaker.ui.m3e.PetalDialog
import app.spectra.tweaker.services.SpectraAccessibilityService
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.ui.m3e.ExpressiveButtonGroup
import app.spectra.tweaker.ui.m3e.ExpressiveSegmentItem
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalInfoCard
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSettingsToggleRow
import app.spectra.tweaker.ui.m3e.PetalSlider
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraColorPickerRow
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import app.spectra.tweaker.utils.PermissionManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private fun hasWriteSettings(context: Context) = Settings.System.canWrite(context)

private fun hasDndAccess(context: Context) =
    (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).isNotificationPolicyAccessGranted

private fun openWriteSettings(context: Context) = context.startActivity(
    Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
)

private fun openDndSettings(context: Context) = context.startActivity(
    Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
)

@Composable
fun ControlCenterScreen(navController: NavController) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val enabled by AppPreferences.get(AppPreferences.CC_ENABLED, false).collectAsState(false)
    val style by AppPreferences.get(AppPreferences.CC_STYLE, CC_STYLE_17).collectAsState(CC_STYLE_17)
    val edgeZone by AppPreferences.get(AppPreferences.CC_EDGE_ZONE, true).collectAsState(true)
    val zoneSide by AppPreferences.get(AppPreferences.CC_ZONE_SIDE, CcPrefs.ZONE_SPLIT).collectAsState(CcPrefs.ZONE_SPLIT)
    val zoneWidth by AppPreferences.get(AppPreferences.CC_ZONE_WIDTH, 0.5f).collectAsState(0.5f)
    val zoneHeight by AppPreferences.get(AppPreferences.CC_ZONE_HEIGHT, 1f).collectAsState(1f)
    val coverQs by AppPreferences.get(AppPreferences.CC_COVER_QS, true).collectAsState(true)
    val coverKeyword by AppPreferences.get(AppPreferences.CC_COVER_KEYWORD, "").collectAsState("")
    val lockscreen by AppPreferences.get(AppPreferences.CC_LOCKSCREEN, false).collectAsState(false)
    val passThroughTouch by AppPreferences.get(AppPreferences.CC_PASSTHROUGH_TOUCH, false).collectAsState(false)
    val hideSystemShade by AppPreferences.get(AppPreferences.CC_HIDE_SYSTEM_SHADE, false).collectAsState(false)
    val blurDp by AppPreferences.get(AppPreferences.CC_BLUR_DP, 28f).collectAsState(28f)
    val dim by AppPreferences.get(AppPreferences.CC_DIM, 0.25f).collectAsState(0.25f)
    val theme by AppPreferences.get(AppPreferences.CC_THEME, CcPrefs.THEME_SYSTEM).collectAsState(CcPrefs.THEME_SYSTEM)
    val dynamic by AppPreferences.get(AppPreferences.CC_DYNAMIC, true).collectAsState(true)
    val savedColor by AppPreferences.get(AppPreferences.CC_COLOR, "#D0BCFF").collectAsState("#D0BCFF")
    val haptics by AppPreferences.get(AppPreferences.CC_HAPTICS, true).collectAsState(true)
    val showVolume by AppPreferences.get(AppPreferences.CC_SHOW_VOLUME, false).collectAsState(false)
    val showMedia by AppPreferences.get(AppPreferences.CC_SHOW_MEDIA, true).collectAsState(true)
    var confirmWriteSystem by remember { mutableStateOf(false) }

    val liveBlurAvailable = remember {
        !app.spectra.tweaker.features.controlcenter.CcSurfaceBlur.isSystemBlurDisabled(context)
    }
    var accessibilityOn by remember { mutableStateOf(PermissionManager.isAccessibilityEnabled(context)) }
    var writeSettings by remember { mutableStateOf(hasWriteSettings(context)) }
    var dndAccess by remember { mutableStateOf(hasDndAccess(context)) }
    var listenerOn by remember { mutableStateOf(PermissionManager.isNotificationListenerEnabled(context)) }
    val shizukuReady by ShizukuManager.readyFlow.collectAsState()
    val debugSavedSide by CcDebugState.savedZoneSide.collectAsState()
    val debugZoneAdded by CcDebugState.zoneWindowAdded.collectAsState()
    val debugLastPull by CcDebugState.lastPullStartPanel.collectAsState()
    val debugFirstFrameMs by CcDebugState.lastFirstFrameMs.collectAsState()
    val debugMaxGapMs by CcDebugState.lastLongestPullGapMs.collectAsState()
    val debugBlurPath by CcDebugState.blurPath.collectAsState()
    val debugPassThrough by CcDebugState.passThroughStatus.collectAsState()
    val debugSuppress by CcDebugState.suppressStatus.collectAsState()
    val debugUnmapped by CcDebugState.unmappedTileSpecs.collectAsState()
    val debugTouchesSeen by CcDebugState.stripTouchesSeen.collectAsState()
    val debugTouchesRejected by CcDebugState.stripTouchesRejected.collectAsState()
    val debugLastSysUi by CcDebugState.lastSystemUiEvent.collectAsState()
    val debugZoneBounds by CcDebugState.zoneBoundsText.collectAsState()
    val debugCrossBlur by CcDebugState.crossWindowBlurEnabled.collectAsState()
    LaunchedEffect(Unit) { ShizukuManager.refreshState() }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityOn = PermissionManager.isAccessibilityEnabled(context)
                writeSettings = hasWriteSettings(context)
                dndAccess = hasDndAccess(context)
                listenerOn = PermissionManager.isNotificationListenerEnabled(context)
                ShizukuManager.refreshState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    var showAdvanced by remember { mutableStateOf(false) }

    fun <T> save(key: androidx.datastore.preferences.core.Preferences.Key<T>, value: T) {
        scope.launch {
            AppPreferences.set(key, value)
            if (value == false && (key == AppPreferences.CC_ENABLED || key == AppPreferences.CC_HIDE_SYSTEM_SHADE)) {
                app.spectra.tweaker.features.controlcenter.CcShadeSuppressor.sync(context, false)
            }
        }
    }

    SpectraScaffold(
        title = "Control Center",
        subtitle = "Material 3 Expressive",
        pageKey = "control_center",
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
                    title = if (style == CC_STYLE_15) "Android 15 Control Center" else "Android 17 Control Center",
                    subtitle = "Live-blur quick settings that replace the system shade",
                    statusText = if (enabled && accessibilityOn) "Active" else "Disabled",
                    icon = SpectraIcons.GridView,
                    statusActive = enabled && accessibilityOn,
                )
            }

            item(key = "preview") {
                val previewDark = when (theme) {
                    CcPrefs.THEME_DARK -> true
                    CcPrefs.THEME_LIGHT -> false
                    else -> isSystemInDarkTheme()
                }
                var previewBrightness by remember { mutableStateOf(0.72f) }
                var previewWifi by remember { mutableStateOf(true) }
                var previewBt by remember { mutableStateOf(false) }
                var previewTorch by remember { mutableStateOf(false) }

                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    SpectraExpressiveTheme(
                        darkTheme = previewDark,
                        dynamicColor = dynamic,
                        customPrimaryHex = if (dynamic) "" else savedColor,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainer)
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            M3EStreamRow(
                                label = "Brightness",
                                icon = SpectraIcons.BrightnessMedium,
                                fraction = previewBrightness,
                                hapticsEnabled = haptics,
                                style = if (style == CC_STYLE_15) VOLUME_STYLE_ANDROID_15 else VOLUME_STYLE_ANDROID_17,
                                onChange = { previewBrightness = it },
                                onChangeFinished = {},
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                CcPreviewMiniTile(
                                    label = "Internet",
                                    icon = SpectraIcons.Wifi,
                                    on = previewWifi,
                                    is15 = style == CC_STYLE_15,
                                    modifier = Modifier.weight(2f),
                                    onClick = { previewWifi = !previewWifi },
                                )
                                CcPreviewMiniTile(
                                    label = "BT",
                                    icon = SpectraIcons.Bluetooth,
                                    on = previewBt,
                                    is15 = style == CC_STYLE_15,
                                    modifier = Modifier.weight(1f),
                                    onClick = { previewBt = !previewBt },
                                )
                                CcPreviewMiniTile(
                                    label = "Torch",
                                    icon = SpectraIcons.FlashlightOn,
                                    on = previewTorch,
                                    is15 = style == CC_STYLE_15,
                                    modifier = Modifier.weight(1f),
                                    onClick = { previewTorch = !previewTorch },
                                )
                            }
                        }
                    }
                }
            }

            if (!accessibilityOn) {
                item(key = "a11y_perm") {
                    PetalInfoCard(
                        icon = SpectraIcons.AccessibilityNew,
                        title = "Accessibility Service Required",
                        subtitle = "Hosts the overlay, detects the system shade and handles the Back gesture.",
                        isError = true,
                        actionLabel = "Enable",
                        onAction = { PermissionManager.openAccessibilitySettings(context) },
                    )
                }
            }

            item(key = "test") {
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PetalButton(
                            onClick = {
                                save(AppPreferences.CC_ENABLED, true)
                                SpectraAccessibilityService.instance?.openControlCenter()
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            enabled = accessibilityOn,
                        ) {
                            Icon(SpectraIcons.GridView, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Control Center", maxLines = 1)
                        }
                    }
                }
            }

            item(key = "sec_enable") {
                PetalSettingsSection(title = "Control Center") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = SpectraIcons.GridView,
                                title = "Enable Control Center",
                                subtitle = "Swipe down to open it instead of the system shade",
                                checked = enabled,
                                onCheckedChange = { save(AppPreferences.CC_ENABLED, it) },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = SpectraIcons.Layers,
                                title = "Hide system shade (Shizuku)",
                                subtitle = "Disables the stock shade while unlocked so it never flashes",
                                checked = hideSystemShade,
                                onCheckedChange = { save(AppPreferences.CC_HIDE_SYSTEM_SHADE, it) },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = SpectraIcons.Layers,
                                title = "Allow on Lock Screen",
                                subtitle = "Off keeps the system shade while the device is locked",
                                checked = lockscreen,
                                onCheckedChange = { save(AppPreferences.CC_LOCKSCREEN, it) },
                                position = pos,
                                variant = variant,
                            )
                        }
                    }
                }
            }

            item(key = "sec_style") {
                PetalSettingsSection(title = "Style") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem(CC_STYLE_17, "Android 17"),
                                    ExpressiveSegmentItem(CC_STYLE_15, "Android 15"),
                                ),
                                selectedId = if (style == CC_STYLE_15) CC_STYLE_15 else CC_STYLE_17,
                                onItemSelected = { save(AppPreferences.CC_STYLE, it) },
                            )
                        }
                    }
                }
            }

            item(key = "sec_zone") {
                PetalSettingsSection(title = "Swipe Zone") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Side", style = MaterialTheme.typography.labelLarge)
                            if (zoneSide == CcPrefs.ZONE_SPLIT) {
                                Text(
                                    "Swipe down on the left half for notifications, on the right half for the Control Center.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem(CcPrefs.ZONE_SPLIT, "Split"),
                                    ExpressiveSegmentItem(CcPrefs.ZONE_LEFT, "Left"),
                                    ExpressiveSegmentItem(CcPrefs.ZONE_RIGHT, "Right"),
                                    ExpressiveSegmentItem(CcPrefs.ZONE_FULL, "Full"),
                                ),
                                selectedId = zoneSide,
                                onItemSelected = { save(AppPreferences.CC_ZONE_SIDE, it) },
                            )
                            if (zoneSide == CcPrefs.ZONE_LEFT || zoneSide == CcPrefs.ZONE_RIGHT) {
                                Text("Width ${(zoneWidth * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                                PetalSlider(
                                    value = zoneWidth,
                                    onValueChange = { save(AppPreferences.CC_ZONE_WIDTH, it) },
                                    valueRange = 0.2f..1f,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            PetalSettingsToggleRow(
                                icon = SpectraIcons.Layers,
                                title = "Advanced & Diagnostics",
                                subtitle = "Edge zone tuning, Shizuku pass-through, and live debug stats",
                                checked = showAdvanced,
                                onCheckedChange = { showAdvanced = it },
                            )
                            if (showAdvanced) {
                                PetalSettingsToggleRow(
                                    icon = SpectraIcons.Layers,
                                    title = "Cover System Quick Settings",
                                    subtitle = "Closes the system shade the moment it appears and opens this one",
                                    checked = coverQs,
                                    onCheckedChange = { save(AppPreferences.CC_COVER_QS, it) },
                                )
                                PetalSettingsToggleRow(
                                    icon = SpectraIcons.Layers,
                                    title = "Edge Swipe Zone",
                                    subtitle = "A thin strip at the top of the screen that follows your finger",
                                    checked = edgeZone,
                                    onCheckedChange = { save(AppPreferences.CC_EDGE_ZONE, it) },
                                )
                                PetalSettingsToggleRow(
                                    icon = SpectraIcons.Layers,
                                    title = "Pass-through touch (Shizuku)",
                                    subtitle = "Reads top-edge pulls without an overlay; falls back to edge zone if unavailable",
                                    checked = passThroughTouch,
                                    onCheckedChange = { save(AppPreferences.CC_PASSTHROUGH_TOUCH, it) },
                                )
                                Text("Zone height ${(zoneHeight * 100).toInt()}% of status bar", style = MaterialTheme.typography.labelLarge)
                                PetalSlider(
                                    value = zoneHeight,
                                    onValueChange = { save(AppPreferences.CC_ZONE_HEIGHT, it) },
                                    valueRange = 0.5f..1.5f,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                androidx.compose.material3.TextField(
                                    value = coverKeyword,
                                    onValueChange = { save(AppPreferences.CC_COVER_KEYWORD, it) },
                                    label = { Text("Shade keyword (optional)") },
                                    supportingText = { Text("Only if your language or OEM labels the system shade differently") },
                                    singleLine = true,
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                                    colors = androidx.compose.material3.TextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                                        unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                                    ),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Text(
                                    "Debug: saved=$zoneSide (active=$debugSavedSide), window=${if (debugZoneAdded) "added" else "not added"} ($debugZoneBounds), touches=$debugTouchesSeen (rej=$debugTouchesRejected), last pull=$debugLastPull, firstFrame=${debugFirstFrameMs}ms, maxGap=${debugMaxGapMs}ms, blur=$debugBlurPath (crossBlur=$debugCrossBlur), passThrough=$debugPassThrough, suppress=$debugSuppress, lastSysUI=$debugLastSysUi${if (debugUnmapped.isNotEmpty()) ", unmapped=${debugUnmapped.joinToString(",")}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            item(key = "sec_look") {
                PetalSettingsSection(title = "Appearance") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Theme", style = MaterialTheme.typography.labelLarge)
                            ExpressiveButtonGroup(
                                items = listOf(
                                    ExpressiveSegmentItem(CcPrefs.THEME_SYSTEM, "System"),
                                    ExpressiveSegmentItem(CcPrefs.THEME_LIGHT, "Light"),
                                    ExpressiveSegmentItem(CcPrefs.THEME_DARK, "Dark"),
                                ),
                                selectedId = theme,
                                onItemSelected = { save(AppPreferences.CC_THEME, it) },
                            )
                            Text(
                                if (liveBlurAvailable) "Live blur is enabled ($debugBlurPath)."
                                else "Window blur is disabled in system developer options, so a static blurred screenshot is used.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text("Blur ${blurDp.toInt()} dp", style = MaterialTheme.typography.labelLarge)
                            PetalSlider(
                                value = blurDp,
                                onValueChange = { save(AppPreferences.CC_BLUR_DP, it) },
                                valueRange = 4f..60f,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text("Dim ${(dim * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                            PetalSlider(
                                value = dim,
                                onValueChange = { save(AppPreferences.CC_DIM, it) },
                                valueRange = 0f..0.8f,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = SpectraIcons.Palette,
                                title = "Dynamic Monet Colors",
                                subtitle = "Follow your wallpaper colors",
                                checked = dynamic,
                                onCheckedChange = { save(AppPreferences.CC_DYNAMIC, it) },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = SpectraIcons.Vibration,
                                title = "Haptic Feedback",
                                subtitle = "Tick on taps, drags and reorder",
                                checked = haptics,
                                onCheckedChange = { save(AppPreferences.CC_HAPTICS, it) },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = SpectraIcons.Tune,
                                title = "Volume Slider",
                                subtitle = "Show a media volume slider under brightness",
                                checked = showVolume,
                                onCheckedChange = { save(AppPreferences.CC_SHOW_VOLUME, it) },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = SpectraIcons.MusicNote,
                                title = "Media Card",
                                subtitle = "Now playing with controls (needs notification access)",
                                checked = showMedia,
                                onCheckedChange = { save(AppPreferences.CC_SHOW_MEDIA, it) },
                                position = pos,
                                variant = variant,
                            )
                        }
                    }
                }
            }

            if (!dynamic) {
                item(key = "sec_color") {
                    PetalSettingsSection(title = "Custom Accent Color") {
                        PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                            SpectraColorPickerRow(
                                label = "Accent Color",
                                colorHex = savedColor,
                                onColorChange = { save(AppPreferences.CC_COLOR, it) },
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            }

            item(key = "sec_perms") {
                PetalSettingsSection(title = "Tile Permissions") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PetalInfoCard(
                            icon = SpectraIcons.Tune,
                            title = if (shizukuReady) "Shizuku / ADB ready" else "Shizuku not connected",
                            subtitle = "Lets Wi-Fi, Bluetooth, mobile data, airplane mode, location and more toggle exactly like the system.",
                            isError = !shizukuReady,
                            actionLabel = if (shizukuReady) null else "Set up",
                            onAction = if (shizukuReady) null else {
                                { navController.navigate(app.spectra.tweaker.ui.navigation.Screen.Shizuku.route) { launchSingleTop = true } }
                            },
                        )
                        PetalInfoCard(
                            icon = SpectraIcons.Opacity,
                            title = if (writeSettings) "Modify system settings granted" else "Modify system settings needed",
                            subtitle = "Live brightness, auto-rotate and font scale.",
                            isError = !writeSettings,
                            actionLabel = if (writeSettings) null else "Grant",
                            onAction = if (writeSettings) null else { { openWriteSettings(context) } },
                        )
                        PetalInfoCard(
                            icon = SpectraIcons.Layers,
                            title = if (dndAccess) "Do Not Disturb access granted" else "Do Not Disturb access needed",
                            subtitle = "Needed for the Do Not Disturb tile without Shizuku.",
                            isError = !dndAccess,
                            actionLabel = if (dndAccess) null else "Grant",
                            onAction = if (dndAccess) null else { { openDndSettings(context) } },
                        )
                        PetalInfoCard(
                            icon = SpectraIcons.MusicNote,
                            title = if (listenerOn) "Notification access granted" else "Notification access needed",
                            subtitle = "Lets the media card read the current player.",
                            isError = !listenerOn,
                            actionLabel = if (listenerOn) null else "Grant",
                            onAction = if (listenerOn) null else {
                                {
                                    if (ShizukuManager.isReady()) {
                                        scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                            val ok = PermissionManager.grantNotificationListenerViaShizuku(context)
                                            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                                listenerOn = PermissionManager.isNotificationListenerEnabled(context)
                                                if (ok) {
                                                    Toast.makeText(context, trText("Notification access granted via Shizuku"), Toast.LENGTH_SHORT).show()
                                                } else {
                                                    PermissionManager.openNotificationListenerSettings(context)
                                                }
                                            }
                                        }
                                    } else {
                                        PermissionManager.openNotificationListenerSettings(context)
                                    }
                                }
                            },
                        )
                    }
                }
            }

            item(key = "sec_mirror") {
                PetalTonalButton(
                    onClick = {
                        scope.launch {
                            val (raw, source) = CcActions.readSystemQsTiles(context)
                            if (raw.isNullOrBlank()) {
                                val reason = if (ShizukuManager.isReady()) {
                                    "System Quick Settings list was empty or unavailable."
                                } else {
                                    "Could not read system Quick Settings (connect Shizuku or grant permission)."
                                }
                                Toast.makeText(context, trText(reason), Toast.LENGTH_LONG).show()
                                return@launch
                            }
                            val layout15 = CcTiles.fromSystemSpecsOrNull(raw, CC_STYLE_15)
                            val layout17 = CcTiles.fromSystemSpecsOrNull(raw, CC_STYLE_17)
                            if (layout15 == null || layout17 == null) {
                                Toast.makeText(
                                    context,
                                    trText("No supported Quick Settings tiles matched ($raw)."),
                                    Toast.LENGTH_LONG,
                                ).show()
                                return@launch
                            }
                            AppPreferences.set(AppPreferences.CC_LAYOUT_15, CcTiles.serialize(layout15))
                            AppPreferences.set(AppPreferences.CC_LAYOUT_17, CcTiles.serialize(layout17))
                            val names = layout17.take(4).joinToString(", ") { CcTiles.get(it.id)?.label ?: it.id }
                            val more = if (layout17.size > 4) " +${layout17.size - 4} more" else ""
                            Toast.makeText(
                                context,
                                trText("Copied ${layout17.size} tiles via $source: $names$more"),
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Copy tiles from system Quick Settings") }
            }

            item(key = "sec_write_system") {
                PetalTonalButton(
                    onClick = { confirmWriteSystem = true },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Use this layout for system Quick Settings") }
            }

            item(key = "sec_reset") {
                PetalTonalButton(
                    onClick = {
                        scope.launch {
                            AppPreferences.set(AppPreferences.CC_LAYOUT_15, "")
                            AppPreferences.set(AppPreferences.CC_LAYOUT_17, "")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) { Text("Reset tile layouts") }
            }
        }
    }

    if (confirmWriteSystem) {
        PetalDialog(
            onDismissRequest = { confirmWriteSystem = false },
            title = "Replace system Quick Settings tiles?",
            confirmText = "Replace",
            onConfirm = {
                confirmWriteSystem = false
                scope.launch {
                    val key = if (style == CC_STYLE_15) AppPreferences.CC_LAYOUT_15 else AppPreferences.CC_LAYOUT_17
                    val layout = CcTiles.parse(AppPreferences.get(key, "").first(), style)
                    val specs = CcTiles.toSystemSpecs(layout)
                    val msg = if (specs.isBlank()) "None of these tiles exist in system Quick Settings"
                    else SystemSettingsRepository.write(SettingsNamespace.SECURE, "sysui_qs_tiles", specs, context).message +
                        " - undo or restore it in System Tuner"
                    Toast.makeText(context, trText(msg), Toast.LENGTH_LONG).show()
                }
            },
        ) {
            Text(
                "Writes this Control Center layout to Android's own tile list (sysui_qs_tiles). Spectra-only tiles " +
                    "(lock, power, Private DNS) are skipped. Your current system list is backed up first. " +
                    "Samsung, Xiaomi and ColorOS may keep their own list and ignore this.",
            )
        }
    }
}

@Composable
private fun CcPreviewMiniTile(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    on: Boolean,
    is15: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val corner by animateDpAsState(
        targetValue = if (is15) 28.dp else if (on) 24.dp else 36.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "cc_preview_corner",
    )
    val bg by animateColorAsState(
        targetValue = if (on) scheme.primary else scheme.secondaryContainer,
        label = "cc_preview_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (on) scheme.onPrimary else scheme.onSecondaryContainer,
        label = "cc_preview_fg",
    )
    Row(
        modifier = modifier
            .height(64.dp)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        Icon(icon, contentDescription = label, tint = fg, modifier = Modifier.size(24.dp))
        if (label == "Internet") {
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1)
        }
    }
}
