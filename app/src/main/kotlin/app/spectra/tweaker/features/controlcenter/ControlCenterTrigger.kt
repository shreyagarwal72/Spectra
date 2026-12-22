// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import rikka.shizuku.Shizuku
import kotlin.math.abs

object CcDebugState {
    val savedZoneSide = MutableStateFlow(CcPrefs.ZONE_SPLIT)
    val zoneWindowAdded = MutableStateFlow(false)
    val lastPullStartPanel = MutableStateFlow("None")
    val debugLogEnabled = MutableStateFlow(false)
    val lastFirstFrameMs = MutableStateFlow(-1L)
    val lastLongestPullGapMs = MutableStateFlow(-1L)
    val blurPath = MutableStateFlow("Unknown")
    val passThroughStatus = MutableStateFlow("Off")
    val passThroughActive = MutableStateFlow(false)
    val suppressStatus = MutableStateFlow("Off")
    val unmappedTileSpecs = MutableStateFlow<List<String>>(emptyList())

    // Phase 0 diagnostic counters
    val stripTouchesSeen = MutableStateFlow(0)
    val stripTouchesRejected = MutableStateFlow(0)
    val lastSystemUiEvent = MutableStateFlow("None")
    val zoneBoundsText = MutableStateFlow("Unknown")
    val crossWindowBlurEnabled = MutableStateFlow(false)

    @Volatile var lastActionDownUptimeMs: Long = 0L
}

/** Receives a pull-down that starts in the edge zone or Shizuku input monitor. */
interface CcGestureSink {
    /** A finger touched the edge zone. */
    fun onTouchDown(panel: Int) {}

    /** The touch ended without becoming a pull. */
    fun onTouchAbandoned() {}

    /** A downward pull began. [panel] is a ControlCenterController.PANEL_* value. Return false if it cannot be shown. */
    fun onPullStart(panel: Int): Boolean

    /** [dyPx] is how far the finger has moved down since DOWN (with initial ease-in). */
    fun onPullProgress(dyPx: Float)

    /** [velocityY] is in px/s, positive = downward. */
    fun onPullEnd(velocityY: Float, distancePx: Float = 0f, durationMs: Long = 0L)
}

/**
 * Classifies SystemUI window events into [ShadeKind.QUICK_SETTINGS], [ShadeKind.NOTIFICATION_SHADE],
 * or [ShadeKind.NONE].
 *
 * Uses a Pixel / AOSP / OEM class and resource-id allow-list first, then falls back to localized
 * text or user-supplied [keyword].
 */
object CcShadeDetector {
    enum class ShadeKind { NONE, NOTIFICATION_SHADE, QUICK_SETTINGS }

    private val qsIdentifiers = listOf(
        "quick settings",
        "quicksettings",
        "qspanel",
        "qs_panel",
        "quick_settings_panel",
        "qs_container",
        "qs_frame",
        "control center",
        "controlcenter",
        "control_center",
        "oplus_qs",
    )

    private val notifIdentifiers = listOf(
        "notification shade",
        "notificationshade",
        "notification_shade",
        "notification_panel",
        "notificationpanel",
        "notification_stack_scroller",
        "shade_window",
    )

    fun classify(
        pkg: String?,
        cls: String?,
        text: String,
        viewId: String? = null,
        keyword: String = "",
    ): ShadeKind {
        if (pkg.isNullOrBlank() || !pkg.contains("systemui", ignoreCase = true)) {
            return ShadeKind.NONE
        }
        val haystack = buildString {
            if (!cls.isNullOrBlank()) append(cls).append(' ')
            if (!viewId.isNullOrBlank()) append(viewId).append(' ')
            if (text.isNotBlank()) append(text)
        }.lowercase()

        val custom = keyword.trim().lowercase()
        if (custom.isNotEmpty() && haystack.contains(custom)) {
            return ShadeKind.QUICK_SETTINGS
        }
        if (qsIdentifiers.any { haystack.contains(it) }) {
            return ShadeKind.QUICK_SETTINGS
        }
        // Lock screen (keyguard) windows carry the same notification-panel ids as the real shade.
        if (haystack.contains("keyguard") || haystack.contains("lockscreen") || haystack.contains("lock_screen")) {
            return ShadeKind.NONE
        }
        if (notifIdentifiers.any { haystack.contains(it) } ||
            haystack.trim() == "notifications" ||
            haystack.contains("notifications ")
        ) {
            return ShadeKind.NOTIFICATION_SHADE
        }
        return ShadeKind.NONE
    }

