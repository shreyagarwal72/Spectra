// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.volume
import app.spectra.tweaker.ui.m3e.SpectraIcons

import app.spectra.tweaker.utils.SpectraSounds
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.graphics.Outline
import android.view.View
import android.view.ViewOutlineProvider
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.ArrowDropUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.ClosedCaptionOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Settings as SettingsIcon
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import android.view.animation.AccelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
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
    private var dismissJob: Job? = null
    /** True from the moment a dismiss starts until the window is gone, so a late timer cannot undo it. */
    private var dismissing = false
    /** True while a finger is on a slider; system volume broadcasts must not move the slider then. */
    private var userTouching = false
    private var lastDeniedToastAt = 0L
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
    /** 0 none, 1 side-bar pill, 2 docked sheet: which shape the window's blur layer currently has. */
    private var blurShape = 0
    private val blurListener = java.util.function.Consumer<Boolean> { enabled ->
        blurEnabled = enabled
        updateWindowParams()
    }
    private var activeStream by mutableIntStateOf(AudioManager.STREAM_MUSIC)
    private var activeFrac by mutableFloatStateOf(0.5f)
    private var draggingActive = false
    /** Extra controls (media keys, boost, DND, output, per-app, sleep). Closed unless the user opts in. */
    private var moreExpanded by mutableStateOf(false)
    private var moreByDefault by mutableStateOf(false)
    /** Drives the enter and exit animation; the window is removed once the exit has played. */
    private var shown by mutableStateOf(false)
    private var panelStyle by mutableStateOf(VOLUME_STYLE_ANDROID_17)
    private var useDynamicColor by mutableStateOf(true)
    private var customColorHex by mutableStateOf("")
    private var hapticsEnabled by mutableStateOf(true)
    private var timeoutMs by mutableStateOf(2500L)

    private val volumeReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            if (composeView != null && !userTouching) syncStreamsFromAudioManager()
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
        moreByDefault = AppPreferences.get(AppPreferences.VOLUME_MORE_OPTIONS, false).first()
        // A new key press or tile tap brings a panel that is on its way out back.
        dismissJob?.cancel()
        dismissing = false

        // The system applies the key press after our accessibility callback returns.
        if (fromKey) delay(80)
        syncStreamsFromAudioManager()

        if (composeView == null) {
            attachOverlay()
            // The whole window slides in, so the blur layer travels with the content.
            composeView?.let { v ->
                v.translationX = (if (edge == "left") -1f else 1f) * dpToPx(80)
                v.animate().translationX(0f).setDuration(260)
                    .setInterpolator(DecelerateInterpolator(1.6f)).start()
            }
        } else {
            // Shown again while it was leaving: bring it back.
            composeView?.let { v ->
                v.animate().cancel()
                v.translationX = 0f
                v.translationY = 0f
            }
            updateWindowParams()
        }
        shown = true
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
        AudioManager.STREAM_VOICE_CALL -> SpectraIcons.Call
        AudioManager.STREAM_RING -> SpectraIcons.Notifications
        AudioManager.STREAM_ALARM -> SpectraIcons.Alarm
        else -> SpectraIcons.MusicNote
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

    /** Number of real volume steps of a stream, so slider ticks land on actual steps. */
    private fun streamSteps(stream: Int): Int {
        val min = audioManager.getStreamMinVolume(stream)
        return (audioManager.getStreamMaxVolume(stream) - min).coerceAtLeast(1)
    }

    private fun setStreamFraction(stream: Int, fraction: Float) {
        val min = audioManager.getStreamMinVolume(stream)
        val max = audioManager.getStreamMaxVolume(stream).coerceAtLeast(min + 1)
        val target = (min + fraction.coerceIn(0f, 1f) * (max - min)).roundToInt().coerceIn(min, max)
        // Dragging fires many events per step; only touch the audio system when the step changes.
        if (audioManager.getStreamVolume(stream) == target) return
        try {
            audioManager.setStreamVolume(stream, target, 0)
        } catch (_: SecurityException) {
            // Ring and notification volume cannot change while the ringer is silent without DND access.
            val now = android.os.SystemClock.elapsedRealtime()
            if (now - lastDeniedToastAt < 3000L) return
            lastDeniedToastAt = now
            SpectraSounds.toastText(
                this,
                "Grant Do Not Disturb access to change this volume",
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }

    /** Called once when the finger lifts, so the sliders land on the real volume step. */
    private fun onStreamDragFinished() {
        syncStreamsFromAudioManager()
        scheduleHide(released = true)
    }

    private fun setRingerModeDirect(mode: Int) {
        if (mode == AudioManager.RINGER_MODE_SILENT) {
            val nm = getSystemService(NOTIFICATION_SERVICE) as? android.app.NotificationManager
            if (nm?.isNotificationPolicyAccessGranted != true) {
                SpectraSounds.toastText(
                    this,
                    "Grant Do Not Disturb access for Silent mode",
                    android.widget.Toast.LENGTH_SHORT,
                ).show()
                return
            }
        }
        try {
            audioManager.ringerMode = mode
        } catch (_: SecurityException) {
        }
        syncStreamsFromAudioManager()
    }

    private fun cycleRingerMode() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as? android.app.NotificationManager
        val dndGranted = nm?.isNotificationPolicyAccessGranted == true
        val next = when (ringerMode) {
            AudioManager.RINGER_MODE_NORMAL -> AudioManager.RINGER_MODE_VIBRATE
            AudioManager.RINGER_MODE_VIBRATE -> if (dndGranted) {
                AudioManager.RINGER_MODE_SILENT
            } else {
                SpectraSounds.toastText(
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
                        LocalVolumeBlur provides barBlurActive,
                    ) {
                        M3EVolumeOverlayRoot()
                    }
                }
            }
        }
        view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> v.invalidateOutline() }
        // The compact bar only covers its own pill, so a tap anywhere else arrives as ACTION_OUTSIDE.
        view.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_OUTSIDE) dismiss()
            false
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
        val systemDisabled = app.spectra.tweaker.features.controlcenter.CcSurfaceBlur.isSystemBlurDisabled(this)
        if (systemDisabled) {
            app.spectra.tweaker.features.controlcenter.CcSurfaceBlur.apply(view, 0)
            view.background = null
            view.clipToOutline = false
            view.outlineProvider = ViewOutlineProvider.BACKGROUND
            blurShape = 0
            barBlurActive = false
            return
        }
        val shape = if (isExpanded) 2 else 1
        val barWidth = if (panelStyle == VOLUME_STYLE_ANDROID_15) ClassicBarWidth else BarWidth
        val cornerPx = if (shape == 2) dpToPx(SHEET_CORNER_DP).toFloat() else barWidth.value * resources.displayMetrics.density / 2f
        val radiusPx = dpToPx(BLUR_RADIUS_DP)
        if (blurEnabled && (view.background == null || blurShape != shape)) {
            view.background = null
            view.background = if (shape == 2) {
                createShapedBlur(view, radiusPx, cornerPx, 0f)
            } else {
                createPillBlur(view, radiusPx = radiusPx, cornerPx = cornerPx)
            }
            blurShape = shape
        }
        val surfaceBlurOk = app.spectra.tweaker.features.controlcenter.CcSurfaceBlur.apply(view, radiusPx)
        barBlurActive = surfaceBlurOk || view.background != null
        if (barBlurActive) {
            // Cut the window itself to the pill or top-rounded sheet shape so live blur never bleeds outside.
            view.outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(v: View, outline: Outline) {
                    val extra = if (shape == 2) cornerPx.toInt() else 0
                    outline.setRoundRect(0, 0, v.width, v.height + extra, cornerPx)
                }
            }
            view.clipToOutline = true
        } else {
            view.clipToOutline = false
            view.outlineProvider = ViewOutlineProvider.BACKGROUND
        }
    }

    private fun buildLayoutParams(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

        // The open sheet is a window of its own size, docked to the bottom edge and full width, so
        // the system can blur exactly its area; the screen behind it is only dimmed.
        return WindowManager.LayoutParams(
            if (isExpanded) WindowManager.LayoutParams.MATCH_PARENT else WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                // The blur layers only draw in a hardware accelerated window.
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                // Taps outside arrive as ACTION_OUTSIDE. The compact bar lets them through to the
                // app underneath; the open sheet swallows them and closes.
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                (if (isExpanded) WindowManager.LayoutParams.FLAG_DIM_BEHIND
                else WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL),
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = if (isExpanded) Gravity.BOTTOM else {
                (if (edge == "left") Gravity.START else Gravity.END) or Gravity.CENTER_VERTICAL
            }
            x = if (isExpanded) 0 else dpToPx(12)
            y = 0
            if (isExpanded) {
                dimAmount = if (blurEnabled || barBlurActive) 0.22f else 0.34f
                applyBlurBehind(windowManager, dpToPx(BLUR_RADIUS_DP))
            }
        }
    }

    /**
     * [released] is true only when a finger actually lifted. A volume key press or a tile tap
     * while a finger is still down keeps the panel pinned and the slider under the finger.
     */
    private fun scheduleHide(released: Boolean = false) {
        if (released) userTouching = false
        if (dismissing || userTouching) return
        hideJob?.cancel()
        // Like the system panel: the compact bar leaves quickly, the open sheet waits a bit longer.
        val wait = if (isExpanded) (timeoutMs + 2000L).coerceAtLeast(4500L) else timeoutMs
        hideJob = scope.launch {
            delay(wait)
            dismiss()
        }
    }

    private fun pauseHide() {
        userTouching = true
        if (dismissing) return
        hideJob?.cancel()
    }

    /** Plays the exit animation, then removes the window. */
    private fun dismiss() {
        if (composeView == null) {
            stopSelf()
            return
        }
        if (dismissing) return
        dismissing = true
        hideJob?.cancel()
        composeView?.let { v ->
            val dx = if (isExpanded) 0f else (if (edge == "left") -1f else 1f) * (v.width + dpToPx(12))
            val dy = if (isExpanded) v.height.toFloat() else 0f
            v.animate().translationX(dx).translationY(dy).setDuration(EXIT_ANIMATION_MS)
                .setInterpolator(AccelerateInterpolator(1.4f)).start()
        }
        dismissJob = scope.launch {
            delay(EXIT_ANIMATION_MS)
            removeOverlay()
            stopSelf()
        }
    }

    private fun removeOverlay() {
        hideJob?.cancel()
        dismissJob?.cancel()
        dismissing = false
        userTouching = false
        composeView?.let {
            try { windowManager?.removeView(it) } catch (_: Exception) {}
        }
        composeView = null
        isExpanded = false
        moreExpanded = false
        shown = false
        blurShape = 0
    }

    @Composable
    private fun M3EVolumeOverlayRoot() {
        val expanded = isExpanded
        AnimatedVisibility(
            visible = shown,
            // The window animates itself so its blur layer moves with the content.
            enter = EnterTransition.None,
            exit = ExitTransition.None,
        ) {
            // The bar is replaced outright when the window turns into the docked sheet.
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
            steps = streamSteps(activeStream),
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
            onRingerModeSelect = { mode ->
                setRingerModeDirect(mode)
                scheduleHide()
            },
            onExpandClick = {
                moreExpanded = moreByDefault
                isExpanded = true
                // The window slides up with its blur layer, instead of content sliding inside a fixed blur.
                composeView?.translationY = dpToPx(56).toFloat()
                updateWindowParams()
                composeView?.animate()?.translationY(0f)?.setDuration(260)
                    ?.setInterpolator(DecelerateInterpolator(1.6f))?.start()
                scheduleHide()
            },
        )
    }

    @Composable
    private fun ExpandedVolumeSheet() {
        val classic = panelStyle == VOLUME_STYLE_ANDROID_15
        val ringMuted = ringerMode != AudioManager.RINGER_MODE_NORMAL
        val captionOn by CaptionAddonClient.isRunning.collectAsState()
        val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val maxSheetHeight = (LocalConfiguration.current.screenHeightDp * (if (isLandscape) 0.92f else 0.84f)).dp
        val sheetShape = RoundedCornerShape(topStart = SHEET_CORNER_DP.dp, topEnd = SHEET_CORNER_DP.dp)

        // Overlay windows often report no insets to Compose, so the real ones are read from the
        // window manager too and the larger value wins on each side.
        val density = LocalDensity.current
        val layoutDirection = LocalLayoutDirection.current
        val composeInsets = WindowInsets.systemBars
        val realInsets = remember { overlayInsetsPx() }
        val padStart = with(density) { maxOf(composeInsets.getLeft(density, layoutDirection), realInsets.left).toDp() }
        val padTop = with(density) { maxOf(composeInsets.getTop(density), realInsets.top).toDp() }
        val padEnd = with(density) { maxOf(composeInsets.getRight(density, layoutDirection), realInsets.right).toDp() }
        val padBottom = with(density) { maxOf(composeInsets.getBottom(density), realInsets.bottom).toDp() }

        val scrollState = rememberScrollState()

        // The window itself is the frosted panel (blur layer and rounded outline are set on the
        // view), docked to the bottom edge; this surface only tints it.
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
        Surface(
            shape = sheetShape,
            color = volumePanelColor(),
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isLandscape) 640.dp else 560.dp)
                .heightIn(max = maxSheetHeight)
                // Any touch keeps the panel open; it starts counting down again once the finger lifts.
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        var down = false
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val pressed = event.changes.any { it.pressed }
                            if (pressed && !down) pauseHide()
                            if (!pressed && down) scheduleHide(released = true)
                            down = pressed
                        }
                    }
                }
                .pointerInput(scrollState) {
                    var total = 0f
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = { if (scrollState.value == 0 && total > 42.dp.toPx()) dismiss() },
                        onDragCancel = {},
                        onVerticalDrag = { _, amount -> if (scrollState.value == 0 && amount > 0f) total += amount },
                    )
                }
                .pointerInput(Unit) { detectTapGestures { /* consume */ } },
        ) {
                Column(modifier = Modifier.animateContentSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(scrollState)
                        .padding(start = 24.dp + padStart, end = 24.dp + padEnd, top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(if (classic) 12.dp else 10.dp),
                ) {
                    // Pixel top drag handle
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .width(32.dp)
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .clickable {
                                runCatching {
                                    startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                                removeOverlay()
                                stopSelf()
                            }
                            .then(
                                if (classic) Modifier
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (LocalVolumeBlur.current) 0.5f else 1f))
                                    .padding(horizontal = 20.dp, vertical = 14.dp)
                                else Modifier.padding(vertical = 4.dp),
                            ),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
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
                                maxLines = 1,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(if (classic) 40.dp else 56.dp)
                                .clip(if (classic) CircleShape else RoundedCornerShape(20.dp))
                                .background(if (classic) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = SpectraIcons.Smartphone,
                                contentDescription = null,
                                tint = if (classic) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }

                    if (classic) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                SheetRow("Media", SpectraIcons.MusicNote, mediaFrac, AudioManager.STREAM_MUSIC) { mediaFrac = it }
                            }
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable { moreExpanded = !moreExpanded },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (moreExpanded) SpectraIcons.ArrowDropUp else SpectraIcons.ArrowDropDown,
                                    contentDescription = if (moreExpanded) "Show fewer options" else "Show more options",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(modifier = Modifier.weight(1f)) {
                                SheetRow("Media", SpectraIcons.MusicNote, mediaFrac, AudioManager.STREAM_MUSIC) { mediaFrac = it }
                            }
                            // Sits level with the track, under the label.
                            M3EChevronButton(
                                expanded = moreExpanded,
                                hapticsEnabled = hapticsEnabled,
                                onClick = { moreExpanded = !moreExpanded },
                                modifier = Modifier.padding(top = 20.dp),
                            )
                        }
                    }

                    if (!classic || moreExpanded) {
                        if (isLandscape) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.weight(1f)) {
                                    SheetRow("Call", SpectraIcons.Call, callFrac, AudioManager.STREAM_VOICE_CALL) { callFrac = it }
                                }
                                Box(Modifier.weight(1f)) {
                                    SheetRow(
                                        "Ring",
                                        when {
                                            ringerMode == AudioManager.RINGER_MODE_VIBRATE -> SpectraIcons.Vibration
                                            ringMuted -> SpectraIcons.NotificationsOff
                                            else -> SpectraIcons.NotificationsActive
                                        },
                                        ringFrac,
                                        AudioManager.STREAM_RING,
                                    ) { ringFrac = it }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(Modifier.weight(1f)) {
                                    SheetRow(
                                        "Notification",
                                        if (ringMuted) SpectraIcons.NotificationsOff else SpectraIcons.Notifications,
                                        notifFrac,
                                        AudioManager.STREAM_NOTIFICATION,
                                        enabled = !ringMuted,
                                    ) { notifFrac = it }
                                }
                                Box(Modifier.weight(1f)) {
                                    SheetRow("Alarm", SpectraIcons.Alarm, alarmFrac, AudioManager.STREAM_ALARM) { alarmFrac = it }
                                }
                            }
                        } else {
                            SheetRow("Call", SpectraIcons.Call, callFrac, AudioManager.STREAM_VOICE_CALL) { callFrac = it }
                            SheetRow(
                                "Ring",
                                when {
                                    ringerMode == AudioManager.RINGER_MODE_VIBRATE -> SpectraIcons.Vibration
                                    ringMuted -> SpectraIcons.NotificationsOff
                                    else -> SpectraIcons.NotificationsActive
                                },
                                ringFrac,
                                AudioManager.STREAM_RING,
                            ) { ringFrac = it }
                            SheetRow(
                                "Notification",
                                if (ringMuted) SpectraIcons.NotificationsOff else SpectraIcons.Notifications,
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
                                        SpectraIcons.Info,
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
                            SheetRow("Alarm", SpectraIcons.Alarm, alarmFrac, AudioManager.STREAM_ALARM) { alarmFrac = it }
                        }
                    }

                    AnimatedVisibility(
                        visible = moreExpanded,
                        enter = expandVertically(tween(240)) + fadeIn(tween(200)),
                        exit = shrinkVertically(tween(200)) + fadeOut(tween(120)),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = outputDeviceName(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            VolumePanelExtras(
                                style = panelStyle,
                                hapticsEnabled = hapticsEnabled,
                                onLeave = {
                                    removeOverlay()
                                    stopSelf()
                                },
                            )
                        }
                    }

                }
                // Settings and Done stay in view however long the sliders get.
                Box(modifier = Modifier.padding(start = 24.dp + padStart, end = 24.dp + padEnd, top = 12.dp, bottom = 20.dp + padBottom)) {
                    if (!classic) {
                        M3EOfficialActions(
                            captionOn = captionOn,
                            hapticsEnabled = hapticsEnabled,
                            onDeviceSettings = {
                                val intent = Intent(Settings.Panel.ACTION_VOLUME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                val started = runCatching { startActivity(intent) }.isSuccess
                                if (!started) {
                                    runCatching { startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                }
                                removeOverlay()
                                stopSelf()
                            },
                            onCaption = { toggleCaption() },
                            onSettings = {
                                runCatching { startActivity(Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                removeOverlay()
                                stopSelf()
                            },
                            onDone = { dismiss() },
                        )
                    } else M3EConnectedActions(
                        hapticsEnabled = hapticsEnabled,
                        items = listOf(
                            M3EActionItem(
                                label = "Settings",
                                icon = SpectraIcons.SettingsIcon,
                                contentDescription = "Sound settings",
                                onClick = {
                                    val intent = Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { startActivity(intent) }
                                    removeOverlay()
                                    stopSelf()
                                },
                            ),
                            M3EActionItem(
                                label = null,
                                icon = if (captionOn) SpectraIcons.ClosedCaption else SpectraIcons.ClosedCaptionOff,
                                contentDescription = if (captionOn) "Stop Live Caption" else "Start Live Caption",
                                selected = captionOn,
                                weight = 0.55f,
                                onClick = { toggleCaption() },
                            ),
                            M3EActionItem(
                                label = "Done",
                                icon = SpectraIcons.Check,
                                contentDescription = "Done",
                                emphasized = true,
                                onClick = { dismiss() },
                            ),
                        ),
                    )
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
            steps = streamSteps(stream),
            hapticsEnabled = hapticsEnabled,
            onChange = { f ->
                setLocal(f)
                setStreamFraction(stream, f)
            },
            onChangeFinished = { onStreamDragFinished() },
            onInteractionStart = { pauseHide() },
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

    /** System bar and cut-out insets of the display, for overlay windows that get none from Compose. */
    private fun overlayInsetsPx(): android.graphics.Insets = runCatching {
        val types = android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout()
        windowManager!!.currentWindowMetrics.windowInsets.getInsetsIgnoringVisibility(types)
    }.getOrDefault(android.graphics.Insets.NONE)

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
        private const val SHEET_CORNER_DP = 32
        private const val EXIT_ANIMATION_MS = 220L

        /** Set by the accessibility service when a hardware volume key opened the panel. */
        const val EXTRA_FROM_KEY = "from_key"
    }
}
