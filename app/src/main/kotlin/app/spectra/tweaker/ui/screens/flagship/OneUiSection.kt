// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.screens.flagship

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Power
import androidx.compose.material.icons.rounded.Tune
import app.spectra.tweaker.features.flagship.OneUiHelper
import app.spectra.tweaker.features.flagship.OneUiState
import app.spectra.tweaker.ui.m3e.PetalRowGroup
import app.spectra.tweaker.ui.m3e.PetalSettingsSection
import app.spectra.tweaker.utils.SpectraSounds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Samsung One UI hidden-features section modeled on lab-ok/galaxy-goat (GPL-3.0). */
fun LazyListScope.oneUiSection(
    context: Context,
    scope: CoroutineScope,
    shizukuReady: Boolean,
    isBusy: Boolean,
    oneUiState: OneUiState,
    onBusyChange: (Boolean) -> Unit,
    onStateChange: (OneUiState) -> Unit,
) {
    item(key = "oneui_hidden") {
        PetalSettingsSection(title = "Hidden One UI Controls") {
            PetalRowGroup {
                toggle(
                    icon = Icons.Rounded.Bolt,
                    title = "Turn Off GOS",
                    subtitle = "Disable Samsung Game Optimizing Service (com.samsung.android.game.gos). Device may run warmer",
                    checked = oneUiState.gosDisabled,
                    enabled = shizukuReady && !isBusy,
                    onCheckedChange = { v ->
                        scope.launch {
                            onBusyChange(true)
                            val ok = OneUiHelper.setGosDisabled(v)
                            if (ok) onStateChange(oneUiState.copy(gosDisabled = v))
                            SpectraSounds.toastText(context, if (ok) "GOS ${if (v) "disabled" else "enabled"}" else "Failed", Toast.LENGTH_SHORT).show()
                            onBusyChange(false)
                        }
                    },
                )
                toggle(
                    icon = Icons.Rounded.Power,
                    title = "Turn Off Doze",
                    subtitle = "Reduce delayed notifications while screen is off (resets on reboot)",
                    checked = oneUiState.dozeDisabled,
                    enabled = shizukuReady && !isBusy,
                    onCheckedChange = { v ->
                        scope.launch {
                            onBusyChange(true)
                            val ok = OneUiHelper.setDozeDisabled(v)
                            if (ok) onStateChange(oneUiState.copy(dozeDisabled = v))
                            SpectraSounds.toastText(context, if (ok) "Doze ${if (v) "disabled" else "enabled"}" else "Failed", Toast.LENGTH_SHORT).show()
                            onBusyChange(false)
                        }
                    },
                )
                toggle(
                    icon = Icons.Rounded.Tune,
                    title = "Mute Camera Shutter",
                    subtitle = "Override region-forced camera shutter sound so it follows ringer mode",
                    checked = oneUiState.shutterMuted,
                    enabled = shizukuReady && !isBusy,
                    onCheckedChange = { v ->
                        scope.launch {
                            onBusyChange(true)
                            val ok = OneUiHelper.setShutterMuted(v)
                            if (ok) onStateChange(oneUiState.copy(shutterMuted = v))
                            SpectraSounds.toastText(context, if (ok) "Shutter mute ${if (v) "on" else "off"}" else "Failed", Toast.LENGTH_SHORT).show()
                            onBusyChange(false)
                        }
                    },
                )
                toggle(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Force Dark Mode",
                    subtitle = "Apply Android force-dark rendering to apps without a dark theme",
                    checked = oneUiState.forceDark,
                    enabled = shizukuReady && !isBusy,
                    onCheckedChange = { v ->
                        scope.launch {
                            onBusyChange(true)
                            val ok = OneUiHelper.setForceDark(v)
                            if (ok) onStateChange(oneUiState.copy(forceDark = v))
                            SpectraSounds.toastText(context, if (ok) "Force dark ${if (v) "on" else "off"}" else "Failed", Toast.LENGTH_SHORT).show()
                            onBusyChange(false)
                        }
                    },
                )
            }
        }
    }
}