    fun isQuickSettings(pkg: String?, cls: String?, text: String, keyword: String): Boolean =
        classify(pkg, cls, text, null, keyword) == ShadeKind.QUICK_SETTINGS
}

/**
 * A thin invisible strip along the top edge (split left/right by default).
 *
 * A downward swipe that starts on it pulls the Spectra panel down, following the finger.
 * Non-pull taps are optionally replayed underneath via [onReplayTap] (Accessibility gesture
 * dispatch) so status-bar icons and heads-up notifications remain reachable in Tier A.
 */
class ControlCenterEdgeZone(
    private val context: Context,
    private val sink: CcGestureSink,
    private val onReplayTap: ((x: Float, y: Float, onDone: () -> Unit) -> Unit)? = null,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val keyguard = context.getSystemService(KeyguardManager::class.java)
    private val handler = Handler(Looper.getMainLooper())

    private var view: ZoneView? = null
    private var side = CcPrefs.ZONE_SPLIT
    private var widthFraction = 0.5f
    private var heightScale = 1f
    private var allowLocked = false
    private var fullscreen = false
    private var replayUntouchable = false
    private var receiverRegistered = false

    private val lockReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context?, intent: Intent?) {
            // The keyguard state settles a moment after these broadcasts.
            handler.postDelayed({ applyTouchable() }, 200L)
        }
    }

    private val relayout = Runnable { place() }

    fun show(side: String, widthFraction: Float, allowLocked: Boolean, heightScale: Float = 1f) {
        this.side = side
        this.widthFraction = widthFraction.coerceIn(0.2f, 1f)
        this.heightScale = heightScale.coerceIn(0.5f, 1.5f)
        this.allowLocked = allowLocked
        CcDebugState.savedZoneSide.value = side
        CcDebugState.crossWindowBlurEnabled.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            windowManager.isCrossWindowBlurEnabled
        } else false
        if (view == null) {
            val v = ZoneView(
                context = context,
                sink = sink,
                getConfig = { buildTriggerConfig() },
                onConfig = { handler.post(relayout) },
                onStatusBarVisibility = { visible -> setFullscreen(!visible) },
                onTapReplay = { x, y -> replayTap(x, y) },
            )
            val lp = buildParams()
            try {
                windowManager.addView(v, lp)
                view = v
                CcDebugState.zoneWindowAdded.value = true
                updateBoundsDebug(lp)
            } catch (_: Exception) {
                CcDebugState.zoneWindowAdded.value = false
                return
            }
        } else {
            CcDebugState.zoneWindowAdded.value = true
            place()
        }
        registerReceiver()
        applyTouchable()
    }

    /** Shrinks the zone to a thin 6dp top handle in fullscreen/immersive apps so it never blocks app UI. */
    fun setFullscreen(isFullscreen: Boolean) {
        if (fullscreen == isFullscreen) return
        fullscreen = isFullscreen
        handler.post(relayout)
    }

    fun hide() {
        handler.removeCallbacksAndMessages(null)
        replayUntouchable = false
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(lockReceiver) }
            receiverRegistered = false
        }
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        CcDebugState.zoneWindowAdded.value = false
        CcDebugState.zoneBoundsText.value = "Hidden"
    }

    private fun replayTap(x: Float, y: Float) {
        val replay = onReplayTap ?: return
        replayUntouchable = true
        applyTouchable()
        var restored = false
        val restore = {
            if (!restored) {
                restored = true
                replayUntouchable = false
                applyTouchable()
            }
        }
        handler.postDelayed(restore, 300L)
        replay(x, y) {
            handler.post(restore)
        }
    }

    private fun registerReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(lockReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(lockReceiver, filter)
            }
            receiverRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun screenWidthPx(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        windowManager.currentWindowMetrics.bounds.width()
    } else {
        context.resources.displayMetrics.widthPixels
    }

    fun buildTriggerConfig(): CcTriggerConfig {
        val screenWidth = screenWidthPx()
        val minEdgePx = (48f * context.resources.displayMetrics.density).toInt()
        return CcTriggerConfig(
            side = side,
            widthFraction = widthFraction,
            edgeHeightPx = maxOf(statusBarHeightPx(), minEdgePx),
            screenWidthPx = screenWidth,
            touchSlopPx = ViewConfiguration.get(context).scaledTouchSlop.toFloat(),
        )
    }

    private fun statusBarHeightPx(): Int {
        val insetsTop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                windowManager.currentWindowMetrics.windowInsets
                    .getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
            }.getOrDefault(0)
        } else 0
        val res = context.resources
        val px = if (insetsTop > 0) insetsTop else {
            val id = res.getIdentifier("status_bar_height", "dimen", "android")
            if (id > 0) res.getDimensionPixelSize(id) else 0
        }
        if (fullscreen) {
            return (20f * res.displayMetrics.density).toInt().coerceAtLeast(1)
        }
        val base = if (px > 0) px else (24f * res.displayMetrics.density).toInt()
        return (base * heightScale).toInt().coerceAtLeast((6f * res.displayMetrics.density).toInt())
    }

    private fun buildParams(): WindowManager.LayoutParams {
        val screenWidth = screenWidthPx()
        val width = if (side == CcPrefs.ZONE_FULL || side == CcPrefs.ZONE_SPLIT) WindowManager.LayoutParams.MATCH_PARENT
        else (screenWidth * widthFraction).toInt()
        return WindowManager.LayoutParams(
            width,
            statusBarHeightPx(),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or (if (side == CcPrefs.ZONE_LEFT || side == CcPrefs.ZONE_SPLIT) Gravity.START else Gravity.END)
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            title = "SpectraControlCenterEdge"
        }
    }

    /** Re-sizes the strip (rotation, settings change) while keeping the locked/unlocked state. */
    private fun place() {
        val v = view ?: return
        val lp = buildParams()
        val current = v.layoutParams as? WindowManager.LayoutParams
        if (current != null && current.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0) {
            lp.flags = lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        runCatching { windowManager.updateViewLayout(v, lp) }
        updateBoundsDebug(lp)
    }

    private fun applyTouchable() {
        val v = view ?: return
        val lp = v.layoutParams as? WindowManager.LayoutParams ?: return
        val blocked = replayUntouchable || (!allowLocked && keyguard.isKeyguardLocked)
        val isBlocked = lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0
        if (blocked == isBlocked) return
        lp.flags = if (blocked) lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        runCatching { windowManager.updateViewLayout(v, lp) }
        updateBoundsDebug(lp)
    }

    private fun updateBoundsDebug(lp: WindowManager.LayoutParams) {
        val wStr = if (lp.width == WindowManager.LayoutParams.MATCH_PARENT) "MATCH" else "${lp.width}px"
        val touchable = lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE == 0
        CcDebugState.zoneBoundsText.value = "${wStr}x${lp.height}px touch=$touchable fs=$fullscreen"
    }

    private class ZoneView(
        context: Context,
        private val sink: CcGestureSink,
        private val getConfig: () -> CcTriggerConfig,
        private val onConfig: () -> Unit,
        private val onStatusBarVisibility: (Boolean) -> Unit,
        private val onTapReplay: (x: Float, y: Float) -> Unit,
    ) : View(context) {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
        private var downX = 0f
        private var downY = 0f
        private var downTimeMs = 0L
        private var tracker: VelocityTracker? = null

        private val recognizer = CcPullRecognizer(object : CcPullRecognizer.Listener {
            override fun onTouchDown(panel: Int) {
                sink.onTouchDown(panel)
            }

            override fun onPullStart(panel: Int): Boolean = sink.onPullStart(panel)

            override fun onPullProgress(dyPx: Float) {
                sink.onPullProgress(dyPx)
            }

            override fun onPullEnd(velocityY: Float, distancePx: Float, durationMs: Long) {
                sink.onPullEnd(velocityY, distancePx, durationMs)
            }

            override fun onTouchAbandoned(rejected: Boolean) {
                if (rejected) {
                    CcDebugState.stripTouchesRejected.value = CcDebugState.stripTouchesRejected.value + 1
                }
                sink.onTouchAbandoned()
            }
        })

        override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
            // Do not shrink the strip from overlay window insets: on OEM ROMs (e.g. realmeUI/ColorOS),
            // TYPE_ACCESSIBILITY_OVERLAY receives statusBars=invisible even when the status bar is visible,
            // which falsely shrinks the zone to 6dp (18px) and makes swipes miss it.
            return super.onApplyWindowInsets(insets)
        }

        override fun onDetachedFromWindow() {
            super.onDetachedFromWindow()
            tracker?.recycle()
            tracker = null
        }

        override fun onConfigurationChanged(newConfig: Configuration?) {
            super.onConfigurationChanged(newConfig)
            onConfig()
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    downTimeMs = e.eventTime
                    CcDebugState.lastActionDownUptimeMs = e.eventTime
                    CcDebugState.stripTouchesSeen.value = CcDebugState.stripTouchesSeen.value + 1
                    tracker?.recycle()
                    tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                    recognizer.onDown(
                        x = e.rawX,
                        y = e.rawY,
                        eventTimeMs = e.eventTime,
                        cfg = getConfig(),
                        requireEdgeBounds = false,
                    )
                    return true
                }
                MotionEvent.ACTION_POINTER_DOWN -> {
                    recognizer.onPointerDown(e.pointerCount)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    tracker?.addMovement(e)
                    recognizer.onMove(e.rawX, e.rawY, e.eventTime, slop)
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    tracker?.addMovement(e)
                    tracker?.computeCurrentVelocity(1000)
                    val trackerVy = tracker?.yVelocity ?: 0f
                    tracker?.recycle()
                    tracker = null
                    val wasPulling = recognizer.isPulling
                    val isCancel = e.actionMasked == MotionEvent.ACTION_CANCEL
                    recognizer.onUpOrCancel(
                        x = e.rawX,
                        y = e.rawY,
                        eventTimeMs = e.eventTime,
                        isCancel = isCancel,
                        touchSlopPx = slop,
                        velocityOverrideY = trackerVy,
                    )
                    if (!wasPulling && !isCancel) {
                        val dist = maxOf(abs(e.rawX - downX), abs(e.rawY - downY))
                        val dur = e.eventTime - downTimeMs
                        if (dist < slop * 0.6f && dur < 350L) {
                            onTapReplay(downX, downY)
                        }
                    }
                    return true
                }
            }
            return super.onTouchEvent(e)
        }
    }
}

