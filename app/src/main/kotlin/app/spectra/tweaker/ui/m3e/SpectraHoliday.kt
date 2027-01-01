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
import android.view.HapticFeedbackConstants
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sqrt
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

/** Winter Spectrum: winter season decorations only. */
fun isWinterSpectrumActive(mode: String, today: Calendar = Calendar.getInstance()): Boolean = when (mode) {
    "on" -> true
    "off" -> false
    else -> {
        val month = today.get(Calendar.MONTH)
        month == Calendar.DECEMBER || month == Calendar.JANUARY || month == Calendar.FEBRUARY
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
private const val FLAKES = 40
private const val SWIRL_MS = 1400L
private const val SHAKE_G = 2.3f

/** Scroll wind shared by the header snow and card drifts. It dies away on its own. */
object SnowWind {
    private var strength = 0f
    private var atMs = 0L

    /** Counts hard flings, so card drifts can slide off. */
    var gusts by mutableIntStateOf(0)
        private set
    private var lastGustMs = 0L

    fun current(nowMs: Long = SystemClock.uptimeMillis()): Float =
        strength * exp(-(nowMs - atMs).coerceAtLeast(0L) / 450f)

    val connection = object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            val now = SystemClock.uptimeMillis()
            strength = (current(now) - consumed.y / 120f).coerceIn(-1f, 1f)
            atMs = now
            if (abs(consumed.y) > 90f && now - lastGustMs > 3000L) {
                lastGustMs = now
                gusts++
            }
            return Offset.Zero
        }
    }
}

/** Ribbons in spectrum colours, drawn behind the header snow in dark mode. */
private val Aurora = listOf(Color(0xFF4DDC7A), Color(0xFF3DB8FF), Color(0xFFB36BFF))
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
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val view = LocalView.current
    var shakenAt by remember { mutableLongStateOf(-SWIRL_MS) }
    val flakes = remember {
        List(FLAKES) { i ->
            // Half far, a third middle, the rest near.
            val depth = if (i % 6 < 3) 0 else if (i % 6 < 5) 1 else 2
            Flake(Random.nextFloat(), Random.nextFloat(), Random.nextFloat() * 6.28f, depth)
        }
    }
    var now by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    var moving by remember { mutableStateOf(false) }
    var tilt by remember { mutableFloatStateOf(0f) }
    val bursts = remember { mutableListOf<Burst>() }
    // Last drawn flake positions, for tap hit-testing.
    val positions = remember { Array(FLAKES) { Offset.Unspecified } }

    LaunchedEffect(owner, reduceMotion, tiltOn) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val sensors = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val (x, y, z) = event.values
                    val force = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
                    val at = SystemClock.uptimeMillis()
                    if (force > SHAKE_G && at - shakenAt > SWIRL_MS) {
                        shakenAt = at
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    }
                    if (!tiltOn) return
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
                    listen(!still)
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
            val wind = SnowWind.current(time)
            val swirl = ((time - shakenAt).toFloat() / SWIRL_MS).coerceIn(0f, 1f)
            // Rises and falls back to zero over one shake.
            val whirl = sin(swirl * PI.toFloat())

            if (dark) {
                Aurora.forEachIndexed { k, hue ->
                    val ribbon = Path()
                    for (step in 0..16) {
                        val x = size.width * step / 16f
                        val y = size.height * (0.2f + k * 0.16f) +
                            sin(step * 0.45f + seconds * 0.5f + k * 2f) * 10.dp.toPx()
                        if (step == 0) ribbon.moveTo(x, y) else ribbon.lineTo(x, y)
                    }
                    drawPath(ribbon, hue.copy(alpha = 0.09f), style = Stroke(22.dp.toPx(), cap = StrokeCap.Round))
                }
            }

            flakes.forEachIndexed { i, f ->
                val radius = (1.5f + f.depth * 2.5f).dp.toPx()
                val speed = (7f + f.depth * 11f).dp.toPx()
                val span = size.height + radius * 2
                val y = (f.phase * span + seconds * speed) % span - radius
                val sway = sin(seconds * (0.6f + f.depth * 0.2f) + f.sway) * (3f + f.depth * 4f).dp.toPx()
                val lean = (tilt * (28f + f.depth * 36f) + wind * (10f + f.depth * 18f)).dp.toPx()
                val spin = f.sway + swirl * 2f * PI.toFloat()
                val orbit = whirl * (18f + f.depth * 16f).dp.toPx()
                val at = Offset(
                    (f.x * size.width + sway + lean + cos(spin) * orbit).mod(size.width),
                    y + sin(spin) * orbit,
                )
                positions[i] = at
                val tint = if (i % 2 == 0) color else accent
                val faded = tint.copy(alpha = 0.16f + f.depth * 0.13f)
                if (f.depth == 0) drawCircle(faded, radius, at) else drawSnowflake(at, radius, faded)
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
