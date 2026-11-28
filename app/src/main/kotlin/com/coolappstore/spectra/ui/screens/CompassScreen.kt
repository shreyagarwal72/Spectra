// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateLeft
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.coolappstore.spectra.ui.m3e.PetalFilterChip
import com.coolappstore.spectra.ui.m3e.PetalHeroCard
import com.coolappstore.spectra.ui.m3e.PetalInfoCard
import com.coolappstore.spectra.ui.m3e.PetalRowGroup
import com.coolappstore.spectra.ui.m3e.PetalSettingsSection
import com.coolappstore.spectra.ui.m3e.PetalText
import com.coolappstore.spectra.ui.m3e.SpectraScaffold
import com.coolappstore.spectra.ui.m3e.statusColors
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

@Composable
fun CompassScreen(navController: NavController) {
    val context = LocalContext.current
    var azimuth by remember { mutableFloatStateOf(0f) }
    var pitch by remember { mutableFloatStateOf(0f) }
    var roll by remember { mutableFloatStateOf(0f) }
    var magStrength by remember { mutableFloatStateOf(0f) }
    var rawX by remember { mutableFloatStateOf(0f) }
    var rawY by remember { mutableFloatStateOf(0f) }
    var rawZ by remember { mutableFloatStateOf(0f) }
    var lux by remember { mutableFloatStateOf(-1f) }
    var dbMeterActive by remember { mutableStateOf(false) }
    var decibels by remember { mutableFloatStateOf(0f) }
    var compassTheme by remember { mutableStateOf("Classic") }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) dbMeterActive = true
    }

    LaunchedEffect(dbMeterActive) {
        if (!dbMeterActive) {
            decibels = 0f
            return@LaunchedEffect
        }
        withContext(Dispatchers.IO) {
            val minBuf = AudioRecord.getMinBufferSize(8000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(1024)
            val recorder = runCatching {
                @Suppress("MissingPermission")
                AudioRecord(MediaRecorder.AudioSource.MIC, 8000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf)
            }.getOrNull() ?: return@withContext
            val buf = ShortArray(minBuf / 2)
            try {
                recorder.startRecording()
                while (isActive && dbMeterActive) {
                    val read = recorder.read(buf, 0, buf.size)
                    if (read > 0) {
                        var sum = 0.0
                        for (i in 0 until read) {
                            val s = buf[i].toDouble()
                            sum += s * s
                        }
                        val rms = sqrt(sum / read).coerceAtLeast(1.0)
                        val db = (20.0 * log10(rms)).toFloat().coerceIn(0f, 110f)
                        withContext(Dispatchers.Main) { decibels = db }
                    }
                }
            } finally {
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
            }
        }
    }
    val compassThemes = listOf("Classic", "Neon", "Minimal", "Military", "Space", "Ocean")

    val animAzimuth by animateFloatAsState(
        targetValue = azimuth,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessVeryLow),
        label = "az",
    )

    val sm = remember { context.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val gravity = remember { FloatArray(3) }
    val geomag = remember { FloatArray(3) }

    DisposableEffect(Unit) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(ev: SensorEvent) {
                when (ev.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> gravity.indices.forEach { gravity[it] = ev.values[it] }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        geomag.indices.forEach { geomag[it] = ev.values[it] }
                        rawX = ev.values[0]
                        rawY = ev.values[1]
                        rawZ = ev.values[2]
                        magStrength = sqrt(geomag[0] * geomag[0] + geomag[1] * geomag[1] + geomag[2] * geomag[2])
                    }
                    Sensor.TYPE_LIGHT -> {
                        lux = ev.values[0]
                    }
                }
                val r = FloatArray(9)
                val inc = FloatArray(9)
                if (SensorManager.getRotationMatrix(r, inc, gravity, geomag)) {
                    val ori = FloatArray(3)
                    SensorManager.getOrientation(r, ori)
                    azimuth = Math.toDegrees(ori[0].toDouble()).toFloat().let { if (it < 0) it + 360 else it }
                    pitch = Math.toDegrees(ori[1].toDouble()).toFloat()
                    roll = Math.toDegrees(ori[2].toDouble()).toFloat()
                }
            }

            override fun onAccuracyChanged(s: Sensor, a: Int) {}
        }
        sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        sm.getDefaultSensor(Sensor.TYPE_LIGHT)?.let { sm.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm.unregisterListener(listener) }
    }

    val dir = when {
        azimuth < 22.5 || azimuth >= 337.5 -> "N"
        azimuth < 67.5 -> "NE"
        azimuth < 112.5 -> "E"
        azimuth < 157.5 -> "SE"
        azimuth < 202.5 -> "S"
        azimuth < 247.5 -> "SW"
        azimuth < 292.5 -> "W"
        else -> "NW"
    }

    val scheme = MaterialTheme.colorScheme
    val statusColors = scheme.statusColors
    val (bgCol, primaryCol, northCol, ringCol) = when (compassTheme) {
        "Neon" -> listOf(scheme.surfaceContainerHighest, statusColors.success, scheme.error, scheme.tertiary)
        "Military" -> listOf(scheme.surfaceContainerHigh, statusColors.success, statusColors.warning, scheme.secondary)
        "Space" -> listOf(scheme.surfaceContainerLowest, scheme.primary, scheme.tertiary, scheme.secondary)
        "Ocean" -> listOf(scheme.secondaryContainer, scheme.primary, scheme.error, scheme.tertiary)
        "Minimal" -> listOf(scheme.surfaceContainerHigh, scheme.onSurface, scheme.error, scheme.outline)
        else -> listOf(scheme.surfaceContainerHigh, scheme.primary, scheme.error, scheme.primary)
    }

    SpectraScaffold(
        title = "Sensor Lab",
        subtitle = "$dir · ${azimuth.toInt()}° · ${magStrength.toInt()} µT",
        pageKey = "compass",
        onBack = { navController.popBackStack() },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            item(key = "themes") {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(compassThemes.size) { i ->
                        PetalFilterChip(
                            selected = compassTheme == compassThemes[i],
                            onClick = { compassTheme = compassThemes[i] },
                            label = { Text(compassThemes[i], style = PetalText.chip) },
                        )
                    }
                }
            }

            item(key = "rose") {
                PetalHeroCard(containerColor = bgCol) {
                    Column(
                        Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                drawThemedCompass(animAzimuth, primaryCol, northCol, ringCol, compassTheme, size.minDimension)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(dir, style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Black, color = primaryCol)
                        Text("${azimuth.toInt()}°", style = MaterialTheme.typography.headlineSmall, color = primaryCol.copy(alpha = 0.8f))
                    }
                }
            }

            item(key = "stats") {
                val isLevel = kotlin.math.abs(pitch) < 2f && kotlin.math.abs(roll) < 2f
                PetalSettingsSection(title = "Orientation & Level") {
                    PetalRowGroup {
                        stat(icon = Icons.Rounded.Explore, label = "Bearing", value = "$dir (${azimuth.toInt()}°)")
                        stat(icon = Icons.Rounded.Straighten, label = "Surface Level", value = if (isLevel) "Level" else "Tilted")
                        stat(icon = Icons.AutoMirrored.Rounded.RotateLeft, label = "Pitch", value = "${pitch.toInt()}°")
                        stat(icon = Icons.AutoMirrored.Rounded.RotateRight, label = "Roll", value = "${roll.toInt()}°")
                        if (lux >= 0f) {
                            stat(icon = Icons.Rounded.LightMode, label = "Ambient Light", value = "${lux.toInt()} lux")
                        }
                    }
                }
            }

            item(key = "magnetometer") {
                val magnetLabel = when {
                    magStrength > 80f -> "High Interference"
                    magStrength > 40f -> "Moderate"
                    magStrength > 0f -> "Normal"
                    else -> "No reading"
                }
                PetalSettingsSection(title = "3-Axis Magnetometer") {
                    PetalRowGroup {
                        progress(
                            icon = Icons.Rounded.Sensors,
                            title = "Magnetic Field Strength ($magnetLabel)",
                            subtitle = "${"%.1f".format(magStrength)} µT (0 – 120+ µT)",
                            progress = (magStrength / 120f).coerceIn(0f, 1f),
                        )
                        stat(icon = Icons.Rounded.Sensors, label = "X / Y / Z (µT)", value = "${rawX.toInt()} / ${rawY.toInt()} / ${rawZ.toInt()}")
                    }
                }
            }

            item(key = "db_meter") {
                PetalSettingsSection(title = "Acoustic Decibel Meter") {
                    PetalRowGroup {
                        toggle(
                            icon = Icons.Rounded.Mic,
                            title = "Live Sound Level (dB)",
                            subtitle = if (dbMeterActive) "${"%.1f".format(decibels)} dB SPL" else "Tap to measure ambient noise",
                            checked = dbMeterActive,
                            onCheckedChange = { enable ->
                                if (enable) {
                                    val hasMic = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                    if (hasMic) dbMeterActive = true else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                } else {
                                    dbMeterActive = false
                                }
                            },
                        )
                        if (dbMeterActive) {
                            progress(
                                icon = Icons.Rounded.Mic,
                                title = "Ambient Noise",
                                subtitle = "${"%.1f".format(decibels)} dB (0 – 110 dB)",
                                progress = (decibels / 110f).coerceIn(0f, 1f),
                            )
                        }
                    }
                }
            }

            item(key = "calibration") {
                PetalInfoCard(
                    icon = Icons.Rounded.Info,
                    title = "Calibration",
                    subtitle = "Move your phone in a figure-8 pattern to calibrate. Keep away from metal objects for accurate readings.",
                    isError = false,
                )
            }
        }
    }
}

