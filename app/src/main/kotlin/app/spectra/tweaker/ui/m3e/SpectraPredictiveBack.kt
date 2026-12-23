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

    /**
     * How long (ms) NavHost must keep the exiting card composed after a committed gesture. The pop now
     * happens at release, so the card still has its release tail to play after the back stack changed.
     */
    var holdMillis: Int = 0
        private set

    fun markGestureDismissed(holdMs: Int = 0) {
        holdMillis = holdMs
        gestureDismissed = true
    }

    fun clearGestureDismissed() {
        gestureDismissed = false
        holdMillis = 0
    }
}

/**
 * LRU bitmap snapshot store for Petal-style live predictive back underlays.
 */
object PredictiveSnapshotStore {
    private const val MAX_ENTRIES = 5
    private const val SCALE = 0.75f

    /** Home is the target of most back gestures; it must never be evicted by other captures. */
    private const val PINNED_ROUTE = "home"

    /** True only while a snapshot is being drawn; overlays such as the floating bar skip themselves. */
    var capturing = false
        private set

    private val map = LinkedHashMap<String, ImageBitmap>(MAX_ENTRIES + 1, 0.75f, true)

    private fun trim() {
        while (map.size > MAX_ENTRIES) {
            val victim = map.keys.firstOrNull { it != PINNED_ROUTE } ?: break
            map.remove(victim)
        }
    }

