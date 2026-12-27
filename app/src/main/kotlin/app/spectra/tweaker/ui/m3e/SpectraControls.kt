// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.ui.m3e

import androidx.compose.ui.semantics.selected
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Close
import app.spectra.tweaker.ui.kit.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import app.spectra.tweaker.ui.kit.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import app.spectra.tweaker.ui.kit.OutlinedButton
import androidx.compose.material3.SliderColors
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import app.spectra.tweaker.ui.m3e.sliders.FancySlider
import app.spectra.tweaker.ui.m3e.sliders.fancyThumbShape
import androidx.compose.material3.ButtonShapes
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.ToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import app.spectra.tweaker.utils.Sfx
import app.spectra.tweaker.utils.SpectraSounds
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.spectra.tweaker.ui.glass.LocalUiStyle
import app.spectra.tweaker.ui.glass.UiStyle
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

// Material 3 Expressive Switch modeled after Petal's PetalSwitch & IconSwitch.
@Composable
fun PetalSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbIcon: ImageVector? = SpectraIcons.Check,
    enabled: Boolean = true,
    colors: SwitchColors? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = PetalSpring.quick(),
        label = "switchScale",
    )

    val switchColors = colors ?: SwitchDefaults.colors(
        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
        checkedTrackColor = MaterialTheme.colorScheme.primary,
        checkedIconColor = MaterialTheme.colorScheme.primary,
        uncheckedThumbColor = MaterialTheme.colorScheme.outline,
        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
        uncheckedBorderColor = MaterialTheme.colorScheme.outline,
        uncheckedIconColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )

    val thumbContent: (@Composable () -> Unit)? = thumbIcon?.let { icon ->
        {
            AnimatedContent(checked to icon, label = "switchThumbIcon") { (isOn, ic) ->
                Icon(
                    imageVector = if (isOn) ic else SpectraIcons.Close,
                    contentDescription = null,
                    modifier = Modifier.size(SwitchDefaults.IconSize),
                )
            }
        }
    }

    if (LocalUiStyle.current == UiStyle.MIUIX) {
        top.yukonga.miuix.kmp.basic.Switch(
            checked = checked,
            onCheckedChange = onCheckedChange?.let { cb ->
                { next ->
                    cb(next)
                    SpectraHapticEngine.selectionChanged(context, sound = null)
                    SpectraSounds.play(if (next) Sfx.TOGGLE_ON else Sfx.TOGGLE_OFF)
                    focus.clearFocus()
                }
            },
            modifier = modifier,
            enabled = enabled,
        )
        return
    }

    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange?.let { cb ->
                { next ->
                    cb(next)
                    SpectraHapticEngine.selectionChanged(context, sound = null)
                    SpectraSounds.play(if (next) Sfx.TOGGLE_ON else Sfx.TOGGLE_OFF)
                    focus.clearFocus()
                }
            },
            modifier = modifier.scale(scale),
            thumbContent = thumbContent,
            enabled = enabled,
            colors = switchColors,
            interactionSource = interactionSource,
        )
    }
}

@Composable
fun IconSwitch(
    checked: Boolean,
    icon: ImageVector = SpectraIcons.Check,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    PetalSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        thumbIcon = icon,
        enabled = enabled,
    )
}

/**
 * Material 3 Expressive FancySlider modeled after Petal's PetalSlider
 * (38dp rounded pill FancyTrack, tick dots, rotating 26dp MaterialStarShape thumb,
 * spring easing when updated programmatically, stepped tick haptics).
 */
