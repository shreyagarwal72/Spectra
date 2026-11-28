// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.data.AppPreferences
import com.coolappstore.spectra.services.SpectraForegroundService
import com.coolappstore.spectra.ui.m3e.PetalGroupContainerCard
import com.coolappstore.spectra.ui.m3e.PetalGroupPosition
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalSettingsToggleRow
import com.coolappstore.spectra.ui.m3e.PetalSliderRow
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import kotlinx.coroutines.launch

@Composable
fun ShakeTorchScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.SHAKE_TORCH_ENABLED, false).collectAsState(false)
    val proximityEnabled by AppPreferences.get(AppPreferences.SHAKE_PROXIMITY_ENABLED, false).collectAsState(false)
    val savedSensitivity by AppPreferences.get(AppPreferences.SHAKE_SENSITIVITY, 12f).collectAsState(12f)
    var sensitivity by remember { mutableFloatStateOf(12f) }
    LaunchedEffect(savedSensitivity) { sensitivity = savedSensitivity }
    LaunchedEffect(enabled) { if (enabled) SpectraForegroundService.start(context) }

    SpectraScaffold(
        title = "Shake for Torch",
        subtitle = "Gesture flashlight toggle",
        pageKey = "shake_torch",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                PetalStatusHeroCard(
                    title = "Shake to Toggle Torch",
                    subtitle = "Shake your phone to turn the flashlight on or off",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = Icons.Rounded.FlashOn,
                    statusActive = enabled,
                )
            }
            item {
                PetalSettingsSection(title = "Gesture Controls") {
                    PetalSettingsToggleRow(
                        title = "Enable Shake Torch",
                        subtitle = "Shake device to toggle flashlight",
                        icon = Icons.Rounded.FlashOn,
                        checked = enabled,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SHAKE_TORCH_ENABLED, it) } },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalSettingsToggleRow(
                        title = "Proximity Guard",
                        subtitle = "Block torch when phone is covered or in pocket",
                        icon = Icons.Rounded.Sensors,
                        checked = proximityEnabled,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.SHAKE_PROXIMITY_ENABLED, it) } },
                        position = PetalGroupPosition.BOTTOM,
                    )
                }
            }
            item {
                val label = when {
                    sensitivity < 3f -> "Ultra Sensitive"
                    sensitivity < 6f -> "Very Sensitive"
                    sensitivity < 10f -> "Sensitive"
                    sensitivity < 15f -> "Default"
                    sensitivity < 25f -> "Firm Shake"
                    sensitivity < 35f -> "Hard Shake"
                    else -> "Very Hard Shake"
                }
                PetalSettingsSection(title = "Sensitivity") {
                    PetalGroupContainerCard {
                        PetalSliderRow(
                            title = label,
                            subtitle = "Accelerometer threshold (1 – 50 m/s²)",
                            valueLabel = "${"%.1f".format(sensitivity)} m/s²",
                            value = sensitivity,
                            onValueChange = {
                                sensitivity = it
                                scope.launch { AppPreferences.set(AppPreferences.SHAKE_SENSITIVITY, it) }
                            },
                            valueRange = 1f..50f,
                        )
                    }
                }
            }
            item {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Battery Optimized",
                    subtitle = "Uses hardware accelerometer with low-power batching. Proximity Guard prevents accidental pocket triggers.",
                )
            }
        }
    }
}
