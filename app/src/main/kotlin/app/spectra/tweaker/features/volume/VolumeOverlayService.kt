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
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Smartphone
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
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

    private val volumeReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            if (overlayView != null) syncStreamsFromAudioManager()
        }
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val filter = android.content.IntentFilter().apply {
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        }
        registerReceiver(volumeReceiver, filter, RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val fromKey = intent?.getBooleanExtra(EXTRA_FROM_KEY, false) == true
        scope.launch { showOrUpdateOverlay(fromKey) }
        return START_NOT_STICKY
    }

    private suspend fun showOrUpdateOverlay(fromKey: Boolean) {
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

        // The system applies the key press after our accessibility callback returns.
        if (fromKey) delay(80)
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
        val min = audioManager.getStreamMinVolume(stream)
        val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(min + 1)
        val cur = audioManager.getStreamVolume(stream)
        return ((cur - min).toFloat() / (max - min)).coerceIn(0f, 1f)
    }

    private fun setStreamFraction(stream: Int, fraction: Float) {
        val min = audioManager.getStreamMinVolume(stream)
        val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(min + 1)
        val target = (min + fraction.coerceIn(0f, 1f) * (max - min)).roundToInt().coerceIn(min, max)
        try {
            audioManager.setStreamVolume(stream, target, 0)
        } catch (_: SecurityException) {
        }
    }

    /** Called once when the finger lifts, so the sliders land on the real volume step. */
    private fun onStreamDragFinished() {
        syncStreamsFromAudioManager()
        scheduleHide()
    }

    private fun cycleRingerMode() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as? android.app.NotificationManager
        val dndGranted = nm?.isNotificationPolicyAccessGranted == true
        val next = when (ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> if (dndGranted) {
                AudioManager.RINGER_MODE_SILENT
            } else {
                android.widget.Toast.makeText(
                    this,
                    "Grant Do Not Disturb access for Silent mode",
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
                AudioManager.RINGER_MODE_NORMAL
            }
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
            if (isExpanded) applyBlurBehind(windowManager, dpToPx(24))
        }
    }

    private fun scheduleHide() {
        hideJob?.cancel()
        // The expanded sheet stays open until Done or a tap outside.
        if (isExpanded) return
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
        M3EVolumeBar(
            mediaFraction = mediaFrac,
            ringerMode = ringerMode,
            liveCaptionOn = liveCaptionOn,
            showLiveCaption = showLiveCaption,
            cornerRadiusDp = cornerRadiusDp,
            opacity = opacity,
            hapticsEnabled = hapticsEnabled,
            onMediaChange = { f ->
                mediaFrac = f
                setStreamFraction(AudioManager.STREAM_MUSIC, f)
            },
            onMediaChangeFinished = { onStreamDragFinished() },
            onInteractionStart = { pauseHide() },
            onRingerClick = {
                cycleRingerMode()
                scheduleHide()
            },
            onLiveCaptionClick = {
                liveCaptionOn = !liveCaptionOn
                scheduleHide()
            },
            onExpandClick = {
                isExpanded = true
                pauseHide()
                updateWindowParams()
            },
        )
    }

    @Composable
    private fun ExpandedVolumeSheet() {
        val view = LocalView.current
        val ringMuted = ringerMode != AudioManager.RINGER_MODE_NORMAL
        val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * 0.9f).dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.3f))
                .pointerInput(Unit) {
                    detectTapGestures {
                        removeOverlay()
                        stopSelf()
                    }
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            // Docked to the bottom, full width, only the top corners are large.
            Surface(
                shape = RoundedCornerShape(topStart = 36.dp, topEnd = 36.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = opacity.coerceAtLeast(0.95f)),
                tonalElevation = 8.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxSheetHeight)
                    .pointerInput(Unit) { detectTapGestures { /* consume */ } },
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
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

                    SheetRow("Media", Icons.Rounded.MusicNote, mediaFrac, AudioManager.STREAM_MUSIC) { mediaFrac = it }
                    SheetRow("Call", Icons.Rounded.Call, callFrac, AudioManager.STREAM_VOICE_CALL) { callFrac = it }
                    SheetRow(
                        "Ring",
                        if (ringMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive,
                        ringFrac,
                        AudioManager.STREAM_RING,
                    ) { ringFrac = it }
                    SheetRow(
                        "Notification",
                        if (ringMuted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications,
                        notifFrac,
                        AudioManager.STREAM_NOTIFICATION,
                        enabled = !ringMuted,
                    ) { notifFrac = it }
                    if (ringMuted) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = "Unavailable because ring is muted",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    SheetRow("Alarm", Icons.Rounded.Alarm, alarmFrac, AudioManager.STREAM_ALARM) { alarmFrac = it }

                    if (activeApps.isNotEmpty()) {
                        Text(
                            text = "App Volumes",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        activeApps.forEach { app ->
                            M3EStreamRow(
                                label = app.appName,
                                icon = Icons.Rounded.MusicNote,
                                fraction = app.volume,
                                hapticsEnabled = hapticsEnabled,
                                onChange = { v -> PerAppVolumeManager.setAppVolume(this@VolumeOverlayService, app.packageName, v) },
                                onChangeFinished = {
                                    activeApps = PerAppVolumeManager.getActiveAudioApps(this@VolumeOverlayService)
                                },
                            )
                        }
                    }

                    if (showLiveCaption) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(88.dp)
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (liveCaptionOn) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceContainerLowest,
                                    )
                                    .clickable {
                                        if (hapticsEnabled) view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                        liveCaptionOn = !liveCaptionOn
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (liveCaptionOn) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff,
                                    contentDescription = "Live Caption",
                                    tint = if (liveCaptionOn) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Text(
                                text = "Live Caption",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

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

    /** One system-stream row: sets only this stream while dragging, syncs once on lift. */
    @Composable
    private fun SheetRow(
        label: String,
        icon: androidx.compose.ui.graphics.vector.ImageVector,
        fraction: Float,
        stream: Int,
        enabled: Boolean = true,
        setLocal: (Float) -> Unit,
    ) {
        M3EStreamRow(
            label = label,
            icon = icon,
            fraction = fraction,
            enabled = enabled,
            hapticsEnabled = hapticsEnabled,
            onChange = { f ->
                setLocal(f)
                setStreamFraction(stream, f)
            },
            onChangeFinished = { onStreamDragFinished() },
        )
    }

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        try { unregisterReceiver(volumeReceiver) } catch (_: IllegalArgumentException) {}
        removeOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        /** Set by the accessibility service when a hardware volume key opened the panel. */
        const val EXTRA_FROM_KEY = "from_key"
    }
}