@Composable
fun PetalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    steps: Int = 0,
    colors: SliderColors? = null,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    drawContainer: Boolean = false,
) {
    val haptics = LocalHapticFeedback.current
    val dragging by interactionSource.collectIsDraggedAsState()
    val pressing by interactionSource.collectIsPressedAsState()
    val eased by animateFloatAsState(value, PetalSpring.quick(), label = "sliderValue")
    val shown = if (dragging || pressing) value else eased

    var lastStep by remember { mutableIntStateOf(-1) }
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-4f)
    val currentStep = if (steps > 0) (((value - valueRange.start) / span) * (steps + 1)).roundToInt() else -1
    LaunchedEffect(currentStep) {
        if (steps > 0 && lastStep != -1 && lastStep != currentStep && (dragging || pressing)) {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        lastStep = currentStep
    }

    // Soft tick while dragging: every step on stepped sliders, every 1/24th of the track on continuous ones.
    val tickBucket = if (steps > 0) currentStep else (((value - valueRange.start) / span) * 24f).toInt()
    var lastTickBucket by remember { mutableIntStateOf(tickBucket) }
    LaunchedEffect(tickBucket) {
        if (tickBucket != lastTickBucket && (dragging || pressing)) SpectraSounds.play(Sfx.SLIDER_TICK)
        lastTickBucket = tickBucket
    }

    if (LocalUiStyle.current == UiStyle.MIUIX) {
        top.yukonga.miuix.kmp.basic.Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            modifier = modifier,
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            onValueChangeFinished = onValueChangeFinished,
        )
    } else if (LocalLegacySliderUi.current) {
        val scheme = MaterialTheme.colorScheme
        val sliderColors = colors ?: SliderDefaults.colors(
            thumbColor = scheme.onPrimaryContainer,
            activeTrackColor = scheme.primaryContainer,
            inactiveTrackColor = scheme.secondaryContainer.copy(alpha = 0.55f),
            activeTickColor = scheme.inverseSurface,
            inactiveTickColor = scheme.surface,
            disabledThumbColor = SwitchDefaults.colors().disabledCheckedThumbColor,
            disabledActiveTrackColor = scheme.primaryContainer.copy(alpha = 0.38f),
            disabledInactiveTrackColor = SwitchDefaults.colors().disabledCheckedTrackColor,
        )

        FancySlider(
            value = shown.coerceIn(valueRange.start, valueRange.endInclusive),
            enabled = enabled,
            colors = sliderColors,
            interactionSource = interactionSource,
            thumbShape = fancyThumbShape(),
            modifier = modifier,
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            steps = steps,
            drawContainer = drawContainer,
        )
    } else {
        PetalPillSlider(
            value = shown.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            modifier = modifier,
            valueRange = valueRange,
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
            steps = steps,
        )
    }
}

