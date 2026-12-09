// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.content.Intent
import android.provider.Settings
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.pixelui.PixelActionCornersOverlay
import app.spectra.tweaker.features.pixelui.PixelClipboardOverlay
import app.spectra.tweaker.features.pixelui.PixelCutoutRimOverlay
import app.spectra.tweaker.features.pixelui.PixelExtrasConfig
import app.spectra.tweaker.features.pixelui.PixelExtrasPrefs
import app.spectra.tweaker.features.pixelui.PixelPrivacyChip
import app.spectra.tweaker.features.pixelui.PixelQuickNoteOverlay
import app.spectra.tweaker.features.pixelui.PixelRotationOverlay
import app.spectra.tweaker.features.pixelui.PixelScreenRecordOverlay
import app.spectra.tweaker.features.pixelui.PixelScreenshotOverlay
import app.spectra.tweaker.features.pixelui.PixelStandbyActivity
import app.spectra.tweaker.features.volume.PixelMediaOutputSheet
import app.spectra.tweaker.services.SpectraAccessibilityService
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSettingsToggleRow
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun PixelExtrasScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showOutput by remember { mutableStateOf(false) }
    var cfg by remember { mutableStateOf(PixelExtrasPrefs.load(context)) }
    fun updateCfg(transform: (PixelExtrasConfig) -> PixelExtrasConfig) {
        val next = transform(cfg)
        cfg = next
        PixelExtrasPrefs.save(context, next)
    }

    Box(Modifier.fillMaxSize()) {
        SpectraScaffold(
            title = "Pixel SystemUI Suite",
            subtitle = "Android 17 Overlays",
            pageKey = "pixel_extras",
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
                        title = "Pixel Android 17 Overlays",
                        subtitle = "Real-time system triggers & Pixel floating UI overlays",
                        statusText = if (SpectraAccessibilityService.instance != null) "Active" else "Enable Service",
                        icon = Icons.Rounded.AutoAwesome,
                        statusActive = SpectraAccessibilityService.instance != null,
                    )
                }

                item(key = "auto_triggers") {
                    PetalSettingsSection(title = "Automatic Pixel Triggers") {
                        PetalRowGroup {
                            row { pos, variant ->
                                PetalSettingsToggleRow(
                                    icon = Icons.Rounded.Videocam,
                                    title = "Auto Privacy Chip",
                                    subtitle = "Show top-right pill when camera or mic is active",
                                    checked = cfg.autoPrivacyChip,
                                    onCheckedChange = { on -> updateCfg { it.copy(autoPrivacyChip = on) } },
                                    position = pos,
                                    variant = variant,
                                )
                            }
                            row { pos, variant ->
                                PetalSettingsToggleRow(
                                    icon = Icons.Rounded.Face,
                                    title = "Auto Cutout Scanning Rim",
                                    subtitle = "Pulse camera cutout ring whenever camera opens",
                                    checked = cfg.autoCutoutRim,
                                    onCheckedChange = { on -> updateCfg { it.copy(autoCutoutRim = on) } },
                                    position = pos,
                                    variant = variant,
                                )
                            }
                            row { pos, variant ->
                                PetalSettingsToggleRow(
                                    icon = Icons.Rounded.ScreenRotation,
                                    title = "Auto Rotate-Suggestion Pill",
                                    subtitle = "Suggest rotation when tilted while Auto-Rotate is off",
                                    checked = cfg.autoRotatePill,
                                    onCheckedChange = { on -> updateCfg { it.copy(autoRotatePill = on) } },
                                    position = pos,
                                    variant = variant,
                                )
                            }
                            row { pos, variant ->
                                PetalSettingsToggleRow(
                                    icon = Icons.Rounded.Bedtime,
                                    title = "StandBy Clock on Charge",
                                    subtitle = "Launch StandBy clock when plugged in while locked",
                                    checked = cfg.standbyOnCharge,
                                    onCheckedChange = { on -> updateCfg { it.copy(standbyOnCharge = on) } },
                                    position = pos,
                                    variant = variant,
                                )
                            }
                        }
                    }
                }

                item(key = "overlays") {
                    PetalSettingsSection(title = "Floating Overlays") {
                        PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { PixelClipboardOverlay.copyAndShow(context, "Copied from Spectra Pixel Clipboard") },
                                        modifier = Modifier.weight(1f).height(50.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Clipboard", maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            val a11y = SpectraAccessibilityService.instance
                                            if (a11y != null) {
                                                PixelScreenshotOverlay.captureAndShow(a11y)
                                            } else {
                                                PixelScreenshotOverlay.showPreview(context, null, null)
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(50.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                    ) {
                                        Icon(Icons.Rounded.Screenshot, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Screenshot", maxLines = 1)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    FilledTonalButton(
                                        onClick = {
                                            PixelPrivacyChip.show(context, cameraActive = true, micActive = true)
                                            scope.launch {
                                                delay(5000L)
                                                PixelPrivacyChip.dismiss(context)
                                            }
                                        },
                                        modifier = Modifier.weight(1f).height(50.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                    ) {
                                        Icon(Icons.Rounded.Videocam, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Privacy Pill", maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = { showOutput = true },
                                        modifier = Modifier.weight(1f).height(50.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                    ) {
                                        Icon(Icons.Rounded.SpeakerGroup, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Media Output", maxLines = 1)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    FilledTonalButton(
                                        onClick = { PixelRotationOverlay.show(context) },
                                        modifier = Modifier.weight(1f).height(50.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                    ) {
                                        Icon(Icons.Rounded.ScreenRotation, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Rotate Pill", maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = { PixelCutoutRimOverlay.show(context) },
                                        modifier = Modifier.weight(1f).height(50.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                    ) {
                                        Icon(Icons.Rounded.Face, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Cutout Rim", maxLines = 1)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    FilledTonalButton(
                                        onClick = { PixelScreenRecordOverlay.show(context) },
                                        modifier = Modifier.weight(1f).height(50.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                    ) {
                                        Icon(Icons.Rounded.FiberManualRecord, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Rec Pill", maxLines = 1)
                                    }
                                    FilledTonalButton(
                                        onClick = { PixelActionCornersOverlay.toggle(context) },
                                        modifier = Modifier.weight(1f).height(50.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                    ) {
                                        Icon(Icons.Rounded.TouchApp, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Action Corners", maxLines = 1)
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    FilledTonalButton(
                                        onClick = { PixelQuickNoteOverlay.show(context) },
                                        modifier = Modifier.weight(1f).height(50.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                    ) {
                                        Icon(Icons.Rounded.EditNote, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Quick Note", maxLines = 1)
                                    }
                                    Button(
                                        onClick = {
                                            context.startActivity(
                                                Intent(context, PixelStandbyActivity::class.java)
                                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                            )
                                        },
                                        modifier = Modifier.weight(1f).height(50.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                    ) {
                                        Icon(Icons.Rounded.Bedtime, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("StandBy", maxLines = 1)
                                    }
                                }

                                Button(
                                    onClick = { navController.navigate(app.spectra.tweaker.ui.navigation.Screen.LockscreenWidgets.route) },
                                    modifier = Modifier.fillMaxWidth().height(50.dp),
                                ) {
                                    Icon(Icons.Rounded.Widgets, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Lock Screen Widgets & Hub")
                                }
                            }
                        }
                    }
                }
            }
        }

        PixelMediaOutputSheet(
            visible = showOutput,
            onDismiss = { showOutput = false },
            onOpenBluetoothSettings = {
                runCatching {
                    context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            },
        )
    }
}
