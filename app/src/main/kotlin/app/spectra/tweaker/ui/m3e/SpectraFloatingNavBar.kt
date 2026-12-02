// SPDX-License-Identifier: GPL-3.0-or-later
// Layout and liquid pill motion inspired by Essentials (EssentialsFloatingToolbar.kt, MIT, sameerasw.com).
package app.spectra.tweaker.ui.m3e

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import kotlinx.coroutines.launch

private enum class BarMode { TABS, ARROW, DETAIL }

private val PillHeight = 62.dp
private val SearchSize = 64.dp
private val BarGap = 8.dp
private val TabInset = 4.dp

/**
 * Floating bottom bar, Essentials style:
 *  - Home / Settings tabs with a liquid sliding pill,
 *  - a separate Ghostish-shaped search button on the right,
 *  - on every other page the pill turns into a back button + page title,
 *  - while the user swipes back, the pill shrinks into a back arrow that follows the swipe.
 *
 * [detailTitle] is null on Home and Settings and the page title everywhere else.
 */
@Composable
fun SpectraFloatingNavBar(
    currentRoute: String?,
    detailTitle: String?,
    searchActive: Boolean,
    onNavigateHome: () -> Unit,
    onNavigateSettings: () -> Unit,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val solidIcons = LocalIconStyleSolid.current

    val isDetail = detailTitle != null
    val isSettings = currentRoute == "settings"
    val selectedIndex = if (isSettings) 1 else 0

    // Keep the last title so it does not flash empty while the bar morphs back to tabs.
    var lastTitle by remember { mutableStateOf("") }
    if (detailTitle != null) lastTitle = detailTitle

    // Back swipe progress from the page being swiped (published by SpectraPredictiveBackContainer).
    val backProgress by animateFloatAsState(
        targetValue = SpectraNavBarBack.progress,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium),
        label = "bar_back_progress",
    )
    val collapse = (backProgress * 1.8f).coerceIn(0f, 1f)

    val detailT = animateFloatAsState(
        targetValue = if (isDetail) 1f else 0f,
        animationSpec = spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow),
        label = "bar_detail",
    ).value.coerceIn(0f, 1f)

    val screenW = LocalConfiguration.current.screenWidthDp.dp
    val fullW = screenW - 32.dp
    val tabsW = minOf(220.dp, fullW - SearchSize - BarGap)
    val tabWidth = (tabsW - TabInset * 2) / 2
    val baseW = lerp(tabsW, fullW, detailT)
    val pillW = lerp(baseW, PillHeight, collapse)
    val searchSlotW = lerp(SearchSize, 0.dp, detailT)
    val gapW = lerp(BarGap, 0.dp, detailT)

    // Liquid pill: the edge that moves ahead is fast, the trailing edge lags and catches up.
    val pillLeft = remember { Animatable(with(density) { (TabInset + tabWidth * selectedIndex).toPx() }) }
    val pillRight = remember { Animatable(with(density) { (TabInset + tabWidth * (selectedIndex + 1)).toPx() }) }
    LaunchedEffect(selectedIndex, tabWidth) {
        val targetLeft = with(density) { (TabInset + tabWidth * selectedIndex).toPx() }
        val targetRight = with(density) { (TabInset + tabWidth * (selectedIndex + 1)).toPx() }
        val lead = spring<Float>(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)
        val trail = spring<Float>(0.6f, Spring.StiffnessLow)
        val movingRight = targetLeft > pillLeft.value
        launch { pillLeft.animateTo(targetLeft, if (movingRight) trail else lead) }
        launch { pillRight.animateTo(targetRight, if (movingRight) lead else trail) }
    }

    val activeContainer = if (solidIcons) scheme.primary else scheme.primaryContainer
    val activeContent = if (solidIcons) scheme.onPrimary else scheme.onPrimaryContainer

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(bottom = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = scheme.surfaceContainerHigh.copy(alpha = 0.9f),
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            modifier = Modifier.width(pillW).height(PillHeight),
        ) {
            val mode = when {
                isDetail -> BarMode.DETAIL
                collapse > 0.15f -> BarMode.ARROW
                else -> BarMode.TABS
            }
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    (fadeIn(tween(180, delayMillis = 60)) + scaleIn(initialScale = 0.85f)) togetherWith
                        (fadeOut(tween(110)) + scaleOut(targetScale = 0.85f))
                },
                label = "bar_mode",
            ) { m ->
                when (m) {
                    BarMode.TABS -> Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val top = TabInset.toPx()
                                val h = size.height - top * 2
                                drawRoundRect(
                                    color = activeContainer,
                                    topLeft = Offset(pillLeft.value, top),
                                    size = Size((pillRight.value - pillLeft.value).coerceAtLeast(0f), h),
                                    cornerRadius = CornerRadius(h / 2f, h / 2f),
                                )
                            },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = TabInset),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NavTab(
                                selected = !isSettings,
                                label = "Home",
                                selectedIcon = Icons.Rounded.Home,
                                unselectedIcon = Icons.Outlined.Home,
                                width = tabWidth,
                                selectedColor = activeContent,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNavigateHome()
                                },
                            )
                            NavTab(
                                selected = isSettings,
                                label = "Settings",
                                selectedIcon = Icons.Rounded.Settings,
                                unselectedIcon = Icons.Outlined.Settings,
                                width = tabWidth,
                                selectedColor = activeContent,
                                spinWhenSelected = true,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNavigateSettings()
                                },
                            )
                        }
                    }

                    BarMode.ARROW -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        BackArrow(progress = backProgress, tint = scheme.primary)
                    }

                    BarMode.DETAIL -> Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = TabInset),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(PillHeight - TabInset * 2)
                                .clip(CircleShape)
                                .background(scheme.primaryContainer)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    role = Role.Button,
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onBack()
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            BackArrow(progress = backProgress, tint = scheme.onPrimaryContainer)
                        }
                        Text(
                            text = lastTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = scheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 14.dp, end = 18.dp)
                                .graphicsLayer { alpha = (1f - collapse * 2f).coerceIn(0f, 1f) },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.width(gapW))

        // Search slot shrinks to nothing on detail pages so the pill can use the full width.
        Box(
            modifier = Modifier.width(searchSlotW).height(SearchSize),
            contentAlignment = Alignment.Center,
        ) {
            SearchButton(
                active = searchActive,
                enabled = !isDetail,
                hideProgress = detailT,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSearch()
                },
            )
        }
    }
}

