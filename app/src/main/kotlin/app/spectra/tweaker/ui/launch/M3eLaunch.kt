// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.launch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/** Where Home's header and mark are, so the splash can land on them. */
object LaunchTarget {
    var header: LayoutCoordinates? = null
    var mark: LayoutCoordinates? = null
    var content by mutableStateOf(1f)
}

private const val STEP = 0.33f
private const val GO = 1.42f
internal const val M3E_SECONDS = GO + 1.15f

/** Underdamped spring from 0 to 1, starting at rest. */
private fun spring(t: Float, damping: Float, stiffness: Float): Float {
    if (t <= 0f) return 0f
    val w = sqrt(stiffness)
    val wd = w * sqrt(1f - damping * damping)
    return 1f - exp(-damping * w * t) * (cos(wd * t) + damping * w / wd * sin(wd * t))
}

private fun smooth(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
private fun mix(a: Float, b: Float, f: Float) = a + (b - a) * f

/** Circle, cookie, clover, flower, circle: lobes and depth. */
private val Shapes = listOf(0 to 0f, 9 to 0.075f, 4 to 0.19f, 6 to 0.15f, 0 to 0f)

private fun radius(shape: Pair<Int, Float>, angle: Float) =
    if (shape.first == 0) 36f else 37f * (1f + shape.second * cos(shape.first * angle))

@Composable
internal fun M3eSplash(seconds: () -> Float) {
    val cookie = colorResource(R.color.spectra_splash_cookie)
    val prism = colorResource(R.color.spectra_splash_prism)
    val beam = colorResource(R.color.spectra_splash_beam)
    val top = colorResource(R.color.spectra_splash_ray_top)
    val mid = colorResource(R.color.spectra_splash_ray_mid)
    val bottom = colorResource(R.color.spectra_splash_ray_bot)
    val scheme = MaterialTheme.colorScheme
    val blue = lerp(cookie, mid, 0.25f)
    val tones = listOf(cookie, blue, lerp(cookie, top, 0.3f), lerp(blue, top, 0.2f), cookie)

    Canvas(Modifier.fillMaxSize()) {
        val t = seconds()
        val u = t - GO
        val unit = 288.dp.toPx() / 108f
        fun splash(x: Float, y: Float) = center + Offset((x - 54f) * unit, (y - 54f) * unit)
        val markBox = LaunchTarget.mark?.takeIf { it.isAttached }?.boundsInRoot()
        val headerBox = LaunchTarget.header?.takeIf { it.isAttached }?.boundsInRoot()
        val landing = markBox != null && headerBox != null
        // Cross-fades to the real header once everything has landed.
        val alpha = 1f - smooth((u - 0.55f) / 0.45f)

        var pulse = 1f
        var pop = 0f
        if (u < 0f) {
            val envelope = smooth(t / 0.3f) * smooth(-u / 0.3f)
            pulse = 1f + 0.03f * envelope * (1f - cos(2f * PI.toFloat() * (t - 0.04f) / STEP))
            // The prism squashes and pops back each time a morph starts.
            repeat(4) {
                val since = t - 0.04f - it * STEP
                if (since > 0f) pop += exp(-9f * since) * sin(18f * since)
            }
            pop *= smooth(-u / 0.3f)

            fun outline(time: Float, grow: Float, alpha: Float) {
                val springs = FloatArray(4) { spring(time - 0.04f - it * STEP, 0.55f, 420f) }
                var turn = 0f
                repeat(4) { turn += (PI.toFloat() / 2f) * spring(time - 0.04f - it * STEP, 0.72f, 240f) }
                var color: Color = tones[0]
                repeat(4) { color = lerp(color, tones[it + 1], springs[it].coerceIn(0f, 1f)) }
                val path = Path()
                for (i in 0 until 180) {
                    val angle = i * 2f * PI.toFloat() / 180f
                    var r = 36f
                    repeat(4) { r += (radius(Shapes[it + 1], angle) - radius(Shapes[it], angle)) * springs[it] }
                    val d = r * grow * pulse
                    val p = splash(54f + d * cos(angle + turn), 54f + d * sin(angle + turn))
                    if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                }
                path.close()
                drawPath(path, color, alpha = alpha)
            }
            // A faint halo that trails the shape by a beat, then fades before landing.
            outline(t - 0.09f, 1.22f, 0.22f * envelope)
            outline(t, 1f, 1f)
        } else if (headerBox != null && landing) {
            val m = spring(u, 0.72f, 190f)
            val w = min(1f, spring(u - 0.02f, 0.95f, 190f))
            val r = 36f * unit
            val rect = Rect(
                mix(center.x - r, headerBox.left, w),
                mix(center.y - r, headerBox.top - 40.dp.toPx(), m),
                mix(center.x + r, headerBox.right, w),
                mix(center.y + r, headerBox.bottom, m),
            )
            val corner = max(0f, mix(r, 28.dp.toPx(), m.coerceIn(0f, 1f)))
            val path = Path().apply { addRoundRect(RoundRect(rect, CornerRadius(corner))) }
            drawPath(path, lerp(cookie, scheme.surfaceContainer, m.coerceIn(0f, 1f)), alpha = alpha)
        } else {
            drawCircle(cookie, 36f * unit, center, alpha = 1f - smooth(u / 0.4f))
        }

        val fx = if (landing) spring(u, 0.78f, 170f) else 0f
        val fy = if (landing) spring(u, 0.72f, 200f) else 0f
        val colorShift = fy.coerceIn(0f, 1f)
        val markScale = markBox?.let { min(it.width / 69f, it.height / 45f) } ?: unit
        val scale = mix(unit * pulse, markScale, colorShift)
        val markAlpha = if (landing) 1f - smooth((u - 0.85f) / 0.3f) else 1f - smooth(u / 0.4f)

        // Starts where the system splash draws it, then glides to the middle of the shape.
        val centring = smooth(t / 0.3f)

        fun point(x: Float, y: Float): Offset {
            val from = splash(
                47f + 7f * centring + (x - 47f) * pulse * (1f + 0.14f * pop),
                55f - 1.33f * centring + (y - 55f) * pulse * (1f - 0.10f * pop),
            )
            val box = markBox ?: return from
            val toX = box.left + (box.width - 69f * markScale) / 2f + (x - 18f) * markScale
            val toY = box.top + (box.height - 45f * markScale) / 2f + (y - 29f) * markScale
            return Offset(mix(from.x, toX, fx), mix(from.y, toY, fy))
        }

        fun ray(index: Int, color: Color, x1: Float, y1: Float, x2: Float, y2: Float) {
            val g = spring(u - 0.26f - index * 0.045f, 0.55f, 320f)
            if (!landing || g <= 0.01f) return
            drawLine(
                color, point(x1, y1), point(mix(x1, x2, g), mix(y1, y2, g)),
                strokeWidth = 6f * scale * min(1f, g * 1.5f), cap = StrokeCap.Round, alpha = markAlpha,
            )
        }
        ray(0, lerp(beam, scheme.onSurface, colorShift), 36f, 56.5f, 23.5f, 60.5f)
        ray(1, lerp(top, scheme.tertiary, colorShift), 70f, 46.5f, 81f, 40.5f)
        ray(2, lerp(mid, scheme.primary, colorShift), 69f, 55f, 82f, 55f)
        ray(3, lerp(bottom, scheme.secondary, colorShift), 71f, 63.5f, 81f, 69f)

        val a = point(47f, 36f)
        val b = point(33f, 65f)
        val c = point(61f, 65f)
        val triangle = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close() }
        val prismColor = lerp(prism, scheme.primary, colorShift)
        drawPath(triangle, prismColor, alpha = markAlpha)
        drawPath(triangle, prismColor, markAlpha, Stroke(9f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
