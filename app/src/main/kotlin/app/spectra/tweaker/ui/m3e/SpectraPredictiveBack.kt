// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.activity.BackEventCompat
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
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
private const val POSE_DURATION_MS = 360
private const val FALLBACK_DIM = 0.16f

/**
 * Petal-style predictive back + depth-blur page container.
 *
 * All poses are driven by child animations of the NavHost transition, so the real system
 * gesture scrubs them live and commit/cancel settle without snapping or double-animating:
 *  - Foreground screen (pop exit): scales down, rounded corners and shadow grow, slides out
 *    toward the swipe direction and fades at the very end.
 *  - Screen behind (pop enter): parallax slide-in, depth blur and dim that clear as the top
 *    card leaves. Blur strength, dim and on/off follow the Background Blur settings.
 *  - Screen covered by a forward push: same depth blur/dim, so push and back match.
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

    // Settings wiring: master toggle + "Blur During Back Gesture" + strength + dim.
    val blurOn = blur.enabled
    val blurDp = if (blurOn) blur.strengthDp.coerceAtMost(40f) else 0f
    val dimMax = if (blurOn) (blur.dim * 2f).coerceIn(0f, 0.5f) else FALLBACK_DIM

    CompositionLocalProvider(LocalPredictiveBackState provides backState) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    when (latch.role) {
                        PredictiveTransitionRole.FOREGROUND_POP_EXIT -> {
                            val p = exitP.value.coerceIn(0f, 1f)
                            val slide = 0.10f * p + 0.90f * p.pow(2.5f)
                            val s = 1f - 0.14f * p
                            val chrome = (p * 6f).coerceIn(0f, 1f)
                            scaleX = s
                            scaleY = s
                            translationX = latch.dir * size.width * slide
                            alpha = 1f - ((p - 0.85f) / 0.15f).coerceIn(0f, 1f)
                            if (chrome > 0f) {
                                shape = RoundedCornerShape((32f * chrome).dp)
                                clip = true
                                shadowElevation = 16f * chrome * density
                            }
                        }

                        PredictiveTransitionRole.BEHIND_POP_ENTER -> {
                            val q = enterQ.value.coerceIn(0f, 1f)
                            translationX = -latch.dir * size.width * 0.22f * q
                            val s = 1f - 0.05f * q
                            scaleX = s
                            scaleY = s
                            val r = blurDp * density * q
                            renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Clamp) else null
                        }

                        PredictiveTransitionRole.BEHIND_EXIT -> {
                            val r = blurDp * density * exitP.value.coerceIn(0f, 1f)
                            renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Clamp) else null
                        }

                        PredictiveTransitionRole.NONE -> Unit
                    }
                }
                .drawWithContent {
                    drawContent()
                    val a = when (latch.role) {
                        PredictiveTransitionRole.BEHIND_POP_ENTER -> dimMax * enterQ.value
                        PredictiveTransitionRole.BEHIND_EXIT -> dimMax * exitP.value
                        else -> 0f
                    }.coerceIn(0f, 1f)
                    if (a > 0.004f) drawRect(Color.Black.copy(alpha = a))
                },
        ) {
            content()
        }
    }
}
