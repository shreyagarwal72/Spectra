// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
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
    val unmappedTileSpecs = MutableStateFlow<List<String>>(emptyList())

    @Volatile var lastActionDownUptimeMs: Long = 0L
}

/** Receives a pull-down that starts in the edge zone. */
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
 * Recognises the system Quick Settings window, so the Spectra panel can cover it when the user
 * opens it by any route (two-finger swipe, a second pull, another app asking for it).
 *
 * The match is on the window's announced text or class: stock SystemUI announces
 * "Quick settings." for the expanded panel. [keyword] lets a phone with a translated or
 * customised SystemUI use its own word instead.
 */
object CcShadeDetector {
    fun isQuickSettings(pkg: String?, cls: String?, text: String, keyword: String): Boolean {
        if (pkg.isNullOrBlank() || !pkg.contains("systemui", ignoreCase = true)) return false
        val haystack = ((cls ?: "") + " " + text).lowercase()
        val custom = keyword.trim().lowercase()
        if (custom.isNotEmpty()) return haystack.contains(custom)
        // Do not hijack the system notification shade as Quick Settings.
        if (haystack.contains("notification shade") ||
            (haystack.contains("notifications") && !haystack.contains("quick settings") && !haystack.contains("quicksettings"))
        ) {
            return false
        }
        return haystack.contains("quick settings") ||
            haystack.contains("quicksettings") ||
            haystack.contains("qspanel") ||
            haystack.contains("qs_panel") ||
            haystack.contains("control center") ||
            haystack.contains("controlcenter") ||
            haystack.contains("control_center")
    }
}

/**
 * A thin invisible strip along the top edge (right half by default, like the iOS Control Center).
 * A downward swipe that starts on it pulls the Spectra panel down, following the finger. It is
 * an accessibility overlay, so it needs no extra permission. While the phone is locked it is
 * made untouchable (unless allowed), so the system's own lock screen shade keeps working.
 */
class ControlCenterEdgeZone(
    private val context: Context,
    private val sink: CcGestureSink,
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
        if (view == null) {
            val v = ZoneView(
                context = context,
                sink = sink,
                isSplit = { this.side == CcPrefs.ZONE_SPLIT },
                onConfig = { handler.post(relayout) },
                onStatusBarVisibility = { visible -> setFullscreen(!visible) },
            )
            try {
                windowManager.addView(v, buildParams())
                view = v
                CcDebugState.zoneWindowAdded.value = true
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
        if (receiverRegistered) {
            runCatching { context.unregisterReceiver(lockReceiver) }
            receiverRegistered = false
        }
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        CcDebugState.zoneWindowAdded.value = false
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

    private fun statusBarHeightPx(): Int {
        val insetsTop = runCatching {
            windowManager.currentWindowMetrics.windowInsets
                .getInsetsIgnoringVisibility(WindowInsets.Type.statusBars()).top
        }.getOrDefault(0)
        val res = context.resources
        val px = if (insetsTop > 0) insetsTop else {
            val id = res.getIdentifier("status_bar_height", "dimen", "android")
            if (id > 0) res.getDimensionPixelSize(id) else 0
        }
        if (fullscreen) {
            return (6f * res.displayMetrics.density).toInt().coerceAtLeast(1)
        }
        val base = if (px > 0) px else (24f * res.displayMetrics.density).toInt()
        return (base * heightScale).toInt().coerceAtLeast((6f * res.displayMetrics.density).toInt())
    }

    private fun buildParams(): WindowManager.LayoutParams {
        val screenWidth = windowManager.currentWindowMetrics.bounds.width()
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
    }

    private fun applyTouchable() {
        val v = view ?: return
        val lp = v.layoutParams as? WindowManager.LayoutParams ?: return
        val blocked = !allowLocked && keyguard.isKeyguardLocked
        val isBlocked = lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE != 0
        if (blocked == isBlocked) return
        lp.flags = if (blocked) lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        runCatching { windowManager.updateViewLayout(v, lp) }
    }

    private class ZoneView(
        context: Context,
        private val sink: CcGestureSink,
        private val isSplit: () -> Boolean,
        private val onConfig: () -> Unit,
        private val onStatusBarVisibility: (Boolean) -> Unit,
    ) : View(context) {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var downEventTimeMs = 0L
        private var pullStartDy = 0f
        private var pulling = false
        private var rejected = false
        private var tracker: VelocityTracker? = null

        override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
            val statusVisible = insets.isVisible(WindowInsets.Type.statusBars()) ||
                insets.getInsets(WindowInsets.Type.statusBars()).top > 0
            onStatusBarVisibility(statusVisible)
            return super.onApplyWindowInsets(insets)
        }

        override fun onConfigurationChanged(newConfig: Configuration?) {
            super.onConfigurationChanged(newConfig)
            onConfig()
        }

        private fun panelFor(x: Float): Int {
            val splitX = if (width > 0) width / 2f else resources.displayMetrics.widthPixels / 2f
            return if (isSplit() && x < splitX) ControlCenterController.PANEL_NOTIFICATIONS
            else ControlCenterController.PANEL_CONTROLS
        }

        override fun onTouchEvent(e: MotionEvent): Boolean {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    downEventTimeMs = e.eventTime
                    CcDebugState.lastActionDownUptimeMs = e.eventTime
                    pullStartDy = 0f
                    pulling = false
                    rejected = false
                    tracker?.recycle()
                    tracker = VelocityTracker.obtain().also { it.addMovement(e) }
                    sink.onTouchDown(panelFor(downX))
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    tracker?.addMovement(e)
                    val dy = e.rawY - downY
                    val dx = e.rawX - downX
                    if (!pulling && !rejected && dy > slop * 0.5f && dy >= abs(dx) * 0.8f) {
                        pulling = sink.onPullStart(panelFor(downX))
                        rejected = !pulling
                        if (pulling) pullStartDy = dy
                    }
                    if (pulling) {
                        val ramp = ((dy - pullStartDy) / slop).coerceIn(0f, 1f)
                        sink.onPullProgress((dy * ramp).coerceAtLeast(0f))
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    tracker?.addMovement(e)
                    tracker?.computeCurrentVelocity(1000)
                    val distancePx = e.rawY - downY
                    val dx = e.rawX - downX
                    val durationMs = (e.eventTime - downEventTimeMs).coerceAtLeast(1L)
                    if (!pulling && !rejected && e.actionMasked == MotionEvent.ACTION_UP &&
                        distancePx > slop * 0.5f && distancePx >= abs(dx) * 0.8f
                    ) {
                        pulling = sink.onPullStart(panelFor(downX))
                        if (pulling) sink.onPullProgress(distancePx.coerceAtLeast(0f))
                    }
                    val trackerVy = tracker?.yVelocity ?: 0f
                    val fallbackVy = distancePx * 1000f / durationMs
                    val vy = if (abs(trackerVy) < 100f && abs(fallbackVy) > abs(trackerVy)) fallbackVy else trackerVy
                    tracker?.recycle()
                    tracker = null
                    if (pulling) {
                        sink.onPullEnd(
                            velocityY = if (e.actionMasked == MotionEvent.ACTION_CANCEL) 0f else vy,
                            distancePx = distancePx,
                            durationMs = durationMs,
                        )
                    } else {
                        sink.onTouchAbandoned()
                    }
                    pulling = false
                    return true
                }
            }
            return super.onTouchEvent(e)
        }
    }
}


