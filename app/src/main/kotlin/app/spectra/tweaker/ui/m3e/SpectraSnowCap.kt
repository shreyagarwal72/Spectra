// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.sin

private const val PILE_MS = 12_000

/** Winter Spectrum: snow piles on a container's top edge. Touch it to brush it off; it builds back. */
@Composable
fun Modifier.snowCap(position: PetalGroupPosition = PetalGroupPosition.SINGLE): Modifier {
    val onTop = position == PetalGroupPosition.TOP || position == PetalGroupPosition.SINGLE
    if (!onTop || !rememberWinterSpectrum()) return this

    val scheme = MaterialTheme.colorScheme
    // Tinted rather than pure white, so it still shows in light mode.
    val whiten = if (scheme.background.luminance() < 0.5f) 0.75f else 0.4f
    val snow = lerp(scheme.primary, Color.White, whiten)
    val still = rememberReduceMotion() || PetalSpring.reduceMotion
    val pile = remember { Animatable(0f) }
    var brushed by remember { mutableIntStateOf(0) }

    val slide = remember { Animatable(0f) }
    // Only flings that happen while this card is on screen count.
    val gustsAtStart = remember { SnowWind.gusts }
    LaunchedEffect(SnowWind.gusts) {
        if (!still && SnowWind.gusts != gustsAtStart) {
            slide.animateTo(1f, tween(450))
            brushed++
        }
    }

    LaunchedEffect(brushed, still) {
        slide.snapTo(0f)
        if (still) {
            pile.snapTo(1f)
        } else {
            pile.snapTo(0f)
            pile.animateTo(1f, tween(PILE_MS, delayMillis = 400, easing = LinearOutSlowInEasing))
        }
    }

    return this
        .pointerInput(still) {
            // Watches without consuming, so the card's own clicks and scrolling keep working.
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (!still && down.position.y < 20.dp.toPx()) brushed++
            }
        }
        .drawWithContent {
            drawContent()
            val height = 8.dp.toPx() * pile.value
            if (height <= 0.5f || slide.value >= 1f) return@drawWithContent
            val inset = 18.dp.toPx()
            val width = size.width - inset * 2
            val path = Path().apply {
                moveTo(inset, 0f)
                for (i in 1..23) {
                    val x = inset + width * i / 24f
                    val edge = (minOf(i, 24 - i) / 4f).coerceAtMost(1f)
                    val bump = 0.7f + 0.3f * sin(i * 1.3f) * sin(i * 0.5f)
                    lineTo(x, -height * bump * edge)
                }
                lineTo(size.width - inset, 0f)
                for (i in 23 downTo 1) {
                    val drip = 2.dp.toPx() + 2.dp.toPx() * sin(i * 0.9f)
                    lineTo(inset + width * i / 24f, drip * pile.value)
                }
                close()
            }
            translate(top = slide.value * 28.dp.toPx()) {
                drawPath(path, snow, alpha = 1f - slide.value)
            }
        }
}