    fun capture(route: String, view: View) {
        if (route.isBlank() || !view.isAttachedToWindow || view.width <= 0 || view.height <= 0) return
        runCatching {
            val w = (view.width * SCALE).roundToInt().coerceAtLeast(1)
            val h = (view.height * SCALE).roundToInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = AndroidCanvas(bmp)
            canvas.scale(SCALE, SCALE)
            capturing = true
            try {
                view.draw(canvas)
            } finally {
                capturing = false
            }
            synchronized(map) {
                map[route] = bmp.asImageBitmap()
                trim()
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
private const val DIM_NO_BLUR = 0.40f
// How much of the blur and dim is cleared by dragging alone. The rest clears after release, so the
// effect stays visible for the whole time the finger is down.
private const val DRAG_CLEAR_FRACTION = 0.5f

/** Strength (1 -> 0) of the underlay blur and dim for the current gesture frame. */
private fun underlayStrength(progress: Float, state: PredictiveBackState): Float {
    if (state.dismissed) return 0f
    if (!state.committing) return 1f - DRAG_CLEAR_FRACTION * progress
    return (1f - DRAG_CLEAR_FRACTION * state.releaseProgress) * (1f - state.settleTime)
}

// Commit (finger lifted past the threshold) duration: long when released early, short when released late.
private const val COMMIT_MAX_MS = 280f
private const val COMMIT_MIN_MS = 120f

/** Extra time the exiting card is kept alive after the commit tail, so it never leaves a frame early. */
private const val HOLD_SLACK_MS = 60

/** Share of the commit tail after which the snapshot underlay cross-fades into the real page below. */
private const val UNDERLAY_FADE_START = 0.5f

/**
 * Petal-style Predictive Back & Depth-Blur Page Container:
 * - Layer 0 (base): opaque page colour, so the transparent window can never show through ("shutter").
 * - Layer 1 (underlay): previous page snapshot with depth blur, parallax slide-in.
 * - Layer 2 (dim): static dark scrim over the underlay.
 * - Layer 3 (foreground card): M3 emphasized scale (1.0 -> 0.85), cubic slide, corner rounding, shadow.
 * The edge arrow is drawn by the system (like in Essentials); the floating nav bar folds into its back
 * button while this container publishes the swipe progress, so there is exactly one arrow.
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

    var released by remember { mutableStateOf(false) }

    val progressAnim = remember { Animatable(0f) }
    val backStateHolder = remember { mutableStateOf(PredictiveBackState.Idle) }
    val gestureSerial = remember { AtomicInteger(0) }

    // The floating nav bar lives outside the NavHost. Progress is published straight from the gesture
    // (not through composition + SideEffect), so the bar follows the finger with no frame of lag.
    fun publishBar(progress: Float) {
        SpectraNavBarBack.toHome = behindRoute == "home"
        SpectraNavBarBack.progress = progress
    }

    // Disabled once released: the card is on its way out and must not start a second gesture.
    PredictiveBackHandler(enabled = enabled && !released) { progressFlow: Flow<BackEventCompat> ->
        val myGesture = gestureSerial.incrementAndGet()
        SpectraPredictiveJunction.clearGestureDismissed()
        gestureActive = true
        hapticFired = false
        isDismissed = false
        released = false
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
                    SpectraHapticEngine.selectionChanged(context, sound = null)
                }
                progressAnim.snapTo(prog)
                publishBar(prog)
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
                        publishBar(value)
                        backStateHolder.value = backStateHolder.value.copy(isActive = true, progress = value)
                    }
                } catch (_: CancellationException) {
                    // A new gesture took over progressAnim; it owns the state now.
                }
            }
            if (gestureSerial.get() == myGesture) {
                gestureActive = false
                backStateHolder.value = PredictiveBackState.Idle
                SpectraNavBarBack.progress = 0f
            }
            return@PredictiveBackHandler
        }

        // Finger lifted & committed. Like Essentials, the back stack is popped RIGHT NOW:
        //  - the page below becomes the real, live page (no waiting for the card to finish),
        //  - the floating bar switches to its tabs while the card is still sliding away,
        //  - NavHost keeps the exiting card composed for the length of the tail (see holdMillis).
        val release = progressAnim.value.coerceIn(0f, 1f)
        val commitMs = (COMMIT_MAX_MS - (COMMIT_MAX_MS - COMMIT_MIN_MS) * release).roundToInt()
        SpectraPredictiveJunction.markGestureDismissed(commitMs + HOLD_SLACK_MS)
        val popped = onBack()
        if (!popped) {
            // Pop was refused (already popped / nothing behind us): spring the card back instead of
            // leaving an invisible one.
            SpectraPredictiveJunction.clearGestureDismissed()
            backStateHolder.value = backStateHolder.value.copy(committing = false)
            progressAnim.animateTo(
                targetValue = 0f,
                animationSpec = PetalSpring.bouncy(),
            ) {
                publishBar(value)
                backStateHolder.value = backStateHolder.value.copy(isActive = true, progress = value)
            }
            gestureActive = false
            backStateHolder.value = PredictiveBackState.Idle
            SpectraNavBarBack.progress = 0f
            return@PredictiveBackHandler
        }
        released = true
        app.spectra.tweaker.utils.SpectraSounds.play(app.spectra.tweaker.utils.Sfx.BACK)

        // Finish the slide with a deterministic, non-overshooting tween.
        backStateHolder.value = backStateHolder.value.copy(committing = true, releaseProgress = release)
        progressAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = commitMs, easing = LinearEasing),
        ) {
            val settle = ((value - release) / (1f - release).coerceAtLeast(0.01f)).coerceIn(0f, 1f)
            publishBar(value.coerceIn(0f, 1f))
            backStateHolder.value = backStateHolder.value.copy(progress = value.coerceIn(0f, 1f), settleTime = settle)
        }

        isDismissed = true
        backStateHolder.value = backStateHolder.value.copy(isActive = true, progress = 1f, settleTime = 1f, dismissed = true)
        // The snapshot underlay has faded into the real page by now; this container leaves composition
        // when NavHost's hold ends, so there is never an empty frame or a low-res -> sharp swap.
    }

    val snapshotRoute = behindRoute
    val behindSnapshot = remember(snapshotRoute, gestureActive) {
        if (gestureActive) PredictiveSnapshotStore.get(snapshotRoute) else null
    }
    val dimMax = if (blurEnabled) blurState.dim else DIM_NO_BLUR

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { SpectraNavBarBack.progress = 0f }
    }

    CompositionLocalProvider(
        LocalPredictiveBackState provides backStateHolder,
        LocalPageBloomSettled provides true,
    ) {
        Box(modifier = modifier.fillMaxSize().onSizeChanged { containerSize = it }) {

            if (gestureActive) {
              // Underlay group: faded as ONE unit over the end of the commit tail so the blurred snapshot
              // cross-fades into the real page that is already composed beneath this card.
              Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val st = backStateHolder.value
                        alpha = if (st.committing) {
                            1f - ((st.settleTime - UNDERLAY_FADE_START) / (1f - UNDERLAY_FADE_START)).coerceIn(0f, 1f)
                        } else {
                            1f
                        }
                    },
              ) {
                // Layer 0: opaque base (never let the transparent window show through)
                Box(Modifier.fillMaxSize().background(baseColor))

                // Layer 1: previous page snapshot, depth blur + parallax
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = progressAnim.value.coerceIn(0f, 1f)
                            val eased = PetalM3EmphasizedEasing.transform(p)
                            // Starts oversized so the parallax shift never uncovers the screen edge.
                            val scale = 1.10f - 0.10f * eased
                            val dir = if (swipeEdge == BackEventCompat.EDGE_RIGHT) 0.05f else -0.05f
                            scaleX = scale
                            scaleY = scale
                            translationX = size.width * dir * (1f - eased)
                            if (blurEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                val radiusPx = blurState.strengthDp.dp.toPx() * underlayStrength(p, backStateHolder.value)
                                renderEffect = if (radiusPx > 0.5f) BlurEffect(radiusPx, radiusPx, TileMode.Clamp) else null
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
                            alpha = (dimMax * underlayStrength(p, backStateHolder.value)).coerceIn(0f, 1f)
                        }
                        .background(Color.Black)
                )
              }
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
                    // The moving card must be opaque, or the blurred underlay bleeds through it.
                    .then(if (gestureActive) Modifier.background(baseColor) else Modifier)
            ) {
                content()
            }
        }
    }
}
