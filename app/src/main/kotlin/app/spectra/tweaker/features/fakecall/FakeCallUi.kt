// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.fakecall

import app.spectra.tweaker.utils.SpectraSounds
import app.spectra.tweaker.utils.Sfx
import android.app.Activity
import android.graphics.BitmapFactory
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import app.spectra.tweaker.ui.m3e.PetalMaterialShapes
import app.spectra.tweaker.ui.m3e.PetalSpring
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Everything the call screen can ask for. [ControllerActions] forwards these to [FakeCallController]. */
interface FakeCallActions {
    fun answer()
    fun decline()
    fun end()
    fun silence()
    fun toggleMute()
    fun toggleEcho()
    fun cycleRoute()
    fun toggleHold()
    fun toggleRecord()
    fun dtmf(c: Char)
    fun reply(text: String)
    fun remind(minutes: Int)
    fun dial(number: String)
    fun minimize()
}

class ControllerActions(private val onMinimize: () -> Unit) : FakeCallActions {
    override fun answer() = FakeCallController.answer()
    override fun decline() = FakeCallController.decline()
    override fun end() = FakeCallController.end(EndReason.LOCAL)
    override fun silence() = FakeCallController.silence()
    override fun toggleMute() = FakeCallController.toggleMute()
    override fun toggleEcho() = FakeCallController.toggleEcho()
    override fun cycleRoute() = FakeCallController.cycleRoute()
    override fun toggleHold() = FakeCallController.toggleHold()
    override fun toggleRecord() = FakeCallController.toggleRecord()
    override fun dtmf(c: Char) = FakeCallController.dtmf(c)
    override fun reply(text: String) = FakeCallController.reply(text)
    override fun remind(minutes: Int) = FakeCallController.remind(minutes)
    override fun dial(number: String) = FakeCallController.dialedNumber(number)
    override fun minimize() = onMinimize()
}

// Palette

@Immutable
class CallPalette(
    val background: Brush,
    val isLight: Boolean,
    val onBackground: Color,
    val onBackgroundVariant: Color,
    val avatarContainer: Color,
    val onAvatar: Color,
    val answer: Color,
    val onAnswer: Color,
    val decline: Color,
    val onDecline: Color,
    val end: Color,
    val onEnd: Color,
    val tile: Color,
    val onTile: Color,
    val tileActive: Color,
    val onTileActive: Color,
    val sheet: Color,
    val onSheet: Color,
    val accent: Color,
)

private fun oemPalette(g0: Long, g1: Long, g2: Long, avatar: Long, accept: Long) = CallPalette(
    background = Brush.verticalGradient(listOf(Color(g0), Color(g1), Color(g2))),
    isLight = false,
    onBackground = Color.White,
    onBackgroundVariant = Color.White.copy(alpha = 0.7f),
    avatarContainer = Color(avatar),
    onAvatar = Color.White,
    answer = Color(accept),
    onAnswer = Color.White,
    decline = Color(0xFFE53935),
    onDecline = Color.White,
    end = Color(0xFFE53935),
    onEnd = Color.White,
    tile = Color.White.copy(alpha = 0.12f),
    onTile = Color.White,
    tileActive = Color.White,
    onTileActive = Color(g0),
    sheet = Color(0xFF1E1F24),
    onSheet = Color.White,
    accent = Color(accept),
)

