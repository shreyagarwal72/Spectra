// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.Toast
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
import app.spectra.tweaker.features.powermenu.PowerMenuBackdrop
import app.spectra.tweaker.features.powermenu.PowerMenuLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
    private var scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private var root: KeyRoot? = null
    private var params: WindowManager.LayoutParams? = null
    private var nativeBlur = false
    private var lastBlurRadius = -1

    val density: Float = context.resources.displayMetrics.density
    val state = CcStateHolder(context)
    val mediaTracker = CcMediaTracker(context)

    /** 0 = hidden, 1 = fully open. Read in graphics layers, so animating it never recomposes. */
    val progress = mutableFloatStateOf(0f)
    val openState = mutableStateOf(false)
    val editing = mutableStateOf(false)
    val config = mutableStateOf<CcConfig?>(null)

    /** A blurred screenshot, only when the window cannot blur what is behind it. */
    val backdrop = mutableStateOf<Bitmap?>(null)
    val hasBlur: Boolean get() = nativeBlur || backdrop.value != null

    /** Height of the panel in px, updated by the UI once measured. */
    var panelHeightPx: Int = 0

    // The UI animates towards [settleTarget] whenever [settleToken] changes.
    val settleToken = mutableIntStateOf(0)
    @Volatile var settleTarget: Float? = null
    @Volatile var settleVelocity: Float = 0f

    val isShowing: Boolean get() = root != null
    val isOpen: Boolean get() = openState.value

    // ---- window ----------------------------------------------------------------------------

    /** Adds the (still invisible) window. Safe to call more than once. */
    fun prepare(): Boolean {
        if (root != null) return true

        nativeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            runCatching { windowManager.isCrossWindowBlurEnabled }.getOrDefault(false)

        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        val container = KeyRoot(context).apply {
            setViewTreeLifecycleOwner(this@ControlCenterController)
            setViewTreeSavedStateRegistryOwner(this@ControlCenterController)
            isFocusableInTouchMode = true
            onBack = {
                if (editing.value) editing.value = false else requestClose()
            }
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
        root = container
        params = lp

        state.start()
        scope.launch {
            CcPrefs.configFlow().collect { cfg ->
                config.value = cfg
                if (cfg.showMedia) mediaTracker.start() else mediaTracker.stop()
                if (cfg.layout.any { it.id == CcTiles.HOTSPOT }) state.refreshHotspot()
            }
        }
        if (!nativeBlur) {
            // No window blur on this phone (or it is switched off): use a screenshot instead.
            scope.launch {
                val result = PowerMenuBackdrop.prepare(windowManager, a11y, false)
                backdrop.value = result.bitmap
            }
        }
        return true
    }

    /** Opens the panel with the spring animation (tile, settings button, shade cover). */
    fun open() {
        if (prepare()) settle(0f, 1f)
    }

    fun requestClose() {
        if (root == null) return
        editing.value = false
        settle(0f, 0f)
    }

    /** Called with the finger's distance from where the pull began. */
    fun dragTo(dyPx: Float) {
        if (root == null) return
        cancelSettle()
        val h = if (panelHeightPx > 0) panelHeightPx.toFloat() else 520f * density
        progress.floatValue = (dyPx / (h * 0.85f)).coerceIn(0f, 1f)
    }

    /** Called when the open panel itself is dragged. [fraction] is a share of the panel height. */
    fun dragBy(fraction: Float) {
        if (root == null) return
        cancelSettle()
        progress.floatValue = (progress.floatValue + fraction).coerceIn(0f, 1f)
    }

    /** [velocityY] in px/s, positive = down. [forceTarget] skips the fling logic. */
    fun settle(velocityY: Float, forceTarget: Float? = null) {
        if (root == null) return
        val target = forceTarget ?: when {
            velocityY > FLING_PX_PER_S -> 1f
            velocityY < -FLING_PX_PER_S -> 0f
            progress.floatValue > 0.5f -> 1f
            else -> 0f
        }
        val h = if (panelHeightPx > 0) panelHeightPx.toFloat() else 520f * density
        settleVelocity = velocityY / h
        settleTarget = target
        settleToken.intValue = settleToken.intValue + 1
    }

    private fun cancelSettle() {
        settleTarget = null
        settleToken.intValue = settleToken.intValue + 1
    }

    /** The UI finished animating to [target]. */
    fun onSettled(target: Float) {
        if (target <= 0f) dismissNow() else makeInteractive()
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

    /** Follows [progress]: the window's own blur grows as the panel comes down. */
    fun applyBlur(p: Float) {
        if (!nativeBlur) return
        val r = root ?: return
        val lp = params ?: return
        val maxPx = (config.value?.blurDp ?: 28f) * density
        val radius = ((maxPx * p.coerceIn(0f, 1f)).toInt() / 2) * 2
        if (radius == lastBlurRadius) return
        lastBlurRadius = radius
        lp.blurBehindRadius = radius
        runCatching { windowManager.updateViewLayout(r, lp) }
    }

    fun dismissNow() {
        val r = root ?: return
        root = null
        openState.value = false
        runCatching { windowManager.removeView(r) }
        state.stop()
        mediaTracker.stop()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        scope.cancel()
        onClosed()
    }

    // ---- actions used by the UI ------------------------------------------------------------

    fun toast(message: String) {
        mainHandler.post { Toast.makeText(app, message, Toast.LENGTH_SHORT).show() }
    }

    /** Closes the panel, then runs [block] once it is gone (so it is not in a screenshot, say). */
    fun closeThen(delayMs: Long, block: () -> Unit) {
        requestClose()
        mainHandler.postDelayed(block, delayMs)
    }

    fun launch(intent: Intent) {
        closeThen(220L) {
            try {
                app.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {
                toast("Could not open that page.")
            }
        }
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
            CcTiles.CAST, CcTiles.ALARM -> CcActions.detailsIntent(spec.id)?.let { launch(it) }
            CcTiles.SCREENSHOT -> closeThen(420L) {
                a11y?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT)
            }
            CcTiles.LOCK -> closeThen(150L) {
                a11y?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
            }
            CcTiles.POWER -> closeThen(280L) { PowerMenuLauncher.showOrToast(app, "control_center") }
            CcTiles.FONT -> scope.launch {
                val result = CcActions.cycleFontScale(app)
                if (!result.ok) {
                    result.message?.let { toast(it) }
                    result.fallback?.let { launch(it) }
                }
                state.requestRefresh(150L)
            }
        }
    }

    fun onTileLongClick(id: String) {
        val intent = CcActions.detailsIntent(id)
        if (intent != null) launch(intent) else toast("Nothing more to show for this tile.")
    }

    fun onBrightnessChange(value: Float) {
        CcBrightness.writeLive(app, value)
    }

    /** Without "Modify system settings" the value is applied once, through the shell, on release. */
    fun onBrightnessFinished(value: Float) {
        if (!Settings.System.canWrite(app)) {
            scope.launch(Dispatchers.IO) {
                if (!CcBrightness.commitViaShell(value)) {
                    toast("Allow \"Modify system settings\" or connect Shizuku to change brightness.")
                }
            }
        }
        state.requestRefresh(150L)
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

        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) onBack?.invoke()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
    }

    private companion object {
        const val FLING_PX_PER_S = 1200f
    }
}
