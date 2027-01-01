// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import androidx.navigation.NavController
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.services.SpectraForegroundService
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun CouiShakeTorchScreen(navController: NavController) = CouiGestureScreen(
    navController = navController,
    title = "Shake for Torch",
    toggleTitle = "Enable Shake Torch",
    toggleSummary = "Shake device to toggle flashlight",
    enabledKey = AppPreferences.SHAKE_TORCH_ENABLED,
    proximityKey = AppPreferences.SHAKE_PROXIMITY_ENABLED,
    sensitivityKey = AppPreferences.SHAKE_SENSITIVITY,
    defaultSensitivity = 12f,
    range = 1f..50f,
    unit = "m/s²",
)

@Composable
fun CouiTwistCameraScreen(navController: NavController) = CouiGestureScreen(
    navController = navController,
    title = "Twist for Camera",
    toggleTitle = "Enable Twist Gesture",
    toggleSummary = "Double wrist twist opens camera",
    enabledKey = AppPreferences.TWIST_CAMERA_ENABLED,
    proximityKey = AppPreferences.TWIST_PROXIMITY_ENABLED,
    sensitivityKey = AppPreferences.TWIST_SENSITIVITY,
    defaultSensitivity = 3.5f,
    range = 0.3f..8f,
    unit = "rad/s",
)

@Composable
private fun CouiGestureScreen(
    navController: NavController,
    title: String,
    toggleTitle: String,
    toggleSummary: String,
    enabledKey: Preferences.Key<Boolean>,
    proximityKey: Preferences.Key<Boolean>,
    sensitivityKey: Preferences.Key<Float>,
    defaultSensitivity: Float,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
) = CouiPageTheme {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val enabled by remember { AppPreferences.get(enabledKey, false) }.collectAsState(false)
    val proximity by remember { AppPreferences.get(proximityKey, false) }.collectAsState(false)
    val sensitivity by remember { AppPreferences.get(sensitivityKey, defaultSensitivity) }
        .collectAsState(defaultSensitivity)
    LaunchedEffect(enabled) { if (enabled) SpectraForegroundService.start(context) }

    CouiScreen(title = title, snow = couiSnowEnabled(), onBack = { navController.popBackStack() }) {
        item {
            CouiSection("Gesture controls") {
                CouiToggleRow(toggleTitle, enabled, { on ->
                    scope.launch { AppPreferences.set(enabledKey, on) }
                }, CouiIcons.Tune, toggleSummary)
                CouiToggleRow("Proximity Guard", proximity, { on ->
                    scope.launch { AppPreferences.set(proximityKey, on) }
                }, CouiIcons.Lock, "Prevents accidental triggers")
            }
        }
        item {
            val value = String.format(Locale.US, "%.1f %s", sensitivity, unit)
            CouiSection("Sensitivity: $value") {
                CouiSliderRow(
                    title = "Threshold (lower is more sensitive)",
                    value = sensitivity,
                    onValueChange = { v -> scope.launch { AppPreferences.set(sensitivityKey, v) } },
                    icon = CouiIcons.Tune,
                    valueRange = range,
                )
            }
        }
    }
}