@Composable
private fun PetalPillSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    steps: Int = 0,
) {
    val scheme = MaterialTheme.colorScheme
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(1e-4f)
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    var active by remember { mutableStateOf(false) }
    val handleWidth by animateDpAsState(
        if (active) 3.dp else 4.dp,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "petalPillSliderHandle",
    )
    val fillPath = remember { androidx.compose.ui.graphics.Path() }
    val trackPath = remember { androidx.compose.ui.graphics.Path() }
    val fillColor = if (enabled) scheme.primary else scheme.primary.copy(alpha = 0.38f)
    val trackColor = if (enabled) scheme.secondaryContainer else scheme.secondaryContainer.copy(alpha = 0.38f)

    fun emitFraction(rawFraction: Float) {
        if (!enabled) return
        val clamped = rawFraction.coerceIn(0f, 1f)
        val snapped = if (steps > 0) {
            val stepCount = steps + 1
            (clamped * stepCount).roundToInt().toFloat() / stepCount
        } else {
            clamped
        }
        onValueChange(valueRange.start + snapped * span)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .drawBehind {
                val h = size.height
                val trackH = 40.dp.toPx()
                val trackTop = (h - trackH) / 2f
                val gap = 6.dp.toPx()
                val handleW = handleWidth.toPx()
                val outerRadius = androidx.compose.ui.geometry.CornerRadius(trackH / 2f)
                val innerRadius = androidx.compose.ui.geometry.CornerRadius(12.dp.toPx())
                val travel = (size.width - handleW - gap * 2f).coerceAtLeast(0f)
                val handleX = (travel * fraction + gap).coerceIn(gap, (size.width - handleW - gap).coerceAtLeast(gap))

                val fillW = (handleX - gap).coerceAtLeast(0f)
                if (fillW > 0f) {
                    fillPath.rewind()
                    fillPath.addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            rect = androidx.compose.ui.geometry.Rect(0f, trackTop, fillW, trackTop + trackH),
                            topLeft = outerRadius,
                            bottomLeft = outerRadius,
                            topRight = innerRadius,
                            bottomRight = innerRadius,
                        ),
                    )
                    drawPath(fillPath, fillColor)
                }

                val trackStart = handleX + handleW + gap
                if (trackStart < size.width) {
                    trackPath.rewind()
                    trackPath.addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            rect = androidx.compose.ui.geometry.Rect(trackStart, trackTop, size.width, trackTop + trackH),
                            topLeft = innerRadius,
                            bottomLeft = innerRadius,
                            topRight = outerRadius,
                            bottomRight = outerRadius,
                        ),
                    )
                    drawPath(trackPath, trackColor)
                }

                drawRoundRect(
                    color = fillColor,
                    topLeft = androidx.compose.ui.geometry.Offset(handleX, 0f),
                    size = androidx.compose.ui.geometry.Size(handleW, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(handleW / 2f),
                )
            }
            .pointerInput(enabled, valueRange, steps) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    emitFraction(offset.x / w)
                    onValueChangeFinished?.invoke()
                }
            }
            .pointerInput(enabled, valueRange, steps) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        active = true
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        emitFraction(offset.x / w)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        emitFraction(change.position.x / w)
                    },
                    onDragEnd = {
                        active = false
                        onValueChangeFinished?.invoke()
                    },
                    onDragCancel = {
                        active = false
                        onValueChangeFinished?.invoke()
                    },
                )
            },
    )
}

@Composable
fun PetalSliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(title, style = PetalText.rowTitle)
                if (!subtitle.isNullOrBlank()) {
                    Text(subtitle, style = PetalText.rowSubtitle)
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = valueLabel,
                    style = PetalText.value,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        PetalSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
        )
    }
}

data class ExpressiveSegmentItem(
    val id: String,
    val label: String,
    val icon: ImageVector? = null,
)

private fun expressiveButtonShape(index: Int, count: Int): Shape = when {
    count <= 1 -> RoundedCornerShape(50.dp)
    index == 0 -> RoundedCornerShape(topStart = 50.dp, bottomStart = 50.dp, topEnd = 6.dp, bottomEnd = 6.dp)
    index == count - 1 -> RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp, topEnd = 50.dp, bottomEnd = 50.dp)
    else -> RoundedCornerShape(6.dp)
}