/**
 * Manages [CcShadeSuppressService] in the Shizuku shell-uid process to disable the system
 * notification shade and Quick Settings via `IStatusBarService` while Control Center is active.
 */
object CcShadeSuppressor {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val clientDeathToken = android.os.Binder()
    private var serviceBinder: IBinder? = null
    private var bound = false
    private var desiredSuppressed = false
    private var conn: ServiceConnection? = null
    private val bindTimeoutRunnable = Runnable {
        if (bound && serviceBinder == null) {
            CcDebugState.suppressStatus.value = "Error (bind timeout)"
        }
    }

    private fun userServiceArgs(context: Context): Shizuku.UserServiceArgs =
        Shizuku.UserServiceArgs(
            ComponentName(context.applicationContext, CcShadeSuppressService::class.java),
        )
            .daemon(false)
            .processNameSuffix("cc_suppress")
            .debuggable(app.spectra.tweaker.BuildConfig.DEBUG)
            .version(app.spectra.tweaker.BuildConfig.VERSION_CODE)

    fun sync(context: Context, shouldSuppress: Boolean) {
        desiredSuppressed = shouldSuppress
        if (!shouldSuppress) {
            if (bound || serviceBinder != null) {
                sendSuppressed(false)
                stop(context)
            } else {
                killOrphanedSuppressProcesses()
            }
            CcDebugState.suppressStatus.value = "Off"
            return
        }
        if (!app.spectra.tweaker.shizuku.ShizukuManager.isShizukuReady()) {
            stop(context)
            CcDebugState.suppressStatus.value = "Off (Shizuku not ready)"
            return
        }
        if (serviceBinder != null) {
            sendSuppressed(true)
            return
        }
        if (bound) return

        val args = userServiceArgs(context)

        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                mainHandler.removeCallbacks(bindTimeoutRunnable)
                serviceBinder = service
                if (service == null) {
                    CcDebugState.suppressStatus.value = "Error (null binder)"
                    return
                }
                sendSuppressed(desiredSuppressed)
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                mainHandler.removeCallbacks(bindTimeoutRunnable)
                serviceBinder = null
                bound = false
                CcDebugState.suppressStatus.value = "Off (disconnected)"
            }

