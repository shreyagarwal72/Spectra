// SPDX-License-Identifier: GPL-3.0-or-later
// Adapted from Zenith's FeaturedCarousel (https://github.com/1372Slash/Zenith, GPL-3.0).
package app.spectra.tweaker.ui.m3e
import app.spectra.tweaker.i18n.trText
import androidx.compose.foundation.basicMarquee

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

enum class FeaturedCardVariant { PRIMARY, SECONDARY, TERTIARY }

data class SpectraFeaturedCard(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val variant: FeaturedCardVariant = FeaturedCardVariant.PRIMARY,
    val onClick: () -> Unit,
)

private const val AUTO_ADVANCE_MS = 5000L
private val CarouselHeight = 84.dp
private val CarouselSpacing = 4.dp

/** Share of the row a card gets: wide when focused, a sliver when it is a neighbour, none beyond that. */
private fun cardWeight(index: Int, progress: Float, count: Int): Float {
    val dist = (progress - index).absoluteValue
    return when {
        dist < 1f -> lerp(if (index == 0 || index == count - 1) 0.9f else 0.82f, 0.1f, dist)
        dist < 2f -> lerp(0.1f, 0f, dist - 1f)
        else -> 0f
    }
}

/**
 * Featured carousel for the top of the home screen: one wide focused card, slivers for its neighbours,
 * swipe or tap to move, auto-advance every 5 s with a progress bar in the active page dot.
 */
