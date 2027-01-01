// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.glass.shell

import app.spectra.tweaker.i18n.trText
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.ui.glass.components.GlassRadialMenuItem
import app.spectra.tweaker.ui.glass.components.GlassRadialMenuState
import app.spectra.tweaker.ui.glass.components.glassRadialMenuSource
import app.spectra.tweaker.ui.glass.engine.GlassAppearance
import app.spectra.tweaker.ui.glass.engine.GlassScope
import app.spectra.tweaker.ui.glass.engine.sizedFor

enum class PrismTab(val label: String) { Home("Home"), Flows("Flows"), Profiles("Profiles"), Alerts("Alerts") }

private fun PrismTab.icon() = when (this) {
    PrismTab.Home -> Icons.Rounded.Home
    PrismTab.Flows -> Icons.Rounded.Bolt
    PrismTab.Profiles -> Icons.Rounded.Person
    PrismTab.Alerts -> Icons.Rounded.Notifications
}

sealed interface PrismDockMode {
    data object Tabs : PrismDockMode
    data object Compact : PrismDockMode
    data class Detail(val title: String, val pinned: Boolean, val canPin: Boolean = true) : PrismDockMode
}

private val DockHeight = 64.dp
private val Slot = 64.dp
private val Inset = 8.dp
private val DetailWidth = 280.dp

/** Glass tab bar plus action button. Navigation stays with the caller. */
@Composable
fun GlassScope.PrismDock(
    mode: PrismDockMode,
    selected: PrismTab,
    onSelect: (PrismTab) -> Unit,
    onSearch: () -> Unit,
    onBack: () -> Unit,
    onPin: () -> Unit,
    radialState: GlassRadialMenuState,
    actions: List<GlassRadialMenuItem>,
    modifier: Modifier = Modifier,
    reducedMotion: Boolean = false,
    reducedTransparency: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val tint = scheme.surfaceContainerHigh.copy(alpha = if (reducedTransparency) 1f else 0.75f)
    val appearance = remember(reducedTransparency) {
        val sized = GlassAppearance().sizedFor(56.dp)
        if (reducedTransparency) sized.copy(strength = 0f, aberration = 0f, blurRadius = 0.dp) else sized
    }
    val barWidth by animateDpAsState(
        targetValue = when (mode) {
            PrismDockMode.Tabs -> Slot * PrismTab.entries.size + Inset * 2
            PrismDockMode.Compact -> Slot + Inset * 2
            is PrismDockMode.Detail -> DetailWidth
        },
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.75f, stiffness = Spring.StiffnessMediumLow),
        label = "dockWidth",
    )

    Row(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(Inset),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(barWidth.coerceAtLeast(DockHeight))
                .height(DockHeight)
                .glass(cornerRadius = DockHeight / 2, tint = tint, appearance = appearance),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = mode,
                // Tabs and Compact share content, so the pill and icons move instead of crossfading.
                contentKey = { it is PrismDockMode.Detail },
                transitionSpec = {
                    if (reducedMotion) EnterTransition.None togetherWith ExitTransition.None
                    else fadeIn() togetherWith fadeOut()
                },
                label = "dockContent",
            ) { state ->
                if (state is PrismDockMode.Detail) {
                    DetailBar(state, onBack, onPin)
                } else {
                    TabBar(state == PrismDockMode.Compact, selected, onSelect, reducedMotion)
                }
            }
        }
        if (mode !is PrismDockMode.Detail) {
            Box(
                Modifier
                    .size(56.dp)
                    .glass(
                        cornerRadius = 28.dp,
                        tint = scheme.primaryContainer.copy(alpha = if (reducedTransparency) 1f else 0.75f),
                        appearance = appearance,
                    )
                    // Keeps the ripple inside the glass circle.
                    .clip(CircleShape)
                    .clickable(onClickLabel = trText("Search"), role = Role.Button, onClick = onSearch)
                    // After clickable, so it sees the long press first and cancels the tap.
                    .glassRadialMenuSource(radialState, "dockAction")
                    .semantics {
                        contentDescription = trText("Search")
                        customActions = actions.map { item ->
                            CustomAccessibilityAction(item.label) { item.onClick(); true }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = scheme.onPrimaryContainer)
            }
        }
    }
}

@Composable
private fun TabBar(compact: Boolean, selected: PrismTab, onSelect: (PrismTab) -> Unit, reducedMotion: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val index = if (compact) 0 else selected.ordinal
    // The pill's two edges run on different springs: the leading one is stiffer, so it stretches.
    // Rebuilt when the bar compacts, so the pill never slides in from outside it.
    val start = remember(compact) { Animatable(index.toFloat()) }
    val end = remember(compact) { Animatable(index + 1f) }
    LaunchedEffect(index, reducedMotion) {
        if (reducedMotion) {
            start.snapTo(index.toFloat())
            end.snapTo(index + 1f)
        }
    }
    val forward = index >= start.targetValue
    val lead = spring<Float>(dampingRatio = 0.7f, stiffness = 600f)
    val trail = spring<Float>(dampingRatio = 0.8f, stiffness = 200f)
    LaunchedEffect(index, compact) { if (!reducedMotion) start.animateTo(index.toFloat(), if (forward) trail else lead) }
    LaunchedEffect(index, compact) { if (!reducedMotion) end.animateTo(index + 1f, if (forward) lead else trail) }

    val slots = if (compact) 1 else PrismTab.entries.size
    Box(
        Modifier
            .requiredWidth(Slot * slots)
            .height(48.dp)
            .drawBehind {
                val slot = Slot.toPx()
                val width = ((end.value - start.value) * slot).coerceAtLeast(size.height)
                val x = if (rtl) size.width - end.value * slot else start.value * slot
                drawRoundRect(
                    color = scheme.primary,
                    topLeft = Offset(x, 0f),
                    size = Size(width, size.height),
                    cornerRadius = CornerRadius(size.height / 2),
                )
            },
    ) {
        PrismTab.entries.forEach { tab ->
            val isSelected = tab == selected
            if (compact && !isSelected) return@forEach
            Box(
                Modifier
                    .offset(x = Slot * (if (compact) 0 else tab.ordinal))
                    .size(Slot, 48.dp)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(tab) }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    tab.icon(),
                    contentDescription = tab.label,
                    tint = if (isSelected) scheme.onPrimary else scheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun DetailBar(state: PrismDockMode.Detail, onBack: () -> Unit, onPin: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.requiredWidth(DetailWidth).padding(horizontal = Inset), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp).clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = trText("Back"), tint = scheme.onSurface) }
        Text(
            state.title,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            style = MaterialTheme.typography.titleMedium,
            color = scheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (state.canPin) {
            Box(
                Modifier.size(48.dp).toggleable(value = state.pinned, role = Role.Switch, onValueChange = { onPin() }),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.PushPin,
                    contentDescription = trText("Pin"),
                    tint = if (state.pinned) scheme.primary else scheme.onSurfaceVariant,
                )
            }
        }
    }
}