private fun DrawScope.drawThemedCompass(
    azimuth: Float,
    primary: Color,
    north: Color,
    ring: Color,
    theme: String,
    sz: Float,
) {
    val cx = sz / 2f
    val cy = sz / 2f
    val radius = sz * 0.40f
    val glowAlpha = if (theme == "Neon" || theme == "Space") 0.25f else 0.12f

    drawCircle(color = ring.copy(alpha = glowAlpha), radius = radius + 14f, center = Offset(cx, cy))
    drawCircle(
        color = ring.copy(alpha = 0.5f),
        radius = radius + 14f,
        center = Offset(cx, cy),
        style = Stroke(if (theme == "Neon") 4f else 2f),
    )

    for (i in 0 until 360 step 5) {
        val isCardinal = i % 90 == 0
        val is45 = i % 45 == 0
        val tickLen = if (isCardinal) 28f else if (is45) 18f else 8f
        val rad = Math.toRadians(i.toDouble()).toFloat()
        val sa = rad - Math.toRadians(azimuth.toDouble()).toFloat()
        val sinA = sin(sa)
        val cosA = cos(sa)
        drawLine(
            color = if (isCardinal) primary else ring.copy(alpha = 0.4f),
            start = Offset(cx + radius * sinA, cy - radius * cosA),
            end = Offset(cx + (radius - tickLen) * sinA, cy - (radius - tickLen) * cosA),
            strokeWidth = if (isCardinal) 3.5f else 1f,
        )
    }

    val nAngle = -Math.toRadians(azimuth.toDouble()).toFloat()
    drawLine(
        color = north,
        start = Offset(cx, cy),
        end = Offset(cx + sin(nAngle) * radius * 0.68f, cy - cos(nAngle) * radius * 0.68f),
        strokeWidth = 7f,
    )
    val sAngle = nAngle + Math.PI.toFloat()
    drawLine(
        color = primary.copy(alpha = 0.45f),
        start = Offset(cx, cy),
        end = Offset(cx + sin(sAngle) * radius * 0.5f, cy - cos(sAngle) * radius * 0.5f),
        strokeWidth = 5f,
    )
    drawCircle(color = ring, radius = 14f, center = Offset(cx, cy))
    drawCircle(color = north, radius = 7f, center = Offset(cx, cy))
}