            override fun onBindingDied(name: ComponentName?) {
                mainHandler.removeCallbacks(bindTimeoutRunnable)
                serviceBinder = null
                bound = false
                CcDebugState.suppressStatus.value = "Error (binding died)"
            }
        }
        conn = connection
        try {
            Shizuku.bindUserService(args, connection)
            bound = true
            CcDebugState.suppressStatus.value = "Binding..."
            mainHandler.removeCallbacks(bindTimeoutRunnable)
            mainHandler.postDelayed(bindTimeoutRunnable, 5_000L)
        } catch (t: Throwable) {
            conn = null
            bound = false
            CcDebugState.suppressStatus.value = "Error (${t.javaClass.simpleName})"
        }
    }

    private fun sendSuppressed(suppressed: Boolean) {
        val b = serviceBinder ?: return
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(CcShadeSuppressService.DESCRIPTOR)
            data.writeInt(if (suppressed) 1 else 0)
            data.writeStrongBinder(clientDeathToken)
            b.transact(CcShadeSuppressService.TRANSACTION_SET_SUPPRESSED, data, reply, 0)
            reply.readException()
            val ok = reply.readInt() == 1
            val detail = reply.readString().orEmpty()
            CcDebugState.suppressStatus.value = if (ok) detail else "Error ($detail)"
        } catch (t: Throwable) {
            CcDebugState.suppressStatus.value = "Error (${t.javaClass.simpleName})"
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    fun stop(context: Context) {
        mainHandler.removeCallbacks(bindTimeoutRunnable)
        if (serviceBinder != null) sendSuppressed(false)
        serviceBinder = null
        val c = conn
        conn = null
        if (bound && c != null) {
            runCatching { Shizuku.unbindUserService(userServiceArgs(context), c, true) }
        }
        bound = false
        desiredSuppressed = false
        killOrphanedSuppressProcesses()
    }

    private fun killOrphanedSuppressProcesses() {
        if (!app.spectra.tweaker.shizuku.ShizukuManager.isReady()) return
        Thread {
            runCatching {
                app.spectra.tweaker.shizuku.ShizukuProcessHelper.runCommand(
                    "for p in \$(ps -A -o PID,NAME | awk '/com\\.spectra\\.tweaker:cc_suppress/{print \$1}'); do kill -9 \$p; done",
                )
            }
        }.start()
    }
}

