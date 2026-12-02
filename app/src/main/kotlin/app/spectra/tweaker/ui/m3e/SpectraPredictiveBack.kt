// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.os.Build
import android.view.View
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicInteger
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
 * When a gesture commits, [gestureDismissed] is set so that NavHost's pop transitions know the exit
 * visual has already completed and skip animating a second time.
 *
 * The flag is cleared by SpectraNavHost AFTER NavHost has read it (not synchronously inside the
 * destination-changed listener, which runs before NavHost reads it and made the flag useless).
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
    private const val MAX_ENTRIES = 5
    private const val SCALE = 0.6f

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

// Commit (finger lifted past the threshold) duration: long when released early, short when released late.
private const val COMMIT_MAX_MS = 280f
private const val COMMIT_MIN_MS = 120f

/**
 * Petal-style Predictive Back & Depth-Blur Page Container:
 * - Layer 0 (base): opaque page colour, so the transparent window can never show through ("shutter").
 * - Layer 1 (underlay): previous page snapshot with depth blur, parallax slide-in.
 * - Layer 2 (dim): static dark scrim over the underlay.
 * - Layer 3 (foreground card): M3 emphasized scale (1.0 -> 0.85), cubic slide, corner rounding, shadow.
 * - Layer 4 (edge indicator): floating M3E back pill tracking the finger with haptic feedback.
 *
 * All per-frame values are read inside graphicsLayer / offset lambdas (draw/layout phase), so a drag
 * no longer recomposes the container every frame.
 *
 * [onBack] must return true when the pop actually happened; if it returns false the card is restored
 * instead of being left invisible.
 */
