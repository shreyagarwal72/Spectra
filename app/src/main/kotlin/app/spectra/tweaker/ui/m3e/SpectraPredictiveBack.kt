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
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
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
)

val LocalPredictiveBackState = compositionLocalOf { PredictiveBackState() }

/**
 * Lightweight 1/4-resolution LRU snapshot cache for Petal-style live predictive back underlays.
 */
object PredictiveSnapshotStore {
    private const val MAX_ENTRIES = 6
    private const val SCALE = 0.25f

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

/**
 * Petal-style Predictive Back & Depth-Blur Page Container:
 * - Layer 0 (behind): Previous page snapshot with 24.dp -> 0.dp live RenderEffect depth blur,
 *   parallax slide-in, and clearing dark dim overlay.
 * - Layer 1 (foreground): Scales down (1.0 -> 0.86) with 32.dp rounded corners, 18.dp shadow,
 *   vertical touchY follow, and horizontal swipe-edge pull.
 * - Layer 2 (edge pill): Floating M3E circular back indicator anchored near the user's finger.
 */
@Composable
fun SpectraPredictiveBackContainer(
    enabled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    animatedVisibilityScope: AnimatedVisibilityScope? = null,
    isBehindTop: Boolean = false,
    behindRoute: String? = null,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var gestureActive by remember { mutableStateOf(false) }
    var swipeEdge by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var touchY by remember { mutableFloatStateOf(0f) }
    var initialTouchY by remember { mutableFloatStateOf(0f) }
    var hapticFired by remember { mutableStateOf(false) }
    val animatedProgress = remember { Animatable(0f) }
    val density = LocalDensity.current

    PredictiveBackHandler(enabled = enabled) { progressFlow: Flow<BackEventCompat> ->
        gestureActive = true
        hapticFired = false
        var capturedInitial = false
        try {
            progressFlow.collect { event ->
                swipeEdge = event.swipeEdge
                touchY = event.touchY
                if (!capturedInitial) {
                    initialTouchY = event.touchY
                    capturedInitial = true
                }
                val prog = event.progress.coerceIn(0f, 1f)
                if (!hapticFired && prog >= 0.25f) {
                    hapticFired = true
                    SpectraHapticEngine.selectionChanged(context)
                }
                animatedProgress.snapTo(prog)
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
    val edgeDir = if (swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f
    val shiftXPx = with(density) { 32.dp.toPx() } * p * edgeDir
    val shiftYPx = if (gestureActive) ((touchY - initialTouchY) * 0.16f).coerceIn(-64f, 64f) else 0f
    val cornerDp = (32f * (p * 3f).coerceIn(0f, 1f)).dp
    val shadowPx = with(density) { (18f * (p * 4f).coerceIn(0f, 1f)).dp.toPx() }

    val transition = animatedVisibilityScope?.transition
    val transitionDimAlpha = if (transition != null && isBehindTop) {
        val anim by transition.animateFloat(
            transitionSpec = { PetalSpring.calm() },
            label = "behindDim",
        ) { state ->
            if (state == EnterExitState.PostExit || state == EnterExitState.PreEnter) 0.34f else 0f
        }
        anim
    } else 0f

    val transitionBlurDp = if (transition != null && isBehindTop) {
        val anim by transition.animateDp(
            transitionSpec = { PetalSpring.calm() },
            label = "behindBlur",
        ) { state ->
            if (state == EnterExitState.PostExit || state == EnterExitState.PreEnter) 20.dp else 0.dp
        }
        anim
    } else 0.dp

    val behindSnapshot = remember(behindRoute, gestureActive) {
        if (gestureActive || p > 0.002f) PredictiveSnapshotStore.get(behindRoute) else null
    }

    CompositionLocalProvider(
        LocalPredictiveBackState provides PredictiveBackState(
            isActive = gestureActive,
            progress = p,
            swipeEdge = swipeEdge,
            touchY = touchY,
            initialTouchY = initialTouchY,
        )
    ) {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val fullWidthPx = with(density) { maxWidth.toPx() }
            val fullHeightPx = with(density) { maxHeight.toPx() }

            // Layer 0: Previous screen snapshot with live depth blur & parallax
            if (behindSnapshot != null && (gestureActive || p > 0.002f)) {
                val behindBlur = (24f * (1f - p)).coerceAtLeast(0f).dp
                val behindDim = (0.40f * (1f - p)).coerceIn(0f, 0.40f)
                val behindScale = 0.94f + 0.06f * p
                val behindShiftX = -fullWidthPx * 0.10f * (1f - p) * edgeDir

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (behindBlur > 0.dp) Modifier.blur(behindBlur) else Modifier)
                        .graphicsLayer {
                            scaleX = behindScale
                            scaleY = behindScale
                            translationX = behindShiftX
                        }
                ) {
                    Image(
                        bitmap = behindSnapshot,
                        contentDescription = null,
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (behindDim > 0.005f) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = behindDim))
                        )
                    }
                }
            }

            // Layer 1: Foreground page surface
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (transitionBlurDp > 0.dp && !gestureActive) Modifier.blur(transitionBlurDp) else Modifier)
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
                if (transitionDimAlpha > 0.005f && !gestureActive) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = transitionDimAlpha))
                    )
                }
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
