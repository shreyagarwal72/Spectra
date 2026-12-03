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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import app.spectra.tweaker.features.livecaption.AddonStatus
import app.spectra.tweaker.features.livecaption.CaptionAddonClient
import androidx.compose.runtime.collectAsState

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

    private var edge by mutableStateOf("right")
    private var blurEnabled by mutableStateOf(false)
    private var barBlurActive by mutableStateOf(false)
    private val blurListener = java.util.function.Consumer<Boolean> { enabled ->
        blurEnabled = enabled
        updateWindowParams()
    }
    private var activeStream by mutableIntStateOf(AudioManager.STREAM_MUSIC)
    private var activeFrac by mutableFloatStateOf(0.5f)
    private var draggingActive = false
    private var showAllStreams by mutableStateOf(true)
    private var panelStyle by mutableStateOf(VOLUME_STYLE_ANDROID_17)
    private var useDynamicColor by mutableStateOf(true)
    private var customColorHex by mutableStateOf("")
    private var hapticsEnabled by mutableStateOf(true)
    private var timeoutMs by mutableStateOf(2500L)

    private val volumeReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            if (composeView != null) syncStreamsFromAudioManager()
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
        blurEnabled = windowManager?.isCrossWindowBlurEnabled == true
        windowManager?.addCrossWindowBlurEnabledListener(mainExecutor, blurListener)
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

        panelStyle = AppPreferences.get(AppPreferences.VOLUME_STYLE, VOLUME_STYLE_ANDROID_17).first()
        edge = AppPreferences.get(AppPreferences.VOLUME_EDGE, "right").first()
        useDynamicColor = AppPreferences.get(AppPreferences.VOLUME_USE_DYNAMIC_COLOR, true).first()
        customColorHex = AppPreferences.get(AppPreferences.VOLUME_COLOR, "#D0BCFF").first()
        hapticsEnabled = AppPreferences.get(AppPreferences.VOLUME_HAPTICS, true).first()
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
        // The side slider never switches streams under a finger.
        if (!draggingActive) activeStream = currentStream()
        activeFrac = streamFraction(activeStream)
    }

    private fun currentStream(): Int = when {
        audioManager.mode == AudioManager.MODE_IN_CALL ||
            audioManager.mode == AudioManager.MODE_IN_COMMUNICATION -> AudioManager.STREAM_VOICE_CALL
        audioManager.mode == AudioManager.MODE_RINGTONE -> AudioManager.STREAM_RING
        audioManager.activePlaybackConfigurations.any {
            it.audioAttributes.usage == android.media.AudioAttributes.USAGE_ALARM
        } -> AudioManager.STREAM_ALARM
        else -> AudioManager.STREAM_MUSIC
    }

    private fun activeStreamIcon(): androidx.compose.ui.graphics.vector.ImageVector = when (activeStream) {
        AudioManager.STREAM_VOICE_CALL -> Icons.Rounded.Call
        AudioManager.STREAM_RING -> Icons.Rounded.Notifications
        AudioManager.STREAM_ALARM -> Icons.Rounded.Alarm
        else -> Icons.Rounded.MusicNote
    }

    private fun outputDeviceName(): String {
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val bt = devices.firstOrNull {
            it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                it.type == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == android.media.AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
        if (bt != null) return bt.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth"
        val wired = devices.firstOrNull {
            it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == android.media.AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (wired != null) return "Wired headphones"
        return "Phone speaker"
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
                    CompositionLocalProvider(
                        LocalVolumeBlur provides if (isExpanded) blurEnabled else barBlurActive,
                    ) {
                        M3EVolumeOverlayRoot()
                    }
                }
            }
        }
        composeView = view
        try {
            windowManager?.addView(view, buildLayoutParams())
            updateBarBlur()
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
            updateBarBlur()
        } catch (_: Exception) {
        }
    }

    /**
     * The collapsed bar blurs only the area under its pill, like the system panel. The expanded
     * sheet blurs the whole screen through its window flags instead.
     */
    private fun updateBarBlur() {
        val view = composeView ?: return
        if (isExpanded || !blurEnabled) {
            view.background = null
            barBlurActive = false
            return
        }
        if (view.background == null) {
            val barWidth = if (panelStyle == VOLUME_STYLE_ANDROID_15) ClassicBarWidth else BarWidth
            view.background = createPillBlur(
                view,
                radiusPx = dpToPx(BLUR_RADIUS_DP),
                cornerPx = barWidth.value * resources.displayMetrics.density / 2f,
            )
        }
        barBlurActive = view.background != null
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
            if (isExpanded) applyBlurBehind(windowManager, dpToPx(BLUR_RADIUS_DP))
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
        val captionOn by CaptionAddonClient.isRunning.collectAsState()
        M3EVolumeBar(
            captionOn = captionOn,
            onCaptionClick = { toggleCaption() },
            style = panelStyle,
            mediaFraction = activeFrac,
            ringerMode = ringerMode,
            hapticsEnabled = hapticsEnabled,
            activeStreamIcon = activeStreamIcon(),
            onMediaChange = { f ->
                draggingActive = true
                activeFrac = f
                setStreamFraction(activeStream, f)
            },
            onMediaChangeFinished = {
                draggingActive = false
                onStreamDragFinished()
            },
            onInteractionStart = { pauseHide() },
            onRingerClick = {
                cycleRingerMode()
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
        val classic = panelStyle == VOLUME_STYLE_ANDROID_15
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
                color = volumePanelColor(),
                tonalElevation = if (LocalVolumeBlur.current) 0.dp else 8.dp,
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (classic) Modifier
                                    .clip(RoundedCornerShape(28.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .padding(horizontal = 20.dp, vertical = 16.dp)
                                else Modifier,
                            ),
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
                                text = outputDeviceName().let { if (it == "Phone speaker") "This phone" else it },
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

                    if (classic) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                SheetRow("Media", Icons.Rounded.MusicNote, mediaFrac, AudioManager.STREAM_MUSIC) { mediaFrac = it }
                            }
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable { showAllStreams = !showAllStreams },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (showAllStreams) Icons.Rounded.ArrowDropDown else Icons.Rounded.ArrowDropUp,
                                    contentDescription = if (showAllStreams) "Show media only" else "Show all volumes",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                    } else {
                        SheetRow("Media", Icons.Rounded.MusicNote, mediaFrac, AudioManager.STREAM_MUSIC) { mediaFrac = it }
                    }
                    if (!classic || showAllStreams) {
                    SheetRow("Call", Icons.Rounded.Call, callFrac, AudioManager.STREAM_VOICE_CALL) { callFrac = it }
                    SheetRow(
                        "Ring",
                        when {
                            ringerMode == AudioManager.RINGER_MODE_VIBRATE -> Icons.Rounded.Vibration
                            ringMuted -> Icons.Rounded.NotificationsOff
                            else -> Icons.Rounded.NotificationsActive
                        },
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
                    if (ringMuted && !classic) {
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
                    }

                    if (!classic) {
                        Text(
                            text = outputDeviceName(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    VolumePanelExtras(
                        style = panelStyle,
                        hapticsEnabled = hapticsEnabled,
                        onLeave = {
                            removeOverlay()
                            stopSelf()
                        },
                    )
                    val captionOn by CaptionAddonClient.isRunning.collectAsState()
                    Column(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 148.dp, height = 56.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(
                                    if (captionOn) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceContainerLowest,
                                )
                                .clickable { toggleCaption() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                if (captionOn) Icons.Rounded.ClosedCaption else Icons.Rounded.ClosedCaptionOff,
                                contentDescription = "Live Caption",
                                tint = if (captionOn) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text("Live Caption", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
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
            style = panelStyle,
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

    private fun toggleCaption() {
        val context = this
        removeOverlay()
        if (CaptionAddonClient.verifyAddon(context) is AddonStatus.Ready) {
            CaptionAddonClient.toggle(context)
        } else {
            runCatching {
                context.startActivity(
                    Intent(context, app.spectra.tweaker.MainActivity::class.java)
                        .putExtra("route", "live_caption")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
        stopSelf()
    }

    private fun dpToPx(dp: Int): Int =
        (dp * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        try { unregisterReceiver(volumeReceiver) } catch (_: IllegalArgumentException) {}
        windowManager?.removeCrossWindowBlurEnabledListener(blurListener)
        removeOverlay()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val BLUR_RADIUS_DP = 32

        /** Set by the accessibility service when a hardware volume key opened the panel. */
        const val EXTRA_FROM_KEY = "from_key"
    }
}