private fun buildPalette(style: String, cs: ColorScheme): CallPalette = when (style) {
    FakeCallStyles.COLOROS -> oemPalette(0xFF081C15, 0xFF112D24, 0xFF091512, 0xFF2D6A4F, 0xFF00C853)
    FakeCallStyles.SAMSUNG -> oemPalette(0xFF0B162C, 0xFF182B4D, 0xFF0D1526, 0xFF3B5998, 0xFF2EBD59)
    FakeCallStyles.PIXEL -> oemPalette(0xFF131314, 0xFF1F2024, 0xFF131314, 0xFF3C4043, 0xFF34A853)
    FakeCallStyles.XIAOMI -> oemPalette(0xFF111118, 0xFF1C1E2E, 0xFF111118, 0xFF3F51B5, 0xFF00BFA5)
    FakeCallStyles.SPECTRA -> oemPalette(0xFF0D1B2A, 0xFF1A1A2E, 0xFF16213E, 0xFF3D5A80, 0xFF43A047)
    else -> CallPalette(
        background = Brush.verticalGradient(
            listOf(cs.primaryContainer.copy(alpha = 0.55f).compositeOver(cs.surface), cs.surface, cs.surface),
        ),
        isLight = cs.surface.luminance() > 0.5f,
        onBackground = cs.onSurface,
        onBackgroundVariant = cs.onSurfaceVariant,
        avatarContainer = cs.tertiaryContainer,
        onAvatar = cs.onTertiaryContainer,
        answer = Color(0xFF84D99A),
        onAnswer = Color(0xFF00391A),
        decline = Color(0xFFFFB4AB),
        onDecline = Color(0xFF690005),
        end = cs.error,
        onEnd = cs.onError,
        tile = cs.surfaceContainerHigh,
        onTile = cs.onSurface,
        tileActive = cs.primary,
        onTileActive = cs.onPrimary,
        sheet = cs.surfaceContainerHigh,
        onSheet = cs.onSurface,
        accent = cs.primary,
    )
}

@Composable
fun rememberCallPalette(style: String): CallPalette {
    val cs = MaterialTheme.colorScheme
    return remember(style, cs) { buildPalette(style, cs) }
}

// Root

private enum class Sheet { NONE, REPLY, REMIND }

private val QuickReplies = listOf(
    "Can't talk right now. What's up?",
    "I'll call you back.",
    "I'm on my way.",
    "Can I call you later?",
)

private val RemindOptions = listOf("In 5 minutes" to 5, "In 15 minutes" to 15, "In 1 hour" to 60)

@Composable
fun FakeCallRoot(state: FakeCallState, actions: FakeCallActions, modifier: Modifier = Modifier) {
    val palette = rememberCallPalette(state.config.style)
    var sheet by rememberSaveable { mutableStateOf(Sheet.NONE) }
    var keypad by rememberSaveable { mutableStateOf(false) }
    var dialMode by rememberSaveable { mutableStateOf(false) }
    var digits by rememberSaveable { mutableStateOf("") }

    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = palette.isLight
    }

    CompositionLocalProvider(LocalContentColor provides palette.onBackground) {
        Box(modifier.fillMaxSize().background(palette.background)) {
            AnimatedContent(
                targetState = state.phase,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    (fadeIn(animationSpec = PetalSpring.defaultEffects()) +
                        scaleIn(initialScale = 0.94f, animationSpec = PetalSpring.defaultSpatial())) togetherWith
                        fadeOut(animationSpec = PetalSpring.fastEffects())
                },
                label = "fakeCallPhase",
            ) { phase ->
                when (phase) {
                    CallPhase.RINGING -> IncomingScreen(state, palette, actions) { sheet = it }
                    CallPhase.ACTIVE -> if (keypad) {
                        KeypadScreen(
                            state = state,
                            p = palette,
                            digits = digits,
                            dialMode = dialMode,
                            onDigit = { c ->
                                digits += c
                                if (!dialMode) actions.dtmf(c)
                            },
                            onBackspace = { digits = digits.dropLast(1) },
                            onClose = {
                                keypad = false
                                if (dialMode) { dialMode = false; digits = ""; actions.toggleHold() }
                            },
                            onDial = {
                                actions.dial(digits)
                                keypad = false; dialMode = false; digits = ""
                                actions.toggleHold()
                            },
                            onEnd = actions::end,
                        )
                    } else {
                        ActiveScreen(
                            state = state,
                            p = palette,
                            actions = actions,
                            onKeypad = { keypad = true },
                            onAddCall = {
                                if (!state.onHold) actions.toggleHold()
                                dialMode = true; digits = ""; keypad = true
                            },
                        )
                    }
                    CallPhase.ENDED -> EndedScreen(state, palette)
                }
            }

            AnimatedVisibility(
                visible = sheet != Sheet.NONE,
                enter = fadeIn(animationSpec = PetalSpring.defaultEffects()),
                exit = fadeOut(animationSpec = PetalSpring.fastEffects()),
            ) {
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))
                        .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                            sheet = Sheet.NONE
                        },
                )
            }
            Box(Modifier.align(Alignment.BottomCenter)) {
                AnimatedVisibility(
                    visible = sheet != Sheet.NONE,
                    enter = slideInVertically(animationSpec = PetalSpring.defaultSpatial<IntOffset>(), initialOffsetY = { it }) +
                        fadeIn(animationSpec = PetalSpring.defaultEffects()),
                    exit = slideOutVertically(animationSpec = PetalSpring.fastSpatial<IntOffset>(), targetOffsetY = { it }) +
                        fadeOut(animationSpec = PetalSpring.fastEffects()),
                ) {
                    SheetPanel(sheet, palette, actions) { sheet = Sheet.NONE }
                }
            }
        }
    }
}

