// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.launch

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.R
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class LaunchStyle {
    DEPTH, SPECTRUM;

    companion object {
        fun fromName(name: String) = entries.firstOrNull { it.name == name } ?: SPECTRUM
    }
}

private const val DURATION_MS = 1500
private const val START_TIMEOUT_MS = 2500L

private fun seg(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)
private fun ease(x: Float) = 1f - (1f - x) * (1f - x) * (1f - x)
private fun overshoot(x: Float): Float {
    val k = x - 1f
    return 1f + 2.7f * k * k * k + 1.7f * k * k
}

/** Seven spectral colours, red to violet. */
private val Spectrum = listOf(
    Color(0xFFFF4D4D), Color(0xFFFF9A3D), Color(0xFFFFE14D), Color(0xFF4DDC7A),
    Color(0xFF3DB8FF), Color(0xFF5B6CFF), Color(0xFFB36BFF),
)

private const val COOKIE = "M54,18 C62,18 67,21 73,24 C79,27 84,32 87,38 C90,44 90,50 90,54 " +
    "C90,58 90,64 87,70 C84,76 79,81 73,84 C67,87 62,90 54,90 C46,90 41,87 35,84 C29,81 24,76 21,70 " +
    "C18,64 18,58 18,54 C18,50 18,44 21,38 C24,32 29,27 35,24 C41,21 46,18 54,18 Z"

/** Draws in the 108 x 108 coordinate space of the splash vector. */
private fun DrawScope.viewport(block: DrawScope.() -> Unit) =
    scale(size.width / 108f, pivot = Offset.Zero, block = block)

private fun prismPath() = Path().apply {
    moveTo(44f, 33f); lineTo(27f, 67f); lineTo(61f, 67f); close()
}

private fun DrawScope.prism(color: Color, alpha: Float = 1f) {
    drawPath(prismPath(), color, alpha)
    drawPath(prismPath(), color, alpha, Stroke(10f, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

/** Small tilt relative to how the phone was held at launch, each axis in -1..1. */
@Composable
private fun rememberTilt(): () -> Offset {
    val context = LocalContext.current
    val tilt = remember { mutableStateOf(Offset.Zero) }
    DisposableEffect(Unit) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        var origin: Offset? = null
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val now = Offset(event.values[0], event.values[1])
                val base = origin ?: now.also { origin = it }
                tilt.value = Offset(
                    ((base.x - now.x) / 3f).coerceIn(-1f, 1f),
                    ((now.y - base.y) / 3f).coerceIn(-1f, 1f),
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sensor != null) manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        onDispose { manager?.unregisterListener(listener) }
    }
    return { tilt.value }
}

/**
 * Plays over Home on a cold open. The first frame matches the system splash (badge and prism).
 *
 * @param style null until the saved choice has loaded.
 * @param start true once the system splash is gone and Home is composed.
 * @param onReveal Home's entrance progress, 0 to 1.
 */
@Composable
fun LaunchAnimationOverlay(
    style: LaunchStyle?,
    start: Boolean,
    snow: Boolean,
    onReveal: (Float) -> Unit,
    onFinished: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)
    val reveal by rememberUpdatedState(onReveal)
    val tilt = rememberTilt()
    var skipped by remember { mutableStateOf(false) }
    val ready = start && style != null

    // Never leave Home covered if the splash callback does not arrive.
    LaunchedEffect(Unit) {
        delay(START_TIMEOUT_MS)
        if (progress.value == 0f) finish()
    }
    LaunchedEffect(ready, skipped) {
        if (skipped) {
            progress.animateTo(1f, tween(150))
        } else if (ready) {
            progress.animateTo(1f, tween(DURATION_MS, easing = LinearEasing))
        } else {
            return@LaunchedEffect
        }
        reveal(1f)
        finish()
    }
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { progress.value }
            .collect { reveal(ease(seg(it, 0.66f, 1f))) }
    }

    val background = colorResource(R.color.spectra_splash_bg)
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { skipped = true } },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val t = progress.value
            drawRect(background, alpha = 1f - ease(seg(t, 0.64f, 0.9f)))
            if (snow) snowfall(t, tilt())
        }
        if (style == LaunchStyle.DEPTH) {
            PrismDepth({ progress.value }, tilt)
        } else {
            SpectrumReveal({ progress.value }, tilt)
        }
    }
}

/** Far parallax layer for the Winter Spectrum theme. */
private fun DrawScope.snowfall(t: Float, tilt: Offset) {
    repeat(14) { i ->
        val x = size.width * ((i * 0.37f) % 1f) + tilt.x * 10.dp.toPx()
        val y = size.height * ((i * 0.61f) % 1f) + t * 40.dp.toPx()
        drawCircle(Spectrum[4], 2.5.dp.toPx(), Offset(x, y), alpha = 0.5f * (1f - seg(t, 0.6f, 0.9f)))
    }
}

