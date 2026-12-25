// SPDX-License-Identifier: GPL-3.0-or-later
// Layout, liquid pill and back-collapse motion ported from Essentials
// (EssentialsFloatingToolbar.kt, MIT, sameerasw.com).
package app.spectra.tweaker.ui.m3e

import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glass
import top.yukonga.miuix.kmp.material.GlassShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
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
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import android.view.HapticFeedbackConstants
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.Text
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class NavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val effect: NavIconEffect,
    val onClick: () -> Unit,
)

// Same metrics as EssentialsFloatingToolbar.
private val ItemHeight = 48.dp
private val ItemWidth = 48.dp
private val ItemGap = 2.dp
private val TitleBleedStart = 56.dp
private val TitleBleedEnd = 4.dp
private val TitleFade = 12.dp
private val LabelStart = 12.dp
private val LabelEnd = 4.dp
private val LabelFade = 8.dp

/** Swipe progress (0..1) after which the bar folds into the back button. Same 5% as Essentials. */
private const val BACK_COLLAPSE_THRESHOLD = 0.05f
private const val BACK_EXPAND_THRESHOLD = 0.02f
/** How long the folded back button is kept as-is while it fades out into the tabs. */
private const val BACK_MODE_EXIT_HOLD_MS = 260L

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
    showLabels: Boolean,
    onNavigateHome: () -> Unit,
    onNavigateFlows: () -> Unit,
    onNavigateProfiles: () -> Unit,
    onNavigateNotifications: () -> Unit,
    onNavigateSettings: () -> Unit,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onAi: () -> Unit,
    modifier: Modifier = Modifier,
    glassBackdrop: LayerBackdrop? = null,
) {
    val view = LocalView.current
    val tick: () -> Unit = {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        app.spectra.tweaker.utils.SpectraSounds.play(app.spectra.tweaker.utils.Sfx.NAV)
    }
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val amoled = LocalAmoledEnabled.current

    // Miuix / Oneuix: a neutral bar with an accent pill. Layout and behaviour are the same in every style.
    val miuix = app.spectra.tweaker.ui.kit.isMiuix()
    val oneuix = app.spectra.tweaker.ui.kit.isOneuix()
    val neutralBar = miuix || oneuix
    val glassBar = miuix && glassBackdrop != null
    val barGlass = if (glassBackdrop != null && glassBar) {
        Modifier.outsetSurface(
            4.dp,
            Modifier.glass(
                backdrop = glassBackdrop,
                shape = remember { GlassShape(28.dp) },
                material = GlassTopAppBarDefaults.buttonMaterial(),
                stroke = GlassTopAppBarDefaults.buttonStroke(),
                shading = false,
            ),
        ).padding(4.dp)
    } else {
        Modifier
    }
    val toolbarContainer = if (glassBar) Color.Transparent else if (neutralBar) scheme.surfaceContainer else scheme.primary
    val toolbarContent = when {
        neutralBar -> scheme.onSurface
        amoled -> Color.Black
        else -> scheme.background
    }
    val pillColor = if (neutralBar) scheme.primary else toolbarContent
    val selectedContent = if (neutralBar) scheme.onPrimary else scheme.primary

    val isDetail = detailTitle != null
    val routeIndex = when (currentRoute) {
        "flows" -> 1
        "app_profiles" -> 2
        "notifications" -> 3
        "settings" -> 4
        else -> 0
    }
    // On detail pages keep the last tab selected, so the tabs fading out do not jump to "Home" and the
    // bar width (label of the selected tab) stays identical in both modes, like Essentials.
    var heldIndex by remember { mutableIntStateOf(routeIndex) }
    if (!isDetail) heldIndex = routeIndex
    val selectedIndex = heldIndex

    var latestTitle by remember { mutableStateOf(detailTitle ?: "") }
    if (detailTitle != null) latestTitle = detailTitle

    val items = listOf(
        NavItem("Home", SpectraIcons.Home, Icons.Outlined.Home, NavIconEffect.REVEAL) {
            tick()
            onNavigateHome()
        },
        NavItem("Flows", SpectraIcons.AutoAwesome, Icons.Outlined.AutoAwesome, NavIconEffect.SHINE) {
            tick()
            onNavigateFlows()
        },
        NavItem("Studio", SpectraIcons.Apps, Icons.Outlined.Apps, NavIconEffect.SHAKE) {
            tick()
            onNavigateProfiles()
        },
        NavItem("Updates", SpectraIcons.Notifications, Icons.Outlined.Notifications, NavIconEffect.SHAKE) {
            tick()
            onNavigateNotifications()
        },
        NavItem("Settings", SpectraIcons.Settings, Icons.Outlined.Settings, NavIconEffect.SPIN) {
            tick()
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

    // Tab page being swiped back to Home: 0..1, drives the pill (and label widths) towards Home.
    val homeSwipe = if (!isDetail && selectedIndex != 0 && SpectraNavBarBack.toHome) {
        SpectraNavBarBack.progress.coerceIn(0f, 1f)
    } else {
        0f
    }

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelLarge
    val selectedLabel = items[selectedIndex].label
    val labelTextWidth = remember(selectedLabel, labelStyle) {
        with(density) { textMeasurer.measure(selectedLabel, labelStyle, maxLines = 1, softWrap = false).size.width.toDp() }
    }
    val maxTabbedWidth = (screenWidth - 32.dp - 8.dp - 64.dp).coerceAtLeast(ItemHeight)
    val iconSlotsWidth = (ItemHeight + ItemGap) * (items.size - 1)
    val selectedLabeledWidth = if (showLabels) {
        (LabelStart + 24.dp + LabelFade * 2 + labelTextWidth + LabelEnd)
            .coerceIn(ItemHeight, (maxTabbedWidth - iconSlotsWidth).coerceAtLeast(ItemHeight))
    } else {
        ItemHeight
    }
    val homeTextWidth = remember(items[0].label, labelStyle) {
        with(density) { textMeasurer.measure(items[0].label, labelStyle, maxLines = 1, softWrap = false).size.width.toDp() }
    }
    val homeLabeledWidth = (LabelStart + 24.dp + LabelFade * 2 + homeTextWidth + LabelEnd)
        .coerceIn(ItemHeight, (maxTabbedWidth - iconSlotsWidth).coerceAtLeast(ItemHeight))
    val tabbedWidth = if (showLabels) {
        iconSlotsWidth + selectedLabeledWidth
    } else {
        (ItemWidth * items.size + ItemGap * (items.size - 1)).coerceAtMost(maxTabbedWidth)
    }
    // Same as Essentials: back button + gap + title is exactly as wide as the tabs, so the bar keeps its
    // size while the tabs morph into the back button and the title (no width jump mid-transition).
    val titleWidth = (tabbedWidth - ItemHeight - 8.dp).coerceAtLeast(0.dp)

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

    // The AI button sits above the search FAB. It is a sibling of the bar (not a child) so it cannot
    // change the bar's width math, and it follows the FAB's measured position.
    var fabLeft by remember { mutableFloatStateOf(0f) }
    var fabWidth by remember { mutableFloatStateOf(0f) }
    var hostLeft by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { hostLeft = it.positionInRoot().x },
        contentAlignment = Alignment.BottomCenter,
    ) {
    if (fabWidth > 0f) {
        val aiSize = 40.dp
        SmallFloatingActionButton(
            onClick = {
                tick()
                onAi()
            },
            containerColor = scheme.secondaryContainer,
            contentColor = scheme.onSecondaryContainer,
            shape = MaterialTheme.shapes.medium,
            elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .imePadding()
                .offset { IntOffset((fabLeft - hostLeft + (fabWidth - aiSize.toPx()) / 2f).roundToInt(), 0) }
                .padding(bottom = 8.dp + 56.dp + 8.dp)
                .graphicsLayer {
                    val p = enterProgress.value
                    alpha = p.coerceIn(0f, 1f)
                }
                .size(aiSize),
        ) {
            Icon(SpectraIcons.SmartToy, contentDescription = "Spectra AI", modifier = Modifier.size(20.dp))
        }
    }
    Box(
        modifier = Modifier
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
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .height(56.dp),
            expanded = true,
            contentPadding = PaddingValues(4.dp),
            colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(
                toolbarContentColor = toolbarContent,
                toolbarContainerColor = toolbarContainer,
            ),
            floatingActionButton = {
                FloatingActionButton(
                    modifier = Modifier.onGloballyPositioned {
                        fabLeft = it.positionInRoot().x
                        fabWidth = it.size.width.toFloat()
                    },
                    onClick = {
                        tick()
                        if (isDetail) onNavigateHome() else onSearch()
                    },
                    containerColor = scheme.primaryContainer,
                    contentColor = scheme.onPrimaryContainer,
                    shape = MaterialTheme.shapes.large,
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
                ) {
                    AnimatedContent(
                        targetState = when {
                            isDetail -> SpectraIcons.Home
                            searchActive -> SpectraIcons.Close
                            else -> SpectraIcons.Search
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
                SharedTransitionLayout(barGlass) {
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
                                        tick()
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
                                        imageVector = SpectraIcons.AutoMirrored.ArrowBack,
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
                                // TABS: liquid pill, the leading edge moves fast, the trailing edge lags
                                val selectedBounds = itemBounds[selectedIndex]
                                val targetLeft = selectedBounds?.first
                                val targetRight = selectedBounds?.second
                                LaunchedEffect(targetLeft, targetRight, showLabels) {
                                    if (targetLeft == null || targetRight == null) return@LaunchedEffect
                                    // A back swipe owns the pill until it ends.
                                    if (homeSwipe > 0f) return@LaunchedEffect
                                    // While tabs are resizing for labels the pill just follows the layout.
                                    if (!pillPlaced || showLabels) {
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

                                // Back swipe to Home: the pill tracks the finger. A cancelled swipe springs the
                                // progress back to 0; a committed one leaves the pill on Home.
                                LaunchedEffect(selectedIndex) {
                                    if (selectedIndex == 0) return@LaunchedEffect
                                    var last = 0f
                                    snapshotFlow {
                                        Triple(
                                            if (SpectraNavBarBack.toHome) SpectraNavBarBack.progress.coerceIn(0f, 1f) else 0f,
                                            itemBounds[selectedIndex],
                                            itemBounds[0],
                                        )
                                    }.collect { (p, from, home) ->
                                        // A jump from ~1 to 0 is the swiped page being disposed after commit.
                                        val disposedAfterCommit = p == 0f && last > 0.9f
                                        val swiping = p > 0f || last > 0f
                                        last = p
                                        if (!swiping || disposedAfterCommit || from == null || home == null) return@collect
                                        pillLeft.snapTo(from.first + (home.first - from.first) * p)
                                        pillRight.snapTo(from.second + (home.second - from.second) * p)
                                    }
                                }

                                var rowSize by remember { mutableStateOf(IntSize.Zero) }
                                var pillPosition by remember { mutableStateOf(Offset.Zero) }
                                Box(
                                    contentAlignment = Alignment.CenterStart,
                                    modifier = Modifier.onSizeChanged { rowSize = it },
                                ) {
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
                                                .onPlaced { pillPosition = it.positionInParent() }
                                                .drawBehind {
                                                    // The bouncy trailing edge may overshoot: clip the pill to the bar's shape.
                                                    val pill = Path().apply {
                                                        addRoundRect(RoundRect(size.toRect(), CornerRadius(size.height / 2f)))
                                                    }
                                                    val rowRect = Rect(
                                                        -pillPosition.x,
                                                        -pillPosition.y,
                                                        rowSize.width - pillPosition.x,
                                                        rowSize.height - pillPosition.y,
                                                    )
                                                    val row = Path().apply {
                                                        addRoundRect(RoundRect(rowRect, CornerRadius(rowRect.height / 2f)))
                                                    }
                                                    drawPath(Path.combine(PathOperation.Intersect, pill, row), pillColor)
                                                },
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        items.forEachIndexed { index, item ->
                                            val isSelected = selectedIndex == index
                                            val itemWidth by animateDpAsState(
                                                targetValue = when {
                                                    showLabels && isSelected ->
                                                        selectedLabeledWidth + (ItemHeight - selectedLabeledWidth) * homeSwipe
                                                    showLabels && index == 0 ->
                                                        ItemHeight + (homeLabeledWidth - ItemHeight) * homeSwipe
                                                    showLabels -> ItemHeight
                                                    else -> ItemWidth
                                                },
                                                animationSpec = if (showLabels) {
                                                    tween(durationMillis = 300, easing = LinearOutSlowInEasing)
                                                } else {
                                                    spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
                                                },
                                                label = "item_width_$index",
                                            )
                                            Box(
                                                modifier = Modifier.onPlaced { coords ->
                                                    val x = coords.positionInParent().x
                                                    itemBounds[index] = x to x + coords.size.width
                                                },
                                            ) {
                                                IconButton(
                                                    onClick = item.onClick,
                                                    modifier = Modifier.width(itemWidth).height(ItemHeight),
                                                    colors = IconButtonDefaults.iconButtonColors(
                                                        contentColor = toolbarContent,
                                                        containerColor = Color.Transparent,
                                                    ),
                                                ) {
                                                    val coverage = if (pillPlaced) {
                                                        pillCoverage(itemBounds[index], pillLeft.value, pillRight.value)
                                                    } else if (isSelected) 1f else 0f
                                                    val tint = lerp(toolbarContent, selectedContent, coverage)
                                                    val labelShown = showLabels && index == (if (homeSwipe > 0.5f) 0 else selectedIndex)
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.Center,
                                                        modifier = if (labelShown) Modifier.padding(start = LabelStart, end = LabelEnd) else Modifier,
                                                    ) {
                                                        AnimatedNavIcon(
                                                            icon = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                                            contentDescription = item.label,
                                                            tint = tint,
                                                            selected = isSelected,
                                                            effect = item.effect,
                                                            modifier = Modifier.size(24.dp),
                                                        )
                                                        if (labelShown) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .weight(1f, fill = false)
                                                                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                                                                    .drawWithContent {
                                                                        drawContent()
                                                                        val fade = LabelFade.toPx() / size.width
                                                                        drawRect(
                                                                            brush = Brush.horizontalGradient(
                                                                                0f to Color.Transparent,
                                                                                fade to Color.Black,
                                                                                1f - fade to Color.Black,
                                                                                1f to Color.Transparent,
                                                                            ),
                                                                            blendMode = BlendMode.DstIn,
                                                                        )
                                                                    },
                                                            ) {
                                                                Text(
                                                                    text = item.label,
                                                                    style = labelStyle,
                                                                    color = tint,
                                                                    maxLines = 1,
                                                                    softWrap = false,
                                                                    modifier = Modifier
                                                                        .basicMarquee(iterations = Int.MAX_VALUE)
                                                                        .padding(horizontal = LabelFade),
                                                                )
                                                            }
                                                        }
                                                    }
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
}

/** How much of an item's slot the sliding pill currently covers, used to cross-fade the icon tint. */
private fun pillCoverage(bounds: Pair<Float, Float>?, pillLeft: Float, pillRight: Float): Float {
    if (bounds == null) return 0f
    val width = bounds.second - bounds.first
    if (width <= 0f) return 0f
    val overlap = (minOf(bounds.second, pillRight) - maxOf(bounds.first, pillLeft)).coerceAtLeast(0f)
    return (overlap / width).coerceIn(0f, 1f)
}
