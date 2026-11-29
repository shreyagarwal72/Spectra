// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import kotlin.math.pow

data class PredictiveBackState(
    val isActive: Boolean = false,
    val progress: Float = 0f,
    val swipeEdge: Int = BackEventCompat.EDGE_LEFT,
    val touchY: Float = 0f,
    val initialTouchY: Float = 0f,
)

private val IdleBackState: State<PredictiveBackState> = object : State<PredictiveBackState> {
    override val value: PredictiveBackState = PredictiveBackState()
}

/**
 * Live gesture state of the screen that is currently being swiped away. Provided as a [State] so
 * that only the readers (the header's draw lambda) update per frame, never the whole screen.
 */
val LocalPredictiveBackState = compositionLocalOf { IdleBackState }

/**
 * Which way the navigation transition that is about to run goes. Set from the NavHost's own
 * transition lambdas, which run before the screens of a transition are composed, so it is
 * never stale (unlike a flag updated from a destination-changed listener).
 */
object SpectraBackDirection {
    @Volatile
    var isPop: Boolean = false
}

/**
 * Best-effort edge of the last touch-down. NavHost's built-in predictive back does not expose
 * the [BackEventCompat], so the swipe edge is inferred from where the finger landed.
 */
object SpectraBackEdge {
    @Volatile
    var edge: Int = BackEventCompat.EDGE_LEFT
}

fun Modifier.trackBackEdge(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        SpectraBackEdge.edge =
            if (down.position.x < size.width / 2f) BackEventCompat.EDGE_LEFT else BackEventCompat.EDGE_RIGHT
    }
}

private enum class PredictiveTransitionRole {
    NONE,
    BEHIND_EXIT,
    BEHIND_POP_ENTER,
    FOREGROUND_POP_EXIT,
}

private class RoleLatch {
    var role = PredictiveTransitionRole.NONE
    var dir = 1f
    var edge = BackEventCompat.EDGE_LEFT
}

// Linear so that scrubbing with the finger maps 1:1 onto the gesture; commit/cancel reuse it.
private const val POSE_DURATION_MS = 350

// Petal's "petal" back style, ported 1:1 from PetalBackMotion.petal / PetalTransitions.kt.
private val BackEmphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val TOP_SCALE_DELTA = 0.15f
private const val CORNER_DP = 32f
private const val SHADOW_DP = 16f
private const val BEHIND_BASE_SCALE = 0.94f
private const val DIM_WITH_BLUR = 0.40f
private const val DIM_NO_BLUR = 0.75f

/**
 * Petal-style predictive back + depth-blur page container.
 *
 * All poses are driven by child animations of the NavHost transition, so the real system
 * gesture scrubs them live and commit/cancel settle without snapping or double-animating:
 *  - Foreground screen: Petal's exact curves (M3 emphasized scale 1 -> 0.85, cubic slide, 32dp
 *    corners, 16dp shadow).
 *  - Screen behind: scale 0.94 -> 1, parallax from a third of the width, 32dp corners, depth blur
 *    and dim (0.40, or 0.75 with blur off) that clear as the top card leaves. Blur on/off and
 *    strength follow the Background Blur settings.
 *  - Screen covered by a forward push: the same pose in reverse, so push and back mirror.
 */
@Composable
fun SpectraPredictiveBackContainer(
    entry: NavBackStackEntry,
    navController: NavController,
    modifier: Modifier = Modifier,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    content: @Composable () -> Unit,
) {
    val transition = animatedVisibilityScope?.transition
    if (transition == null) {
        Box(modifier.fillMaxSize()) { content() }
        return
    }
    PredictiveTransitionBox(transition, entry, navController, modifier, content)
}

