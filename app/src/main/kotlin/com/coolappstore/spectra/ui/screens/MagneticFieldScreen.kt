// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalStatusHeroCard
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.ui.m3e.statusColors
import kotlin.math.sqrt

@Composable
fun MagneticFieldScreen(navController: NavController) {
    val context = LocalContext.current
    var magneticStrength by remember { mutableFloatStateOf(0f) }
    var rawX by remember { mutableFloatStateOf(0f) }
    var rawY by remember { mutableFloatStateOf(0f) }
    var rawZ by remember { mutableFloatStateOf(0f) }
    var hasSensor by remember { mutableStateOf(true) }

    val sensorManager = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }

    DisposableEffect(Unit) {
        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        if (sensor == null) hasSensor = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                rawX = e.values[0]
                rawY = e.values[1]
                rawZ = e.values[2]
                magneticStrength = sqrt((rawX * rawX + rawY * rawY + rawZ * rawZ).toDouble()).toFloat()
            }

            override fun onAccuracyChanged(s: Sensor, a: Int) {}
        }
        sensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sensorManager.unregisterListener(listener) }
    }

    val statusColors = MaterialTheme.colorScheme.statusColors
    val magnetColor = when {
        magneticStrength > 80f -> statusColors.danger
        magneticStrength > 40f -> statusColors.warning
        else -> statusColors.success
    }
    val magnetLabel = when {
        magneticStrength > 80f -> "High Interference"
        magneticStrength > 40f -> "Moderate"
        magneticStrength > 0f -> "Normal"
        else -> "No reading"
    }

    SpectraScaffold(
        title = "Magnetic Field",
        subtitle = if (magneticStrength > 0f) "${"%.1f".format(magneticStrength)} µT · $magnetLabel" else "Magnetometer sensor",
        pageKey = "magnetic_field",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "hero") {
                PetalStatusHeroCard(
                    title = if (magneticStrength > 0f) "${"%.1f".format(magneticStrength)} µT" else "—",
                    subtitle = "3-axis magnetometer live reading",
                    statusText = magnetLabel,
                    icon = Icons.Rounded.Explore,
                    statusActive = hasSensor && magneticStrength > 0f,
                )
            }

            if (!hasSensor) {
                item(key = "no_sensor") {
                    PetalInfoCard(
                        icon = Icons.Rounded.Warning,
                        title = "No Sensor",
                        subtitle = "This device does not have a magnetic field sensor.",
                        isError = true,
                    )
                }
            }

            item(key = "readings") {
                PetalSettingsSection(title = "Field & Axis Readings") {
                    PetalRowGroup {
                        progress(
                            icon = Icons.Rounded.Sensors,
                            title = "Field Strength",
                            subtitle = "0 – 120+ µT",
                            progress = (magneticStrength / 120f).coerceIn(0f, 1f),
                            valueLabel = "${"%.1f".format(magneticStrength)} µT",
                        )
                        stat(icon = Icons.Rounded.Explore, label = "X Axis", value = "${"%.2f".format(rawX)} µT", valueColor = magnetColor)
                        stat(icon = Icons.Rounded.Explore, label = "Y Axis", value = "${"%.2f".format(rawY)} µT", valueColor = magnetColor)
                        stat(icon = Icons.Rounded.Explore, label = "Z Axis", value = "${"%.2f".format(rawZ)} µT", valueColor = magnetColor)
                    }
                }
            }

            item(key = "info") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "What it measures",
                    subtitle = "High values (>80 µT) indicate nearby magnets, metal objects, or electronic interference. Normal ambient field is typically 25–65 µT.",
                    isError = false,
                )
            }
        }
    }
}
