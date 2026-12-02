// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.volume

import android.media.AudioManager
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Pill width of the collapsed side bar. The slider fills the pill minus its padding. */
private val BarWidth = 72.dp
private val BarPadding = 8.dp
private val BarSliderHeight = 200.dp
private val HandleGap = 4.dp

/**
 * The collapsed side bar. Takes plain values and callbacks so the real overlay and the
 * preview card on the Volume & Power screen draw exactly the same thing.
 */
@Composable
fun M3EVolumeBar(
    mediaFraction: Float,
    ringerMode: Int,
    liveCaptionOn: Boolean,
    showLiveCaption: Boolean,
    cornerRadiusDp: Float,
    opacity: Float,
    hapticsEnabled: Boolean,
    onMediaChange: (Float) -> Unit,
    onMediaChangeFinished: () -> Unit,
    onInteractionStart: () -> Unit,
    onRingerClick: () -> Unit,
    onLiveCaptionClick: () -> Unit,
    onExpandClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val ringerIcon = when (ringerMode) {
        AudioManager.RINGER_MODE_SILENT -> Icons.Rounded.NotificationsOff
        AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration
        else -> Icons.Rounded.Notifications
    }

    Surface(
        shape = RoundedCornerShape(cornerRadiusDp.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = opacity),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        modifier = modifier.width(BarWidth),
    ) {
        Column(
            modifier = Modifier.padding(BarPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Big round ringer button
            Box(
                modifier = Modifier
                    .size(BarWidth - BarPadding * 2)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable {
                        if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onInteractionStart()
                        onRingerClick()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = ringerIcon,
                    contentDescription = "Ringer mode",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(26.dp),
                )
            }

            M3EVerticalSlider(
                fraction = mediaFraction,
                icon = if (mediaFraction <= 0f) Icons.Rounded.VolumeOff else Icons.Rounded.MusicNote,
                hapticsEnabled = hapticsEnabled,
                onChange = onMediaChange,
                onChangeFinished = onMediaChangeFinished,
                onInteractionStart = onInteractionStart,
                modifier = Modifier.fillMaxWidth().height(BarSliderHeight),
            )

            if (showLiveCaption) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (liveCaptionOn) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHighest,
                        )
                        .clickable {
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            onInteractionStart()
                            onLiveCaptionClick()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (liveCaptionOn) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff,
                        contentDescription = "Live Caption",
                        tint = if (liveCaptionOn) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable {
                        if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        onExpandClick()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = "Open volume panel",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/**
 * Tall slider: dark track, icon at the top, light fill from the bottom and a thin horizontal
 * handle line centered on the fill edge with a small gap above the fill.
 *
 * While the finger is down the slider shows the finger position and does not wait for the
 * audio system, so it never jumps between volume steps.
 */
@Composable
fun M3EVerticalSlider(
    fraction: Float,
    icon: ImageVector,
    hapticsEnabled: Boolean,
    onChange: (Float) -> Unit,
    onChangeFinished: () -> Unit,
    onInteractionStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnFinished by rememberUpdatedState(onChangeFinished)
    val currentOnStart by rememberUpdatedState(onInteractionStart)

    var heightPx by remember { mutableFloatStateOf(1f) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var lastTick by remember { mutableFloatStateOf(-1f) }
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "m3e_vertical_fraction",
    )
    val shown = dragFraction ?: animated

    fun fractionAt(y: Float): Float = (1f - y / heightPx).coerceIn(0f, 1f)
    fun tick(f: Float) {
        val step = (f * 20f).toInt().toFloat()
        if (hapticsEnabled && step != lastTick) {
            lastTick = step
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .pointerInput(Unit) {
                heightPx = size.height.toFloat().coerceAtLeast(1f)
                detectTapGestures { offset ->
                    currentOnStart()
                    val f = fractionAt(offset.y)
                    tick(f)
                    currentOnChange(f)
                    currentOnFinished()
                }
            }
            .pointerInput(Unit) {
                heightPx = size.height.toFloat().coerceAtLeast(1f)
                detectDragGestures(
                    onDragStart = { offset ->
                        currentOnStart()
                        dragFraction = fractionAt(offset.y)
                    },
                    onDragEnd = {
                        dragFraction = null
                        currentOnFinished()
                    },
                    onDragCancel = {
                        dragFraction = null
                        currentOnFinished()
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val f = fractionAt(change.position.y)
                        dragFraction = f
                        tick(f)
                        currentOnChange(f)
                    },
                )
            },
    ) {
        val trackHeight = maxHeight
        val handleHeight = 4.dp
        val half = handleHeight / 2
        // Handle centre sits on the fill edge, but never leaves the track.
        val edge = (trackHeight * shown).coerceIn(half, trackHeight - half)
        val fillHeight = (edge - half - HandleGap).coerceAtLeast(0.dp)
        val iconOnFill = shown > 0.9f

        if (fillHeight > 0.dp) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(fillHeight)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = -(edge - half))
                .padding(horizontal = 10.dp)
                .fillMaxWidth()
                .height(handleHeight)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (iconOnFill) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 14.dp)
                .size(22.dp),
        )
    }
}

/**
 * One row of the bottom sheet: label above, dark track with a fixed round icon slot at the
 * right end (never covered by the fill), fill growing to its left with a small gap, and a
 * thin vertical handle bar at the fill edge that is a little taller than the track.
 */
@Composable
fun M3EStreamRow(
    label: String,
    icon: ImageVector,
    fraction: Float,
    hapticsEnabled: Boolean,
    onChange: (Float) -> Unit,
    onChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onInteractionStart: () -> Unit = {},
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnFinished by rememberUpdatedState(onChangeFinished)
    val currentOnStart by rememberUpdatedState(onInteractionStart)

    val trackHeight = 44.dp
    val handleHeight = 52.dp
    val iconSlot = 44.dp
    val handleWidth = 4.dp

    var widthPx by remember { mutableFloatStateOf(1f) }
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var lastTick by remember { mutableFloatStateOf(-1f) }
    val animated by animateFloatAsState(
        targetValue = if (enabled) fraction.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "m3e_row_fraction",
    )
    val shown = dragFraction ?: animated
    val slotPx = with(density) { iconSlot.toPx() }

    fun fractionAt(x: Float): Float = (x / (widthPx - slotPx).coerceAtLeast(1f)).coerceIn(0f, 1f)
    fun tick(f: Float) {
        val step = (f * 20f).toInt().toFloat()
        if (hapticsEnabled && step != lastTick) {
            lastTick = step
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(handleHeight)
                .pointerInput(enabled) {
                    widthPx = size.width.toFloat().coerceAtLeast(1f)
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        currentOnStart()
                        val f = fractionAt(offset.x)
                        tick(f)
                        currentOnChange(f)
                        currentOnFinished()
                    }
                }
                .pointerInput(enabled) {
                    widthPx = size.width.toFloat().coerceAtLeast(1f)
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            currentOnStart()
                            dragFraction = fractionAt(offset.x)
                        },
                        onDragEnd = {
                            dragFraction = null
                            currentOnFinished()
                        },
                        onDragCancel = {
                            dragFraction = null
                            currentOnFinished()
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val f = fractionAt(change.position.x)
                            dragFraction = f
                            tick(f)
                            currentOnChange(f)
                        },
                    )
                },
        ) {
            val usable: Dp = (maxWidth - iconSlot).coerceAtLeast(1.dp)
            val halfHandle = handleWidth / 2
            val edge = (usable * shown).coerceIn(halfHandle, usable - halfHandle)
            val fillWidth = (edge - halfHandle - HandleGap).coerceAtLeast(0.dp)

            // Dark track
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(RoundedCornerShape(trackHeight / 2))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            )
            // Fill, left of the handle
            if (fillWidth > 0.dp) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(fillWidth.coerceAtLeast(trackHeight / 2))
                        .height(trackHeight)
                        .clip(RoundedCornerShape(trackHeight / 2))
                        .background(
                            if (enabled) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                )
            }
            // Handle bar
            if (enabled) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .offset(x = edge - halfHandle)
                        .width(handleWidth)
                        .height(handleHeight)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
            // Fixed icon slot, drawn last and never covered
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(iconSlot),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

/**
 * Real blur behind the window (Android 12+ when the system allows it). The caller keeps a soft
 * dim in Compose, so when blur is not available only the dim remains.
 */
fun WindowManager.LayoutParams.applyBlurBehind(windowManager: WindowManager?, radiusPx: Int) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val allowed = runCatching { windowManager?.isCrossWindowBlurEnabled == true }.getOrDefault(false)
    if (!allowed) return
    flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
    blurBehindRadius = radiusPx
}
