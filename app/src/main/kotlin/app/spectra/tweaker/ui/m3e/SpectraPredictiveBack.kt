// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.view.View
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlin.math.roundToInt

data class PredictiveBackState(
    val isActive: Boolean = false,
    val progress: Float = 0f,
    val swipeEdge: Int = BackEventCompat.EDGE_LEFT,
    val touchY: Float = 0f,
    val initialTouchY: Float = 0f,
    val committing: Boolean = false,
    val releaseProgress: Float = 0f,
    val releaseVelocity: Float = 0f,
    val settleTime: Float = 0f,
    val dismissed: Boolean = false,
) {
    companion object {
        val Idle = PredictiveBackState()
    }
}

val LocalPredictiveBackState = compositionLocalOf<State<PredictiveBackState>> {
    mutableStateOf(PredictiveBackState.Idle)
}

/**
 * Coordination junction between in-flight predictive back gestures and NavHost transitions.
 * Ported 1:1 from Petal's PetalPredictiveJunction: when a gesture commits, [gestureDismissed] is set
 * so that NavHost's popExitTransition knows the exit visual has already completed and avoids double-animating.
 */
object SpectraPredictiveJunction {
    var gestureDismissed by mutableStateOf(false)
        private set

    fun markGestureDismissed() {
        gestureDismissed = true
    }

    fun clearGestureDismissed() {
        gestureDismissed = false
    }
}

/**
 * LRU bitmap snapshot store for Petal-style live predictive back underlays.
 */
object PredictiveSnapshotStore {
    private const val MAX_ENTRIES = 6
    private const val SCALE = 0.5f

    private val map = object : LinkedHashMap<String, ImageBitmap>(MAX_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean =
            size > MAX_ENTRIES
    }

    fun capture(route: String, view: View) {
        if (route.isBlank() || !view.isAttachedToWindow || view.width <= 0 || view.height <= 0) return
        runCatching {
            val w = (view.width * SCALE).roundToInt().coerceAtLeast(1)
            val h = (view.height * SCALE).roundToInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bmp)
            canvas.scale(SCALE, SCALE)
            view.draw(canvas)
            synchronized(map) {
                map[route] = bmp.asImageBitmap()
            }
        }
    }

    fun get(route: String?): ImageBitmap? = synchronized(map) {
        if (route.isNullOrBlank()) null else map[route]
    }
}

// Petal's exact M3 Emphasized easing and slide curves from PetalTransitions.kt & PetalBackStyle.kt
private val PetalM3EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val PetalPopExitSlideEasing: Easing = Easing { f -> f * f * f }
private const val PETAL_POP_EXIT_MAX_SCALE_DELTA = 0.15f
private const val DEPTH_BLUR_MAX_DP = 24f
private const val DIM_MAX_WITH_BLUR = 0.40f
private const val DIM_MAX_NO_BLUR = 0.75f

/**
 * Petal-style Predictive Back & Depth-Blur Page Container:
 * - Layer 0 (underlay): previous page snapshot with 24dp depth blur, dark dim, and parallax slide-in.
 * - Layer 1 (foreground card): M3 emphasized cubic scale (1.0 -> 0.85), cubic slide, 32dp corner rounding, and 16dp shadow.
 * - Layer 2 (edge indicator): floating M3E back pill tracking the finger with haptic feedback.
 */
