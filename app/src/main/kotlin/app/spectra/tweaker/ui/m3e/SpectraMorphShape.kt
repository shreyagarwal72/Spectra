// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.toPath
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Springs from one M3E shape to the next with a quarter turn. Holds the first shape when [still]. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpectraMorphShape(color: Color, still: Boolean, modifier: Modifier = Modifier) {
    val morphs = remember {
        val shapes = listOf(MaterialShapes.Cookie9Sided, MaterialShapes.SoftBurst, MaterialShapes.Clover8Leaf)
        shapes.indices.map { Morph(shapes[it], shapes[(it + 1) % shapes.size]) }
    }
    val step = remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(0f) }
    // Reused every frame to avoid allocations.
    val path = remember { android.graphics.Path() }
    val matrix = remember { android.graphics.Matrix() }

    LaunchedEffect(still) {
        progress.snapTo(0f)
        step.intValue = 0
        if (still) return@LaunchedEffect
        while (true) {
            launch { progress.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 200f)) }
            delay(900)
            progress.snapTo(0f)
            // 12 = common cycle of 3 shapes and 4 quarter turns.
            step.intValue = (step.intValue + 1) % 12
        }
    }

    Canvas(modifier) {
        val p = progress.value
        morphs[step.intValue % morphs.size].toPath(p, path)
        matrix.setScale(size.width, size.height)
        path.transform(matrix)
        val pulse = 1f + 0.08f * sin(PI.toFloat() * p.coerceIn(0f, 1f))
        rotate((step.intValue + p) * 90f) {
            scale(pulse) { drawPath(path.asComposePath(), color) }
        }
    }
}
