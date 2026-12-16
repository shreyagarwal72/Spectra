// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.MotionScheme
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.core.snap

/**
 * Spectra's motion tokens, backed by the official Material 3 Expressive [MotionScheme].
 *
 *  - Spatial specs move things (position, size, scale, shape) and may overshoot a little.
 *  - Effects specs change colour / alpha and never overshoot.
 *
 * When the system animator scale is 0 every spec collapses to [snap].
 */
object PetalSpring {
    val EmphasizedEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)

    @Volatile
    var reduceMotion: Boolean = false

    private val scheme: MotionScheme by lazy { MotionScheme.expressive() }

    private inline fun <T> pick(spec: () -> FiniteAnimationSpec<T>): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spec()

    fun <T> defaultSpatial(): FiniteAnimationSpec<T> = pick { scheme.defaultSpatialSpec() }
    fun <T> fastSpatial(): FiniteAnimationSpec<T> = pick { scheme.fastSpatialSpec() }
    fun <T> slowSpatial(): FiniteAnimationSpec<T> = pick { scheme.slowSpatialSpec() }
    fun <T> defaultEffects(): FiniteAnimationSpec<T> = pick { scheme.defaultEffectsSpec() }
    fun <T> fastEffects(): FiniteAnimationSpec<T> = pick { scheme.fastEffectsSpec() }
    fun <T> slowEffects(): FiniteAnimationSpec<T> = pick { scheme.slowEffectsSpec() }

    // Legacy names kept so existing call sites pick up the official tokens automatically.
    fun <T> spatial(): FiniteAnimationSpec<T> = defaultSpatial()
    fun <T> calm(): FiniteAnimationSpec<T> = defaultSpatial()
    fun <T> quick(): FiniteAnimationSpec<T> = fastSpatial()
    fun <T> bouncy(): FiniteAnimationSpec<T> = fastSpatial()
    fun <T> enter(): FiniteAnimationSpec<T> = defaultSpatial()
    fun <T> exit(): FiniteAnimationSpec<T> = fastEffects()
}

object PetalMotion {
    fun <T> spatialFast(): FiniteAnimationSpec<T> = PetalSpring.fastSpatial()
    fun <T> spatialDefault(): FiniteAnimationSpec<T> = PetalSpring.defaultSpatial()
    fun <T> effectsFast(): FiniteAnimationSpec<T> = PetalSpring.fastEffects()
    fun <T> effectsDefault(): FiniteAnimationSpec<T> = PetalSpring.defaultEffects()

    // Shared-axis style page transitions: position/scale use spatial specs, fades use effects specs.
    fun forwardEnter(): EnterTransition =
        fadeIn(effectsDefault()) +
            slideInHorizontally(spatialDefault()) { it / 10 } +
            scaleIn(spatialDefault(), initialScale = 0.96f)

    // Only the TOP layer fades. The layer underneath stays opaque; cross-fading both layers dipped
    // through the transparent window background mid-transition (the "shutter").
    fun forwardExit(): ExitTransition =
        scaleOut(spatialDefault(), targetScale = 0.985f)

    // Same shape as the predictive back gesture: the top page shrinks and slides fully away while
    // the page below drifts in from a third of the width.
    fun backEnter(): EnterTransition =
        slideInHorizontally(spatialDefault()) { -it / 3 } +
            scaleIn(spatialDefault(), initialScale = 0.94f)

    fun backExit(): ExitTransition =
        slideOutHorizontally(spatialDefault()) { it } +
            scaleOut(spatialDefault(), targetScale = 0.85f)

    // Sibling tab switch (bottom bar): the page slides in the direction of the tab that was tapped,
    // in step with the liquid pill, instead of looking like a pushed page.
    fun tabEnter(forward: Boolean): EnterTransition =
        fadeIn(effectsDefault()) +
            slideInHorizontally(spatialDefault()) { if (forward) it / 5 else -it / 5 }

    fun tabExit(forward: Boolean): ExitTransition =
        fadeOut(effectsFast()) +
            slideOutHorizontally(spatialDefault()) { if (forward) -it / 5 else it / 5 }

    // Expand/collapse used for revealing content in place (sections, disclosure rows, banners).
    fun expandEnter(): EnterTransition =
        fadeIn(effectsDefault()) + expandVertically(spatialDefault())

    fun collapseExit(): ExitTransition =
        fadeOut(effectsFast()) + shrinkVertically(spatialDefault())
}

/**
 * One-shot entrance: content fades up into place the first time it is composed. Remembers across
 * scroll recycling, so list items don't replay when scrolled back into view.
 */
@Composable
fun Modifier.petalAppear(distance: Dp = 20.dp): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = PetalSpring.defaultEffects(),
        label = "petalAppearAlpha",
    )
    val offset by animateFloatAsState(
        targetValue = if (shown) 0f else 1f,
        animationSpec = PetalSpring.defaultSpatial(),
        label = "petalAppearOffset",
    )
    return graphicsLayer {
        this.alpha = alpha.coerceIn(0f, 1f)
        translationY = offset * distance.toPx()
    }
}

@Composable
fun rememberPetalPressScale(
    interactionSource: MutableInteractionSource,
    targetScale: Float = 0.97f,
): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) targetScale else 1f,
        animationSpec = PetalSpring.quick(),
        label = "petalPressScale",
    )
    return scale
}

@Composable
fun Modifier.petalPressScale(
    interactionSource: MutableInteractionSource,
    targetScale: Float = 0.97f,
): Modifier {
    val s = rememberPetalPressScale(interactionSource, targetScale)
    return graphicsLayer {
        scaleX = s
        scaleY = s
    }
}

/**
 * Staggered entrance animation for grid/list items using GPU-accelerated [graphicsLayer].
 * Respects [rememberReduceMotion] and caps stagger delay at [maxStagger] items.
 */
@Composable
fun Modifier.staggeredEntrance(
    index: Int,
    maxStagger: Int = 10,
    delayPerItemMs: Long = 28L,
): Modifier {
    val reduce = rememberReduceMotion()
    if (reduce) return this
    var visible by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val clamped = index.coerceIn(0, maxStagger)
        if (clamped > 0) kotlinx.coroutines.delay(clamped * delayPerItemMs)
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = PetalSpring.fastEffects(),
        label = "stagger_alpha",
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 24f,
        animationSpec = PetalSpring.defaultSpatial(),
        label = "stagger_y",
    )
    return graphicsLayer {
        this.alpha = alpha
        translationY = offsetY
    }
}

@Composable
fun Modifier.petalBounceClickable(
    enabled: Boolean = true,
    targetScale: Float = 0.97f,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    return petalPressScale(source, targetScale).clickable(source, ripple(), enabled, onClick = onClick)
}

@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (_: Throwable) {
            false
        }
    }
}

object SpectraHapticEngine {
    /** [sound] plays with the tick; pass null when the caller plays its own, more specific sound. */
    fun selectionChanged(context: Context, sound: app.spectra.tweaker.utils.Sfx? = app.spectra.tweaker.utils.Sfx.SELECT) {
        sound?.let { app.spectra.tweaker.utils.SpectraSounds.play(it) }
        try {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                vib.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                @Suppress("DEPRECATION")
                vib.vibrate(12L)
            }
        } catch (e: Throwable) { app.spectra.tweaker.utils.SpectraLog.w("SpectraSpring", "Handled Throwable", e) }
    }
}
