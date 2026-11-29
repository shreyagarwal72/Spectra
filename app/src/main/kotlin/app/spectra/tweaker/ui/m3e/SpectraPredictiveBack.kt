// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Color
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
    val touchY: Float = 0f,
    val initialTouchY: Float = 0f,
)

val LocalPredictiveBackState = compositionLocalOf { PredictiveBackState() }

/**
 * Petal-style Predictive Back & Page-Stack container:
 * - Tracks swipeEdge, progress, and vertical touchY delta.
 * - Scales foreground page cleanly (1.0 -> 0.86) with 32.dp rounded corners and 16.dp elevation.
 * - Applies behind-page depth dim during NavHost push/pop transitions so internal pages
 *   behave like true layered pages.
 */
@Composable
fun SpectraPredictiveBackContainer(
    enabled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    isBehindTop: Boolean = false,
    content: @Composable () -> Unit,
) {
    var gestureActive by remember { mutableStateOf(false) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var touchY by remember { mutableFloatStateOf(0f) }
    var initialTouchY by remember { mutableFloatStateOf(0f) }
    val animatedProgress = remember { Animatable(0f) }
    val density = LocalDensity.current

    PredictiveBackHandler(enabled = enabled) { progressFlow: Flow<BackEventCompat> ->
        gestureActive = true
        var capturedInitial = false
        try {
            progressFlow.collect { event ->
                swipeEdge = event.swipeEdge
                touchY = event.touchY
                if (!capturedInitial) {
                    initialTouchY = event.touchY
                    capturedInitial = true
                }
                animatedProgress.snapTo(event.progress.coerceIn(0f, 1f))
            }
            gestureActive = false
            onBack()
        } catch (_: CancellationException) {
            gestureActive = false
            animatedProgress.animateTo(0f, animationSpec = PetalSpring.quick())
            touchY = 0f
            initialTouchY = 0f
        }
    }

    val p = animatedProgress.value.coerceIn(0f, 1f)
    val scale = 1f - 0.14f * p
    val shiftXPx = with(density) { 28.dp.toPx() } * p *
        if (swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
    val shiftYPx = if (gestureActive) ((touchY - initialTouchY) * 0.16f).coerceIn(-60f, 60f) else 0f
    val cornerDp = (32f * (p * 3f).coerceIn(0f, 1f)).dp
    val shadowPx = with(density) { (16f * (p * 4f).coerceIn(0f, 1f)).dp.toPx() }

    val transition = animatedVisibilityScope?.transition
    val behindDimAlpha = if (transition != null && isBehindTop) {
        val anim by transition.animateFloat(
            transitionSpec = { PetalSpring.calm() },
            label = "behindDim",
        ) { state ->
            if (state == EnterExitState.PostExit || state == EnterExitState.PreEnter) 0.28f else 0f
        }
        anim
    } else 0f

    CompositionLocalProvider(
        LocalPredictiveBackState provides PredictiveBackState(
            isActive = gestureActive,
            progress = p,
            swipeEdge = swipeEdge,
            touchY = touchY,
            initialTouchY = initialTouchY,
        )
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = shiftXPx
                    translationY = shiftYPx
                    shadowElevation = shadowPx
                    shape = RoundedCornerShape(cornerDp)
                    clip = p > 0.005f
                    transformOrigin = TransformOrigin(
                        pivotFractionX = if (swipeEdge == BackEventCompat.EDGE_LEFT) 0.78f else 0.22f,
                        pivotFractionY = 0.5f,
                    )
                }
        ) {
            content()
            if (behindDimAlpha > 0.005f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = behindDimAlpha))
                )
            }
        }
    }
}