// Incoming call

@Composable
private fun IncomingScreen(s: FakeCallState, p: CallPalette, actions: FakeCallActions, onSheet: (Sheet) -> Unit) {
    val c = s.config
    val view = LocalView.current
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(8.dp))
        TopBar(p, onMinimize = actions::minimize) {
            InfoChip("${c.label} · SIM ${c.simSlot}", p)
            if (c.hdVoice) InfoChip("HD", p)
        }
        Spacer(Modifier.weight(0.7f))
        CallAvatar(c, 176.dp, p, pulsing = !s.silenced)
        Spacer(Modifier.height(36.dp))
        Text(
            c.displayName,
            style = MaterialTheme.typography.displaySmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (c.displayNumber.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(c.displayNumber, style = MaterialTheme.typography.titleMedium, color = p.onBackgroundVariant)
        }
        Spacer(Modifier.height(14.dp))
        Text(
            if (s.silenced) "Incoming call · Silenced" else "Incoming call",
            style = MaterialTheme.typography.titleSmall,
            color = p.onBackgroundVariant,
        )
        if (c.spamLikely) {
            Spacer(Modifier.height(14.dp))
            Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.errorContainer) {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Warning, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Suspected spam caller",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))

        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (c.quickReplies) {
                AssistPill(Icons.Rounded.Sms, "Reply", p) { onSheet(Sheet.REPLY) }
                AssistPill(Icons.Rounded.Alarm, "Remind me", p) { onSheet(Sheet.REMIND) }
            }
            if (!s.silenced) AssistPill(Icons.Rounded.NotificationsOff, "Silence", p) { actions.silence() }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            CallToggleTile(
                if (state.echoEnabled) "Echo On" else "Echo",
                Icons.Rounded.GraphicEq,
                state.echoEnabled,
                p,
                Modifier.fillMaxWidth(0.36f),
            ) { view.haptic(HapticFeedbackConstants.CONTEXT_CLICK); actions.toggleEcho() }
        }
        Spacer(Modifier.height(20.dp))
        if (c.swipeToAnswer) {
            SwipeToAnswer(
                p = p,
                onAnswer = { view.haptic(HapticFeedbackConstants.CONFIRM); actions.answer() },
                onDecline = { view.haptic(HapticFeedbackConstants.REJECT); actions.decline() },
            )
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CallActionButton(
                    "Decline", Icons.Rounded.CallEnd, p.decline, p.onDecline, Modifier.weight(1f),
                ) { view.haptic(HapticFeedbackConstants.REJECT); actions.decline() }
                CallActionButton(
                    "Answer", Icons.Rounded.Call, p.answer, p.onAnswer, Modifier.weight(1f),
                ) { view.haptic(HapticFeedbackConstants.CONFIRM); actions.answer() }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SwipeToAnswer(p: CallPalette, onAnswer: () -> Unit, onDecline: () -> Unit) {
    val density = LocalDensity.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val handle = 72.dp
    val inset = 8.dp
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(88.dp).clip(CircleShape).background(p.tile).semantics {
            customActions = listOf(
                CustomAccessibilityAction("Answer") { onAnswer(); true },
                CustomAccessibilityAction("Decline") { onDecline(); true },
            )
        },
    ) {
        val maxPx = with(density) { (maxWidth - handle - inset * 2).toPx() }
        val offset = remember(maxPx) { Animatable(maxPx / 2f) }
        val frac = if (maxPx > 0f) (offset.value / maxPx).coerceIn(0f, 1f) else 0.5f
        val sideColor = if (frac >= 0.5f) p.answer else p.decline
        val sideOn = if (frac >= 0.5f) p.onAnswer else p.onDecline
        val pull = (kotlin.math.abs(frac - 0.5f) * 2f).coerceIn(0f, 1f)
        val handleColor = lerp(p.tileActive, sideColor, pull)
        val handleOn = lerp(p.onTileActive, sideOn, pull)

        Icon(Icons.Rounded.CallEnd, null, Modifier.align(Alignment.CenterStart).padding(start = 26.dp).size(28.dp), tint = p.decline)
        Icon(Icons.Rounded.Call, null, Modifier.align(Alignment.CenterEnd).padding(end = 26.dp).size(28.dp), tint = p.answer)

        Box(
            Modifier
                .align(Alignment.CenterStart)
                .padding(start = inset)
                .offset { IntOffset(offset.value.roundToInt(), 0) }
                .size(handle)
                .clip(CircleShape)
                .background(handleColor)
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch { offset.snapTo((offset.value + delta).coerceIn(0f, maxPx)) }
                    },
                    onDragStopped = {
                        when {
                            offset.value > maxPx * 0.88f -> onAnswer()
                            offset.value < maxPx * 0.12f -> onDecline()
                            else -> offset.animateTo(maxPx / 2f, PetalSpring.defaultSpatial())
                        }
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (frac < 0.5f) Icons.Rounded.CallEnd else Icons.Rounded.Call,
                contentDescription = "Swipe right to answer, left to decline",
                tint = handleOn,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

// Active call

@Composable
private fun ActiveScreen(
    state: FakeCallState,
    p: CallPalette,
    actions: FakeCallActions,
    onKeypad: () -> Unit,
    onAddCall: () -> Unit,
) {
    val c = state.config
    val view = LocalView.current
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(8.dp))
        TopBar(p, onMinimize = actions::minimize) {
            if (state.recording) RecordingChip(p)
            if (c.hdVoice) InfoChip("HD", p)
        }
        Spacer(Modifier.height(20.dp))
        CallAvatar(c, 112.dp, p, pulsing = false)
        Spacer(Modifier.height(18.dp))
        Text(
            c.displayName,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            if (state.onHold) "On hold" else formatDuration(state.elapsedSec),
            style = MaterialTheme.typography.titleLarge,
            color = if (state.onHold) p.accent else p.onBackgroundVariant,
        )
        Spacer(Modifier.weight(1f))

        val routeIcon = when {
            state.bluetooth -> Icons.Rounded.BluetoothAudio
            state.speaker || !state.bluetoothAvailable -> Icons.AutoMirrored.Rounded.VolumeUp
            else -> Icons.Rounded.PhoneInTalk
        }
        val routeLabel = when {
            state.bluetooth -> "Bluetooth"
            state.speaker -> "Speaker"
            state.bluetoothAvailable -> "Phone"
            else -> "Speaker"
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CallToggleTile(routeLabel, routeIcon, state.speaker || state.bluetooth, p, Modifier.weight(1f)) {
                view.haptic(HapticFeedbackConstants.CONTEXT_CLICK); actions.cycleRoute()
            }
            CallToggleTile(
                if (state.muted) "Unmute" else "Mute",
                if (state.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                state.muted, p, Modifier.weight(1f),
            ) { view.haptic(HapticFeedbackConstants.CONTEXT_CLICK); actions.toggleMute() }
            CallToggleTile("Keypad", Icons.Rounded.Dialpad, false, p, Modifier.weight(1f)) { onKeypad() }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CallToggleTile("Add call", Icons.Rounded.PersonAdd, false, p, Modifier.weight(1f)) { onAddCall() }
            CallToggleTile(
                if (state.onHold) "Resume" else "Hold",
                if (state.onHold) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                state.onHold, p, Modifier.weight(1f),
            ) { view.haptic(HapticFeedbackConstants.CONTEXT_CLICK); actions.toggleHold() }
            CallToggleTile("Record", Icons.Rounded.FiberManualRecord, state.recording, p, Modifier.weight(1f)) {
                view.haptic(HapticFeedbackConstants.CONTEXT_CLICK); actions.toggleRecord()
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            CallToggleTile(
                if (state.echoEnabled) "Echo On" else "Echo",
                Icons.Rounded.GraphicEq,
                state.echoEnabled,
                p,
                Modifier.fillMaxWidth(0.36f),
            ) { view.haptic(HapticFeedbackConstants.CONTEXT_CLICK); actions.toggleEcho() }
        }
        Spacer(Modifier.height(20.dp))
        CallActionButton("End call", Icons.Rounded.CallEnd, p.end, p.onEnd, Modifier.fillMaxWidth()) {
            view.haptic(HapticFeedbackConstants.REJECT); actions.end()
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun KeypadScreen(
    state: FakeCallState,
    p: CallPalette,
    digits: String,
    dialMode: Boolean,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClose: () -> Unit,
    onDial: () -> Unit,
    onEnd: () -> Unit,
) {
    val keys = listOf(
        "1" to "", "2" to "ABC", "3" to "DEF",
        "4" to "GHI", "5" to "JKL", "6" to "MNO",
        "7" to "PQRS", "8" to "TUV", "9" to "WXYZ",
        "*" to "", "0" to "+", "#" to "",
    )
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            if (dialMode) "Add call" else state.config.displayName,
            style = MaterialTheme.typography.titleMedium,
            color = p.onBackgroundVariant,
        )
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth().height(72.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.size(48.dp))
            Text(
                digits.takeLast(16),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineLarge,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            if (digits.isNotEmpty()) {
                IconButton(onClick = onBackspace, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Backspace, "Delete", tint = p.onBackground)
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }
        Spacer(Modifier.weight(1f))
        keys.chunked(3).forEach { rowKeys ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                rowKeys.forEach { (main, sub) ->
                    KeyButton(main, sub, p, Modifier.weight(1f)) { onDigit(main[0]) }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        if (dialMode) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CallActionButton("Cancel", Icons.Rounded.CallEnd, p.decline, p.onDecline, Modifier.weight(1f), 72.dp) { onClose() }
                CallActionButton("Call", Icons.Rounded.Call, p.answer, p.onAnswer, Modifier.weight(1f), 72.dp) { onDial() }
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CallActionButton("Hide", Icons.Rounded.KeyboardArrowDown, p.tile, p.onTile, Modifier.weight(1f), 72.dp) { onClose() }
                CallActionButton("End", Icons.Rounded.CallEnd, p.end, p.onEnd, Modifier.weight(1f), 72.dp) { onEnd() }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            CallToggleTile(
                if (state.echoEnabled) "Echo On" else "Echo",
                Icons.Rounded.GraphicEq,
                state.echoEnabled,
                p,
                Modifier.fillMaxWidth(0.36f),
            ) { view.haptic(HapticFeedbackConstants.CONTEXT_CLICK); actions.toggleEcho() }
        }
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun EndedScreen(s: FakeCallState, p: CallPalette) {
    val label = when (s.endReason) {
        EndReason.MISSED -> "Missed call"
        EndReason.DECLINED -> "Call declined"
        else -> "Call ended · ${formatDuration(s.elapsedSec)}"
    }
    Column(
        Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CallAvatar(s.config, 120.dp, p, pulsing = false)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            CallToggleTile(
                if (state.echoEnabled) "Echo On" else "Echo",
                Icons.Rounded.GraphicEq,
                state.echoEnabled,
                p,
                Modifier.fillMaxWidth(0.36f),
            ) { view.haptic(HapticFeedbackConstants.CONTEXT_CLICK); actions.toggleEcho() }
        }
        Spacer(Modifier.height(20.dp))
        Text(s.config.displayName, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = p.onBackgroundVariant)
    }
}

// Sheets

@Composable
private fun SheetPanel(kind: Sheet, p: CallPalette, actions: FakeCallActions, onDismiss: () -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        color = p.sheet,
        contentColor = p.onSheet,
    ) {
        Column(Modifier.navigationBarsPadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (kind == Sheet.REMIND) "Remind me" else "Reply with a message",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            if (kind == Sheet.REMIND) {
                RemindOptions.forEach { (text, minutes) ->
                    SheetOption(text, p) { onDismiss(); actions.remind(minutes) }
                }
            } else {
                QuickReplies.forEach { text ->
                    SheetOption(text, p) { onDismiss(); actions.reply(text) }
                }
            }
            TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("Cancel") }
        }
    }
}

@Composable
private fun SheetOption(text: String, p: CallPalette, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(20.dp), color = p.tile, contentColor = p.onTile) {
        Text(text, Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp), style = MaterialTheme.typography.bodyLarge)
    }
}

// Building blocks

@Composable
private fun TopBar(p: CallPalette, onMinimize: () -> Unit, chips: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().height(48.dp)) {
        IconButton(onClick = onMinimize, modifier = Modifier.align(Alignment.CenterStart)) {
            Icon(Icons.Rounded.KeyboardArrowDown, "Minimize", Modifier.size(30.dp), tint = p.onBackground)
        }
        Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            chips()
        }
    }
}

@Composable
private fun InfoChip(text: String, p: CallPalette) {
    Surface(shape = RoundedCornerShape(50), color = p.tile, contentColor = p.onTile) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RecordingChip(p: CallPalette) {
    val t = rememberInfiniteTransition(label = "rec")
    val a by t.animateFloat(
        1f, 0.25f,
        infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Reverse),
        label = "recAlpha",
    )
    Surface(shape = RoundedCornerShape(50), color = p.tile, contentColor = p.onTile) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.FiberManualRecord, null, Modifier.size(12.dp).graphicsLayer { alpha = a }, tint = Color(0xFFFF5449))
            Spacer(Modifier.width(6.dp))
            Text("Recording", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun AssistPill(icon: ImageVector, label: String, p: CallPalette, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = RoundedCornerShape(50), color = p.tile, contentColor = p.onTile) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
        }
    }
}