@Composable
fun SpectraPredictiveBackContainer(
    enabled: Boolean,
    onBack: () -> Boolean,
    behindRoute: String? = null,
    modifier: Modifier = Modifier,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val blurState = rememberPetalBlurState(PetalBlurSurface.PREDICTIVE_BACK)
    val blurEnabled = blurState.enabled
    val baseColor = if (LocalAmoledEnabled.current) Color.Black else MaterialTheme.colorScheme.background

    var gestureActive by remember { mutableStateOf(false) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var touchY by remember { mutableFloatStateOf(0f) }
    var initialTouchY by remember { mutableFloatStateOf(0f) }
    var hapticFired by remember { mutableStateOf(false) }
    var isDismissed by remember { mutableStateOf(false) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val progressAnim = remember { Animatable(0f) }
    val backStateHolder = remember { mutableStateOf(PredictiveBackState.Idle) }
    val gestureSerial = remember { AtomicInteger(0) }

    PredictiveBackHandler(enabled = enabled) { progressFlow: Flow<BackEventCompat> ->
        val myGesture = gestureSerial.incrementAndGet()
        SpectraPredictiveJunction.clearGestureDismissed()
        gestureActive = true
        hapticFired = false
        isDismissed = false
        var capturedInitial = false
        var lastNanos = System.nanoTime()
        var lastProgress = 0f
        var velocity = 0f
        var completed = false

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
            completed = true
        } catch (_: CancellationException) {
            // Gesture cancelled by the user (swiped back to the edge) – handled below.
        }

        if (!completed) {
            // The handler's coroutine is already cancelled at this point, so a plain animateTo() would
            // throw immediately and leave the screen stuck half-shrunk. NonCancellable lets the
            // spring-back actually run.
            withContext(NonCancellable) {
                backStateHolder.value = backStateHolder.value.copy(committing = false)
                try {
                    progressAnim.animateTo(
                        targetValue = 0f,
                        animationSpec = PetalSpring.bouncy(),
                    ) {
                        backStateHolder.value = backStateHolder.value.copy(isActive = true, progress = value)
                    }
                } catch (_: CancellationException) {
                    // A new gesture took over progressAnim; it owns the state now.
                }
            }
            if (gestureSerial.get() == myGesture) {
                gestureActive = false
                backStateHolder.value = PredictiveBackState.Idle
            }
            return@PredictiveBackHandler
        }

        // Finger lifted & committed: finish the slide with a deterministic, non-overshooting tween.
        val release = progressAnim.value.coerceIn(0f, 1f)
        backStateHolder.value = backStateHolder.value.copy(committing = true, releaseProgress = release)
        val commitMs = (COMMIT_MAX_MS - (COMMIT_MAX_MS - COMMIT_MIN_MS) * release).roundToInt()
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = commitMs, easing = LinearEasing),
        ) {
            val settle = ((value - release) / (1f - release).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            backStateHolder.value = backStateHolder.value.copy(progress = value.coerceIn(0f, 1f), settleTime = settle)
        }

        isDismissed = true
        SpectraPredictiveJunction.markGestureDismissed()
        backStateHolder.value = backStateHolder.value.copy(isActive = true, progress = 1f, settleTime = 1f, dismissed = true)

        val popped = onBack()
        if (!popped) {
            // Pop was refused (already popped / nothing behind us): restore instead of leaving an invisible card.
            SpectraPredictiveJunction.clearGestureDismissed()
            isDismissed = false
            progressAnim.snapTo(0f)
            gestureActive = false
            backStateHolder.value = PredictiveBackState.Idle
        }
        // When popped: deliberately keep gestureActive = true and progress = 1. The underlay then stays
        // up in its fully-revealed pose (identical to the real page) until this container leaves
        // composition, so there is never an empty frame between "card gone" and "real page drawn".
    }

    val snapshotRoute = behindRoute
    val behindSnapshot = remember(snapshotRoute, gestureActive) {
        if (gestureActive) PredictiveSnapshotStore.get(snapshotRoute) else null
    }
    val dimMax = if (blurEnabled) DIM_MAX_WITH_BLUR else DIM_MAX_NO_BLUR

    // Tell the floating nav bar (it lives outside the NavHost) how far this page is swiped back,
    // so the bar can shrink into a back arrow that follows the finger.
    if (enabled) {
        val barProgress = if (gestureActive) backStateHolder.value.progress else 0f
        androidx.compose.runtime.SideEffect {
            if (gestureActive || SpectraNavBarBack.progress != 0f) SpectraNavBarBack.progress = barProgress
        }
        androidx.compose.runtime.DisposableEffect(Unit) {
            onDispose { SpectraNavBarBack.progress = 0f }
        }
    }

    CompositionLocalProvider(
        LocalPredictiveBackState provides backStateHolder,
        LocalPageBloomSettled provides true,
    ) {
        Box(modifier = modifier.fillMaxSize().onSizeChanged { containerSize = it }) {

            if (gestureActive) {
                // Layer 0: opaque base (never let the transparent window show through)
                Box(Modifier.fillMaxSize().background(baseColor))

                // Layer 1: previous page snapshot, depth blur + parallax
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = progressAnim.value.coerceIn(0f, 1f)
                            val eased = PetalM3EmphasizedEasing.transform(p)
                            val scale = 0.94f + 0.06f * eased
                            val dir = if (swipeEdge == BackEventCompat.EDGE_RIGHT) 1f / 3f else -1f / 3f
                            scaleX = scale
                            scaleY = scale
                            translationX = size.width * dir * (1f - eased)
                            if (blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val radiusPx = DEPTH_BLUR_MAX_DP.dp.toPx() * (1f - eased)
                                if (radiusPx > 0.5f) {
                                    renderEffect = BlurEffect(radiusPx, radiusPx, TileMode.Clamp)
                                }
                            }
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
                }

                // Layer 2: static dim scrim
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = progressAnim.value.coerceIn(0f, 1f)
                            alpha = (dimMax * (1f - PetalM3EmphasizedEasing.transform(p))).coerceIn(0f, 1f)
                        }
                        .background(Color.Black)
                )
            }

            // Layer 3: foreground interactive screen surface
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (isDismissed) {
                            alpha = 0f
                            return@graphicsLayer
                        }
                        val p = progressAnim.value.coerceIn(0f, 1f)
                        if (!gestureActive && p <= 0.002f) return@graphicsLayer

                        val eased = PetalM3EmphasizedEasing.transform(p)
                        val slide = PetalPopExitSlideEasing.transform(p)
                        val edgeSign = if (swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                        val topScale = 1f - PETAL_POP_EXIT_MAX_SCALE_DELTA * eased
                        val cornerDp = 32f * eased

                        scaleX = topScale
                        scaleY = topScale
                        translationX = size.width * edgeSign * slide
                        if (cornerDp > 0.5f) {
                            shape = RoundedCornerShape(cornerDp.dp)
                            clip = true
                            shadowElevation = 16.dp.toPx() * eased
                        }
                        transformOrigin = TransformOrigin(
                            pivotFractionX = if (swipeEdge == BackEventCompat.EDGE_LEFT) 0.8f else 0.2f,
                            pivotFractionY = 0.5f,
                        )
                    }
            ) {
                content()
            }

            // Layer 4: floating Petal predictive back edge pill (hidden once the gesture commits)
            if (gestureActive && !isDismissed) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    tonalElevation = 8.dp,
                    shadowElevation = 10.dp,
                    modifier = Modifier
                        .offset {
                            val p = progressAnim.value.coerceIn(0f, 1f)
                            val pillSizePx = 48.dp.toPx()
                            val minTop = 64.dp.toPx()
                            val maxBottom = (containerSize.height - 110.dp.toPx()).coerceAtLeast(minTop)
                            val y = (touchY - pillSizePx / 2f).coerceIn(minTop, maxBottom)
                            val edgePad = 14.dp.toPx()
                            val travel = 28.dp.toPx() * p
                            val x = if (swipeEdge == BackEventCompat.EDGE_LEFT) {
                                edgePad + travel
                            } else {
                                containerSize.width - pillSizePx - edgePad - travel
                            }
                            IntOffset(x.roundToInt(), y.roundToInt())
                        }
                        .size(48.dp)
                        .graphicsLayer {
                            val p = progressAnim.value.coerceIn(0f, 1f)
                            val bs = backStateHolder.value
                            val settle = if (bs.committing) bs.settleTime else 0f
                            val s = 0.65f + 0.35f * p
                            scaleX = s
                            scaleY = s
                            alpha = ((p * 3.5f).coerceIn(0f, 1f) * (1f - settle)).coerceIn(0f, 1f)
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