// Connected segmented button group modeled after Petal's ExpressiveButtonGroup.
@Composable
fun ExpressiveButtonGroup(
    items: List<ExpressiveSegmentItem>,
    selectedId: String,
    onItemSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
) {
    if (items.isEmpty()) return
    val resolvedMinHeight = height.coerceAtLeast(48.dp)
    val context = LocalContext.current
    val hasSelection = items.any { it.id == selectedId }

    if (app.spectra.tweaker.ui.kit.isMiuix() && hasSelection && items.size >= 3) {
        SpectraDropdownSelector(
            options = items.map { SpectraDropdownOption(it.id, it.label, it.icon) },
            selectedId = selectedId,
            onSelect = { id ->
                SpectraHapticEngine.selectionChanged(context)
                onItemSelected(id)
            },
            modifier = modifier,
        )
        return
    }

    if (app.spectra.tweaker.ui.kit.isMiuix() && hasSelection && items.none { it.icon != null }) {
        top.yukonga.miuix.kmp.basic.TabRowWithContour(
            tabs = items.map { it.label },
            selectedTabIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0),
            onTabSelected = { index ->
                SpectraHapticEngine.selectionChanged(context)
                onItemSelected(items[index].id)
            },
            modifier = modifier.fillMaxWidth(),
            height = resolvedMinHeight,
        )
        return
    }

    // Icons, or no current selection (action buttons): official Miuix buttons, which can show both.
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        MiuixButtonRow(
            labels = items.map { it.label },
            icons = items.map { it.icon },
            isSelected = { items[it].id == selectedId },
            onClick = { index ->
                if (items[index].id != selectedId) SpectraHapticEngine.selectionChanged(context)
                onItemSelected(items[index].id)
            },
            modifier = modifier,
            height = resolvedMinHeight,
        )
        return
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val count = items.size
        items.forEachIndexed { index, item ->
            val isSelected = item.id == selectedId
            val baseShape = expressiveButtonShape(index, count)
            val pillCorner by animateDpAsState(
                targetValue = if (isSelected && count > 1) 50.dp else 6.dp,
                animationSpec = PetalSpring.quick(),
                label = "ExpressiveSegmentPill",
            )
            val shape: Shape = if (isSelected && count > 1) RoundedCornerShape(pillCorner) else baseShape
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()
            val isActive = isSelected || isPressed
            val animatedWeight by animateFloatAsState(
                targetValue = if (!hasSelection && !isPressed) 1f else if (isActive) 1.15f else 0.88f,
                animationSpec = PetalSpring.bouncy(),
                label = "ExpressiveSegmentWeight",
            )

            val containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceContainerHigh
            val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurface

            ToggleButton(
                checked = isSelected,
                onCheckedChange = {
                    if (!isSelected) SpectraHapticEngine.selectionChanged(context)
                    onItemSelected(item.id)
                },
                modifier = Modifier
                    .then(
                        // Selected segment wraps its content so the full label always shows;
                        // the remaining segments share the leftover width.
                        if (isSelected && count > 1) Modifier.animateContentSize(PetalSpring.quick())
                        else Modifier.weight(animatedWeight)
                    )
                    .defaultMinSize(minHeight = resolvedMinHeight)
                    .semantics { role = Role.RadioButton },
                shapes = ToggleButtonShapes(
                    shape = shape,
                    pressedShape = RoundedCornerShape(14.dp),
                    checkedShape = RoundedCornerShape(pillCorner),
                ),
                colors = ToggleButtonDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    checkedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    checkedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
                contentPadding = PaddingValues(horizontal = if (count >= 3) 6.dp else 10.dp, vertical = 8.dp),
                interactionSource = interactionSource,
            ) {
                val compact = count >= 3
                if (isSelected && item.icon == null) {
                    Icon(
                        imageVector = SpectraIcons.Check,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(if (compact) 16.dp else 18.dp),
                    )
                    Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
                }
                if (item.icon != null) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(if (compact) 16.dp else 18.dp),
                    )
                    Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
                }
                Text(
                    text = item.label,
                    style = (if (compact) PetalText.tabLabel else PetalText.chip).copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    maxLines = 1,
                    softWrap = false,
                    overflow = if (isSelected && count > 1) TextOverflow.Clip else TextOverflow.Ellipsis,
                    color = contentColor,
                )
            }
        }
    }
}

/** Equal-width official Miuix buttons; icons sit above the label when three or more share the row. */
@Composable
private fun MiuixButtonRow(
    labels: List<String>,
    icons: List<ImageVector?>,
    isSelected: (Int) -> Boolean,
    onClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            val selected = isSelected(index)
            val icon = icons[index]
            top.yukonga.miuix.kmp.basic.Button(
                onClick = { onClick(index) },
                modifier = Modifier.weight(1f).semantics { this.selected = selected },
                minWidth = 0.dp,
                minHeight = height,
                colors = if (selected) {
                    top.yukonga.miuix.kmp.basic.ButtonDefaults.buttonColorsPrimary()
                } else {
                    top.yukonga.miuix.kmp.basic.ButtonDefaults.buttonColors()
                },
                insideMargin = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
            ) {
                val tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                val text: @Composable () -> Unit = {
                    Text(label, style = PetalText.chip, color = tint, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (icon != null && labels.size >= 3) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(icon, null, Modifier.size(18.dp), tint = tint)
                        text()
                    }
                } else {
                    if (icon != null) {
                        Icon(icon, null, Modifier.size(18.dp), tint = tint)
                        Spacer(Modifier.width(6.dp))
                    }
                    text()
                }
            }
        }
    }
}