/**
 * Experimental Shizuku input-monitor trigger (Phase 9).
 *
 * Binds [CcInputMonitorService] in the Shizuku shell-uid process to run the `monitorGestureInput`
 * feasibility spike. Until an `InputEventReceiver` bridge is available and verified on-device,
 * [ControlCenterEdgeZone] remains active as the automatic fallback trigger.
 */
object CcPassThroughTrigger {
    private var serviceBinder: android.os.IBinder? = null
    private var bound = false
    private var conn: android.content.ServiceConnection? = null

    private val statusCallback = object : android.os.Binder() {
        override fun onTransact(code: Int, data: android.os.Parcel, reply: android.os.Parcel?, flags: Int): Boolean {
            if (code == CcInputMonitorService.CB_ON_STATUS) {
                data.enforceInterface(CcInputMonitorService.CALLBACK_DESCRIPTOR)
                val ok = data.readInt() == 1
                val detail = data.readString().orEmpty()
                CcDebugState.passThroughStatus.value = if (ok) "Probe OK ($detail)" else "Fallback ($detail)"
                return true
            }
            return super.onTransact(code, data, reply, flags)
        }
    }

    fun sync(context: Context, enabled: Boolean) {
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
        if (bound) return
        val args = rikka.shizuku.Shizuku.UserServiceArgs(
            android.content.ComponentName(context.applicationContext, CcInputMonitorService::class.java),
        )
            .daemon(false)
            .processNameSuffix("cc_input")
            .debuggable(app.spectra.tweaker.BuildConfig.DEBUG)
            .version(app.spectra.tweaker.BuildConfig.VERSION_CODE)

        val connection = object : android.content.ServiceConnection {
            override fun onServiceConnected(name: android.content.ComponentName?, service: android.os.IBinder?) {
                serviceBinder = service
                if (service == null) {
                    CcDebugState.passThroughStatus.value = "Fallback (null binder)"
                    return
                }
                val data = android.os.Parcel.obtain()
                val reply = android.os.Parcel.obtain()
                try {
                    data.writeInterfaceToken(CcInputMonitorService.DESCRIPTOR)
                    data.writeStrongBinder(statusCallback)
                    service.transact(CcInputMonitorService.TRANSACTION_PROBE, data, reply, 0)
                    reply.readException()
                } catch (t: Throwable) {
                    CcDebugState.passThroughStatus.value = "Fallback (${t.javaClass.simpleName})"
                } finally {
                    data.recycle()
                    reply.recycle()
                }
            }

            override fun onServiceDisconnected(name: android.content.ComponentName?) {
                serviceBinder = null
                bound = false
                CcDebugState.passThroughStatus.value = "Fallback (disconnected)"
            }
        }
        conn = connection
        try {
            rikka.shizuku.Shizuku.bindUserService(args, connection)
            bound = true
            CcDebugState.passThroughStatus.value = "Probing..."
        } catch (t: Throwable) {
            conn = null
            CcDebugState.passThroughStatus.value = "Fallback (${t.javaClass.simpleName})"
        }
    }

    fun stop(context: Context) {
        serviceBinder?.let { b ->
            val data = android.os.Parcel.obtain()
            val reply = android.os.Parcel.obtain()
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
            val args = rikka.shizuku.Shizuku.UserServiceArgs(
                android.content.ComponentName(context.applicationContext, CcInputMonitorService::class.java),
            ).processNameSuffix("cc_input")
            runCatching { rikka.shizuku.Shizuku.unbindUserService(args, c, true) }
        }
        bound = false
    }
}
