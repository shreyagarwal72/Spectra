// SPDX-License-Identifier: GPL-3.0-or-later
@file:OptIn(ExperimentalSharedTransitionApi::class)

package app.spectra.tweaker.ui.m3e

import androidx.compose.animation.core.VisibilityThreshold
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
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.core.LinearEasing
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
            enter = fadeIn(PetalSpring.defaultEffects()),
            exit = fadeOut(PetalSpring.defaultEffects()),
            boundsTransform = { _, _ ->
                if (reduce || PetalSpring.reduceMotion) snap()
                else spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow, visibilityThreshold = Rect.VisibilityThreshold)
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

/** Half of the back gesture: the new header surface covers the old title, then the new title rises in. */
private const val HEADER_HALF_MILLIS = PetalMotion.BACK_MILLIS / 2

/**
 * Keeps the header in place while pages move underneath it. Every page's header shares one key, so it is
 * drawn above the sliding pages and only resizes. The incoming header fades in over the old one, which
 * stays opaque below it, so the bar never turns see-through. Seeked by the back gesture like the pages.
 */
@Composable
fun Modifier.spectraHeaderShared(): Modifier {
    val shared = LocalSpectraSharedScope.current ?: return this
    val animated = LocalSpectraAnimatedScope.current ?: return this
    if (!LocalSpectraHeaderShared.current || PetalSpring.reduceMotion) return this
    val incoming = animated.transition.targetState == EnterExitState.Visible
    val half = PetalSpring.scaledMillis(HEADER_HALF_MILLIS)
    return with(shared) {
        this@spectraHeaderShared.sharedBounds(
            sharedContentState = rememberSharedContentState(key = "spectra_header"),
            animatedVisibilityScope = animated,
            enter = fadeIn(tween(half, easing = LinearEasing)),
            exit = ExitTransition.None,
            boundsTransform = { _, _ -> tween(half * 2, easing = PetalSpring.EmphasizedEasing) },
            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
            zIndexInOverlay = if (incoming) 5f else 4f,
        )
    }
}

/** The title row of a shared header: waits for the new surface, then rises and grows into place. */
@Composable
fun Modifier.spectraHeaderContent(): Modifier {
    val animated = LocalSpectraAnimatedScope.current ?: return this
    if (LocalSpectraSharedScope.current == null || !LocalSpectraHeaderShared.current || PetalSpring.reduceMotion) return this
    val half = PetalSpring.scaledMillis(HEADER_HALF_MILLIS)
    return with(animated) {
        this@spectraHeaderContent.animateEnterExit(
            enter = fadeIn(tween(half, delayMillis = half, easing = LinearEasing)) +
                slideInVertically(tween(half, delayMillis = half)) { it / 6 } +
                scaleIn(tween(half, delayMillis = half), initialScale = 0.94f),
            exit = ExitTransition.None,
        )
    }
}
