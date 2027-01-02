// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import app.spectra.tweaker.i18n.trText
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.Trace
import android.provider.Settings
import android.view.Choreographer
import android.view.KeyEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationEndReason
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.spectra.tweaker.MainActivity
import app.spectra.tweaker.features.pixelui.PixelScreenshotOverlay
import app.spectra.tweaker.features.powermenu.PowerMenuBackdrop
import app.spectra.tweaker.features.powermenu.PowerMenuLauncher
import app.spectra.tweaker.features.taskmanager.ActiveAppInfo
import app.spectra.tweaker.features.taskmanager.ActiveAppsHelper
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * One Control Center session: the overlay window, its blur and its gestures.
 *
 * The window is added as soon as a pull starts, but stays invisible and untouchable (progress 0)
 * so the first frame is already composed when the panel appears. [progress] (0 hidden .. 1 open)
 * drives the panel position, the dim and the blur, whether it comes from a finger, a spring
 * animation or a tap on the tile. Once fully open the window becomes touchable and focusable (so
 * Back works); when it finishes closing the window is removed and the session ends.
 */
class ControlCenterController(
    private val context: Context,
    private val windowType: Int,
    private val a11y: AccessibilityService?,
    private val onClosed: () -> Unit,
) : LifecycleOwner, SavedStateRegistryOwner {

    private val app: Context = context.applicationContext
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    // A failing tile or background job must never crash the accessibility service (Android would
    // then switch the service off), so every coroutine here is guarded.
    private val guard = CoroutineExceptionHandler { _, _ -> }
    // Animatable needs a frame clock; this controller owns its animation outside of any composition.
    private val frameClock = object : MonotonicFrameClock {
        override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R =
            suspendCancellableCoroutine { cont ->
                val choreographer = Choreographer.getInstance()
                val cb = Choreographer.FrameCallback { nanos ->
                    cont.resumeWith(runCatching { onFrame(nanos) })
                }
                choreographer.postFrameCallback(cb)
                cont.invokeOnCancellation { choreographer.removeFrameCallback(cb) }
            }
    }
    private var scope = CoroutineScope(Dispatchers.Main + SupervisorJob() + guard + frameClock)

    /** Which panel this session shows: controls (right) or notifications (left). */
    val panel = mutableIntStateOf(PANEL_CONTROLS)

    /**
     * One shade, two states: 0 = notifications with a compact quick settings strip on top,
     * 1 = full quick settings. A pull from the left starts at 0, a pull from the right at 1, and
     * dragging down inside the open shade morphs 0 -> 1 (the "second pull").
     */
    val qsExpansion = mutableFloatStateOf(1f)

    /** Tile whose details sheet is showing (long-press), or null. */
    val detailsTile = mutableStateOf<String?>(null)
    val selectedNotif = mutableStateOf<CcNotif?>(null)

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private var watchdogSeq = 0
    private var root: KeyRoot? = null
    private var params: WindowManager.LayoutParams? = null
    private var nativeBlur = false
    private var blurLayer: CcBlurLayer? = null
    private var lastBlurRadius = -1
    private var lastBlurUpdateMs = 0L
    private var pendingBlurProgress = -1f
    private val blurTrailing = Runnable {
        val p = pendingBlurProgress
        pendingBlurProgress = -1f
        if (p >= 0f) applyBlur(p)
    }

    // Work waiting for the close animation to finish, see [closeThen].
    private val afterClose = mutableListOf<Pair<Long, () -> Unit>>()

    // Used by [coverOpen]: runs once when the panel is far enough down to hide what is under it.
    private var coverCallback: (() -> Unit)? = null

    // True once the heavy listeners (receivers, observers, media...) are running.
    private var heavyStarted = false
    private var sessionActive = false
    private var firstDrawRecorded = false
    private var sessionStartUptimeMs = 0L
    private var lastDragUptimeMs = 0L
    private var longestPullGapMs = 0L
    private var preDrawListener: ViewTreeObserver.OnPreDrawListener? = null

    // Finger tracking: the panel's bottom edge sits exactly under the finger.
    private var dragging = false
    private var lastDragDy = 0f
    // Progress at the moment a pull began (0 for a fresh pull, higher when it catches a moving panel).
    private var pullBase = 0f

    // The one animation behind [progress]. Any touch can stop it and take over its velocity.
    private val anim = Animatable(0f)
    private var animJob: Job? = null
    private var caughtTarget: Float? = null
    /** Velocity (px/s, positive = down) the panel had when a touch stopped its animation. */
    @Volatile var handoffVelocityPxPerS = 0f
        private set

    val density: Float = context.resources.displayMetrics.density
    val state = CcStateHolder(context)
    val mediaTracker = CcMediaTracker(context)

    /** 0 = hidden, 1 = fully open. Read in graphics layers, so animating it never recomposes. */
    val progress = mutableFloatStateOf(0f)
    val openState = mutableStateOf(false)
    val editing = mutableStateOf(false)
    val config = mutableStateOf<CcConfig?>(cachedConfig)
    val activeApps = mutableStateOf<List<ActiveAppInfo>>(emptyList())
    val showActiveAppsSheet = mutableStateOf(false)

    /** A blurred screenshot, only when the window cannot blur what is behind it. */
    val backdrop = mutableStateOf<Bitmap?>(null)
    val hasBlur: Boolean get() = nativeBlur || backdrop.value != null

    /** Height of the panel in px, updated by the UI once measured. Seeded from the last session. */
    var panelHeightPx: Int = 0
        private set

    /** Called by the UI whenever the panel is measured. Keeps the pull under the finger. */
    fun onPanelMeasured(heightPx: Int) {
        if (heightPx <= 0 || heightPx == panelHeightPx) return
        panelHeightPx = heightPx
        lastMeasuredHeights[panel.intValue.coerceIn(0, 1)] = heightPx
        // A late measurement re-maps the same finger offset instead of making the panel jump.
        if (dragging && root != null) {
            progress.floatValue = (pullBase + lastDragDy / heightPx).coerceIn(0f, 1f)
        }
    }

    @Volatile var settleTarget: Float? = null
    @Volatile var settleDurationMs: Int = OPEN_DURATION_MS
    @Volatile var settleEasing: Easing = EmphasizedPath

    val isAnimating: Boolean get() = animJob?.isActive == true
    val isCaught: Boolean get() = caughtTarget != null
    val isSessionActive: Boolean get() = root != null && sessionActive
    val isShowing: Boolean get() = root != null && sessionActive
    val isOpen: Boolean get() = openState.value

    // ---- window ----------------------------------------------------------------------------

    /**
     * Pre-composes and attaches the Control Center window in an INVISIBLE, untouchable warm state
     * so opening or pulling is just a visibility flip + first draw without building views on DOWN.
     */
    fun warmUp(panelType: Int = PANEL_CONTROLS): Boolean {
        if (root != null) return true
        Trace.beginSection("CcPrepare")
        return try {
            panel.intValue = panelType
            if (panelHeightPx <= 0) panelHeightPx = lastMeasuredHeights[panelType.coerceIn(0, 1)]
            qsExpansion.floatValue = if (panelType == PANEL_NOTIFICATIONS) 0f else 1f
            CcTiles.labelResolver = { pkg, cls ->
                runCatching {
                    app.packageManager.getServiceInfo(android.content.ComponentName(pkg, cls), 0)
                        .loadLabel(app.packageManager).toString()
                }.getOrNull()
            }

            val crossBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(false)
            CcDebugState.crossWindowBlurEnabled.value = crossBlur
            nativeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !CcSurfaceBlur.isSystemBlurDisabled(app)

            savedStateController.performRestore(null)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

            val container = KeyRoot(context).apply {
                visibility = View.INVISIBLE
                setViewTreeLifecycleOwner(this@ControlCenterController)
                setViewTreeSavedStateRegistryOwner(this@ControlCenterController)
                isFocusableInTouchMode = true
                onBack = {
                    when {
                        selectedNotif.value != null -> selectedNotif.value = null
                        showActiveAppsSheet.value -> showActiveAppsSheet.value = false
                        detailsTile.value != null -> detailsTile.value = null
                        editing.value -> editing.value = false
                        else -> requestClose()
                    }
                }
            }
            // Render-thread blur (hidden API); the window blur below is only the fallback.
            if (nativeBlur) {
                val layer = CcBlurLayer(context).apply {
                    onBlurUnavailable = {
                        CcDebugState.blurPath.value = "SteppedWindowBlur"
                        mainHandler.post { applyBlur(progress.floatValue) }
                    }
                }
                blurLayer = layer
                container.addView(
                    layer,
                    FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
                )
                CcDebugState.blurPath.value = "BackgroundBlurDrawable"
            } else {
                CcDebugState.blurPath.value = "ScreenshotFallback"
            }
            val compose = ComposeView(context).apply {
                setContent { ControlCenterRoot(this@ControlCenterController) }
            }
            container.addView(
                compose,
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
            )

            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                windowType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                PixelFormat.TRANSLUCENT,
            ).apply {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                title = "SpectraControlCenter"
                if (nativeBlur) {
                    flags = flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                    blurBehindRadius = 0
                }
            }

            try {
                windowManager.addView(container, lp)
            } catch (_: Exception) {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                return false
            }
            val drawListener = ViewTreeObserver.OnPreDrawListener {
                if (sessionActive && !firstDrawRecorded && container.visibility == View.VISIBLE) {
                    Trace.beginSection("CcFirstDraw")
                    firstDrawRecorded = true
                    val downRef = CcDebugState.lastActionDownUptimeMs
                    val refMs = if (downRef > 0L && sessionStartUptimeMs - downRef in 0L..2000L) downRef else sessionStartUptimeMs
                    val elapsed = (SystemClock.uptimeMillis() - refMs).coerceAtLeast(0L)
                    CcDebugState.lastFirstFrameMs.value = elapsed
                    if (CcDebugState.debugLogEnabled.value) {
                        android.util.Log.d("ControlCenter", "firstVisibleFrame=${elapsed}ms")
                    }
                    Trace.endSection()
                }
                true
            }
            container.viewTreeObserver.addOnPreDrawListener(drawListener)
            preDrawListener = drawListener
            root = container
            params = lp

            scope.launch {
                CcPrefs.configFlow().collect { cfg ->
                    cachedConfig = cfg
                    config.value = cfg
                    if (heavyStarted) applyHeavyConfig(cfg)
                }
            }
            true
        } finally {
            Trace.endSection()
        }
    }

    /** Starts a visible Control Center session on the warm window (or warms it up if needed). */
    fun beginSession(panelType: Int = PANEL_CONTROLS): Boolean {
        if (!warmUp(panelType)) return false
        val r = root ?: return false
        sessionActive = true
        firstDrawRecorded = false
        sessionStartUptimeMs = SystemClock.uptimeMillis()
        lastDragUptimeMs = 0L
        longestPullGapMs = 0L
        panel.intValue = panelType
        if (panelHeightPx <= 0) panelHeightPx = lastMeasuredHeights[panelType.coerceIn(0, 1)]
        qsExpansion.floatValue = if (panelType == PANEL_NOTIFICATIONS) 0f else 1f
        editing.value = false
        detailsTile.value = null
        showActiveAppsSheet.value = false
        openState.value = false
        dragging = false
        pullBase = 0f
        lastDragDy = 0f
        caughtTarget = null
        settleTarget = null
        progress.floatValue = 0f
        r.visibility = View.VISIBLE
        scheduleHeavyStart()
        if (!nativeBlur && backdrop.value == null) {
            // No window blur on this phone (or it is switched off): use a screenshot instead.
            scope.launch {
                val result = PowerMenuBackdrop.prepare(windowManager, a11y, false)
                backdrop.value = result.bitmap
            }
        }
        return true
    }

    /** Adds/shows the window and starts a session. Safe to call more than once. */
    fun prepare(panelType: Int = PANEL_CONTROLS): Boolean = beginSession(panelType)

    /**
     * Starts the listeners (receivers, content observers, network, display, media, active apps)
     * only after the first frame is on screen, in an idle gap, so the first pull frame is not
     * delayed by main-thread work.
     */
    private fun scheduleHeavyStart() {
        val choreographer = Choreographer.getInstance()
        choreographer.postFrameCallback {
            choreographer.postFrameCallback {
                Looper.myQueue().addIdleHandler {
                    startHeavy()
                    false
                }
            }
        }
    }

    private fun startHeavy() {
        if (heavyStarted || root == null || !sessionActive) return
        heavyStarted = true
        state.start()
        refreshActiveApps()
        config.value?.let { applyHeavyConfig(it) }
    }

    private fun applyHeavyConfig(cfg: CcConfig) {
        if (cfg.showMedia) mediaTracker.start() else mediaTracker.stop()
        if (cfg.layout.any { it.id == CcTiles.HOTSPOT }) state.refreshHotspot()
    }

    /** Opens the panel with the timed animation (tile, settings button, shade cover). */
    fun open(panelType: Int = PANEL_CONTROLS) {
        if (prepare(panelType)) settle(0f, 1f)
    }

    fun requestClose() {
        if (root == null) return
        editing.value = false
        detailsTile.value = null
        settle(0f, 0f)
    }

    /** Called with the finger's distance from where the pull began. */
    fun dragTo(dyPx: Float) {
        if (root == null || !sessionActive) return
        Trace.beginSection("CcDragTo")
        try {
            val now = SystemClock.uptimeMillis()
            if (lastDragUptimeMs > 0L) {
                longestPullGapMs = maxOf(longestPullGapMs, now - lastDragUptimeMs)
            }
            lastDragUptimeMs = now
            cancelSettle()
            dragging = true
            lastDragDy = dyPx.coerceAtLeast(0f)
            // Not measured yet (first ever pull): hold at 0 instead of guessing a height, the real
            // measurement re-maps the same finger offset in onPanelMeasured.
            if (panelHeightPx <= 0) return
            // The panel's bottom edge sits exactly under the finger: bottom = progress * height.
            progress.floatValue = (pullBase + lastDragDy / panelHeightPx).coerceIn(0f, 1f)
        } finally {
            Trace.endSection()
        }
    }

    /** Called when the open panel itself is dragged. [fraction] is a share of the panel height. */
    fun dragBy(fraction: Float) {
        if (root == null) return
        cancelSettle()
        caughtTarget = null
        dragging = false
        progress.floatValue = (progress.floatValue + fraction).coerceIn(0f, 1f)
    }

    /** [velocityY] in px/s, positive = down. [forceTarget] skips the fling logic. */
    fun settle(
        velocityY: Float,
        forceTarget: Float? = null,
        distancePx: Float = 0f,
        durationMs: Long = 0L,
    ) {
        if (root == null || !sessionActive) return
        Trace.beginSection("CcSettle")
        try {
            if (longestPullGapMs > 0L) {
                CcDebugState.lastLongestPullGapMs.value = longestPullGapMs
                if (CcDebugState.debugLogEnabled.value) {
                    android.util.Log.d("ControlCenter", "longestPullGap=${longestPullGapMs}ms")
                }
            }
            lastDragUptimeMs = 0L
            dragging = false
            pullBase = 0f
            caughtTarget = null
            val minQuickSwipePx = maxOf(16f * density, ViewConfiguration.get(context).scaledTouchSlop.toFloat())
            val minQuickClosePx = minQuickSwipePx
            val flung = forceTarget == null && (velocityY > FLING_PX_PER_S || velocityY < -CLOSE_FLING_PX_PER_S)
            val target = computeSettleTarget(
                progress = progress.floatValue,
                velocityY = velocityY,
                distancePx = distancePx,
                durationMs = durationMs,
                minQuickSwipePx = if (velocityY <= 0f) minQuickClosePx else minQuickSwipePx,
                flingThresholdPxPerS = FLING_PX_PER_S,
                closeFlingThresholdPxPerS = CLOSE_FLING_PX_PER_S,
                quickSwipeMaxMs = QUICK_SWIPE_MAX_MS,
                forceTarget = forceTarget,
            )
            val quickDownSwipe = forceTarget == null &&
                velocityY >= 0f &&
                distancePx >= minQuickSwipePx &&
                durationMs in 1L..QUICK_SWIPE_MAX_MS
            val quickUpSwipe = forceTarget == null &&
                velocityY <= 0f &&
                distancePx >= minQuickClosePx &&
                durationMs in 1L..QUICK_SWIPE_MAX_MS
            val h = if (panelHeightPx > 0) panelHeightPx.toFloat() else 520f * density
            val from = progress.floatValue
            val distanceLeftPx = abs(target - from) * h
            val speed = abs(velocityY)
            // Moving towards the target is "with" the fling; a slow release or a release that
            // points away from where we settle is "against" it (Pixel uses a fixed 350 ms there).
            val towardsTarget = (target > from && velocityY >= 0f) || (target < from && velocityY <= 0f)
            when {
                forceTarget != null || (!flung && !quickDownSwipe) -> {
                    settleDurationMs = OPEN_DURATION_MS
                    settleEasing = EmphasizedPath
                }
                !towardsTarget -> {
                    settleDurationMs = AGAINST_FLING_DURATION_MS
                    settleEasing = FastOutSlowIn
                }
                quickUpSwipe && !flung -> {
                    val ms = if (speed > 350f) (distanceLeftPx / speed * 1000f * FLING_SLOWDOWN).toInt() else OPEN_DURATION_MS
                    settleDurationMs = ms.coerceIn(MIN_FLING_DURATION_MS, OPEN_DURATION_MS)
                    settleEasing = LinearOutSlowIn
                }
                quickDownSwipe && !flung -> {
                    val ms = if (speed > 400f) (distanceLeftPx / speed * 1000f * FLING_SLOWDOWN).toInt() else OPEN_DURATION_MS
                    settleDurationMs = ms.coerceIn(MIN_FLING_DURATION_MS, OPEN_DURATION_MS)
                    settleEasing = LinearOutSlowIn
                }
                else -> {
                    // Velocity-based: the distance left at the release speed, kept in a sane window.
                    val ms = (distanceLeftPx / speed * 1000f * FLING_SLOWDOWN).toInt()
                    settleDurationMs = ms.coerceIn(MIN_FLING_DURATION_MS, OPEN_DURATION_MS)
                    settleEasing = LinearOutSlowIn
                }
            }
            settleTarget = target
            if (target > 0f) makeTouchableWhileOpening()
            startAnimation(target)
            armWatchdog(target)
        } finally {
            Trace.endSection()
        }
    }

    /**
     * Opens over the system Quick Settings shade. The panel starts part way down so it hides the
     * system shade at once, and runs a short, quick animation; [onCovered] fires once when the
     * panel is far enough down to hide the system shade collapsing underneath.
     */
    fun coverOpen(onCovered: () -> Unit) {
        if (root == null) return
        dragging = false
        pullBase = 0f
        caughtTarget = null
        progress.floatValue = COVER_HEAD_START
        coverCallback = onCovered
        settleDurationMs = COVER_DURATION_MS
        settleEasing = LinearOutSlowIn
        settleTarget = 1f
        makeTouchableWhileOpening()
        startAnimation(1f)
        armWatchdog(1f)
    }

    private fun startAnimation(target: Float) {
        val duration = settleDurationMs
        val easing = settleEasing
        animJob?.cancel()
        animJob = scope.launch {
            anim.snapTo(progress.floatValue)
            val result = anim.animateTo(target, tween(duration, easing = easing)) {
                progress.floatValue = value
                if (value >= COVER_READY_PROGRESS) coverCallback?.let { cb ->
                    coverCallback = null
                    cb()
                }
            }
            if (result.endReason == AnimationEndReason.Finished) {
                progress.floatValue = target
                onSettled(target)
            }
        }
    }

    /** Stops the animation where it is, remembering how fast the panel was moving. */
    private fun stopAnimation() {
        if (isAnimating) {
            val h = if (panelHeightPx > 0) panelHeightPx.toFloat() else 520f * density
            handoffVelocityPxPerS = anim.velocity * h
            animJob?.cancel()
        }
        animJob = null
    }

    /** A finger landed on the panel: freeze it so the finger can take over. */
    fun catchPanel() {
        if (root == null || !isAnimating) return
        caughtTarget = settleTarget
        cancelSettle()
    }

    /** The finger lifted without dragging: carry on to where the panel was heading. */
    fun releaseCatch() {
        val target = caughtTarget ?: return
        caughtTarget = null
        if (root == null) return
        val remaining = abs(target - progress.floatValue)
        settleDurationMs = (OPEN_DURATION_MS * remaining).toInt().coerceIn(MIN_FLING_DURATION_MS, OPEN_DURATION_MS)
        settleEasing = EmphasizedPath
        settleTarget = target
        startAnimation(target)
        armWatchdog(target)
    }

    /**
     * A new pull from the edge zone while the panel is still animating: stop it and let the
     * finger take over from the current position. Returns false when there is nothing to catch.
     */
    fun beginPull(): Boolean {
        if (root == null || !isAnimating) return false
        cancelSettle()
        caughtTarget = null
        pullBase = progress.floatValue
        dragging = true
        lastDragDy = 0f
        return true
    }

    /** If the spring never reports back (interrupted, view detached), finish the session anyway. */
    private fun armWatchdog(target: Float) {
        val seq = ++watchdogSeq
        mainHandler.postDelayed({
            if (seq == watchdogSeq && root != null && settleTarget == target) {
                progress.floatValue = target
                onSettled(target)
            }
        }, 1600L)
    }

    private fun cancelSettle() {
        watchdogSeq++
        settleTarget = null
        stopAnimation()
    }

    /** The UI finished animating to [target]. */
    fun onSettled(target: Float) {
        watchdogSeq++
        if (target <= 0f) dismissNow() else makeInteractive()
    }

    /**
     * From release on, the panel can be caught mid-opening, so the window starts taking touches.
     * It stays unfocusable until it is fully open (see [makeInteractive]).
     */
    private fun makeTouchableWhileOpening() {
        val r = root ?: return
        val lp = params ?: return
        if (lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE == 0) return
        lp.flags = lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        runCatching { windowManager.updateViewLayout(r, lp) }
    }

    private fun makeInteractive() {
        val r = root ?: return
        val lp = params ?: return
        if (openState.value) return
        openState.value = true
        lp.flags = lp.flags and
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv() and
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        runCatching { windowManager.updateViewLayout(r, lp) }
        r.post { r.requestFocus() }
    }

    /**
     * Follows [progress]: the window's own blur grows as the panel comes down. Every change is a
     * WindowManager call, so it moves in coarse steps and skips updates that arrive faster than
     * a frame; a trailing update makes sure the last value always lands.
     */
    fun applyBlur(p: Float) {
        if (!nativeBlur) {
            CcDebugState.blurPath.value = "ScreenshotFallback"
            return
        }
        val r = root ?: return
        val lp = params ?: return
        val clamped = p.coerceIn(0f, 1f)
        val maxPx = (config.value?.blurDp ?: 28f) * density
        val targetPx = (maxPx * clamped).toInt()
        // Tier 1: Pixel-style direct SurfaceControl background blur (zero WindowManager relayouts).
        if (CcSurfaceBlur.apply(r, targetPx)) {
            CcDebugState.blurPath.value = "SurfaceControlBlur"
            return
        }
        // Tier 2: Render-thread BackgroundBlurDrawable.
        val layer = blurLayer
        if (layer != null && layer.state != CcBlurLayer.FAILED) {
            CcDebugState.blurPath.value = "BackgroundBlurDrawable"
            layer.setBlurRadius(targetPx)
            return
        }
        // Tier 3: Stepped WindowManager blurBehindRadius.
        CcDebugState.blurPath.value = "SteppedWindowBlur"
        val atEnd = clamped <= 0f || clamped >= 1f
        val step = maxOf(BLUR_STEP_PX, 8)
        val raw = (maxPx * clamped).toInt()
        val radius = if (atEnd) raw else (raw / step) * step
        if (radius == lastBlurRadius) {
            mainHandler.removeCallbacks(blurTrailing)
            pendingBlurProgress = -1f
            return
        }
        val now = SystemClock.uptimeMillis()
        if (!atEnd && now - lastBlurUpdateMs < BLUR_MIN_INTERVAL_MS) {
            pendingBlurProgress = clamped
            mainHandler.removeCallbacks(blurTrailing)
            mainHandler.postDelayed(blurTrailing, BLUR_MIN_INTERVAL_MS)
            return
        }
        mainHandler.removeCallbacks(blurTrailing)
        pendingBlurProgress = -1f
        lastBlurUpdateMs = now
        lastBlurRadius = radius
        lp.blurBehindRadius = radius
        runCatching { windowManager.updateViewLayout(r, lp) }
    }

    /** Ends the current visible session and returns the window to its warm, invisible, untouchable state. */
    fun dismissNow() {
        val r = root ?: return
        if (!sessionActive) return
        Trace.beginSection("CcDismissNow")
        try {
            sessionActive = false
            watchdogSeq++
            mainHandler.removeCallbacks(blurTrailing)
            dragging = false
            lastDragUptimeMs = 0L
            animJob?.cancel()
            animJob = null
            caughtTarget = null
            settleTarget = null
            openState.value = false
            editing.value = false
            detailsTile.value = null
            showActiveAppsSheet.value = false
            selectedNotif.value = null
            progress.floatValue = 0f
            applyBlur(0f)
            backdrop.value = null
            r.visibility = View.INVISIBLE
            params?.let { lp ->
                val wantFlags = lp.flags or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                if (wantFlags != lp.flags) {
                    lp.flags = wantFlags
                    runCatching { windowManager.updateViewLayout(r, lp) }
                }
            }
            // The window is hidden: run what was waiting for the close, a couple of frames later so the
            // compositor no longer shows the panel.
            val pending = afterClose.toList()
            afterClose.clear()
            coverCallback = null
            pending.forEach { (extra, block) -> mainHandler.postDelayed(block, extra + POST_CLOSE_SETTLE_MS) }
            heavyStarted = false
            runCatching { state.stop() }
            runCatching { mediaTracker.stop() }
            onClosed()
        } finally {
            Trace.endSection()
        }
    }

    /** Permanently removes the warm window and releases all resources. */
    fun release() {
        dismissNow()
        mainHandler.removeCallbacksAndMessages(null)
        val r = root ?: return
        root = null
        params = null
        preDrawListener?.let { l -> runCatching { r.viewTreeObserver.removeOnPreDrawListener(l) } }
        preDrawListener = null
        blurLayer = null
        runCatching { windowManager.removeView(r) }
        runCatching { lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY) }
        runCatching { scope.cancel() }
    }

    // ---- actions used by the UI ------------------------------------------------------------

    fun toast(message: String) {
        mainHandler.post { Toast.makeText(app, trText(message), Toast.LENGTH_SHORT).show() }
    }

    /**
     * Closes the panel, then runs [block] once its close animation has finished and the window
     * is gone (so it is not in a screenshot, say). [extraDelayMs] is added after that, for work
     * that needs the compositor to settle a little longer.
     */
    fun closeThen(extraDelayMs: Long = 0L, block: () -> Unit) {
        if (root == null) {
            mainHandler.postDelayed(block, extraDelayMs)
            return
        }
        afterClose += extraDelayMs to block
        requestClose()
    }

    fun launchPendingIntent(pi: android.app.PendingIntent?, fallbackPkg: String? = null) {
        requestClose()
        if (pi != null) {
            val sent = runCatching {
                val opts = android.app.ActivityOptions.makeBasic().apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        setPendingIntentBackgroundActivityStartMode(
                            android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED,
                        )
                    }
                }
                pi.send(app, 0, null, null, null, null, opts.toBundle())
            }.isSuccess
            if (sent) return
        }
        if (!fallbackPkg.isNullOrBlank()) {
            app.packageManager.getLaunchIntentForPackage(fallbackPkg)?.let {
                runCatching { app.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        }
    }

    fun launch(intent: Intent) {
        closeThen {
            try {
                app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                toast("Could not open that page.")
            }
        }
    }

    fun refreshActiveApps() {
        scope.launch(Dispatchers.IO) {
            val list = runCatching { ActiveAppsHelper.getForegroundServiceApps(app) }.getOrDefault(emptyList())
            activeApps.value = list
        }
    }

    fun stopActiveApp(pkg: String) {
        scope.launch(Dispatchers.IO) {
            val ok = runCatching { ActiveAppsHelper.forceStopApp(pkg) }.getOrDefault(false)
            if (!ok) toast("Could not stop app (connect Shizuku).")
            refreshActiveApps()
        }
    }

    fun openAppInfo(pkg: String) {
        showActiveAppsSheet.value = false
        launch(ActiveAppsHelper.appInfoIntent(pkg))
    }

    fun openMediaApp(pkg: String) {
        val intent = app.packageManager.getLaunchIntentForPackage(pkg) ?: return
        launch(intent)
    }

    fun openSpectraSettings() {
        launch(
            Intent(app, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("route", "control_center")
        )
    }

    fun onTileClick(spec: CcTileSpec) {
        CcTiles.customComponent(spec.id)?.let { component ->
            val lower = component.lowercase()
            val isActionTile = listOf(
                "screenrecorder", "camera", "scanner", "qr", "screenshot",
                "picker", "search", "launcher", "applock", "dustclean", "systemopt", "virusscan",
            ).any { it in lower }
            val runClick: () -> Unit = {
                scope.launch {
                    val pkg = component.substringBefore('/')
                    if (!CcActions.clickCustomTile(component)) {
                        toast("${spec.label} needs Shizuku, wireless ADB or root. Opening its app instead.")
                        val fallback = app.packageManager.getLaunchIntentForPackage(pkg)
                            ?: Intent(android.service.quicksettings.TileService.ACTION_QS_TILE_PREFERENCES).setPackage(pkg)
                        launch(fallback)
                    }
                }
            }
            if (isActionTile) closeThen(60L, runClick) else runClick()
            return
        }
        if (spec.kind == CcKind.TOGGLE) {
            val target = !state.isOn(spec.id)
            state.setOptimistic(spec.id, target)
            scope.launch {
                val result = CcActions.setToggle(app, spec.id, target)
                if (!result.ok) {
                    state.clearOptimistic(spec.id)
                    result.message?.let { toast(it) }
                    result.fallback?.let { launch(it) }
                } else {
                    state.requestRefresh(250L)
                    if (spec.id == CcTiles.HOTSPOT) {
                        delay(900L)
                        state.refreshHotspot()
                    }
                }
            }
            return
        }
        when (spec.id) {
            CcTiles.CAST, CcTiles.ALARM, CcTiles.DREAM -> CcActions.detailsIntent(spec.id)?.let { launch(it) }
            CcTiles.NOTES -> launch(Intent("android.intent.action.CREATE_NOTE"))
            CcTiles.SCREENSHOT -> closeThen(60L) {
                val service = a11y
                if (service != null) {
                    PixelScreenshotOverlay.captureAndShow(service)
                }
            }
            CcTiles.LOCK -> closeThen {
                a11y?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            }
            CcTiles.POWER -> closeThen { PowerMenuLauncher.showOrToast(app, "control_center") }
            CcTiles.FONT -> scope.launch {
                val result = CcActions.cycleFontScale(app)
                if (!result.ok) {
                    result.message?.let { toast(it) }
                    result.fallback?.let { launch(it) }
                }
                state.requestRefresh(150L)
            }
            CcTiles.SCREEN_RECORD -> closeThen(60L) {
                scope.launch {
                    val result = CcActions.performSystemTileAction(app, spec.id)
                    if (!result.ok) {
                        result.message?.let { toast(it) }
                        result.fallback?.let {
                            try {
                                app.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            } catch (_: Exception) {
                                toast("Could not open that page.")
                            }
                        }
                    }
                }
            }
            CcTiles.DEVICE_CONTROLS, CcTiles.QR_SCANNER, CcTiles.WORK_PROFILE,
            CcTiles.HEARING_DEVICES, CcTiles.WALLET, CcTiles.RECORD_ISSUE -> scope.launch {
                val result = CcActions.performSystemTileAction(app, spec.id)
                if (!result.ok) {
                    result.message?.let { toast(it) }
                    result.fallback?.let { launch(it) }
                }
            }
        }
    }

    /** Long-press: show the inline details sheet instead of leaving the shade. */
    fun showDetails(id: String) {
        detailsTile.value = id
    }

    fun onTileLongClick(id: String) {
        val spec = CcTiles.get(id)
        if (spec?.hasDetails == true) {
            showDetails(id)
            return
        }
        CcTiles.customComponent(id)?.let { component ->
            val cn = android.content.ComponentName.unflattenFromString(component)
                ?: android.content.ComponentName(component.substringBefore('/'), component.substringAfter('/', ""))
            val pkg = cn.packageName
            val prefsIntent = Intent(android.service.quicksettings.TileService.ACTION_QS_TILE_PREFERENCES)
                .setPackage(pkg)
                .putExtra(Intent.EXTRA_COMPONENT_NAME, cn)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val resolved = runCatching { app.packageManager.resolveActivity(prefsIntent, 0) }.getOrNull()
            val fallbackAppIntent = app.packageManager.getLaunchIntentForPackage(pkg)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (resolved?.activityInfo != null) {
                val ai = resolved.activityInfo
                prefsIntent.setClassName(ai.packageName, ai.name)
                closeThen {
                    val launchedDirect = if (ai.exported) {
                        runCatching {
                            app.startActivity(prefsIntent)
                            true
                        }.getOrDefault(false)
                    } else false
                    if (!launchedDirect) {
                        scope.launch(Dispatchers.IO) {
                            val flat = "${ai.packageName}/${ai.name}"
                            val launchedShell = CcActions.shell(
                                "am start -a ${android.service.quicksettings.TileService.ACTION_QS_TILE_PREFERENCES} -n $flat"
                            ) || CcActions.shell("am start -n $flat")
                            if (!launchedShell) {
                                withContext(Dispatchers.Main) {
                                    if (fallbackAppIntent != null) {
                                        runCatching { app.startActivity(fallbackAppIntent) }
                                            .onFailure { toast("Could not open that page.") }
                                    } else {
                                        toast("Could not open that page.")
                                    }
                                }
                            }
                        }
                    }
                }
                return
            }
            if (fallbackAppIntent != null) {
                launch(fallbackAppIntent)
                return
            }
        }
        val intent = CcActions.detailsIntent(id)
        if (intent != null) launch(intent) else toast("Nothing more to show for this tile.")
    }

    private var lastBrightnessWriteMs = 0L
    private var lastBrightnessShellMs = 0L
    @Volatile private var brightnessShellInFlight = false

    /**
     * Live drag. Order of preference:
     *  1. Shizuku → IDisplayManager.setTemporaryBrightness (instant, same as SystemUI's slider).
     *  2. WRITE_SETTINGS → Settings.System writes.
     *  3. Shell (ADB / root), throttled.
     */
    /** Bounds resolved once per drag instead of reflecting into Display on every touch event. */
    @Volatile private var dragBounds: CcBrightness.Bounds? = null

    fun onBrightnessDragging(active: Boolean) {
        dragBounds = if (active) CcBrightness.getBounds(app) else null
        state.setBrightnessDragging(active)
    }

    fun onBrightnessChange(value: Float) {
        state.holdBrightness(value)
        if (CcDisplayBrightness.isAvailable()) {
            val bounds = dragBounds ?: CcBrightness.getBounds(app)
            CcDisplayBrightness.setTemporary(CcBrightness.sliderToLinear(bounds, value))
            return
        }
        val now = SystemClock.uptimeMillis()
        if (Settings.System.canWrite(app) && now - lastBrightnessWriteMs >= 32L) {
            lastBrightnessWriteMs = now
            if (CcBrightness.writeLive(app, value)) return
        }
        if (!brightnessShellInFlight && now - lastBrightnessShellMs >= 100L) {
            lastBrightnessShellMs = now
            brightnessShellInFlight = true
            scope.launch(Dispatchers.IO) {
                try {
                    CcBrightness.commitViaShell(app, value)
                } finally {
                    brightnessShellInFlight = false
                }
            }
        }
    }

    /** Always commits the final brightness value on release. */
    fun onBrightnessFinished(value: Float) {
        lastBrightnessWriteMs = SystemClock.uptimeMillis()
        state.holdBrightness(value)
        if (CcDisplayBrightness.isAvailable()) {
            val bounds = dragBounds ?: CcBrightness.getBounds(app)
            CcDisplayBrightness.commit(CcBrightness.sliderToLinear(bounds, value)) { ok ->
                if (!ok) {
                    scope.launch(Dispatchers.IO) { commitFallback(value) }
                } else {
                    // Re-arm the hold from when the system actually accepted the value.
                    scope.launch(Dispatchers.Main) {
                        state.holdBrightness(value, 600L)
                        state.requestRefresh(650L)
                    }
                }
            }
            return
        }
        scope.launch(Dispatchers.IO) { commitFallback(value) }
    }

    private fun commitFallback(value: Float) {
        val ok = (Settings.System.canWrite(app) && CcBrightness.writeLive(app, value)) ||
            CcBrightness.commitViaShell(app, value)
        // The Shizuku path may have left a drag override behind; release it now the setting is written.
        if (ok) CcDisplayBrightness.clearTemporary()
        if (!ok) toast("Connect Shizuku (or allow \"Modify system settings\") to change brightness.")
    }

    fun onAutoBrightness(auto: Boolean) {
        scope.launch(Dispatchers.IO) {
            if (!CcBrightness.setAuto(app, auto)) {
                toast("Allow \"Modify system settings\" or connect Shizuku to change adaptive brightness.")
            }
            state.requestRefresh(100L)
        }
    }

    fun onVolumeChange(value: Float) {
        CcVolume.write(app, value)
    }

    fun saveLayout(items: List<CcLayoutItem>) {
        val style = config.value?.style ?: CC_STYLE_17
        scope.launch { CcPrefs.saveLayout(style, items) }
    }

    fun resetLayout() {
        val style = config.value?.style ?: CC_STYLE_17
        saveLayout(CcTiles.defaultLayout(style))
    }

    private class KeyRoot(context: Context) : FrameLayout(context) {
        var onBack: (() -> Unit)? = null

        // Gesture back on near-stock Android (Motorola etc.) is delivered through the window's
        // OnBackInvokedDispatcher once the app opts in (enableOnBackInvokedCallback), and NOT as a
        // KEYCODE_BACK key event. ColorOS still sends the key event, which is why it only worked
        // there. Overlay windows have no Activity, so register the callback on the root view's own
        // dispatcher.
        private var backCallback: android.window.OnBackInvokedCallback? = null
        private var backDispatcher: android.window.OnBackInvokedDispatcher? = null

        override fun onAttachedToWindow() {
            super.onAttachedToWindow()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val dispatcher = findOnBackInvokedDispatcher() ?: return
                val cb = android.window.OnBackInvokedCallback { onBack?.invoke() }
                backCallback = cb
                backDispatcher = dispatcher
                runCatching {
                    dispatcher.registerOnBackInvokedCallback(
                        android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,
                        cb,
                    )
                }
            }
        }

        override fun onDetachedFromWindow() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val cb = backCallback
                if (cb != null) runCatching { backDispatcher?.unregisterOnBackInvokedCallback(cb) }
            }
            backCallback = null
            backDispatcher = null
            super.onDetachedFromWindow()
        }

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBack?.invoke()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    companion object {
        const val PANEL_CONTROLS = 0
        const val PANEL_NOTIFICATIONS = 1

        private const val FLING_PX_PER_S = 380f
        private const val CLOSE_FLING_PX_PER_S = 320f
        private const val QUICK_SWIPE_MAX_MS = 420L

        private const val COVER_HEAD_START = 0.62f
        private const val COVER_READY_PROGRESS = 0.7f
        private const val COVER_DURATION_MS = 220
        private const val POST_CLOSE_SETTLE_MS = 32L

        /** Pixel's shade open/close duration for taps and tile opens. */
        const val OPEN_DURATION_MS = 368
        private const val AGAINST_FLING_DURATION_MS = 350
        private const val MIN_FLING_DURATION_MS = 150
        private const val FLING_SLOWDOWN = 1.35f

        private const val BLUR_STEP_PX = 8
        private const val BLUR_MIN_INTERVAL_MS = 16L

        val EmphasizedPath: Easing = CubicBezierEasing(0.3f, 0f, 0.1f, 1f)
        val FastOutSlowIn: Easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)
        val LinearOutSlowIn: Easing = CubicBezierEasing(0f, 0f, 0.2f, 1f)

        /** Last measured panel height per panel type, so the next pull maps correctly from frame 0. */
        private val lastMeasuredHeights = IntArray(2)
        @Volatile var cachedConfig: CcConfig? = null
    }
}

internal fun computeSettleTarget(
    progress: Float,
    velocityY: Float,
    distancePx: Float,
    durationMs: Long,
    minQuickSwipePx: Float,
    flingThresholdPxPerS: Float,
    closeFlingThresholdPxPerS: Float,
    quickSwipeMaxMs: Long,
    forceTarget: Float? = null,
): Float {
    if (forceTarget != null) return forceTarget
    val quickDownSwipe = velocityY >= 0f &&
        distancePx >= minQuickSwipePx &&
        durationMs in 1L..quickSwipeMaxMs
    val quickUpSwipe = velocityY <= 0f &&
        distancePx >= minQuickSwipePx &&
        durationMs in 1L..quickSwipeMaxMs
    return when {
        velocityY < -closeFlingThresholdPxPerS -> 0f
        velocityY > flingThresholdPxPerS -> 1f
        quickUpSwipe -> 0f
        quickDownSwipe -> 1f
        progress < 0.85f && velocityY <= -120f -> 0f
        progress > 0.14f && velocityY >= 140f -> 1f
        progress > 0.5f -> 1f
        else -> 0f
    }
}
