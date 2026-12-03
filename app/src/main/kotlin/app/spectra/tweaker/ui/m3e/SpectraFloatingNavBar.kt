// SPDX-License-Identifier: GPL-3.0-or-later
// Layout, liquid pill and back-collapse motion ported from Essentials
// (EssentialsFloatingToolbar.kt, MIT, sameerasw.com).
package app.spectra.tweaker.ui.m3e

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class TabEffect { POP, SPIN }

private data class NavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val effect: TabEffect,
    val onClick: () -> Unit,
)

// Same metrics as EssentialsFloatingToolbar.
private val ItemHeight = 48.dp
private val ItemWidth = 64.dp
private val ItemGap = 2.dp
private val TitleBleedStart = 56.dp
private val TitleBleedEnd = 4.dp
private val TitleFade = 12.dp

/** Swipe progress (0..1) after which the bar folds into the back button. Same 5% as Essentials. */
private const val BACK_COLLAPSE_THRESHOLD = 0.05f
private const val BACK_EXPAND_THRESHOLD = 0.02f
/** How long the folded back button is kept as-is while it fades out into the tabs. */
private const val BACK_MODE_EXIT_HOLD_MS = 500L

/**
 * Floating bottom bar, exact Essentials style:
 *  - primary coloured HorizontalFloatingToolbar with a background coloured liquid pill,
 *  - search FAB (primaryContainer) on the right, a Home shortcut FAB on detail pages,
 *  - detail pages morph the tabs into back button + title with a shared-bounds transition,
 *  - while the user swipes back the title folds away and only the back button remains.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalSharedTransitionApi::class)
@Composable
fun SpectraFloatingNavBar(
    currentRoute: String?,
    detailTitle: String?,
    searchActive: Boolean,
    onNavigateHome: () -> Unit,
    onNavigateFlows: () -> Unit,
    onNavigateProfiles: () -> Unit,
    onNavigateSettings: () -> Unit,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val amoled = LocalAmoledEnabled.current

    val toolbarContainer = scheme.primary
    val toolbarContent = if (amoled) Color.Black else scheme.background
    val pillColor = toolbarContent
    val selectedContent = scheme.primary

    val isDetail = detailTitle != null
    val selectedIndex = when (currentRoute) {
        "flows" -> 1
        "app_profiles" -> 2
        "settings" -> 3
        else -> 0
    }

    var latestTitle by remember { mutableStateOf(detailTitle ?: "") }
    if (detailTitle != null) latestTitle = detailTitle

    val items = listOf(
        NavItem("Home", Icons.Rounded.Home, Icons.Outlined.Home, TabEffect.POP) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onNavigateHome()
        },
        NavItem("Flows", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, TabEffect.POP) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onNavigateFlows()
        },
        NavItem("Profiles", Icons.Rounded.Apps, Icons.Outlined.Apps, TabEffect.POP) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onNavigateProfiles()
        },
        NavItem("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings, TabEffect.SPIN) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onNavigateSettings()
        },
    )

    // The swiped page publishes its progress; the bar folds once the swipe passes the threshold.
    // Hysteresis stops the fold flickering when the cancel spring bounces around the threshold.
    var backCollapsed by remember { mutableStateOf(false) }
    LaunchedEffect(isDetail) {
        if (!isDetail) {
            backCollapsed = false
            return@LaunchedEffect
        }
        var last = 0f
        snapshotFlow { SpectraNavBarBack.progress }.collect { p ->
            // A jump from a committed swipe (~1) straight to 0 is the page being disposed, not a
            // cancelled gesture (that one springs back smoothly): keep the fold.
            val disposedAfterCommit = p == 0f && last > 0.9f
            last = p
            if (disposedAfterCommit) return@collect
            backCollapsed = if (backCollapsed) p > BACK_EXPAND_THRESHOLD else p >= BACK_COLLAPSE_THRESHOLD
        }
    }

    // Only drives the fold while a detail page is showing. When the swipe commits and the bar
    // switches to the tabs, the value is HELD while the back button fades out (it used to animate
    // back to 0 and re-widen the arrow and bring the title back mid-transition), then reset.
    val collapse = remember { Animatable(0f) }
    LaunchedEffect(backCollapsed, isDetail) {
        if (isDetail) {
            collapse.animateTo(
                targetValue = if (backCollapsed) 1f else 0f,
                animationSpec = tween(380, easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)),
            )
        } else {
            delay(BACK_MODE_EXIT_HOLD_MS)
            collapse.snapTo(0f)
        }
    }
    val collapseValue = collapse.value

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val tabbedWidth = ItemWidth * items.size + ItemGap * (items.size - 1)
    // back button + gap + title has to fit next to the FAB
    val titleWidth = (screenWidth - 32.dp - 8.dp - 48.dp - 8.dp - 56.dp - 16.dp).coerceIn(0.dp, 240.dp)

    val itemBounds = remember { mutableStateMapOf<Int, Pair<Float, Float>>() }
    val pillLeft = remember { Animatable(0f) }
    val pillRight = remember { Animatable(0f) }
    var pillPlaced by remember { mutableStateOf(false) }

    val enterProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        enterProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(bottom = 8.dp)
            .graphicsLayer {
                val p = enterProgress.value
                alpha = p.coerceIn(0f, 1f)
                translationY = (1f - p) * 28.dp.toPx()
            },
        contentAlignment = Alignment.Center,
    ) {
        HorizontalFloatingToolbar(
            modifier = Modifier.height(56.dp),
            expanded = true,
            contentPadding = PaddingValues(4.dp),
            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(
                toolbarContentColor = toolbarContent,
                toolbarContainerColor = toolbarContainer,
            ),
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (isDetail) onNavigateHome() else onSearch()
                    },
                    containerColor = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    shape = MaterialTheme.shapes.large,
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                ) {
                    AnimatedContent(
                        targetState = when {
                            isDetail -> Icons.Rounded.Home
                            searchActive -> Icons.Rounded.Close
                            else -> Icons.Rounded.Search
                        },
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(
                                initialScale = 0.55f,
                                animationSpec = spring(
                                    dampingRatio = 0.65f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )) togetherWith
                                (fadeOut(tween(110)) + scaleOut(targetScale = 0.65f))
                        },
                        label = "fab_icon",
                    ) { icon ->
                        Icon(
                            imageVector = icon,
                            contentDescription = when {
                                isDetail -> "Home"
                                searchActive -> "Close search"
                                else -> "Search"
                            },
                        )
                    }
                }
            },
            content = {
                SharedTransitionLayout {
                    AnimatedContent(
                        targetState = isDetail,
                        transitionSpec = {
                            (fadeIn(tween(220)) + scaleIn(
                                initialScale = 0.88f,
                                animationSpec = spring(
                                    dampingRatio = 0.78f,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )) togetherWith
                                (fadeOut(tween(140)) + scaleOut(targetScale = 0.88f)) using SizeTransform(clip = false)
                        },
                        contentAlignment = Alignment.Center,
                        label = "toolbar_mode",
                    ) { isBackMode ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (isBackMode) {
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onBack()
                                    },
                                    modifier = Modifier
                                        .zIndex(1f)
                                        .sharedBounds(
                                            rememberSharedContentState(key = "toolbar_pill"),
                                            this@AnimatedContent,
                                            resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                                        )
                                        .height(ItemHeight)
                                        .width(ItemHeight + (8.dp + titleWidth) * collapseValue),
                                    colors = IconButtonDefaults.filledIconButtonColors(
                                        contentColor = selectedContent,
                                        containerColor = pillColor,
                                    ),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        modifier = Modifier.size(24.dp),
                                    )
                                }

                                Spacer(Modifier.width(8.dp * (1f - collapseValue)))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    modifier = Modifier
                                        .layout { measurable, constraints ->
                                            val visible = (titleWidth * (1f - collapseValue)).roundToPx()
                                            val start = TitleBleedStart.roundToPx()
                                            val end = TitleBleedEnd.roundToPx()
                                            val placeable = measurable.measure(
                                                constraints.copy(
                                                    minWidth = visible + start + end,
                                                    maxWidth = visible + start + end,
                                                ),
                                            )
                                            layout(visible, placeable.height) { placeable.place(-start, 0) }
                                        }
                                        .graphicsLayer {
                                            alpha = 1f - collapseValue
                                            compositingStrategy = CompositingStrategy.Offscreen
                                        }
                                        .drawWithContent {
                                            drawContent()
                                            val fade = TitleFade.toPx() / size.width
                                            drawRect(
                                                brush = Brush.horizontalGradient(
                                                    0f to Color.Transparent,
                                                    fade to Color.Black,
                                                    1f - fade to Color.Black,
                                                    1f to Color.Transparent,
                                                ),
                                                blendMode = BlendMode.DstIn,
                                            )
                                        }
                                        .align(Alignment.CenterVertically),
                                ) {
                                    AnimatedContent(
                                        targetState = latestTitle,
                                        transitionSpec = {
                                            (fadeIn() + slideInVertically { it / 2 }) togetherWith
                                                (fadeOut() + slideOutVertically { -it / 2 }) using SizeTransform(clip = false)
                                        },
                                        modifier = Modifier.weight(1f, fill = false),
                                        contentAlignment = Alignment.Center,
                                        label = "toolbar_title",
                                    ) { shown ->
                                        androidx.compose.material3.Text(
                                            text = shown,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = toolbarContent,
                                            maxLines = 1,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .basicMarquee()
                                                .padding(start = TitleBleedStart - TitleBleedEnd),
                                        )
                                    }
                                }
                            } else {
                                // ── TABS: liquid pill, the leading edge moves fast, the trailing edge lags ──
                                val selectedBounds = itemBounds[selectedIndex]
                                val targetLeft = selectedBounds?.first
                                val targetRight = selectedBounds?.second
                                LaunchedEffect(targetLeft, targetRight) {
                                    if (targetLeft == null || targetRight == null) return@LaunchedEffect
                                    if (!pillPlaced) {
                                        pillLeft.snapTo(targetLeft)
                                        pillRight.snapTo(targetRight)
                                        pillPlaced = true
                                        return@LaunchedEffect
                                    }
                                    val movingRight = targetLeft > pillLeft.value
                                    val lead = spring<Float>(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)
                                    val trail = spring<Float>(0.6f, Spring.StiffnessLow)
                                    launch { pillLeft.animateTo(targetLeft, if (movingRight) trail else lead) }
                                    launch { pillRight.animateTo(targetRight, if (movingRight) lead else trail) }
                                }

                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (pillPlaced) {
                                        Box(
                                            modifier = Modifier
                                                .offset { IntOffset(pillLeft.value.roundToInt(), 0) }
                                                .sharedBounds(
                                                    rememberSharedContentState(key = "toolbar_pill"),
                                                    this@AnimatedContent,
                                                    resizeMode = SharedTransitionScope.ResizeMode.RemeasureToBounds,
                                                    renderInOverlayDuringTransition = false,
                                                )
                                                .width(with(density) { (pillRight.value - pillLeft.value).coerceAtLeast(0f).toDp() })
                                                .height(ItemHeight)
                                                .drawBehind {
                                                    drawRoundRect(
                                                        color = pillColor,
                                                        size = Size(size.width, size.height),
                                                        cornerRadius = CornerRadius(size.height / 2f),
                                                    )
                                                },
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        items.forEachIndexed { index, item ->
                                            val isSelected = selectedIndex == index
                                            Box(
                                                modifier = Modifier.onPlaced { coords ->
                                                    val x = coords.positionInParent().x
                                                    itemBounds[index] = x to x + coords.size.width
                                                },
                                            ) {
                                                IconButton(
                                                    onClick = item.onClick,
                                                    modifier = Modifier.width(ItemWidth).height(ItemHeight),
                                                    colors = IconButtonDefaults.iconButtonColors(
                                                        contentColor = toolbarContent,
                                                        containerColor = Color.Transparent,
                                                    ),
                                                ) {
                                                    val coverage = if (pillPlaced) {
                                                        pillCoverage(itemBounds[index], pillLeft.value, pillRight.value)
                                                    } else if (isSelected) 1f else 0f
                                                    AnimatedNavIcon(
                                                        icon = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                                        contentDescription = item.label,
                                                        tint = lerp(toolbarContent, selectedContent, coverage),
                                                        selected = isSelected,
                                                        effect = item.effect,
                                                    )
                                                }
                                            }
                                            if (index < items.size - 1) Spacer(Modifier.width(ItemGap))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}

/** How much of an item's slot the sliding pill currently covers, used to cross-fade the icon tint. */
private fun pillCoverage(bounds: Pair<Float, Float>?, pillLeft: Float, pillRight: Float): Float {
    if (bounds == null) return 0f
    val width = bounds.second - bounds.first
    if (width <= 0f) return 0f
    val overlap = (minOf(bounds.second, pillRight) - maxOf(bounds.first, pillLeft)).coerceAtLeast(0f)
    return (overlap / width).coerceIn(0f, 1f)
}