data class PetalConnectedButtonItem(
    val label: String,
    val icon: ImageVector? = null,
    val selected: Boolean = false,
)

@Composable
fun PetalConnectedButtonGroup(
    items: List<PetalConnectedButtonItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    miuixTabs: Boolean = false,
) {
    val context = LocalContext.current
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        val isSelected = { index: Int -> items[index].selected || (selectedIndex >= 0 && index == selectedIndex) }
        val pick = { index: Int ->
            if (!isSelected(index)) SpectraHapticEngine.selectionChanged(context)
            onSelect(index)
        }
        val singleChoice = items.indices.count(isSelected) == 1 && items.none { it.icon != null }
        val current = items.indices.firstOrNull(isSelected) ?: 0
        if (singleChoice && items.size >= 3 && !miuixTabs) {
            SpectraDropdownSelector(
                options = items.mapIndexed { i, item -> SpectraDropdownOption(i.toString(), item.label, null) },
                selectedId = current.toString(),
                onSelect = { pick(it.toInt()) },
                modifier = modifier,
            )
        } else if (singleChoice) {
            top.yukonga.miuix.kmp.basic.TabRowWithContour(
                tabs = items.map { it.label },
                selectedTabIndex = current,
                onTabSelected = pick,
                modifier = modifier.fillMaxWidth(),
                height = 48.dp,
            )
        } else {
            MiuixButtonRow(items.map { it.label }, items.map { it.icon }, isSelected, pick, modifier)
        }
        return
    }
    var pressedIndex by remember { mutableStateOf<Int?>(null) }
    var clickedIndex by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(clickedIndex) {
        if (clickedIndex != null) {
            delay(240L)
            clickedIndex = null
        }
    }
    val currentActiveIndex = pressedIndex ?: clickedIndex

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val selected = item.selected || (selectedIndex >= 0 && index == selectedIndex)
            val shape = expressiveButtonShape(index, items.size)
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()

            LaunchedEffect(isPressed) {
                if (isPressed) pressedIndex = index else if (pressedIndex == index) pressedIndex = null
            }

            val animatedWeight by animateFloatAsState(
                targetValue = when (currentActiveIndex) {
                    null -> 1f
                    index -> 1.15f
                    else -> 0.88f
                },
                animationSpec = PetalSpring.quick(),
                label = "connectedButtonWeight",
            )

            Surface(
                onClick = {
                    clickedIndex = index
                    if (!selected) SpectraHapticEngine.selectionChanged(context)
                    onSelect(index)
                },
                modifier = Modifier
                    .then(
                        if (selected && items.size > 1) Modifier.animateContentSize(PetalSpring.quick())
                        else Modifier.weight(animatedWeight)
                    )
                    .defaultMinSize(minHeight = 48.dp),
                shape = shape,
                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                border = null,
                interactionSource = interactionSource,
            ) {
                val compact = items.size >= 3
                Row(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(horizontal = if (compact) 4.dp else 8.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item.icon?.let {
                        Icon(it, null, Modifier.size(if (compact) 16.dp else 18.dp))
                        Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
                    }
                    Text(
                        text = item.label,
                        style = (if (compact) PetalText.tabLabel else PetalText.chip).copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = if (selected && items.size > 1) TextOverflow.Clip else TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

// Official M3E button shape morph: pill at rest, squarer while pressed (animated by the button itself
// with the theme's fast spatial spec).
@Composable
fun petalButtonShapes(): ButtonShapes = ButtonDefaults.shapes(
    shape = ExpressiveButtonShape,
    pressedShape = RoundedCornerShape(14.dp),
)

// Wavy progress (official M3E). Pass progress for determinate, omit for indeterminate.
@Composable
fun PetalLinearProgress(
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
    color: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
) {
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        if (progress != null) {
            app.spectra.tweaker.ui.kit.LinearProgressIndicator(progress = progress, modifier = modifier, color = color)
        } else {
            app.spectra.tweaker.ui.kit.LinearProgressIndicator(modifier = modifier, color = color)
        }
    } else if (progress != null) {
        LinearWavyProgressIndicator(progress = progress, modifier = modifier, color = color, trackColor = trackColor)
    } else {
        LinearWavyProgressIndicator(modifier = modifier, color = color, trackColor = trackColor)
    }
}

@Composable
fun PetalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = PetalSpring.quick(),
        label = "petalButtonScale",
    )
    Button(
        onClick = onClick,
        modifier = modifier
            .scale(scale)
            .defaultMinSize(minHeight = 44.dp),
        enabled = enabled,
        shapes = petalButtonShapes(),
        colors = colors,
        contentPadding = contentPadding,
        interactionSource = source,
        content = content,
    )
}

@Composable
fun PetalTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.filledTonalButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = PetalSpring.quick(),
        label = "petalTonalButtonScale",
    )
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier
            .scale(scale)
            .defaultMinSize(minHeight = 44.dp),
        enabled = enabled,
        shapes = petalButtonShapes(),
        colors = colors,
        contentPadding = contentPadding,
        interactionSource = source,
        content = content,
    )
}

