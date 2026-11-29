// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

data class PredictiveBackState(
    val isActive: Boolean = false,
    val progress: Float = 0f,
    val swipeEdge: Int = BackEventCompat.EDGE_LEFT,
    val touchY: Float = 0f,
    val initialTouchY: Float = 0f,
)

val LocalPredictiveBackState = compositionLocalOf { PredictiveBackState() }

private enum class PredictiveTransitionRole {
    NONE,
    BEHIND_EXIT,
    BEHIND_POP_ENTER,
    FOREGROUND_POP_EXIT,
}

/**
 * Petal-style Predictive Back & Depth-Blur Page Container:
 * Works directly with Navigation Compose's native SeekableTransitionState so
 * predictive back gestures, cancels, and commits scrub live without snapping or
 * double-animating:
 * - Underlying screen (`BEHIND_POP_ENTER` / `BEHIND_EXIT`): live 16.dp RenderEffect
 *   depth blur + subtle dark scrim that clears smoothly as the top card leaves.
 * - Foreground exiting screen (`FOREGROUND_POP_EXIT`): crisp surface with smooth
 *   0.dp -> 28.dp rounded corners and 18.dp elevation shadow during the pull.
 */
@Composable
fun SpectraPredictiveBackContainer(
    route: String,
    currentRoute: String?,
    lastTransitionWasPop: Boolean,
    modifier: Modifier = Modifier,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    content: @Composable () -> Unit,
) {
    val transition = animatedVisibilityScope?.transition
    val density = LocalDensity.current
    var activeRole by remember(route) { mutableStateOf(PredictiveTransitionRole.NONE) }

    if (transition != null) {
        val currentState = transition.currentState
        val targetState = transition.targetState
        if (currentState == EnterExitState.Visible && targetState == EnterExitState.Visible) {
            if (activeRole != PredictiveTransitionRole.NONE) {
                activeRole = PredictiveTransitionRole.NONE
            }
        } else if (activeRole == PredictiveTransitionRole.NONE && currentState != targetState) {
            activeRole = when {
                currentState == EnterExitState.PreEnter &&
                    targetState == EnterExitState.Visible &&
                    (currentRoute != route || lastTransitionWasPop) -> {
                    PredictiveTransitionRole.BEHIND_POP_ENTER
                }

                currentState == EnterExitState.Visible &&
                    targetState == EnterExitState.PostExit &&
                    currentRoute != route &&
                    !lastTransitionWasPop -> {
                    PredictiveTransitionRole.BEHIND_EXIT
                }

                currentState == EnterExitState.Visible &&
                    targetState == EnterExitState.PostExit -> {
                    PredictiveTransitionRole.FOREGROUND_POP_EXIT
                }

                else -> PredictiveTransitionRole.NONE
            }
        }
    }

    val blurDp = if (transition != null) {
        val anim by transition.animateDp(
            transitionSpec = { PetalSpring.calm() },
            label = "petalDepthBlur",
        ) { state ->
            when (activeRole) {
                PredictiveTransitionRole.BEHIND_POP_ENTER ->
                    if (state == EnterExitState.PreEnter) 16.dp else 0.dp
                PredictiveTransitionRole.BEHIND_EXIT ->
                    if (state == EnterExitState.PostExit) 16.dp else 0.dp
                else -> 0.dp
            }
        }
        anim
    } else 0.dp

    val dimAlpha = if (transition != null) {
        val anim by transition.animateFloat(
            transitionSpec = { PetalSpring.calm() },
            label = "petalDepthDim",
        ) { state ->
            when (activeRole) {
                PredictiveTransitionRole.BEHIND_POP_ENTER ->
                    if (state == EnterExitState.PreEnter) 0.32f else 0f
                PredictiveTransitionRole.BEHIND_EXIT ->
                    if (state == EnterExitState.PostExit) 0.32f else 0f
                else -> 0f
            }
        }
        anim
    } else 0f

    val cornerDp = if (transition != null) {
        val anim by transition.animateDp(
            transitionSpec = { PetalSpring.calm() },
            label = "petalExitCorner",
        ) { state ->
            if (activeRole == PredictiveTransitionRole.FOREGROUND_POP_EXIT && state == EnterExitState.PostExit) {
                28.dp
            } else {
                0.dp
            }
        }
        anim
    } else 0.dp

    val shadowDp = if (transition != null) {
        val anim by transition.animateDp(
            transitionSpec = { PetalSpring.calm() },
            label = "petalExitShadow",
        ) { state ->
            if (activeRole == PredictiveTransitionRole.FOREGROUND_POP_EXIT && state == EnterExitState.PostExit) {
                18.dp
            } else {
                0.dp
            }
        }
        anim
    } else 0.dp

    CompositionLocalProvider(
        LocalPredictiveBackState provides PredictiveBackState(),
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .then(if (blurDp > 0.5.dp) Modifier.blur(blurDp) else Modifier)
                .graphicsLayer {
                    if (cornerDp > 0.5.dp || shadowDp > 0.5.dp) {
                        shape = RoundedCornerShape(cornerDp)
                        clip = cornerDp > 0.5.dp
                        shadowElevation = with(density) { shadowDp.toPx() }
                    }
                },
        ) {
            content()
            if (dimAlpha > 0.005f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha)),
                )
            }
        }
    }
}
