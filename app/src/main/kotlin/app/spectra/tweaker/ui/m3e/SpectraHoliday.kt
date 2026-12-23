// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.data.rememberCachedPref
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.PI
import kotlin.random.Random
import androidx.compose.ui.unit.dp
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

/** Winter Spectrum: decorations only, always drawn in colors the caller already uses. */
fun isWinterSpectrumActive(mode: String, today: Calendar = Calendar.getInstance()): Boolean = when (mode) {
    "on" -> true
    "off" -> false
    else -> {
        val month = today.get(Calendar.MONTH)
        val day = today.get(Calendar.DAY_OF_MONTH)
        (month == Calendar.DECEMBER && day >= 20) || (month == Calendar.JANUARY && day <= 2)
    }
}

@Composable
fun rememberWinterSpectrum(): Boolean {
    val mode by rememberCachedPref(AppPreferences.HOLIDAY_THEME, "auto")
    return isWinterSpectrumActive(mode)
}

/** A still six-arm snowflake. */
fun DrawScope.drawSnowflake(center: Offset, radius: Float, color: Color) {
    repeat(3) { i ->
        val angle = Math.PI * i / 3
        val arm = Offset((cos(angle) * radius).toFloat(), (sin(angle) * radius).toFloat())
        drawLine(color, center - arm, center + arm, radius * 0.18f, StrokeCap.Round)
    }
}

private class Flake(val x: Float, val phase: Float, val sway: Float, val depth: Int)

private class Burst(val at: Offset, val startMs: Long, val color: Color)

/** Process-wide, so the drift settles once instead of regrowing on every screen. */
private var driftStartMs = 0L

private const val SETTLE_MS = 6000f
private const val BURST_MS = 700L

/**
 * Falling, settling, tappable header snow. Time is read only while drawing, so nothing recomposes
 * per frame. Shows still flakes when animations are off or battery saver is on.
 */
@Composable
fun Modifier.winterSnow(color: Color, accent: Color): Modifier {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val reduceMotion = rememberReduceMotion() || PetalSpring.reduceMotion
    val tiltOn by rememberCachedPref(AppPreferences.HOLIDAY_TILT, false)
    val flakes = remember {
        List(20) { i ->
            Flake((i + Random.nextFloat()) / 20f, Random.nextFloat(), Random.nextFloat() * 6.28f, i % 3)
        }
    }
    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    var moving by remember { mutableStateOf(false) }
    var tilt by remember { mutableFloatStateOf(0f) }
    val bursts = remember { mutableListOf<Burst>() }
    // Last drawn flake positions, for tap hit-testing.
    val positions = remember { Array(20) { Offset.Unspecified } }

    LaunchedEffect(owner, reduceMotion, tiltOn) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val target = (-event.values[0] / SensorManager.GRAVITY_EARTH).coerceIn(-1f, 1f)
                    tilt += (target - tilt) * 0.08f
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            var listening = false
            fun listen(on: Boolean) {
                if (on == listening) return
                val sensor = sensors?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
                if (on) {
                    sensors.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
                } else {
                    sensors.unregisterListener(listener)
                    tilt = 0f
                }
                listening = on
            }
            try {
                while (true) {
                    val still = reduceMotion || power?.isPowerSaveMode == true
                    moving = !still
                    listen(tiltOn && !still)
                    if (still) {
                        kotlinx.coroutines.delay(2000)
                        continue
                    }
                    val checkAt = SystemClock.uptimeMillis() + 2000
                    if (driftStartMs == 0L) driftStartMs = SystemClock.uptimeMillis()
                    while (SystemClock.uptimeMillis() < checkAt) {
                        withFrameNanos { now = SystemClock.uptimeMillis() }
                    }
                }
            } finally {
                listen(false)
            }
        }
    }

    return this
        .pointerInput(Unit) {
            // Buttons are children, so they consume their own taps first.
            detectTapGestures { tap ->
                if (!moving) return@detectTapGestures
                val reach = 24.dp.toPx()
                val hit = positions.indices
                    .filter { positions[it] != Offset.Unspecified && (positions[it] - tap).getDistance() < reach }
                    .minByOrNull { (positions[it] - tap).getDistance() }
                    ?: return@detectTapGestures
                if (bursts.size >= 4) bursts.removeAt(0)
                bursts.add(Burst(positions[hit], SystemClock.uptimeMillis(), if (hit % 2 == 0) color else accent))
            }
        }
        .drawBehind {
            if (!moving) {
                drawSnowflake(Offset(size.width * 0.62f, size.height * 0.24f), 6.dp.toPx(), color.copy(alpha = 0.3f))
                drawSnowflake(Offset(size.width * 0.84f, size.height * 0.80f), 9.dp.toPx(), accent.copy(alpha = 0.3f))
                drawSnowflake(Offset(size.width * 0.36f, size.height * 0.90f), 4.dp.toPx(), color.copy(alpha = 0.3f))
                return@drawBehind
            }
            val time = now
            val seconds = (time % 3_600_000L) / 1000f
            flakes.forEachIndexed { i, f ->
                val radius = (3f + f.depth * 2f).dp.toPx()
                val speed = (10f + f.depth * 7f).dp.toPx()
                val span = size.height + radius * 2
                val y = (f.phase * span + seconds * speed) % span - radius
                val sway = sin(seconds * (0.6f + f.depth * 0.2f) + f.sway) * (4f + f.depth * 3f).dp.toPx()
                val lean = tilt * (10f + f.depth * 10f).dp.toPx()
                val at = Offset(f.x * size.width + sway + lean, y)
                positions[i] = at
                val tint = if (i % 2 == 0) color else accent
                drawSnowflake(at, radius, tint.copy(alpha = 0.22f + f.depth * 0.1f))
            }

            val grown = ((time - driftStartMs) / SETTLE_MS).coerceIn(0f, 1f)
            val depth = 6.dp.toPx() * grown
            val drift = Path().apply {
                moveTo(0f, size.height)
                for (i in 0..24) {
                    val bump = 0.65f + 0.35f * sin(i * 1.7f) * sin(i * 0.6f)
                    lineTo(size.width * i / 24f, size.height - depth * bump)
                }
                lineTo(size.width, size.height)
                close()
            }
            drawPath(drift, color.copy(alpha = 0.22f))

            bursts.removeAll { time - it.startMs > BURST_MS }
            bursts.forEach { b ->
                val t = ((time - b.startMs).toFloat() / BURST_MS).coerceIn(0f, 1f)
                repeat(6) { k ->
                    val angle = (PI * k / 3).toFloat()
                    val reach = 28.dp.toPx() * t
                    val at = b.at + Offset(cos(angle) * reach, sin(angle) * reach + 14.dp.toPx() * t * t)
                    drawSnowflake(at, 3.dp.toPx(), b.color.copy(alpha = 0.6f * (1f - t)))
                }
            }
        }
}