/** Big M3E action button: starts as a pill and squares off while pressed. */
@Composable
private fun CallActionButton(
    label: String,
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    height: Dp = 88.dp,
    onClick: () -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 22.dp else height / 2,
        animationSpec = PetalSpring.fastSpatial(),
        label = "actionCorner",
    )
    Surface(
        onClick = onClick,
        modifier = modifier.height(height),
        shape = RoundedCornerShape(corner),
        color = container,
        contentColor = content,
        interactionSource = source,
    ) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Toggle tile: rounded square when off, full pill when on (the M3E toggle-button morph). */
@Composable
private fun CallToggleTile(
    label: String,
    icon: ImageVector,
    checked: Boolean,
    p: CallPalette,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val corner by animateDpAsState(
        targetValue = if (checked) 48.dp else 30.dp,
        animationSpec = PetalSpring.fastSpatial(),
        label = "tileCorner",
    )
    val container by animateColorAsState(
        if (checked) p.tileActive else p.tile,
        animationSpec = PetalSpring.defaultEffects(),
        label = "tileColor",
    )
    val content by animateColorAsState(
        if (checked) p.onTileActive else p.onTile,
        animationSpec = PetalSpring.defaultEffects(),
        label = "tileContent",
    )
    Surface(
        onClick = onClick,
        modifier = modifier.height(96.dp),
        shape = RoundedCornerShape(corner),
        color = container,
        contentColor = content,
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, Modifier.size(28.dp))
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun KeyButton(main: String, sub: String, p: CallPalette, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val corner by animateDpAsState(
        targetValue = if (pressed) 16.dp else 36.dp,
        animationSpec = PetalSpring.fastSpatial(),
        label = "keyCorner",
    )
    Surface(
        onClick = onClick,
        modifier = modifier.height(72.dp),
        shape = RoundedCornerShape(corner),
        color = p.tile,
        contentColor = p.onTile,
        interactionSource = source,
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(main, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium)
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.labelSmall, color = p.onBackgroundVariant)
        }
    }
}

