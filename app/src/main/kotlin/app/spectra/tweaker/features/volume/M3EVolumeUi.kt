// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.volume
import app.spectra.tweaker.i18n.trText
import androidx.compose.foundation.basicMarquee
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import app.spectra.tweaker.utils.Sfx
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import app.spectra.tweaker.ui.m3e.TrText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.lsposed.hiddenapibypass.HiddenApiBypass

/** Pill width of the collapsed side bar (Pixel volume_dialog_width = 60dp). */
internal val BarWidth = 60.dp
private val BarPadding = 6.dp
private val BarSliderHeight = 254.dp
private val HandleGap = 6.dp

/** True while real system blur is drawn behind the panel, so its surfaces turn frosted. */
val LocalVolumeBlur = staticCompositionLocalOf { false }

/** Panel background: see-through over blur, solid when the system cannot blur. */
@Composable
fun volumePanelColor(): Color =
    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (LocalVolumeBlur.current) 0.72f else 1f)

@Composable
private fun volumeTrackColor(): Color =
    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (LocalVolumeBlur.current) 0.52f else 1f)
internal val ClassicBarWidth = 56.dp
private val ClassicSliderHeight = 192.dp

/** Look of the volume panel, stored in [app.spectra.tweaker.data.AppPreferences.VOLUME_STYLE]. */
const val VOLUME_STYLE_ANDROID_17 = "android17"
const val VOLUME_STYLE_ANDROID_15 = "android15"

/**
 * The collapsed side bar. Takes plain values and callbacks so the real overlay and the
 * preview card on the Volume & Power screen draw exactly the same thing.
 */