@Composable
private fun PredictiveTransitionBox(
    transition: Transition<EnterExitState>,
    entry: NavBackStackEntry,
    navController: NavController,
    modifier: Modifier,
    content: @Composable () -> Unit,
) {
    val blur = rememberPetalBlurState(PetalBlurSurface.PREDICTIVE_BACK)
    val density = LocalDensity.current.density
    val latch = remember { RoleLatch() }

    val current = transition.currentState
    val target = transition.targetState
    if (current == EnterExitState.Visible && target == EnterExitState.Visible) {
        latch.role = PredictiveTransitionRole.NONE
    } else if (latch.role == PredictiveTransitionRole.NONE && current != target) {
        val isTop = entry.id == navController.currentBackStackEntry?.id
        val pop = SpectraBackDirection.isPop
        latch.role = when {
            current == EnterExitState.PreEnter && target == EnterExitState.Visible ->
                if (pop || !isTop) PredictiveTransitionRole.BEHIND_POP_ENTER else PredictiveTransitionRole.NONE
            current == EnterExitState.Visible && target == EnterExitState.PostExit ->
                if (pop || isTop) PredictiveTransitionRole.FOREGROUND_POP_EXIT else PredictiveTransitionRole.BEHIND_EXIT
            else -> PredictiveTransitionRole.NONE
        }
        latch.edge = SpectraBackEdge.edge
        latch.dir = if (latch.edge == BackEventCompat.EDGE_LEFT) 1f else -1f
    }

    // 0 = resting, 1 = fully gone (screen leaving) / 1 = fully behind (screen entering).
    val exitP = transition.animateFloat(
        transitionSpec = { tween(POSE_DURATION_MS, easing = LinearEasing) },
        label = "spectraExitProgress",
    ) { state -> if (state == EnterExitState.PostExit) 1f else 0f }
    val enterQ = transition.animateFloat(
        transitionSpec = { tween(POSE_DURATION_MS, easing = LinearEasing) },
        label = "spectraEnterProgress",
    ) { state -> if (state == EnterExitState.PreEnter) 1f else 0f }

    val backState = remember(transition) {
        derivedStateOf {
            if (latch.role == PredictiveTransitionRole.FOREGROUND_POP_EXIT) {
                val p = exitP.value
                PredictiveBackState(isActive = p > 0.001f, progress = p, swipeEdge = latch.edge)
            } else {
                PredictiveBackState()
            }
        }
    }

    // Settings wiring: master toggle + "Blur During Back Gesture" + strength (default 24dp = Petal's depth blur).
    val blurOn = blur.enabled
    val blurDp = if (blurOn) blur.strengthDp.coerceAtMost(40f) else 0f
    val dimMax = if (blurOn) DIM_WITH_BLUR else DIM_NO_BLUR

    CompositionLocalProvider(
        LocalPredictiveBackState provides backState,
        LocalPageBloomSettled provides (latch.role == PredictiveTransitionRole.BEHIND_POP_ENTER),
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    when (latch.role) {
                        PredictiveTransitionRole.FOREGROUND_POP_EXIT -> {
                            val p = exitP.value.coerceIn(0f, 1f)
                            val eased = BackEmphasized.transform(p)
                            val s = 1f - TOP_SCALE_DELTA * eased
                            scaleX = s
                            scaleY = s
                            translationX = latch.dir * size.width * (p * p * p)
                            val cornerDp = CORNER_DP * eased
                            if (cornerDp > 0.01f) {
                                shape = RoundedCornerShape(cornerDp.dp)
                                clip = true
                            }
                            shadowElevation = SHADOW_DP * eased * density
                        }

                        PredictiveTransitionRole.BEHIND_POP_ENTER -> {
                            val e = BackEmphasized.transform(1f - enterQ.value.coerceIn(0f, 1f))
                            val k = 1f - e
                            val s = BEHIND_BASE_SCALE + (1f - BEHIND_BASE_SCALE) * e
                            scaleX = s
                            scaleY = s
                            translationX = size.width * (-latch.dir / 3f) * k
                            val cornerDp = CORNER_DP * k
                            if (cornerDp > 0.01f) {
                                shape = RoundedCornerShape(cornerDp.dp)
                                clip = true
                            }
                            val r = blurDp * density * k
                            renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Clamp) else null
                        }

                        PredictiveTransitionRole.BEHIND_EXIT -> {
                            // Reverse of the behind pose, so a push and a back gesture mirror each other.
                            val e = BackEmphasized.transform(exitP.value.coerceIn(0f, 1f))
                            val s = 1f - (1f - BEHIND_BASE_SCALE) * e
                            scaleX = s
                            scaleY = s
                            translationX = -size.width / 3f * e
                            val cornerDp = CORNER_DP * e
                            if (cornerDp > 0.01f) {
                                shape = RoundedCornerShape(cornerDp.dp)
                                clip = true
                            }
                            val r = blurDp * density * e
                            renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Clamp) else null
                        }

                        PredictiveTransitionRole.NONE -> Unit
                    }
                }
                .drawWithContent {
                    drawContent()
                    val a = when (latch.role) {
                        PredictiveTransitionRole.BEHIND_POP_ENTER ->
                            dimMax * (1f - BackEmphasized.transform(1f - enterQ.value.coerceIn(0f, 1f)))
                        PredictiveTransitionRole.BEHIND_EXIT ->
                            dimMax * BackEmphasized.transform(exitP.value.coerceIn(0f, 1f))
                        else -> 0f
                    }.coerceIn(0f, 1f)
                    if (a > 0.004f) drawRect(Color.Black.copy(alpha = a))
                },
        ) {
            content()
        }
    }
}