/** Tab icon with the same select effects as Essentials' AnimatedToolbarIcon (POP and SPIN). */
@Composable
private fun AnimatedNavIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    selected: Boolean,
    effect: TabEffect,
) {
    val progress = remember { Animatable(1f) }
    var initialized by remember { mutableStateOf(false) }
    LaunchedEffect(selected) {
        if (!initialized) {
            initialized = true
            return@LaunchedEffect
        }
        if (selected) {
            progress.snapTo(0f)
            val spec = when (effect) {
                TabEffect.POP -> tween<Float>(450, easing = androidx.compose.animation.core.LinearEasing)
                TabEffect.SPIN -> tween<Float>(650, easing = FastOutSlowInEasing)
            }
            progress.animateTo(1f, spec)
        } else if (progress.value < 1f) {
            progress.animateTo(1f, tween(((1f - progress.value) * 250).toInt(), easing = androidx.compose.animation.core.LinearEasing))
        }
    }
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = tint,
        modifier = Modifier
            .size(24.dp)
            .graphicsLayer {
                val p = progress.value
                val bell = sin(PI * p).toFloat()
                when (effect) {
                    TabEffect.POP -> {
                        val s = 1f + 0.22f * bell
                        scaleX = s
                        scaleY = s
                    }
                    TabEffect.SPIN -> {
                        rotationZ = 180f * p
                        val s = 1f + 0.1f * bell
                        scaleX = s
                        scaleY = s
                    }
                }
            },
    )
}
