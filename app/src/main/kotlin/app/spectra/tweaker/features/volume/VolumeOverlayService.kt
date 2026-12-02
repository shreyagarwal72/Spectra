// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.volume

import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.spectra.tweaker.data.AppPreferences
import app.spectra.tweaker.ui.m3e.SpectraExpressiveTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class VolumeOverlayService : Service(), LifecycleOwner, SavedStateRegistryOwner {

    private var windowManager: WindowManager? = null
    private var composeView: ComposeView? = null
    private var hideJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val audioManager by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    // Reactive overlay state
    private var isExpanded by mutableStateOf(false)
    private var mediaFrac by mutableFloatStateOf(0.5f)
    private var callFrac by mutableFloatStateOf(0.5f)
    private var ringFrac by mutableFloatStateOf(0.5f)
    private var notifFrac by mutableFloatStateOf(0.5f)
    private var alarmFrac by mutableFloatStateOf(0.5f)
    private var ringerMode by mutableIntStateOf(AudioManager.RINGER_MODE_NORMAL)
    private var liveCaptionOn by mutableStateOf(false)
    private var activeApps by mutableStateOf<List<ActiveAudioApp>>(emptyList())

    private var edge by mutableStateOf("right")
    private var cornerRadiusDp by mutableFloatStateOf(28f)
    private var opacity by mutableFloatStateOf(0.92f)
    private var useDynamicColor by mutableStateOf(true)
    private var customColorHex by mutableStateOf("")
    private var hapticsEnabled by mutableStateOf(true)
    private var showLiveCaption by mutableStateOf(true)
    private var timeoutMs by mutableStateOf(2500L)

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        scope.launch { showOrUpdateOverlay() }
        return START_NOT_STICKY
    }

    private suspend fun showOrUpdateOverlay() {
        val enabled = AppPreferences.get(AppPreferences.VOLUME_STYLES_ENABLED, false).first()
        if (!enabled) {
            removeOverlay()
            stopSelf()
            return
        }

        edge = AppPreferences.get(AppPreferences.VOLUME_EDGE, "right").first()
        cornerRadiusDp = AppPreferences.get(AppPreferences.VOLUME_CORNER_RADIUS, 28f).first()
        opacity = AppPreferences.get(AppPreferences.VOLUME_OPACITY, 0.92f).first()
        useDynamicColor = AppPreferences.get(AppPreferences.VOLUME_USE_DYNAMIC_COLOR, true).first()
        customColorHex = AppPreferences.get(AppPreferences.VOLUME_COLOR, "#D0BCFF").first()
        hapticsEnabled = AppPreferences.get(AppPreferences.VOLUME_HAPTICS, true).first()
        showLiveCaption = AppPreferences.get(AppPreferences.VOLUME_SHOW_LIVE_CAPTION, true).first()
        timeoutMs = AppPreferences.get(AppPreferences.VOLUME_TIMEOUT_MS, 2500L).first()

        syncStreamsFromAudioManager()

        if (composeView == null) {
            attachOverlay()
        } else {
            updateWindowParams()
        }
        scheduleHide()
    }

    private fun syncStreamsFromAudioManager() {
        mediaFrac = streamFraction(AudioManager.STREAM_MUSIC)
        callFrac = streamFraction(AudioManager.STREAM_VOICE_CALL)
        ringFrac = streamFraction(AudioManager.STREAM_RING)
        notifFrac = streamFraction(AudioManager.STREAM_NOTIFICATION)
        alarmFrac = streamFraction(AudioManager.STREAM_ALARM)
        ringerMode = audioManager.ringerMode
        activeApps = PerAppVolumeManager.getActiveAudioApps(this)
    }

    private fun streamFraction(stream: Int): Float {
        val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(stream)
        return (cur.toFloat() / max).coerceIn(0f, 1f)
    }

    private fun setStreamFraction(stream: Int, fraction: Float) {
        val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(1)
        val target = (fraction.coerceIn(0f, 1f) * max).roundToInt()
        try {
            audioManager.setStreamVolume(stream, target, 0)
        } catch (_: SecurityException) {
        }
        syncStreamsFromAudioManager()
    }

    private fun cycleRingerMode() {
        val next = when (ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> AudioManager.RINGER_MODE_SILENT
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        try {
            audioManager.ringerMode = next
        } catch (_: SecurityException) {
        }
        syncStreamsFromAudioManager()
    }

    private fun attachOverlay() {
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@VolumeOverlayService)
            setViewTreeSavedStateRegistryOwner(this@VolumeOverlayService)
            setContent {
                SpectraExpressiveTheme(
                    dynamicColor = useDynamicColor,
                    customPrimaryHex = if (useDynamicColor) "" else customColorHex,
                ) {
                    M3EVolumeOverlayRoot()
                }
            }
        }
        composeView = view
        try {
            windowManager?.addView(view, buildLayoutParams())
        } catch (e: Exception) {
            e.printStackTrace()
            composeView = null
            stopSelf()
        }
    }

    private fun updateWindowParams() {
        val view = composeView ?: return
        try {
            windowManager?.updateViewLayout(view, buildLayoutParams())
        } catch (_: Exception) {
        }
    }

    private fun buildLayoutParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        val width = if (isExpanded) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT
        val height = if (isExpanded) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT
        val grav = if (isExpanded) Gravity.CENTER else {
            (if (edge == "left") Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
        }

        return WindowManager.LayoutParams(
            width,
            height,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = grav
            x = if (isExpanded) 0 else dpToPx(12)
            y = 0
        }
    }

    private fun scheduleHide() {
        hideJob?.cancel()
        hideJob = scope.launch {
            delay(timeoutMs)
            removeOverlay()
            stopSelf()
        }
    }

    private fun pauseHide() {
        hideJob?.cancel()
    }

    private fun removeOverlay() {
        hideJob?.cancel()
        composeView?.let {
            try { windowManager?.removeView(it) } catch (_: Exception) {}
        }
        composeView = null
        isExpanded = false
    }

    @Composable
    private fun M3EVolumeOverlayRoot() {
        AnimatedContent(
            targetState = isExpanded,
            transitionSpec = { fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) togetherWith fadeOut() },
            label = "volume_expand",
        ) { expanded ->
            if (expanded) {
                ExpandedVolumeSheet()
            } else {
                CollapsedVolumeBar()
            }
        }
    }

    @Composable
    private fun CollapsedVolumeBar() {
        val view = LocalView.current
        val containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = opacity)
        val ringerIcon = when (ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> Icons.Rounded.NotificationsOff
            AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration
            else -> Icons.Rounded.Notifications
        }

        Surface(
            shape = RoundedCornerShape(cornerRadiusDp.dp),
            color = containerColor,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            modifier = Modifier.width(64.dp),
        ) {
            Column(
                modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Top circular ringer mode button
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable {
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            cycleRingerMode()
                            scheduleHide()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = ringerIcon,
                        contentDescription = "Ringer Mode",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }

                // Vertical M3E Slider
                VerticalM3ESlider(
                    fraction = mediaFrac,
                    icon = if (mediaFrac <= 0f) Icons.Rounded.VolumeOff else Icons.Rounded.MusicNote,
                    onFractionChange = { f ->
                        mediaFrac = f
                        setStreamFraction(AudioManager.STREAM_MUSIC, f)
                    },
                    onDragStart = { pauseHide() },
                    onDragEnd = { scheduleHide() },
                    hapticsEnabled = hapticsEnabled,
                )

                // Optional Live Caption quick toggle
                if (showLiveCaption) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (liveCaptionOn) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                            )
                            .clickable {
                                if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                liveCaptionOn = !liveCaptionOn
                                scheduleHide()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (liveCaptionOn) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff,
                            contentDescription = "Live Caption",
                            tint = if (liveCaptionOn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                // Bottom Expand button
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .clickable {
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            isExpanded = true
                            updateWindowParams()
                            scheduleHide()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Expand volume panel",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }

    @Composable
    private fun VerticalM3ESlider(
        fraction: Float,
        icon: ImageVector,
        onFractionChange: (Float) -> Unit,
        onDragStart: () -> Unit,
        onDragEnd: () -> Unit,
        hapticsEnabled: Boolean,
    ) {
        val view = LocalView.current
        var trackHeightPx by mutableIntStateOf(1)
        var isDragging by mutableStateOf(false)
        val animatedFrac by animateFloatAsState(
            targetValue = fraction,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "vol_frac",
        )
        val handleWidth by animateDpAsState(
            targetValue = if (isDragging) 48.dp else 44.dp,
            animationSpec = spring(stiffness = Spring.StiffnessMedium),
            label = "handle_w",
        )

        Box(
            modifier = Modifier
                .width(48.dp)
                .height(190.dp)
                .onSizeChanged { trackHeightPx = it.height.coerceAtLeast(1) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val f = (1f - (offset.y / trackHeightPx.toFloat())).coerceIn(0f, 1f)
                        if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onFractionChange(f)
                        onDragEnd()
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = {
                            isDragging = true
                            onDragStart()
                        },
                        onDragEnd = {
                            isDragging = false
                            onDragEnd()
                        },
                        onDragCancel = {
                            isDragging = false
                            onDragEnd()
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val f = (1f - (change.position.y / trackHeightPx.toFloat())).coerceIn(0f, 1f)
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onFractionChange(f)
                        },
                    )
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            // Inactive track
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                // Inset icon at top of inactive track
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .size(20.dp),
                )
            }

            // Active fill from bottom
            Box(
                modifier = Modifier
                    .width(40.dp)
                    .fillMaxHeight(animatedFrac.coerceIn(0.02f, 1f))
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )

            // Thin horizontal pill handle at the fill boundary
            val handleOffsetDp = (186f * animatedFrac).dp
            Box(
                modifier = Modifier
                    .padding(bottom = handleOffsetDp.coerceAtMost(184.dp))
                    .width(handleWidth)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }

    @Composable
    private fun ExpandedVolumeSheet() {
        val view = LocalView.current
        val ringMuted = ringerMode != AudioManager.RINGER_MODE_NORMAL

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .pointerInput(Unit) {
                    detectTapGestures {
                        removeOverlay()
                        stopSelf()
                    }
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 28.dp, bottomEnd = 28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = opacity.coerceAtLeast(0.95f)),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 16.dp)
                    .pointerInput(Unit) { detectTapGestures { /* consume */ } },
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Audio will play on",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "This phone",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.Smartphone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    HorizontalM3EStreamRow("Media", Icons.Rounded.MusicNote, mediaFrac) {
                        mediaFrac = it; setStreamFraction(AudioManager.STREAM_MUSIC, it)
                    }
                    HorizontalM3EStreamRow("Call", Icons.Rounded.Call, callFrac) {
                        callFrac = it; setStreamFraction(AudioManager.STREAM_VOICE_CALL, it)
                    }
                    HorizontalM3EStreamRow("Ring", if (ringMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications, ringFrac) {
                        ringFrac = it; setStreamFraction(AudioManager.STREAM_RING, it)
                    }
                    HorizontalM3EStreamRow("Notification", if (ringMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications, notifFrac, enabled = !ringMuted) {
                        notifFrac = it; setStreamFraction(AudioManager.STREAM_NOTIFICATION, it)
                    }
                    if (ringMuted) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            Text(
                                text = "Unavailable because ring is muted",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalM3EStreamRow("Alarm", Icons.Rounded.Alarm, alarmFrac) {
                        alarmFrac = it; setStreamFraction(AudioManager.STREAM_ALARM, it)
                    }

                    if (activeApps.isNotEmpty()) {
                        Text(
                            text = "App Volumes",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        activeApps.forEach { app ->
                            HorizontalM3EStreamRow(
                                label = app.appName,
                                icon = Icons.Rounded.MusicNote,
                                fraction = app.volume,
                            ) { v ->
                                PerAppVolumeManager.setAppVolume(this@VolumeOverlayService, app.packageName, v)
                                activeApps = PerAppVolumeManager.getActiveAudioApps(this@VolumeOverlayService)
                            }
                        }
                    }

                    // Live Caption pill
                    if (showLiveCaption) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (liveCaptionOn) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier.clickable {
                                    if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                    liveCaptionOn = !liveCaptionOn
                                    scheduleHide()
                                },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (liveCaptionOn) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff,
                                        contentDescription = null,
                                        tint = if (liveCaptionOn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Live Caption",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (liveCaptionOn) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Bottom action row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                startActivity(intent)
                                removeOverlay()
                                stopSelf()
                            },
                            shape = CircleShape,
                        ) {
                            Text("Settings")
                        }
                        Button(
                            onClick = {
                                removeOverlay()
                                stopSelf()
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Text("Done")
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun HorizontalM3EStreamRow(
        label: String,
        icon: ImageVector,
        fraction: Float,
        enabled: Boolean = true,
        onFractionChange: (Float) -> Unit,
    ) {
        val view = LocalView.current
        var widthPx by mutableIntStateOf(1)
        val animatedFrac by animateFloatAsState(
            targetValue = if (enabled) fraction else 0f,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "h_frac",
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
                    .pointerInput(enabled) {
                        if (!enabled) return@pointerInput
                        detectTapGestures { offset ->
                            val f = (offset.x / widthPx.toFloat()).coerceIn(0f, 1f)
                            if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            onFractionChange(f)
                            scheduleHide()
                        }
                    }
                    .pointerInput(enabled) {
                        if (!enabled) return@pointerInput
                        detectDragGestures(
                            onDragStart = { pauseHide() },
                            onDragEnd = { scheduleHide() },
                            onDragCancel = { scheduleHide() },
                            onDrag = { change, _ ->
                                change.consume()
                                val f = (change.position.x / widthPx.toFloat()).coerceIn(0f, 1f)
                                if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                                onFractionChange(f)
                            },
                        )
                    },
                contentAlignment = Alignment.CenterStart,
            ) {
                // Inactive track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(32.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 10.dp)
                            .size(18.dp),
                    )
                }

                // Active fill
                if (animatedFrac > 0.01f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedFrac)
                            .height(32.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary),
                    )
                }
            }
        }
    }

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        removeOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