@Composable
fun M3EVolumeBar(
    mediaFraction: Float,
    ringerMode: Int,
    hapticsEnabled: Boolean,
    onMediaChange: (Float) -> Unit,
    onMediaChangeFinished: () -> Unit,
    onInteractionStart: () -> Unit,
    onRingerClick: () -> Unit,
    onExpandClick: () -> Unit,
    activeStreamIcon: ImageVector = SpectraIcons.MusicNote,
    modifier: Modifier = Modifier,
    style: String = VOLUME_STYLE_ANDROID_17,
    captionOn: Boolean = false,
    onCaptionClick: () -> Unit = {},
    onRingerModeSelect: ((Int) -> Unit)? = null,
    steps: Int = 20,
) {
    val view = LocalView.current
    val classic = style == VOLUME_STYLE_ANDROID_15
    var ringerDrawerOpen by remember { mutableStateOf(false) }
    // The slider shrinks on short screens so the pill never runs off the top or bottom.
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    val sliderHeight = (screenHeight * 0.9f - 190.dp)
        .coerceIn(150.dp, if (classic) ClassicSliderHeight else BarSliderHeight)
    val barWidth = if (classic) ClassicBarWidth else BarWidth
    val ringerIcon = when (ringerMode) {
        AudioManager.RINGER_MODE_SILENT -> SpectraIcons.NotificationsOff
        AudioManager.RINGER_MODE_VIBRATE -> SpectraIcons.Vibration
        else -> SpectraIcons.Notifications
    }
    val ringerLabel = when (ringerMode) {
        AudioManager.RINGER_MODE_SILENT -> "Ringer silent"
        AudioManager.RINGER_MODE_VIBRATE -> "Ringer vibrate"
        else -> "Ringer normal"
    }

    Column(
        modifier = modifier.width(barWidth),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(barWidth / 2),
            color = volumePanelColor(),
            tonalElevation = if (LocalVolumeBlur.current) 0.dp else 6.dp,
            // The overlay window is exactly as big as the pill, so a shadow would be cut into a hard
            // rectangle. A hairline edge keeps the pill readable over any wallpaper instead.
            shadowElevation = 0.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(BarPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Pixel 48dp (A17) / 42dp (A15) ringer button with squircle corner morph on mode/press.
                val ringerInteraction = remember { MutableInteractionSource() }
                val ringerPressed by ringerInteraction.collectIsPressedAsState()
                val ringerScale by animateFloatAsState(
                    targetValue = if (ringerPressed) 0.92f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "m3e_ringer_scale",
                )
                val ringerCorner by animateDpAsState(
                    targetValue = if (classic) 21.dp else if (ringerPressed || ringerMode != AudioManager.RINGER_MODE_NORMAL) 16.dp else 24.dp,
                    animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
                    label = "m3e_ringer_corner",
                )
                val ringerSize = if (classic) 42.dp else barWidth - BarPadding * 2
                Box(
                    modifier = Modifier
                        .size(ringerSize)
                        .graphicsLayer { scaleX = ringerScale; scaleY = ringerScale }
                        .clip(RoundedCornerShape(ringerCorner))
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(interactionSource = ringerInteraction, indication = null) {
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            SpectraSounds.play(Sfx.CLICK)
                            onInteractionStart()
                            if (onRingerModeSelect != null) {
                                ringerDrawerOpen = !ringerDrawerOpen
                            } else {
                                onRingerClick()
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ringerIcon,
                        contentDescription = ringerLabel,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }

                if (onRingerModeSelect != null) {
                    AnimatedVisibility(
                        visible = ringerDrawerOpen,
                        enter = expandVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(140)),
                        exit = shrinkVertically(spring(stiffness = Spring.StiffnessMedium)) + fadeOut(tween(100)),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val modes = listOf(
                                Triple(AudioManager.RINGER_MODE_NORMAL, SpectraIcons.Notifications, "Normal"),
                                Triple(AudioManager.RINGER_MODE_VIBRATE, SpectraIcons.Vibration, "Vibrate"),
                                Triple(AudioManager.RINGER_MODE_SILENT, SpectraIcons.NotificationsOff, "Silent"),
                            )
                            modes.forEach { (mode, icon, desc) ->
                                val selected = mode == ringerMode
                                val modeCorner by animateDpAsState(
                                    targetValue = if (selected) 20.dp else 12.dp,
                                    animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
                                    label = "m3e_drawer_corner",
                                )
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(modeCorner))
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.secondaryContainer,
                                        )
                                        .clickable {
                                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                            SpectraSounds.play(Sfx.CLICK)
                                            ringerDrawerOpen = false
                                            onRingerModeSelect(mode)
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = desc,
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                M3EVerticalSlider(
                    fraction = mediaFraction,
                    icon = if (mediaFraction <= 0f) SpectraIcons.AutoMirrored.VolumeOff else activeStreamIcon,
                    hapticsEnabled = hapticsEnabled,
                    onChange = onMediaChange,
                    onChangeFinished = onMediaChangeFinished,
                    onInteractionStart = onInteractionStart,
                    style = style,
                    steps = steps,
                    modifier = Modifier.fillMaxWidth().height(sliderHeight),
                )

                if (!classic) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                SpectraSounds.play(Sfx.CLICK)
                                onCaptionClick()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (captionOn) SpectraIcons.ClosedCaption else SpectraIcons.ClosedCaptionOff,
                            contentDescription = trText(if (captionOn) "Stop Live Caption" else "Start Live Caption"),
                            tint = if (captionOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(if (classic) 42.dp else 44.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            SpectraSounds.play(Sfx.CLICK)
                            onExpandClick()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (classic) SpectraIcons.MoreHoriz else SpectraIcons.Tune,
                        contentDescription = trText("Open volume panel"),
                        tint = if (classic) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(if (classic) 24.dp else 20.dp),
                    )
                }
            }
        }

        // Android 15 Pixel volume_dialog.xml: odi_captions sits as its own 56dp floating circle below the main pill.
        if (classic) {
            Surface(
                shape = CircleShape,
                color = if (captionOn) MaterialTheme.colorScheme.primaryContainer else volumePanelColor(),
                tonalElevation = if (LocalVolumeBlur.current) 0.dp else 6.dp,
                shadowElevation = 0.dp,
                modifier = Modifier.size(56.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable {
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            SpectraSounds.play(Sfx.CLICK)
                            onCaptionClick()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (captionOn) SpectraIcons.ClosedCaption else SpectraIcons.ClosedCaptionOff,
                        contentDescription = trText(if (captionOn) "Stop Live Caption" else "Start Live Caption"),
                        tint = if (captionOn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
}

/**
 * Tall slider. Android 17: split track with a gap on both sides of a thin handle line.
 * Android 15: one thick pill with a solid fill. The icon sits at the bottom in both.
 *
 * The value follows the finger from the first touch. While the finger is down the slider shows
 * the finger position and does not wait for the audio system, so it never jumps between steps.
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
    style: String = VOLUME_STYLE_ANDROID_17,
    steps: Int = 20,
) {
    val view = LocalView.current
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnFinished by rememberUpdatedState(onChangeFinished)
    val currentOnStart by rememberUpdatedState(onInteractionStart)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentSteps by rememberUpdatedState(steps)

    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var pressed by remember { mutableStateOf(false) }
    var lastTick by remember { mutableFloatStateOf(-1f) }
    // No spring while the finger is down, so letting go never snaps back to a lagging value.
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (pressed) snap() else spring(stiffness = Spring.StiffnessMediumLow),
        label = "m3e_vertical_fraction",
    )
    val shown = (dragFraction ?: animated).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                fun update(y: Float) {
                    val f = (1f - y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    val step = (f * currentSteps).roundToInt().toFloat()
                    if (currentHaptics && step != lastTick) {
                        lastTick = step
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        SpectraSounds.play(Sfx.SLIDER_TICK)
                    }
                    dragFraction = f
                    currentOnChange(f)
                }
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()
                currentOnStart()
                pressed = true
                try {
                    update(down.position.y)
                    drag(down.id) { change ->
                        change.consume()
                        update(change.position.y)
                    }
                } finally {
                    pressed = false
                    dragFraction = null
                    currentOnFinished()
                }
            }
        },
    ) {
        val trackHeight = maxHeight
        var iconOnFill = false

        if (style == VOLUME_STYLE_ANDROID_15) {
            // The fill is its own pill, never shorter than a circle, with the icon riding its top.
            val fillHeight = maxWidth + (trackHeight - maxWidth).coerceAtLeast(0.dp) * shown
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(volumeTrackColor()),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(fillHeight)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(top = (this@BoxWithConstraints.maxWidth - 22.dp) / 2).size(22.dp),
                    )
                }
            }
        } else {
            // M3E sliders narrow the handle while pressed.
            val handleHeight by animateDpAsState(
                targetValue = if (pressed) 2.dp else 4.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "m3e_vertical_handle",
            )
            val half = handleHeight / 2
            val edge = (trackHeight * shown).coerceWithin(half, trackHeight - half)
            val fillHeight = (edge - half - HandleGap).coerceAtLeast(0.dp)
            val restHeight = (trackHeight - edge - half - HandleGap).coerceAtLeast(0.dp)
            iconOnFill = fillHeight > 40.dp

            if (restHeight > 0.dp) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .height(restHeight)
                        .clip(RoundedCornerShape(20.dp, 20.dp, 12.dp, 12.dp))
                        .background(volumeTrackColor()),
                )
            }
            if (fillHeight > 0.dp) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .height(fillHeight)
                        .clip(RoundedCornerShape(12.dp, 12.dp, 20.dp, 20.dp))
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = -(edge - half))
                    .fillMaxWidth()
                    .height(handleHeight)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        if (style != VOLUME_STYLE_ANDROID_15) {
            val iconTint by animateColorAsState(
                targetValue = if (iconOnFill) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                label = "m3e_vertical_icon",
            )
            val iconAlpha by animateFloatAsState(
                targetValue = if (shown <= 0.03f) 0f else 1f,
                animationSpec = if (shown <= 0.03f) tween(50) else tween(100, delayMillis = 33),
                label = "m3e_vertical_icon_alpha",
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .size(24.dp)
                    .graphicsLayer { alpha = iconAlpha },
            )
        }
    }
}

/** Like coerceIn, but never throws when the space is too small and the range would be empty. */
private fun Dp.coerceWithin(min: Dp, max: Dp): Dp = coerceIn(min, maxOf(min, max))

/**
 * One row of the bottom sheet: label above, dark track with a fixed round icon slot at the
 * right end (never covered by the fill), fill growing to its left with a small gap, and a
 * thin vertical handle bar at the fill edge that is a little taller than the track.
 *
 * One gesture handles tap and drag, and it reads the live width on every event, so the value
 * is right from the first touch even while the sheet is still growing.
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
    style: String = VOLUME_STYLE_ANDROID_17,
    steps: Int = 20,
) {
    if (style == VOLUME_STYLE_ANDROID_15) {
        ClassicStreamRow(label, icon, fraction, hapticsEnabled, onChange, onChangeFinished, modifier, enabled, onInteractionStart, steps)
        return
    }
    val view = LocalView.current
    val density = LocalDensity.current
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnFinished by rememberUpdatedState(onChangeFinished)
    val currentOnStart by rememberUpdatedState(onInteractionStart)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentSteps by rememberUpdatedState(steps)

    val trackHeight = 40.dp
    val handleHeight = 52.dp
    val outerCorner = trackHeight / 2
    val innerCorner = 12.dp
    val fillShape = RoundedCornerShape(outerCorner, innerCorner, innerCorner, outerCorner)
    val restShape = RoundedCornerShape(innerCorner, outerCorner, outerCorner, innerCorner)

    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var pressed by remember { mutableStateOf(false) }
    var lastTick by remember { mutableFloatStateOf(-1f) }
    val animated by animateFloatAsState(
        targetValue = if (enabled) fraction.coerceIn(0f, 1f) else 0f,
        animationSpec = if (pressed) snap() else spring(stiffness = Spring.StiffnessMediumLow),
        label = "m3e_row_fraction",
    )
    val shown = dragFraction ?: animated
    // M3E sliders narrow the handle while pressed.
    val handleWidth by animateDpAsState(
        targetValue = if (pressed) 2.dp else 4.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "m3e_row_handle",
    )

    fun fractionAt(x: Float, widthPx: Int): Float =
        (x / widthPx.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    fun tick(f: Float) {
        val step = (f * currentSteps).roundToInt().toFloat()
        if (currentHaptics && step != lastTick) {
            lastTick = step
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            SpectraSounds.play(Sfx.SLIDER_TICK)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.weight(1f).basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1200),
            )
            Text(
                text = "${(shown * 100f).roundToInt().coerceIn(0, 100)}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(handleHeight)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        currentOnStart()
                        pressed = true
                        try {
                            var f = fractionAt(down.position.x, size.width)
                            dragFraction = f
                            tick(f)
                            currentOnChange(f)
                            drag(down.id) { change ->
                                change.consume()
                                f = fractionAt(change.position.x, size.width)
                                dragFraction = f
                                tick(f)
                                currentOnChange(f)
                            }
                        } finally {
                            pressed = false
                            dragFraction = null
                            currentOnFinished()
                        }
                    }
                },
        ) {
            val usable: Dp = maxWidth.coerceAtLeast(1.dp)
            val halfHandle = handleWidth / 2
            val edge = (usable * shown).coerceWithin(halfHandle, usable - halfHandle)
            // The fill ends exactly one gap before the handle, however small it gets.
            val fillWidth = (edge - halfHandle - HandleGap).coerceAtLeast(0.dp)
            val restStart = edge + halfHandle + HandleGap

            // Dark track + Pixel end stop-indicator dot
            val restStartCoerced = restStart.coerceWithin(0.dp, maxWidth)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = restStartCoerced)
                    .fillMaxWidth()
                    .height(trackHeight)
                    .clip(restShape)
                    .background(volumeTrackColor()),
            ) {
                if (usable - restStartCoerced > 22.dp) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 12.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(
                                if (enabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant,
                            ),
                    )
                }
            }
            // Fill, left of the handle
            if (fillWidth > 0.dp) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .width(fillWidth)
                        .height(trackHeight)
                        .clip(fillShape)
                        .background(
                            if (enabled) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant,
                        ),
                )
            }
            // Handle bar
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = edge - halfHandle)
                    .width(handleWidth)
                    .height(handleHeight)
                    .clip(CircleShape)
                    .background(
                        if (enabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant,
                    ),
            )
            // Stream icon inside the left of the track (Pixel VolumeSlider style)
            val iconOnFill = enabled && fillWidth > 36.dp
            val iconTint by animateColorAsState(
                targetValue = when {
                    !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    iconOnFill -> MaterialTheme.colorScheme.onPrimary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                label = "m3e_row_icon_tint",
            )
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 12.dp)
                    .size(22.dp),
            )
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

/**
 * Blur limited to a rounded area of an overlay window. The platform only exposes this to its own
 * windows, so it is reached through HiddenApiBypass. Returns null if this ROM does not offer it.
 */
fun createPillBlur(view: View, radiusPx: Int, cornerPx: Float): Drawable? = runCatching {
    val root = requireNotNull(HiddenApiBypass.invoke(View::class.java, view, "getViewRootImpl"))
    val drawable = HiddenApiBypass.invoke(root.javaClass, root, "createBackgroundBlurDrawable") as Drawable
    HiddenApiBypass.invoke(drawable.javaClass, drawable, "setBlurRadius", radiusPx)
    // Some ROMs only honour the corners through the four-corner overload; a blur layer that
    // stays square pokes out around the pill as a faint rectangle.
    runCatching {
        HiddenApiBypass.invoke(drawable.javaClass, drawable, "setCornerRadius", cornerPx, cornerPx, cornerPx, cornerPx)
    }.onFailure {
        HiddenApiBypass.invoke(drawable.javaClass, drawable, "setCornerRadius", cornerPx)
    }
    drawable
}.getOrNull()

/**
 * Blur layer for a sheet: rounded on the top, and on the bottom too unless [bottomCornerPx] is 0.
 * The caller sets its bounds and draws it behind the sheet. Null if this ROM does not offer it.
 */
fun createShapedBlur(view: View, radiusPx: Int, topCornerPx: Float, bottomCornerPx: Float): Drawable? = runCatching {
    val root = requireNotNull(HiddenApiBypass.invoke(View::class.java, view, "getViewRootImpl"))
    val drawable = HiddenApiBypass.invoke(root.javaClass, root, "createBackgroundBlurDrawable") as Drawable
    HiddenApiBypass.invoke(drawable.javaClass, drawable, "setBlurRadius", radiusPx)
    runCatching {
        HiddenApiBypass.invoke(
            drawable.javaClass, drawable, "setCornerRadius",
            topCornerPx, topCornerPx, bottomCornerPx, bottomCornerPx,
        )
    }.onFailure {
        HiddenApiBypass.invoke(drawable.javaClass, drawable, "setCornerRadius", topCornerPx)
    }
    drawable
}.getOrNull()

private val ClassicRowHeight = 56.dp

/**
 * Android 15 sheet row: a thick pill with the icon and label inside. The label is drawn twice so
 * it stays readable both on the fill and on the bare track.
 */
@Composable
private fun ClassicStreamRow(
    label: String,
    icon: ImageVector,
    fraction: Float,
    hapticsEnabled: Boolean,
    onChange: (Float) -> Unit,
    onChangeFinished: () -> Unit,
    modifier: Modifier,
    enabled: Boolean,
    onInteractionStart: () -> Unit,
    steps: Int,
) {
    val view = LocalView.current
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnFinished by rememberUpdatedState(onChangeFinished)
    val currentOnStart by rememberUpdatedState(onInteractionStart)
    val currentHaptics by rememberUpdatedState(hapticsEnabled)
    val currentSteps by rememberUpdatedState(steps)
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    var pressed by remember { mutableStateOf(false) }
    var lastTick by remember { mutableFloatStateOf(-1f) }
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = if (pressed) snap() else spring(stiffness = Spring.StiffnessMediumLow),
        label = "m3e_classic_row_fraction",
    )
    val shown = (dragFraction ?: animated).coerceIn(0f, 1f)

    fun fractionAt(x: Float, width: Int, height: Int): Float =
        ((x - height / 2f) / (width - height).coerceAtLeast(1)).coerceIn(0f, 1f)
    fun apply(f: Float) {
        val step = (f * currentSteps).roundToInt().toFloat()
        if (currentHaptics && step != lastTick) {
            lastTick = step
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            SpectraSounds.play(Sfx.SLIDER_TICK)
        }
        currentOnChange(f)
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(ClassicRowHeight)
            .clip(CircleShape)
            .background(
                if (enabled) MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (LocalVolumeBlur.current) 0.75f else 1f)
                else volumeTrackColor(),
            )
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    currentOnStart()
                    pressed = true
                    try {
                        var f = fractionAt(down.position.x, size.width, size.height)
                        dragFraction = f
                        apply(f)
                        drag(down.id) { change ->
                            change.consume()
                            f = fractionAt(change.position.x, size.width, size.height)
                            dragFraction = f
                            apply(f)
                        }
                    } finally {
                        pressed = false
                        dragFraction = null
                        currentOnFinished()
                    }
                }
            },
    ) {
        val total = maxWidth
        if (enabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp)
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        ClassicRowContent(
            label = label,
            icon = icon,
            enabled = enabled,
            color = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(total),
        )
        if (enabled) {
            val fillWidth = ClassicRowHeight + (total - ClassicRowHeight).coerceAtLeast(0.dp) * shown
            Box(
                modifier = Modifier
                    .width(fillWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            ) {
                ClassicRowContent(
                    label = label,
                    icon = icon,
                    enabled = true,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .wrapContentWidth(Alignment.Start, unbounded = true)
                        .width(total),
                )
            }
        }
    }
}

@Composable
private fun ClassicRowContent(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    color: Color,
    modifier: Modifier,
) {
    Row(
        modifier = modifier.height(ClassicRowHeight).padding(horizontal = 17.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(19.dp),
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Column {
            Text(label, style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1)
            if (!enabled) {
                Text(
                    "Unavailable because ring is muted",
                    style = MaterialTheme.typography.bodySmall,
                    color = color,
                    maxLines = 1,
                    modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 1200),
                )
            }
        }
    }
}

/** One segment of [M3EConnectedActions]. */
internal data class M3EActionItem(
    val label: String?,
    val icon: ImageVector,
    val contentDescription: String,
    val onClick: () -> Unit,
    /** Toggle state: a selected segment morphs into a full pill. */
    val selected: Boolean = false,
    /** The single filled call to action (Done). */
    val emphasized: Boolean = false,
    val weight: Float = 1f,
)

/**
 * M3E connected button group: segments sit 2dp apart, the outer ends are fully round and the
 * inner corners are small. A pressed or toggled-on segment morphs its corners into a pill.
 */
@Composable
internal fun M3EConnectedActions(
    items: List<M3EActionItem>,
    hapticsEnabled: Boolean,
    modifier: Modifier = Modifier,
    height: Dp = 56.dp,
) {
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    val outer = height / 2
    Row(
        modifier = modifier.fillMaxWidth().height(height),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEachIndexed { index, item ->
            val interaction = remember { MutableInteractionSource() }
            val pressed by interaction.collectIsPressedAsState()
            val inner by animateDpAsState(
                targetValue = if (pressed || item.selected) outer else 6.dp,
                animationSpec = spring(stiffness = Spring.StiffnessMedium),
                label = "m3e_action_corner",
            )
            val shape = when {
                items.size == 1 -> RoundedCornerShape(outer)
                index == 0 -> RoundedCornerShape(topStart = outer, bottomStart = outer, topEnd = inner, bottomEnd = inner)
                index == items.lastIndex -> RoundedCornerShape(topStart = inner, bottomStart = inner, topEnd = outer, bottomEnd = outer)
                else -> RoundedCornerShape(inner)
            }
            val container = when {
                item.emphasized -> scheme.primary
                item.selected -> scheme.tertiaryContainer
                else -> scheme.secondaryContainer
            }
            val content = when {
                item.emphasized -> scheme.onPrimary
                item.selected -> scheme.onTertiaryContainer
                else -> scheme.onSecondaryContainer
            }
            Surface(
                onClick = {
                    if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    SpectraSounds.play(Sfx.CLICK)
                    item.onClick()
                },
                modifier = Modifier.weight(item.weight).fillMaxHeight(),
                shape = shape,
                color = container,
                contentColor = content,
                interactionSource = interaction,
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(item.icon, contentDescription = item.contentDescription, modifier = Modifier.size(22.dp))
                    if (item.label != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(item.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Small tonal pill that opens or closes the extra controls under the stream sliders. */
@Composable
internal fun M3EMoreOptionsToggle(
    expanded: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    Surface(
        onClick = {
            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            SpectraSounds.play(Sfx.CLICK)
            onClick()
        },
        modifier = modifier.height(40.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.fillMaxHeight().padding(start = 18.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(if (expanded) "Fewer options" else "More options", style = MaterialTheme.typography.labelLarge)
            Icon(
                if (expanded) SpectraIcons.ExpandLess else SpectraIcons.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}


/** Small rounded-square button at the end of the Media row that opens the extra controls. */
@Composable
internal fun M3EChevronButton(
    expanded: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    Surface(
        onClick = {
            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            SpectraSounds.play(Sfx.CLICK)
            onClick()
        },
        modifier = modifier.size(width = 44.dp, height = 40.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                if (expanded) SpectraIcons.ExpandLess else SpectraIcons.ExpandMore,
                contentDescription = trText(if (expanded) "Show fewer options" else "Show more options"),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** A wide icon pill with its caption underneath, as in the Android 17 panel footer. */
@Composable
private fun M3EPillAction(
    icon: ImageVector,
    label: String,
    on: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "m3e_pill_scale",
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) 16.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "m3e_pill_corner",
    )
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale },
            shape = RoundedCornerShape(corner),
            color = if (on) scheme.primaryContainer else scheme.secondaryContainer,
            contentColor = if (on) scheme.onPrimaryContainer else scheme.onSecondaryContainer,
            interactionSource = interaction,
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(icon, contentDescription = label, modifier = Modifier.size(24.dp))
            }
        }
        Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1)
    }
}

/**
 * Android 17 panel footer: two wide icon pills with captions (Device Settings, Live Caption),
 * then an outlined Settings button on the left and a filled Done on the right.
 */
@Composable
internal fun M3EOfficialActions(
    captionOn: Boolean,
    hapticsEnabled: Boolean,
    onDeviceSettings: () -> Unit,
    onCaption: () -> Unit,
    onSettings: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val view = LocalView.current
    val scheme = MaterialTheme.colorScheme
    fun press(block: () -> Unit) {
        if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        SpectraSounds.play(Sfx.CLICK)
        block()
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            M3EPillAction(SpectraIcons.Devices, "Device Settings", false, { press(onDeviceSettings) }, Modifier.weight(1f))
            M3EPillAction(
                if (captionOn) SpectraIcons.ClosedCaption else SpectraIcons.ClosedCaptionOff,
                "Live Caption", captionOn, { press(onCaption) }, Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                onClick = { press(onSettings) },
                shape = CircleShape,
                color = scheme.secondaryContainer,
                contentColor = scheme.onSecondaryContainer,
            ) {
                Text(
                    "Settings",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                )
            }
            Surface(
                onClick = { press(onDone) },
                shape = CircleShape,
                color = scheme.primary,
                contentColor = scheme.onPrimary,
            ) {
                Text(
                    "Done",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 28.dp, vertical = 12.dp),
                )
            }
        }
    }
}