@Composable
fun SpectraFeaturedCarousel(
    items: List<SpectraFeaturedCard>,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    val itemsCount = items.size
    val pagerState = rememberPagerState { itemsCount }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val autoProgress = remember { Animatable(0f) }
    val userScrolling = pagerState.isScrollInProgress

    // Restarts whenever the page settles or a drag ends, so releasing on the same page doesn't stall auto-advance.
    LaunchedEffect(pagerState.settledPage, itemsCount, userScrolling, lifecycleOwner) {
        autoProgress.snapTo(0f)
        if (itemsCount < 2 || userScrolling) return@LaunchedEffect
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            autoProgress.snapTo(0f)
            val start = System.currentTimeMillis()
            while (true) {
                val p = ((System.currentTimeMillis() - start).toFloat() / AUTO_ADVANCE_MS).coerceIn(0f, 1f)
                autoProgress.snapTo(p)
                if (p >= 1f) break
                delay(16)
            }
            pagerState.animateScrollToPage(
                page = (pagerState.currentPage + 1) % itemsCount,
                animationSpec = PetalSpring.slowSpatial(),
            )
        }
    }

    val interactionSources = remember(itemsCount) { List(itemsCount) { MutableInteractionSource() } }
    val visualProgress by remember { derivedStateOf { pagerState.currentPage + pagerState.currentPageOffsetFraction } }

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val totalWidthPx = constraints.maxWidth.toFloat()
            val spacingPx = with(density) { CarouselSpacing.toPx() }

            Row(
                modifier = Modifier.fillMaxWidth().height(CarouselHeight),
                horizontalArrangement = Arrangement.spacedBy(CarouselSpacing),
            ) {
                for (i in 0 until itemsCount) {
                    val dist = (visualProgress - i).absoluteValue
                    val weight = cardWeight(i, visualProgress, itemsCount)
                    if (weight > 0.005f) {
                        val corner = if (dist < 1f) lerp(1000f, 24f, dist) else 24f
                        val alpha = when {
                            dist < 1f -> lerp(1f, 0.4f, dist)
                            dist < 2f -> lerp(0.4f, 0f, dist - 1f)
                            else -> 0f
                        }
                        FeaturedStepCard(
                            item = items[i],
                            dist = dist,
                            isToTheLeft = i < visualProgress,
                            interactionSource = interactionSources[i],
                            containerAlpha = alpha,
                            cornerRadius = corner.dp,
                            modifier = Modifier.weight(weight),
                        )
                    }
                }
            }

            // Invisible pager owns the swipe; taps are hit-tested against the weighted layout above.
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CarouselHeight)
                    .alpha(0f)
                    .pointerInput(itemsCount, items) {
                        detectTapGestures { offset ->
                            val progress = pagerState.currentPage + pagerState.currentPageOffsetFraction
                            val weights = List(itemsCount) { cardWeight(it, progress, itemsCount) }
                            val visible = weights.indices.filter { weights[it] > 0.005f }
                            val available = totalWidthPx - spacingPx * (visible.size - 1).coerceAtLeast(0)
                            var x = 0f
                            for (i in visible) {
                                val w = weights[i] / visible.sumOf { weights[it].toDouble() }.toFloat() * available
                                if (offset.x >= x && offset.x <= x + w) {
                                    scope.launch {
                                        val press = PressInteraction.Press(offset)
                                        interactionSources[i].emit(press)
                                        delay(150)
                                        interactionSources[i].emit(PressInteraction.Release(press))
                                        if (pagerState.currentPage == i) {
                                            items[i].onClick()
                                        } else {
                                            pagerState.animateScrollToPage(i, animationSpec = PetalSpring.slowSpatial())
                                        }
                                    }
                                    break
                                }
                                x += w + spacingPx
                            }
                        }
                    },
            ) {
                Box(Modifier.fillMaxSize())
            }
        }

        if (itemsCount > 1) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(itemsCount) { index ->
                    val active = pagerState.currentPage == index
                    CarouselIndicator(
                        isActive = active,
                        progress = {
                            if (active && pagerState.settledPage == index && !userScrolling) autoProgress.value else 0f
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun CarouselIndicator(isActive: Boolean, progress: () -> Float) {
    val width by animateDpAsState(
        targetValue = if (isActive) 32.dp else 8.dp,
        animationSpec = PetalSpring.fastSpatial(),
        label = "carousel_indicator_width",
    )
    val color by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.primary.copy(alpha = if (isActive) 1f else 0.2f),
        animationSpec = PetalSpring.defaultEffects(),
        label = "carousel_indicator_color",
    )
    val onPrimary = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.4f)
    Box(
        Modifier
            .width(width)
            .height(6.dp)
            .clip(CircleShape)
            .background(color)
            .drawBehind {
                // Read in the draw phase so the 60 fps progress doesn't recompose the carousel.
                if (isActive) drawRect(onPrimary, size = Size(size.width * progress(), size.height))
            },
    )
}

@Composable
private fun RowScope.FeaturedStepCard(
    item: SpectraFeaturedCard,
    dist: Float,
    isToTheLeft: Boolean,
    interactionSource: MutableInteractionSource,
    containerAlpha: Float,
    cornerRadius: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val (base, content) = when (item.variant) {
        FeaturedCardVariant.PRIMARY -> colors.primaryContainer to colors.onPrimaryContainer
        FeaturedCardVariant.SECONDARY -> colors.secondaryContainer to colors.onSecondaryContainer
        FeaturedCardVariant.TERTIARY -> colors.tertiaryContainer to colors.onTertiaryContainer
    }
    val focused = dist < 0.6f
    val shape = RoundedCornerShape(cornerRadius)

    Card(
        modifier = modifier
            .fillMaxHeight()
            .clip(shape)
            .semantics(mergeDescendants = true) {
                contentDescription = trText("${item.title}. ${item.subtitle}")
            }
            .clickable(interactionSource = interactionSource, indication = ripple(), role = Role.Button, onClick = {}),
        colors = CardDefaults.cardColors(containerColor = base.copy(alpha = containerAlpha)),
        shape = shape,
    ) {
        AnimatedContent(
            targetState = focused,
            transitionSpec = {
                val inFrom = if (isToTheLeft) -1 else 1
                val slideIn = slideInHorizontally(PetalSpring.defaultSpatial<IntOffset>()) { inFrom * it }
                val slideOut = slideOutHorizontally(PetalSpring.defaultSpatial<IntOffset>()) { -inFrom * it }
                (fadeIn(PetalSpring.defaultEffects()) + slideIn + scaleIn(PetalSpring.defaultSpatial(), initialScale = 0.92f))
                    .togetherWith(
                        fadeOut(PetalSpring.fastEffects()) + slideOut + scaleOut(PetalSpring.defaultSpatial(), targetScale = 0.92f),
                    )
            },
            label = "carousel_card_content",
            modifier = Modifier.fillMaxSize(),
        ) { isFocused ->
            if (isFocused) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(color = content.copy(alpha = 0.1f), shape = CircleShape, modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(item.icon, contentDescription = null, modifier = Modifier.size(24.dp), tint = content)
                        }
                    }
                    Column(Modifier.padding(start = 12.dp).weight(1f), verticalArrangement = Arrangement.Center) {
                        Text(
                            text = item.title,
                            style = PetalText.rowTitle.copy(color = content),
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1200),
                        )
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = content.copy(alpha = 0.7f),
                            maxLines = 1,
                            modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1200),
                        )
                    }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isToTheLeft) SpectraIcons.AutoMirrored.KeyboardArrowLeft
                        else SpectraIcons.AutoMirrored.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = content.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}
