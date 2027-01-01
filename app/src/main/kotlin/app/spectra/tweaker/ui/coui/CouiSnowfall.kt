// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.coui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import io.github.suqi8.coui.kmp.theme.COUITheme
import kotlin.math.sin
import kotlin.random.Random

private class Flake(val x: Float, val y: Float, val radius: Float, val speed: Float, val phase: Float)

/** Touch-transparent snow layer. The frame loop runs only while this is composed. */
@Composable
fun CouiSnowfall(modifier: Modifier = Modifier) {
    val flakes = remember {
        List(34) {
            Flake(Random.nextFloat(), Random.nextFloat(), 1f + Random.nextFloat() * 2f,
                0.02f + Random.nextFloat() * 0.04f, Random.nextFloat() * 6.28f)
        }
    }
    var seconds by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds = (it - start) / 1_000_000_000f }
    }
    val color = COUITheme.colorScheme.labelSecondary.copy(alpha = 0.45f)
    Canvas(modifier.fillMaxSize()) {
        flakes.forEach { f ->
            val y = (f.y + seconds * f.speed) % 1f
            val drift = sin(seconds + f.phase) * 8.dp.toPx()
            drawCircle(color, f.radius.dp.toPx(), Offset(f.x * size.width + drift, y * size.height))
        }
    }
}