@Composable
fun SpectraPredictiveBackContainer(
    enabled: Boolean,
    onBack: () -> Unit,
    behindRoute: String? = null,
    modifier: Modifier = Modifier,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val blurState = rememberPetalBlurState(PetalBlurSurface.PREDICTIVE_BACK)
    val blurEnabled = blurState.enabled

    var gestureActive by remember { mutableStateOf(false) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var touchY by remember { mutableFloatStateOf(0f) }
    var initialTouchY by remember { mutableFloatStateOf(0f) }
    var hapticFired by remember { mutableStateOf(false) }
    var isDismissed by remember { mutableStateOf(false) }

    val progressAnim = remember { Animatable(0f) }

    val backStateHolder = remember { mutableStateOf(PredictiveBackState.Idle) }

    PredictiveBackHandler(enabled = enabled) { progressFlow: Flow<BackEventCompat> ->
        gestureActive = true
        hapticFired = false
        isDismissed = false
        var capturedInitial = false
        var lastNanos = System.nanoTime()
        var lastProgress = 0f
        var velocity = 0f
        var cancelled = false

        try {
            progressFlow.collect { event ->
                val now = System.nanoTime()
                swipeEdge = event.swipeEdge
                touchY = event.touchY
                if (!capturedInitial) {
                    initialTouchY = event.touchY
                    capturedInitial = true
                    lastProgress = event.progress
                    lastNanos = now
                } else {
                    val dt = (now - lastNanos) / 1_000_000_000f
                    if (dt > 0.001f) {
                        val instant = (event.progress - lastProgress) / dt
                        velocity = velocity * 0.5f + instant * 0.5f
                        lastProgress = event.progress
                        lastNanos = now
                    }
                }

                val prog = event.progress.coerceIn(0f, 1f)
                if (!hapticFired && prog >= 0.25f) {
                    hapticFired = true
                    SpectraHapticEngine.selectionChanged(context)
                }
                progressAnim.snapTo(prog)
                backStateHolder.value = PredictiveBackState(
                    isActive = true,
                    progress = prog,
                    swipeEdge = event.swipeEdge,
                    touchY = event.touchY,
                    initialTouchY = initialTouchY,
                    releaseVelocity = velocity,
                )
            }

            // Finger lifted & committed: settle to 1f with Petal's quick spring
            val release = progressAnim.value
            backStateHolder.value = backStateHolder.value.copy(committing = true, releaseProgress = release)
            progressAnim.animateTo(
                targetValue = 1f,
                animationSpec = PetalSpring.quick(),
            ) {
                val settle = ((value - release) / (1f - release).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
                backStateHolder.value = backStateHolder.value.copy(progress = value, settleTime = settle)
            }
            backStateHolder.value = backStateHolder.value.copy(progress = 1f, settleTime = 1f)
        } catch (_: CancellationException) {
            cancelled = true
            val from = progressAnim.value
            backStateHolder.value = backStateHolder.value.copy(committing = false)
            progressAnim.animateTo(
                targetValue = 0f,
                animationSpec = PetalSpring.bouncy(),
            ) {
                backStateHolder.value = backStateHolder.value.copy(isActive = true, progress = value)
            }
            gestureActive = false
            backStateHolder.value = PredictiveBackState.Idle
        }

        if (!cancelled) {
            try {
                isDismissed = true
                SpectraPredictiveJunction.markGestureDismissed()
                backStateHolder.value = backStateHolder.value.copy(
                    isActive = true,
                    progress = 1f,
                    dismissed = true,
                )
                onBack()
            } finally {
                gestureActive = false
                progressAnim.snapTo(0f)
                backStateHolder.value = PredictiveBackState.Idle
            }
        }
    }

    val p = progressAnim.value.coerceIn(0f, 1f)
    val eased = PetalM3EmphasizedEasing.transform(p)
    val slide = PetalPopExitSlideEasing.transform(p)
    val edgeSign = if (swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
    val bgDir = if (swipeEdge == BackEventCompat.EDGE_RIGHT) 1f / 3f else -1f / 3f

    val topScale = 1f - PETAL_POP_EXIT_MAX_SCALE_DELTA * eased
    val cornerDp = (32f * eased).dp
    val shadowElevationPx = with(density) { (16f * eased).dp.toPx() }

    val dimMax = if (blurEnabled) DIM_MAX_WITH_BLUR else DIM_MAX_NO_BLUR
    val behindDim = dimMax * (1f - eased)
    val behindBlurDp = if (blurEnabled) (DEPTH_BLUR_MAX_DP * (1f - eased)).dp else 0.dp
    val behindScale = 0.94f + 0.06f * eased

    val behindSnapshot = remember(behindRoute, gestureActive) {
        if (gestureActive || p > 0.002f) PredictiveSnapshotStore.get(behindRoute) else null
    }

    CompositionLocalProvider(
        LocalPredictiveBackState provides backStateHolder,
        LocalPageBloomSettled provides true,
    ) {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val fullWidthPx = with(density) { maxWidth.toPx() }
            val fullHeightPx = with(density) { maxHeight.toPx() }
            val topTx = fullWidthPx * edgeSign * slide
            val behindTx = fullWidthPx * bgDir * (1f - eased)

            // Layer 0: Underlying screen snapshot with depth blur, dim, and parallax
            if (gestureActive || p > 0.002f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (behindBlurDp > 0.dp) Modifier.blur(behindBlurDp) else Modifier)
                        .graphicsLayer {
                            scaleX = behindScale
                            scaleY = behindScale
                            translationX = behindTx
                        }
                ) {
                    if (behindSnapshot != null) {
                        Image(
                            bitmap = behindSnapshot,
                            contentDescription = null,
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    if (behindDim > 0.005f) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = behindDim))
                        )
                    }
                }
            }

            // Layer 1: Foreground interactive screen surface
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (isDismissed) {
                            alpha = 0f
                        } else if (gestureActive || p > 0.002f) {
                            scaleX = topScale
                            scaleY = topScale
                            translationX = topTx
                            if (cornerDp > 0.5.dp) {
                                shape = RoundedCornerShape(cornerDp)
                                clip = true
                                shadowElevation = shadowElevationPx
                            }
                            transformOrigin = TransformOrigin(
                                pivotFractionX = if (swipeEdge == BackEventCompat.EDGE_LEFT) 0.8f else 0.2f,
                                pivotFractionY = 0.5f,
                            )
                        }
                    }
            ) {
                content()
            }

            // Layer 2: Floating Petal predictive back edge pill
            if (gestureActive && p > 0.02f) {
                val pillSizePx = with(density) { 48.dp.toPx() }
                val minTop = with(density) { 64.dp.toPx() }
                val maxBottom = (fullHeightPx - with(density) { 110.dp.toPx() }).coerceAtLeast(minTop)
                val clampedY = (touchY - pillSizePx / 2f).coerceIn(minTop, maxBottom).roundToInt()
                val edgePadPx = with(density) { 14.dp.toPx() }
                val travelPx = with(density) { 28.dp.toPx() } * p
                val pillX = if (swipeEdge == BackEventCompat.EDGE_LEFT) {
                    (edgePadPx + travelPx).roundToInt()
                } else {
                    (fullWidthPx - pillSizePx - edgePadPx - travelPx).roundToInt()
                }
                val pillScale = 0.65f + 0.35f * p
                val pillAlpha = (p * 3.5f).coerceIn(0f, 1f)

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    tonalElevation = 8.dp,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .offset { IntOffset(pillX, clampedY) }
                        .size(48.dp)
                        .graphicsLayer {
                            scaleX = pillScale
                            scaleY = pillScale
                            alpha = pillAlpha
                        },
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.graphicsLayer {
                                rotationZ = if (swipeEdge == BackEventCompat.EDGE_RIGHT) 180f else 0f
                            },
                        )
                    }
                }
            }
        }
    }
}
