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
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearOutSlowInEasing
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

    /**
     * User animation speed (0.5 = twice as fast, 1 = default, 2 = twice as slow), ported from Zenith's
     * duration scale. Springs keep their damping ratio and scale stiffness by 1 / scale^2.
     */
    @Volatile
    var durationScale: Float = 1f
        set(value) { field = value.coerceIn(MIN_DURATION_SCALE, MAX_DURATION_SCALE) }

    const val MIN_DURATION_SCALE = 0.5f
    const val MAX_DURATION_SCALE = 2f

    fun scaledStiffness(base: Float): Float {
        val s = durationScale
        return (base / (s * s)).coerceIn(25f, 15_200f)
    }

    fun scaledMillis(base: Int): Int = (base * durationScale).toInt().coerceAtLeast(16)

    private val scheme: MotionScheme by lazy { MotionScheme.expressive() }

    // Official M3 Expressive tokens (same values MotionScheme.expressive() uses).
    private inline fun <T> pick(
        damping: Float,
        stiffness: Float,
        official: () -> FiniteAnimationSpec<T>,
    ): FiniteAnimationSpec<T> = when {
        reduceMotion -> snap()
        durationScale == 1f -> official()
        else -> spring(dampingRatio = damping, stiffness = scaledStiffness(stiffness))
    }

    fun <T> defaultSpatial(): FiniteAnimationSpec<T> = pick(0.8f, 380f) { scheme.defaultSpatialSpec() }
    fun <T> fastSpatial(): FiniteAnimationSpec<T> = pick(0.6f, 800f) { scheme.fastSpatialSpec() }
    fun <T> slowSpatial(): FiniteAnimationSpec<T> = pick(0.8f, 200f) { scheme.slowSpatialSpec() }
    fun <T> defaultEffects(): FiniteAnimationSpec<T> = pick(1f, 1600f) { scheme.defaultEffectsSpec() }
    fun <T> fastEffects(): FiniteAnimationSpec<T> = pick(1f, 3800f) { scheme.fastEffectsSpec() }
    fun <T> slowEffects(): FiniteAnimationSpec<T> = pick(1f, 800f) { scheme.slowEffectsSpec() }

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

    const val PAGE_MILLIS = 400
    const val BACK_MILLIS = 300

    // One curve and duration for every page change. No spring here: an overshooting page would
    // uncover a strip at the screen edge.
    private fun <T> page(): FiniteAnimationSpec<T> =
        if (PetalSpring.reduceMotion) snap()
        else tween(PetalSpring.scaledMillis(PAGE_MILLIS), easing = PetalSpring.EmphasizedEasing)

    // Seeked by the finger, so it responds from the first pixel.
    private fun <T> gesture(): FiniteAnimationSpec<T> =
        if (PetalSpring.reduceMotion) snap()
        else tween(PetalSpring.scaledMillis(BACK_MILLIS), easing = LinearOutSlowInEasing)

    // The top page is always opaque; only the page under it dims (towards the NavHost base colour).
    private const val UNDER_ALPHA = 0.5f

    fun forwardEnter(): EnterTransition = slideInHorizontally(page()) { it }

    fun forwardExit(): ExitTransition =
        slideOutHorizontally(page()) { -it / 3 } + fadeOut(page(), targetAlpha = UNDER_ALPHA)

    fun backEnter(): EnterTransition =
        slideInHorizontally(page()) { -it / 3 } + fadeIn(page(), initialAlpha = UNDER_ALPHA)

    fun backExit(): ExitTransition = slideOutHorizontally(page()) { it }

    fun gestureEnter(fromRight: Boolean): EnterTransition =
        slideInHorizontally(gesture()) { if (fromRight) it / 3 else -it / 3 } +
            fadeIn(gesture(), initialAlpha = UNDER_ALPHA)

    fun gestureExit(fromRight: Boolean): ExitTransition =
        slideOutHorizontally(gesture()) { if (fromRight) -it else it } +
            scaleOut(gesture(), targetScale = 0.90f)

    // Petal's "Scale" back: the page shrinks, then leaves to the right. The slide starts very slowly, so the
    // page stays in place for most of the swipe. One pair for every swipe, fast or slow.
    fun scaleBackEnter(): EnterTransition = fadeIn(gesture(), initialAlpha = 1f)

    fun scaleBackExit(): ExitTransition =
        if (PetalSpring.reduceMotion) ExitTransition.None
        else scaleOut(tween(PetalSpring.scaledMillis(BACK_MILLIS), easing = LinearOutSlowInEasing), targetScale = 0.85f) +
            slideOutHorizontally(
                tween(PetalSpring.scaledMillis(BACK_MILLIS), easing = CubicBezierEasing(0.7f, 0f, 1f, 1f)),
            ) { it }

    // Bottom bar tabs move towards the tab that was tapped.
    fun tabEnter(forward: Boolean): EnterTransition =
        slideInHorizontally(page()) { if (forward) it else -it }

    fun tabExit(forward: Boolean): ExitTransition =
        slideOutHorizontally(page()) { if (forward) -it / 3 else it / 3 } +
            fadeOut(page(), targetAlpha = UNDER_ALPHA)

    fun tabPopEnter(): EnterTransition = backEnter()

    fun tabPopExit(): ExitTransition = backExit()

    // Container transform pages only cross-fade; the growing bounds are the only movement.
    fun morphUnderExit(): ExitTransition =
        fadeOut(effectsDefault())

    fun morphUnderEnter(): EnterTransition =
        fadeIn(effectsDefault())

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
fun Modifier.petalAppear(distance: Dp = 20.dp, delayMillis: Int = 0): Modifier {
    if (PetalSpring.reduceMotion) return this
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!shown) kotlinx.coroutines.delay(delayMillis.toLong())
        shown = true
    }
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
): Modifier = scale(rememberPetalPressScale(interactionSource, targetScale))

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

/** Depth state shared between pages, sheets and the nav host. */
object SpectraDepth {
    /** How strong the depth effects are: 1 full, 0.4 subtle, 0 off. */
    var strength by androidx.compose.runtime.mutableFloatStateOf(1f)
    var openSheets by androidx.compose.runtime.mutableIntStateOf(0)
}

val LocalHeaderCollapsed = androidx.compose.runtime.compositionLocalOf { 0f }
