// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens

import android.view.WindowManager
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.ToggleOn
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.spectra.tweaker.features.lockscreen.LockscreenWidgetsConfig
import app.spectra.tweaker.features.lockscreen.LockscreenWidgetsContent
import app.spectra.tweaker.features.lockscreen.LockscreenWidgetsOverlay
import app.spectra.tweaker.features.lockscreen.LockscreenWidgetsPrefs
import app.spectra.tweaker.ui.m3e.PetalGroupContainerCard
import app.spectra.tweaker.ui.m3e.PetalGroupPosition
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.ui.m3e.PetalSettingsToggleRow
import app.spectra.tweaker.ui.m3e.PetalSlider
import app.spectra.tweaker.ui.m3e.PetalStatusHeroCard
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import app.spectra.tweaker.ui.m3e.SpectraScaffold
import app.spectra.tweaker.ui.m3e.spectraNavBarContentPadding
import kotlin.math.roundToInt

@Composable
fun LockscreenWidgetsScreen(navController: NavController) {
    val context = LocalContext.current
    var cfg by remember { mutableStateOf(LockscreenWidgetsPrefs.load(context)) }

    fun update(block: (LockscreenWidgetsConfig) -> LockscreenWidgetsConfig) {
        val next = block(cfg)
        cfg = next
        LockscreenWidgetsPrefs.save(context, next)
    }

    SpectraScaffold(
        title = "Lock Screen Widgets",
        subtitle = "Pixel Hub & Glanceable Strip",
        pageKey = "lockscreen_widgets",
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
                    title = "Lock Screen Widgets",
                    subtitle = "Battery, Now Playing, Alarm, Quick Note & safe quick-toggle pills over your lock screen",
                    statusText = if (cfg.enabled) "Active" else "Off",
                    icon = Icons.Rounded.Widgets,
                    statusActive = cfg.enabled,
                )
            }

            item(key = "preview") {
                PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                    SpectraExpressiveTheme(darkTheme = true) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(vertical = 16.dp),
                        ) {
                            LockscreenWidgetsContent(cfg = cfg, previewMode = true)
                        }
                    }
                }
            }

            item(key = "test_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            update { it.copy(enabled = true) }
                            LockscreenWidgetsOverlay.show(context, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY)
                        },
                        modifier = Modifier.weight(1f).height(50.dp),
                    ) {
                        Icon(Icons.Rounded.Widgets, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Preview Overlay")
                    }
                    FilledTonalButton(
                        onClick = { LockscreenWidgetsOverlay.dismiss(context) },
                        modifier = Modifier.height(50.dp),
                    ) {
                        Text("Hide")
                    }
                }
            }

            item(key = "toggles") {
                PetalSettingsSection(title = "Widgets & Behavior") {
                    PetalRowGroup {
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.Widgets,
                                title = "Show on Lock Screen",
                                subtitle = "Auto-displays via Accessibility when locked",
                                checked = cfg.enabled,
                                onCheckedChange = { on -> update { it.copy(enabled = on) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.BatteryChargingFull,
                                title = "Battery Widget",
                                subtitle = "Percentage and charging status",
                                checked = cfg.showBattery,
                                onCheckedChange = { on -> update { it.copy(showBattery = on) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.MusicNote,
                                title = "Now Playing Card",
                                subtitle = "Media controls and live equalizer",
                                checked = cfg.showMedia,
                                onCheckedChange = { on -> update { it.copy(showMedia = on) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.Alarm,
                                title = "Next Alarm",
                                subtitle = "Shows upcoming alarm time",
                                checked = cfg.showAlarm,
                                onCheckedChange = { on -> update { it.copy(showAlarm = on) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.EditNote,
                                title = "Quick Note",
                                subtitle = "Tap to open floating scratchpad",
                                checked = cfg.showNote,
                                onCheckedChange = { on -> update { it.copy(showNote = on) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.ToggleOn,
                                title = "Quick-Toggle Pills & Hub",
                                subtitle = "Flashlight, DND, Camera and Hub drawer",
                                checked = cfg.showQuickToggles,
                                onCheckedChange = { on -> update { it.copy(showQuickToggles = on) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                        row { pos, variant ->
                            PetalSettingsToggleRow(
                                icon = Icons.Rounded.Lock,
                                title = "Require Unlock for DND & Camera",
                                subtitle = "Blocks sensitive toggles while locked",
                                checked = cfg.requireUnlockForSensitive,
                                onCheckedChange = { on -> update { it.copy(requireUnlockForSensitive = on) } },
                                position = pos,
                                variant = variant,
                            )
                        }
                    }
                }
            }

            item(key = "position") {
                PetalSettingsSection(title = "Vertical Position") {
                    PetalGroupContainerCard(position = PetalGroupPosition.SINGLE) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Top Offset: ${cfg.topOffsetDp} dp", style = MaterialTheme.typography.labelLarge)
                            PetalSlider(
                                value = cfg.topOffsetDp.toFloat(),
                                onValueChange = { v -> update { it.copy(topOffsetDp = v.roundToInt()) } },
                                valueRange = 80f..480f,
                            )
                        }
                    }
                }
            }
        }
    }
}