@Composable
fun PetalOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    border: BorderStroke? = ButtonDefaults.outlinedButtonBorder(enabled),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = PetalSpring.quick(),
        label = "petalOutlinedButtonScale",
    )
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .scale(scale)
            .defaultMinSize(minHeight = 44.dp),
        enabled = enabled,
        shapes = petalButtonShapes(),
        colors = colors,
        border = border,
        contentPadding = contentPadding,
        interactionSource = source,
        content = content,
    )
}

// Material 3 Expressive SplitButton: connected primary action + trailing menu/sheet trigger.
@Composable
fun PetalSplitButton(
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    if (app.spectra.tweaker.ui.kit.isMiuix()) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val colors = top.yukonga.miuix.kmp.basic.ButtonDefaults.buttonColorsPrimary()
            val tint = if (enabled) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            top.yukonga.miuix.kmp.basic.Button(
                onClick = onPrimaryClick,
                enabled = enabled,
                colors = colors,
                minHeight = 48.dp,
                modifier = Modifier.weight(1f),
            ) {
                Icon(primaryIcon, null, Modifier.size(18.dp), tint = tint)
                Spacer(Modifier.width(8.dp))
                Text(primaryLabel, style = PetalText.button, color = tint)
            }
            top.yukonga.miuix.kmp.basic.Button(
                onClick = onSecondaryClick,
                enabled = enabled,
                colors = colors,
                minHeight = 48.dp,
                insideMargin = PaddingValues(horizontal = 14.dp),
            ) {
                Icon(SpectraIcons.KeyboardArrowDown, contentDescription = "More actions", modifier = Modifier.size(20.dp), tint = tint)
            }
        }
        return
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onPrimaryClick,
            enabled = enabled,
            shape = expressiveButtonShape(0, 2),
            modifier = Modifier.weight(1f).defaultMinSize(minHeight = 48.dp),
        ) {
            Icon(primaryIcon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(primaryLabel, style = PetalText.button)
        }
        Button(
            onClick = onSecondaryClick,
            enabled = enabled,
            shape = expressiveButtonShape(1, 2),
            contentPadding = PaddingValues(horizontal = 14.dp),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Icon(SpectraIcons.KeyboardArrowDown, contentDescription = "More actions", modifier = Modifier.size(20.dp))
        }
    }
}

// Material 3 Expressive Floating Toolbar pill container.
@Composable
fun PetalFloatingToolbar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}