@Composable
private fun NavTab(
    selected: Boolean,
    label: String,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    width: Dp,
    selectedColor: Color,
    onClick: () -> Unit,
    spinWhenSelected: Boolean = false,
) {
    val tint by animateColorAsState(
        targetValue = if (selected) selectedColor else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "tab_tint",
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
        label = "tab_scale",
    )
    val rotation by animateFloatAsState(
        targetValue = if (selected && spinWhenSelected) 90f else 0f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
        label = "tab_rotation",
    )
    Row(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = if (selected) selectedIcon else unselectedIcon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    rotationZ = rotation
                },
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = tint,
            maxLines = 1,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

/** Back arrow that slides left and grows while the swipe progresses. */
@Composable
private fun BackArrow(progress: Float, tint: Color) {
    Icon(
        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
        contentDescription = "Back",
        tint = tint,
        modifier = Modifier
            .size(24.dp)
            .graphicsLayer {
                val s = 1f + 0.35f * progress
                scaleX = s
                scaleY = s
                translationX = -10.dp.toPx() * progress
            },
    )
}

@Composable
private fun SearchButton(
    active: Boolean,
    enabled: Boolean,
    hideProgress: Float,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
        label = "search_press",
    )
    val iconRotation by animateFloatAsState(
        targetValue = if (active) 90f else 0f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow),
        label = "search_rot",
    )
    Surface(
        shape = GhostishSearchShape,
        color = scheme.primaryContainer,
        contentColor = scheme.onPrimaryContainer,
        tonalElevation = 2.dp,
        shadowElevation = 6.dp,
        modifier = Modifier
            .requiredSize(SearchSize)
            .graphicsLayer {
                val s = pressScale * (1f - hideProgress)
                scaleX = s
                scaleY = s
                alpha = 1f - hideProgress
            }
            .clip(GhostishSearchShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = active,
                transitionSpec = { (fadeIn(tween(160)) + scaleIn(initialScale = 0.6f)) togetherWith fadeOut(tween(100)) },
                label = "search_icon",
            ) { isActive ->
                Icon(
                    imageVector = if (isActive) Icons.Rounded.Close else Icons.Rounded.Search,
                    contentDescription = if (isActive) "Close search" else "Search",
                    tint = scheme.primary,
                    modifier = Modifier
                        .size(26.dp)
                        .graphicsLayer { rotationZ = if (isActive) 0f else iconRotation },
                )
            }
        }
    }
}