/**
 * Shizuku `InputMonitor` trigger (Tier S).
 *
 * Binds [CcInputMonitorService] in the shell-uid process, streams top-edge pulls over one-way
 * binder callbacks into [CcGestureSink], and sets [CcDebugState.passThroughActive] when live.
 * Automatically falls back to [ControlCenterEdgeZone] when unavailable or disconnected.
 */
object CcPassThroughTrigger {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val clientDeathToken = android.os.Binder()
    private var serviceBinder: IBinder? = null
    private var bound = false
    private var conn: ServiceConnection? = null
    @Volatile private var sink: CcGestureSink? = null
    @Volatile private var lastConfig: CcTriggerConfig? = null
    @Volatile private var lastActive = false

    private val bindTimeoutRunnable = Runnable {
        if (bound && serviceBinder == null) {
            CcDebugState.passThroughActive.value = false
            CcDebugState.passThroughStatus.value = "Fallback (bind timeout)"
        }
    }

    private val callback = object : Binder() {
        override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
            when (code) {
                CcInputMonitorService.CB_ON_STATUS -> {
                    data.enforceInterface(CcInputMonitorService.CALLBACK_DESCRIPTOR)
                    val ok = data.readInt() == 1
                    val detail = data.readString().orEmpty()
                    CcDebugState.passThroughActive.value = ok
                    CcDebugState.passThroughStatus.value = if (ok) detail else "Fallback ($detail)"
                    return true
                }
                CcInputMonitorService.CB_ON_PULL_START -> {
                    data.enforceInterface(CcInputMonitorService.CALLBACK_DESCRIPTOR)
                    val panel = data.readInt()
                    mainHandler.post {
                        CcDebugState.lastActionDownUptimeMs = android.os.SystemClock.uptimeMillis()
                        sink?.onPullStart(panel)
                    }
                    return true
                }
                CcInputMonitorService.CB_ON_PULL_PROGRESS -> {
                    data.enforceInterface(CcInputMonitorService.CALLBACK_DESCRIPTOR)
                    val dyPx = data.readFloat()
                    mainHandler.post { sink?.onPullProgress(dyPx) }
                    return true
                }
                CcInputMonitorService.CB_ON_PULL_END -> {
                    data.enforceInterface(CcInputMonitorService.CALLBACK_DESCRIPTOR)
                    val velocityY = data.readFloat()
                    val distancePx = data.readFloat()
                    val durationMs = data.readLong()
                    mainHandler.post { sink?.onPullEnd(velocityY, distancePx, durationMs) }
                    return true
                }
            }
            return super.onTransact(code, data, reply, flags)
        }
    }

    fun sync(
        context: Context,
        enabled: Boolean,
        gestureSink: CcGestureSink,
        config: CcTriggerConfig,
        active: Boolean,
    ) {
        sink = gestureSink
        lastConfig = config
        lastActive = active
        if (!enabled) {
            stop(context)
            CcDebugState.passThroughStatus.value = "Off"
            return
        }
        if (!app.spectra.tweaker.shizuku.ShizukuManager.isShizukuReady()) {
            stop(context)
            CcDebugState.passThroughStatus.value = "Fallback (Shizuku not ready)"
            return
        }
        if (serviceBinder != null) {
            sendConfig(serviceBinder!!, config, active)
            return
        }
        if (bound) return

        val args = Shizuku.UserServiceArgs(
            ComponentName(context.applicationContext, CcInputMonitorService::class.java),
        )
            .daemon(false)
            .processNameSuffix("cc_input")
            .debuggable(app.spectra.tweaker.BuildConfig.DEBUG)
            .version(app.spectra.tweaker.BuildConfig.VERSION_CODE)

        val connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                mainHandler.removeCallbacks(bindTimeoutRunnable)
                serviceBinder = service
                if (service == null) {
                    CcDebugState.passThroughActive.value = false
                    CcDebugState.passThroughStatus.value = "Fallback (null binder)"
                    return
                }
                val cfg = lastConfig ?: config
                val data = Parcel.obtain()
                val reply = Parcel.obtain()
                try {
                    data.writeInterfaceToken(CcInputMonitorService.DESCRIPTOR)
                    data.writeStrongBinder(callback)
                    writeConfig(data, cfg, lastActive)
                    service.transact(CcInputMonitorService.TRANSACTION_START, data, reply, 0)
                    reply.readException()
                } catch (t: Throwable) {
                    CcDebugState.passThroughActive.value = false
                    CcDebugState.passThroughStatus.value = "Fallback (${t.javaClass.simpleName})"
                } finally {
                    data.recycle()
                    reply.recycle()
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                mainHandler.removeCallbacks(bindTimeoutRunnable)
                serviceBinder = null
                bound = false
                CcDebugState.passThroughActive.value = false
                CcDebugState.passThroughStatus.value = "Fallback (disconnected)"
            }

            override fun onBindingDied(name: ComponentName?) {
                mainHandler.removeCallbacks(bindTimeoutRunnable)
                serviceBinder = null
                bound = false
                CcDebugState.passThroughActive.value = false
                CcDebugState.passThroughStatus.value = "Fallback (binding died)"
            }
        }
        conn = connection
        try {
            Shizuku.bindUserService(args, connection)
            bound = true
            CcDebugState.passThroughStatus.value = "Probing..."
            mainHandler.removeCallbacks(bindTimeoutRunnable)
            mainHandler.postDelayed(bindTimeoutRunnable, 5_000L)
        } catch (t: Throwable) {
            conn = null
            bound = false
            CcDebugState.passThroughActive.value = false
            CcDebugState.passThroughStatus.value = "Fallback (${t.javaClass.simpleName})"
        }
    }

    private fun writeConfig(data: Parcel, cfg: CcTriggerConfig, active: Boolean) {
        data.writeString(cfg.side)
        data.writeFloat(cfg.widthFraction)
        data.writeInt(cfg.edgeHeightPx)
        data.writeInt(cfg.screenWidthPx)
        data.writeFloat(cfg.touchSlopPx)
        data.writeInt(if (active) 1 else 0)
    }

    private fun sendConfig(binder: IBinder, cfg: CcTriggerConfig, active: Boolean) {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(CcInputMonitorService.DESCRIPTOR)
            writeConfig(data, cfg, active)
            binder.transact(CcInputMonitorService.TRANSACTION_UPDATE_CONFIG, data, reply, 0)
            reply.readException()
        } catch (_: Throwable) {
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    fun stop(context: Context) {
        mainHandler.removeCallbacks(bindTimeoutRunnable)
        CcDebugState.passThroughActive.value = false
        serviceBinder?.let { b ->
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInterfaceToken(CcInputMonitorService.DESCRIPTOR)
                b.transact(CcInputMonitorService.TRANSACTION_STOP, data, reply, 0)
            } catch (_: Throwable) {
            } finally {
                data.recycle()
                reply.recycle()
            }
        }
        serviceBinder = null
        val c = conn
        conn = null
        if (bound && c != null) {
            val args = Shizuku.UserServiceArgs(
                ComponentName(context.applicationContext, CcInputMonitorService::class.java),
            )
                .daemon(false)
                .processNameSuffix("cc_input")
                .debuggable(app.spectra.tweaker.BuildConfig.DEBUG)
                .version(app.spectra.tweaker.BuildConfig.VERSION_CODE)
            runCatching { Shizuku.unbindUserService(args, c, true) }
        }
        bound = false
    }
}