/** Caller avatar in an expressive cookie shape, with pulse rings while ringing. */
@Composable
fun CallAvatar(config: FakeCallConfig, size: Dp, p: CallPalette, pulsing: Boolean, modifier: Modifier = Modifier) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, config.avatarPath) {
        value = if (config.avatarPath.isBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(config.avatarPath)?.asImageBitmap() }.getOrNull()
            }
        }
    }
    val shape = remember { PetalMaterialShapes.Cookie12Sided.toShape() }
    val t = rememberInfiniteTransition(label = "avatar")
    val pulse by t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "pulse",
    )
    val breathe by t.animateFloat(
        1f, 1.035f,
        infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    val bmp = bitmap
    Box(
        modifier.size(size).drawBehind {
            if (pulsing) {
                repeat(2) { i ->
                    val phase = (pulse + i * 0.5f) % 1f
                    drawCircle(
                        color = p.accent.copy(alpha = (1f - phase) * 0.28f),
                        radius = this.size.minDimension / 2f * (1f + 0.55f * phase),
                    )
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.fillMaxSize().scale(if (pulsing) breathe else 1f).clip(shape).background(p.avatarContainer),
            contentAlignment = Alignment.Center,
        ) {
            if (bmp != null) {
                Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            } else {
                Text(
                    config.initials,
                    fontSize = (size.value * 0.34f).sp,
                    fontWeight = FontWeight.Bold,
                    color = p.onAvatar,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Static mini call screen for the settings page. */
@Composable
fun FakeCallPreviewCard(config: FakeCallConfig, modifier: Modifier = Modifier) {
    val p = rememberCallPalette(config.style)
    CompositionLocalProvider(LocalContentColor provides p.onBackground) {
        Box(modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(32.dp)).background(p.background)) {
            Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${config.label} · SIM ${config.simSlot}", style = MaterialTheme.typography.labelMedium, color = p.onBackgroundVariant)
                Spacer(Modifier.weight(1f))
                CallAvatar(config, 88.dp, p, pulsing = false)
                Spacer(Modifier.height(12.dp))
                Text(config.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (config.displayNumber.isNotBlank()) {
                    Text(config.displayNumber, style = MaterialTheme.typography.bodyMedium, color = p.onBackgroundVariant)
                }
                Spacer(Modifier.weight(1f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiniPill("Decline", Icons.Rounded.CallEnd, p.decline, p.onDecline, Modifier.weight(1f))
                    MiniPill("Answer", Icons.Rounded.Call, p.answer, p.onAnswer, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MiniPill(label: String, icon: ImageVector, container: Color, content: Color, modifier: Modifier) {
    Surface(modifier.height(52.dp), shape = CircleShape, color = container, contentColor = content) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun View.haptic(kind: Int) {
    performHapticFeedback(kind)
    SpectraSounds.play(
        when (kind) {
            HapticFeedbackConstants.CONFIRM -> Sfx.CONFIRM
            HapticFeedbackConstants.REJECT -> Sfx.BACK
            else -> Sfx.SELECT
        },
    )
}

private fun formatDuration(totalSec: Int): String {
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
