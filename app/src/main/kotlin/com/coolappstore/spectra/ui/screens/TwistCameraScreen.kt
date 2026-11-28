// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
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
fun TwistCameraScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by AppPreferences.get(AppPreferences.TWIST_CAMERA_ENABLED, false).collectAsState(false)
    val proximityEnabled by AppPreferences.get(AppPreferences.TWIST_PROXIMITY_ENABLED, false).collectAsState(false)
    val savedSensitivity by AppPreferences.get(AppPreferences.TWIST_SENSITIVITY, 3.5f).collectAsState(3.5f)
    var sensitivity by remember { mutableFloatStateOf(3.5f) }
    LaunchedEffect(savedSensitivity) { sensitivity = savedSensitivity }
    LaunchedEffect(enabled) { if (enabled) SpectraForegroundService.start(context) }

    SpectraScaffold(
        title = "Twist for Camera",
        subtitle = "Quick wrist gesture launch",
        pageKey = "twist_camera",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                PetalStatusHeroCard(
                    title = "Twist Wrist to Open Camera",
                    subtitle = "Rotate your wrist twice quickly to launch camera",
                    statusText = if (enabled) "Active" else "Disabled",
                    icon = Icons.Rounded.CameraAlt,
                    statusActive = enabled,
                )
            }
            item {
                PetalSettingsSection(title = "Gesture Controls") {
                    PetalSettingsToggleRow(
                        title = "Enable Twist Gesture",
                        subtitle = "Double wrist twist opens camera",
                        icon = Icons.Rounded.CameraAlt,
                        checked = enabled,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.TWIST_CAMERA_ENABLED, it) } },
                        position = PetalGroupPosition.TOP,
                    )
                    PetalSettingsToggleRow(
                        title = "Proximity Guard",
                        subtitle = "Only trigger when phone is not resting flat/covered",
                        icon = Icons.Rounded.Sensors,
                        checked = proximityEnabled,
                        onCheckedChange = { scope.launch { AppPreferences.set(AppPreferences.TWIST_PROXIMITY_ENABLED, it) } },
                        position = PetalGroupPosition.BOTTOM,
                    )
                }
            }
            item {
                val label = when {
                    sensitivity < 0.6f -> "Ultra Sensitive"
                    sensitivity < 1.2f -> "Very Sensitive"
                    sensitivity < 2.5f -> "Sensitive"
                    sensitivity < 4f -> "Default"
                    sensitivity < 6f -> "Firm"
                    else -> "Strong Twist Only"
                }
                PetalSettingsSection(title = "Sensitivity") {
                    PetalGroupContainerCard {
                        PetalSliderRow(
                            title = label,
                            subtitle = "Gyroscope angular velocity (0.3 – 8.0 rad/s)",
                            valueLabel = "${"%.2f".format(sensitivity)} rad/s",
                            value = sensitivity,
                            onValueChange = {
                                sensitivity = it
                                scope.launch { AppPreferences.set(AppPreferences.TWIST_SENSITIVITY, it) }
                            },
                            valueRange = 0.3f..8f,
                        )
                    }
                }
            }
            item {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Gyroscope Detection",
                    subtitle = "Uses the gyroscope sensor with Proximity Guard to prevent accidental triggers on a table.",
                )
            }
        }
    }
}
