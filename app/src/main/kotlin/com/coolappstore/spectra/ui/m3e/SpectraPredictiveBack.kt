// SPDX-License-Identifier: GPL-3.0-or-later
package com.coolappstore.spectra.ui.m3e

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow

data class PredictiveBackState(
    val isActive: Boolean = false,
    val progress: Float = 0f,
    val swipeEdge: Int = BackEventCompat.EDGE_LEFT,
)

val LocalPredictiveBackState = compositionLocalOf { PredictiveBackState() }

/**
 * Standard Android 14+ predictive back container:
 * As the user drags back from the left or right edge, the screen smoothly shrinks
 * and shifts toward the edge with rounded corners, snapping back on cancel or popping on commit.
 */
@Composable
fun SpectraPredictiveBackContainer(
    enabled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var gestureActive by remember { mutableStateOf(false) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var rawProgress by remember { mutableFloatStateOf(0f) }
    val animatedProgress = remember { Animatable(0f) }
    val density = LocalDensity.current

    PredictiveBackHandler(enabled = enabled) { progressFlow: Flow<BackEventCompat> ->
        gestureActive = true
        try {
            progressFlow.collect { event ->
                swipeEdge = event.swipeEdge
                rawProgress = event.progress.coerceIn(0f, 1f)
                animatedProgress.snapTo(rawProgress)
            }
            gestureActive = false
            animatedProgress.snapTo(0f)
            onBack()
        } catch (_: CancellationException) {
            gestureActive = false
            animatedProgress.animateTo(0f, animationSpec = PetalSpring.quick())
            rawProgress = 0f
        }
    }

    val p = animatedProgress.value.coerceIn(0f, 1f)
    val scale = 1f - 0.10f * p
    val shiftPx = with(density) { 18.dp.toPx() } * p *
        if (swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
    val cornerDp = (28f * (p * 3f).coerceIn(0f, 1f)).dp

    CompositionLocalProvider(
        LocalPredictiveBackState provides PredictiveBackState(
            isActive = gestureActive,
            progress = p,
            swipeEdge = swipeEdge,
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = shiftPx
                    transformOrigin = TransformOrigin(
                        pivotFractionX = if (swipeEdge == BackEventCompat.EDGE_LEFT) 0.72f else 0.28f,
                        pivotFractionY = 0.5f,
                    )
                }
                .then(if (p > 0.005f) Modifier.clip(RoundedCornerShape(cornerDp)) else Modifier)
        ) {
            content()
        }
    }
}