@Composable
private fun PrismDepth(progress: () -> Float, tilt: () -> Offset) {
    val cookie = colorResource(R.color.spectra_splash_cookie)
    val prism = colorResource(R.color.spectra_splash_prism)
    val beam = colorResource(R.color.spectra_splash_beam)
    val rays = listOf(
        colorResource(R.color.spectra_splash_ray_top),
        colorResource(R.color.spectra_splash_ray_mid),
        colorResource(R.color.spectra_splash_ray_bot),
    )
    val cookiePath = remember { PathParser().parsePathString(COOKIE).toPath() }

    @Composable
    fun layer(depth: Float, appearsAt: Float?, draw: DrawScope.() -> Unit) {
        Canvas(
            Modifier
                .size(288.dp)
                .graphicsLayer {
                    val t = progress()
                    val lean = tilt()
                    val fly = seg(t, 0.55f, 0.9f).let { it * it }
                    // One swing out and back, starting and ending square to the viewer.
                    val swing = sin(PI.toFloat() * ease(seg(t, 0f, 0.6f)))
                    val yaw = -30f * swing + lean.x * 10f * (1f - fly)
                    val pitch = 12f * swing + lean.y * 10f * (1f - fly)
                    val pop = appearsAt?.let { overshoot(seg(t, it, it + 0.25f)) } ?: 1f
                    val z = depth * ease(seg(t, 0f, 0.3f))
                    val zoom = pop * (1f + fly * (3f + depth / 40f))
                    rotationY = yaw
                    rotationX = pitch
                    translationX = sin(yaw * PI.toFloat() / 180f) * z * density
                    translationY = -sin(pitch * PI.toFloat() / 180f) * z * density
                    scaleX = zoom
                    scaleY = zoom
                    alpha = if (pop <= 0f) 0f else 1f - seg(t, 0.68f, 0.86f)
                    cameraDistance = 16f * density
                },
        ) { viewport(draw) }
    }

    fun DrawScope.ray(color: Color, angle: Float) {
        val radians = angle * PI.toFloat() / 180f
        drawLine(
            color,
            Offset(58f, 54f),
            Offset(58f + 25f * cos(radians), 54f + 25f * sin(radians)),
            strokeWidth = 8f,
            cap = StrokeCap.Round,
        )
    }

    layer(-70f, null) { drawPath(cookiePath, cookie) }
    layer(-25f, 0.08f) { drawLine(beam, Offset(19.5f, 54f), Offset(38.5f, 54f), 7f, StrokeCap.Round) }
    layer(15f, 0.2f) { ray(rays[0], -21f) }
    layer(30f, 0.25f) { ray(rays[1], 0f) }
    layer(45f, 0.3f) { ray(rays[2], 21f) }
    layer(75f, null) { prism(prism) }
}

@Composable
private fun SpectrumReveal(progress: () -> Float, tilt: () -> Offset) {
    val cookie = colorResource(R.color.spectra_splash_cookie)
    val prismColor = colorResource(R.color.spectra_splash_prism)
    val background = colorResource(R.color.spectra_splash_bg)
    // Additive light washes out on a light background.
    val dark = background.luminance() < 0.5f
    val light = if (dark) Color.White else colorResource(R.color.spectra_splash_beam)
    val blend = if (dark) BlendMode.Plus else BlendMode.SrcOver
    val cookiePath = remember { PathParser().parsePathString(COOKIE).toPath() }

    // Beam and colours: the near-screen layer, moving most with tilt.
    Canvas(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationX = tilt().x * 14.dp.toPx()
                translationY = tilt().y * 14.dp.toPx()
            },
    ) {
        val t = progress()
        val unit = 288.dp.toPx() / 108f
        fun point(x: Float, y: Float) = center + Offset((x - 54f) * unit, (y - 54f) * unit)

        val beam = ease(seg(t, 0.05f, 0.28f))
        val inside = seg(t, 0.28f, 0.36f)
        val beamAlpha = 1f - seg(t, 0.55f, 0.72f)
        val from = Offset(0f, center.y + 40.dp.toPx())
        val entry = point(36f, 56f)
        val exit = point(51f, 54f)
        if (beam > 0f) {
            drawLine(light, from, from + (entry - from) * beam, 5.dp.toPx(), StrokeCap.Round, alpha = beamAlpha)
        }
        if (inside > 0f) {
            drawLine(light, entry, entry + (exit - entry) * inside, 4.dp.toPx(), StrokeCap.Round, alpha = beamAlpha)
        }

        val fan = ease(seg(t, 0.34f, 0.6f))
        if (fan <= 0f) return@Canvas
        val sweep = ease(seg(t, 0.58f, 0.82f))
        val alpha = 0.85f * (1f - ease(seg(t, 0.74f, 1f)))
        val origin = exit - Offset(sweep * size.width * 0.7f, 0f)
        val length = fan * (size.width + size.height)
        Spectrum.forEachIndexed { i, color ->
            val middle = (i - 3) * (0.13f + sweep * 0.22f) + 0.12f * (1f - sweep)
            val half = 0.066f + sweep * 0.2f
            val band = Path().apply {
                moveTo(origin.x, origin.y)
                lineTo(origin.x + cos(middle - half) * length, origin.y + sin(middle - half) * length)
                lineTo(origin.x + cos(middle + half) * length, origin.y + sin(middle + half) * length)
                close()
            }
            drawPath(band, color, alpha = alpha, blendMode = blend)
        }
    }

    // Badge and prism: turn once, then the camera passes through them.
    Canvas(
        Modifier
            .size(288.dp)
            .graphicsLayer {
                val t = progress()
                val fly = seg(t, 0.58f, 0.82f).let { it * it }
                rotationY = -28f * sin(PI.toFloat() * ease(seg(t, 0f, 0.5f))) + tilt().x * 8f * (1f - fly)
                rotationX = tilt().y * 8f * (1f - fly)
                scaleX = 1f + fly * 5f
                scaleY = 1f + fly * 5f
                alpha = 1f - seg(t, 0.62f, 0.8f)
                cameraDistance = 16f * density
            },
    ) {
        viewport {
            drawPath(cookiePath, cookie, alpha = 1f - seg(progress(), 0.4f, 0.65f))
            // Glass: the prism turns translucent as the light arrives.
            prism(prismColor, 1f - 0.45f * seg(progress(), 0.2f, 0.36f))
        }
    }
}
