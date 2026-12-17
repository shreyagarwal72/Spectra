// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(ExperimentalSharedTransitionApi::class)

package app.spectra.tweaker.ui.m3e

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import kotlin.math.hypot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/** Set once around the NavHost; screens read it to take part in container transforms. */
val LocalSpectraSharedScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The scope of the destination currently being composed (provided per screen). */
val LocalSpectraAnimatedScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

private const val TileCornerDp = 28f

/** Corner radius eases from the tile's radius to square as the bounds grow to the full screen. */
private class SpectraContainerClip(
    private val screenWidthPx: Float,
    private val tileCornerPx: Float,
) : SharedTransitionScope.OverlayClip {
    override fun getClipPath(
        sharedContentState: SharedTransitionScope.SharedContentState,
        bounds: Rect,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Path? {
        val grown = ((1f - bounds.width / screenWidthPx) / 0.55f).coerceIn(0f, 1f)
        val r = tileCornerPx * grown
        return Path().apply { addRoundRect(RoundRect(bounds, CornerRadius(r, r))) }
    }
}

/**
 * Container transform between a Home tile ([isPage] = false) and its category page ([isPage] = true).
 * Both sides share [key]: the tile's rectangle grows into the page, the tile content fades out, the page
 * content fades in, and back shrinks it into the tile. Reduce-motion and predictive-back gestures
 * (which already animate the card themselves) skip the bounds animation.
 */
@Composable
fun Modifier.spectraContainer(key: String, isPage: Boolean): Modifier {
    val shared = LocalSpectraSharedScope.current ?: return this
    val animated = LocalSpectraAnimatedScope.current ?: return this
    val reduce = rememberReduceMotion()
    val density = LocalDensity.current
    val screenWidthPx = with(density) { LocalConfiguration.current.screenWidthDp.dp.toPx() }
    val clip = SpectraContainerClip(screenWidthPx, with(density) { TileCornerDp.dp.toPx() })
    return with(shared) {
        this@spectraContainer.sharedBounds(
            sharedContentState = rememberSharedContentState(key = "spectra_container_$key"),
            animatedVisibilityScope = animated,
            // Cross-fade through the whole morph (like Orion Store): on close the page stays visible while it
            // shrinks and the tile fades in underneath, instead of the page vanishing first.
            enter = fadeIn(tween(if (isPage) 200 else 220, delayMillis = if (isPage) 60 else 40)),
            exit = fadeOut(tween(if (isPage) 220 else 160, delayMillis = if (isPage) 60 else 0)),
            boundsTransform = { initial, target ->
                val shrinking = target.width * target.height < initial.width * initial.height
                when {
                    reduce || PetalSpring.reduceMotion || SpectraPredictiveJunction.gestureDismissed -> snap()
                    // Closing: follow a small arc back into the tile (Zenith's quick-action return path).
                    shrinking -> spectraArcBounds(initial, target, PetalSpring.scaledMillis(420))
                    else -> spring(
                        dampingRatio = 0.9f,
                        stiffness = PetalSpring.scaledStiffness(Spring.StiffnessMediumLow),
                    )
                }
            },
            // Measure once and scale (both sides). Remeasuring the page at tile width re-wrapped its title
            // ("Customizat/ion") on every frame of the open/close animation.
            resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(ContentScale.FillWidth, Alignment.TopCenter),
            zIndexInOverlay = if (isPage) 1f else 0f,
            clipInOverlayDuringTransition = clip,
        )
    }
}

/**
 * Bounds path that bows slightly upward while moving from [initial] to [target]. Ported from Zenith's
 * `arcBoundsSpec`; used when a page shrinks back into its tile.
 */
private fun spectraArcBounds(initial: Rect, target: Rect, durationMillis: Int): FiniteAnimationSpec<Rect> {
    val distance = hypot(target.center.x - initial.center.x, target.center.y - initial.center.y)
    val arcHeight = (distance * 0.24f).coerceAtMost(maxOf(initial.height, target.height) * 0.30f)
    val easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)
    val samples = (durationMillis / 8).coerceIn(2, 32)
    return keyframes {
        this.durationMillis = durationMillis
        for (index in 0..samples) {
            val t = index / samples.toFloat()
            val p = easing.transform(t)
            val dy = -arcHeight * 4f * p * (1f - p)
            Rect(
                initial.left + (target.left - initial.left) * p,
                initial.top + (target.top - initial.top) * p + dy,
                initial.right + (target.right - initial.right) * p,
                initial.bottom + (target.bottom - initial.bottom) * p + dy,
            ) at (t * durationMillis).toInt()
        }
    }
}

/** Pages whose header must not join the header-continuity transition (they run their own container morph). */
val LocalSpectraHeaderShared = compositionLocalOf { true }

/**
 * Header continuity between pages. Every page's header surface shares one key, so on navigation the bar
 * stays where it is (resizing if it has to) while the old title/back button/actions fade out and the new
 * ones fade in, like Zenith's persistent header. Snaps for reduce-motion and predictive-back gestures.
 */
@Composable
fun Modifier.spectraHeaderShared(): Modifier {
    if (!LocalSpectraHeaderShared.current) return this
    val shared = LocalSpectraSharedScope.current ?: return this
    val animated = LocalSpectraAnimatedScope.current ?: return this
    val reduce = rememberReduceMotion()
    return with(shared) {
        this@spectraHeaderShared.sharedBounds(
            sharedContentState = rememberSharedContentState(key = "spectra_header"),
            animatedVisibilityScope = animated,
            enter = fadeIn(PetalSpring.defaultEffects()),
            exit = fadeOut(PetalSpring.fastEffects()),
            boundsTransform = { _, _ ->
                if (reduce || PetalSpring.reduceMotion || SpectraPredictiveJunction.gestureDismissed) {
                    snap()
                } else {
                    PetalSpring.defaultSpatial()
                }
            },
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            zIndexInOverlay = 2f,
        )
    }
}
