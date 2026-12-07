// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.charging

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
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
import app.spectra.tweaker.utils.SpectraLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Everything the overlay needs, read once from preferences each time it is shown. */
data class ChargingOverlayConfig(
    val style: ChargingStyle,
    val accentHex: String,
    val dynamicColor: Boolean,
    val showPercent: Boolean,
    val showInfo: Boolean,
    val tapDismiss: Boolean,
    val overLockscreen: Boolean,
    val haptic: Boolean,
    /** Seconds, 0 = until the charger is removed. */
    val durationSec: Int,
)

suspend fun loadChargingOverlayConfig(): ChargingOverlayConfig = ChargingOverlayConfig(
    style = ChargingStyle.fromKey(AppPreferences.get(AppPreferences.CHARGING_ANIMATION_STYLE, ChargingStyle.Default.key).first()),
    accentHex = AppPreferences.get(AppPreferences.CHARGING_ANIMATION_COLOR, "#FFD600").first(),
    dynamicColor = AppPreferences.get(AppPreferences.CHARGING_ANIMATION_DYNAMIC_COLOR, false).first(),
    showPercent = AppPreferences.get(AppPreferences.CHARGING_ANIMATION_SHOW_PCT, true).first(),
    showInfo = AppPreferences.get(AppPreferences.CHARGING_ANIMATION_SHOW_INFO, true).first(),
    tapDismiss = AppPreferences.get(AppPreferences.CHARGING_ANIMATION_TAP_DISMISS, true).first(),
    overLockscreen = AppPreferences.get(AppPreferences.CHARGING_ANIMATION_LOCKSCREEN, false).first(),
    haptic = AppPreferences.get(AppPreferences.CHARGING_ANIMATION_HAPTIC, true).first(),
    durationSec = AppPreferences.get(AppPreferences.CHARGING_ANIMATION_DURATION, 4).first(),
)

fun parseChargingAccent(hex: String, fallback: Color): Color =
    try { Color(android.graphics.Color.parseColor(hex)) } catch (_: Exception) { fallback }

/** Lifecycle and saved-state owner so a ComposeView can live inside a plain WindowManager window. */
private class OverlayOwner : LifecycleOwner, SavedStateRegistryOwner {
    private val registry = LifecycleRegistry(this)
    private val controller = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry: SavedStateRegistry get() = controller.savedStateRegistry

    fun start() {
        controller.performRestore(null)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun stop() {
        registry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        registry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    }
}

private class Session(
    val view: ComposeView,
    val owner: OverlayOwner,
    val visible: MutableState<Boolean>,
)

/**
 * Puts the charging animation in a window above other apps. One instance shows at most one overlay.
 * All calls must happen on the main thread.
 */
class ChargingOverlayHost(context: Context) {

    private val appContext = context.applicationContext
    private val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private var session: Session? = null
    private var stateJob: Job? = null
    private var dismissJob: Job? = null
    private val uiState = mutableStateOf(ChargingUiState())

    val isShowing: Boolean get() = session != null

    /** Returns false if the overlay permission is missing or the window could not be added. */
    fun show(config: ChargingOverlayConfig): Boolean {
        if (!Settings.canDrawOverlays(appContext)) return false
        dismiss(animated = false)

        val owner = OverlayOwner().also { it.start() }
        val visible = mutableStateOf(true)
        uiState.value = ChargingBatteryReader.snapshot(appContext).copy(charging = true)

        val view = ComposeView(appContext).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                ChargingOverlayRoot(
                    config = config,
                    visible = visible,
                    uiState = uiState,
                    onDismiss = { dismiss() },
                )
            }
        }

        try {
            windowManager.addView(view, buildParams(config))
        } catch (e: Exception) {
            SpectraLog.w("ChargingOverlayHost", "addView failed", e)
            owner.stop()
            return false
        }
        session = Session(view, owner, visible)

        if (config.haptic) {
            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        }

        // Live level, watts and time to full while the overlay is up.
        stateJob = scope.launch {
            ChargingBatteryReader.flow(appContext).collect { uiState.value = it.copy(charging = true) }
        }
        if (config.durationSec > 0) {
            dismissJob = scope.launch {
                delay(config.durationSec * 1000L)
                dismiss()
            }
        }
        return true
    }

    fun dismiss(animated: Boolean = true) {
        dismissJob?.cancel()
        dismissJob = null
        stateJob?.cancel()
        stateJob = null
        val s = session ?: return
        session = null
        if (animated) {
            s.visible.value = false
            scope.launch {
                delay(EXIT_MS)
                remove(s)
            }
        } else {
            remove(s)
        }
    }

    /** Call when the owner is done with this host for good. */
    fun release() {
        dismiss(animated = false)
        scope.cancel()
    }

    private fun remove(s: Session) {
        try { windowManager.removeViewImmediate(s.view) } catch (_: Exception) { }
        try { s.view.disposeComposition() } catch (_: Exception) { }
        s.owner.stop()
    }

    @Suppress("DEPRECATION")
    private fun buildParams(config: ChargingOverlayConfig): WindowManager.LayoutParams {
        val compact = config.style.compact
        var flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        // The pill never blocks touches. Full-screen styles only take touches when tap-to-dismiss is on.
        if (compact || !config.tapDismiss) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        if (!compact) flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        // Experimental: many OEMs still hide application overlays above the keyguard.
        if (config.overLockscreen) flags = flags or WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED

        val size = if (compact) WindowManager.LayoutParams.WRAP_CONTENT else WindowManager.LayoutParams.MATCH_PARENT
        val p = WindowManager.LayoutParams(
            size, size,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            flags,
            PixelFormat.TRANSLUCENT,
        )
        if (compact) {
            p.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            val res = appContext.resources
            val id = res.getIdentifier("status_bar_height", "dimen", "android")
            val statusBar = if (id > 0) res.getDimensionPixelSize(id) else 0
            p.y = statusBar + (12 * res.displayMetrics.density).toInt()
        } else {
            p.gravity = Gravity.TOP or Gravity.START
            p.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        p.title = "SpectraChargingAnimation"
        return p
    }

    private companion object {
        const val EXIT_MS = 300L
    }
}

@Composable
private fun ChargingOverlayRoot(
    config: ChargingOverlayConfig,
    visible: State<Boolean>,
    uiState: State<ChargingUiState>,
    onDismiss: () -> Unit,
) {
    SpectraExpressiveTheme(
        darkTheme = true,
        dynamicColor = config.dynamicColor,
        customPrimaryHex = if (config.dynamicColor) "" else config.accentHex,
    ) {
        val themePrimary = MaterialTheme.colorScheme.primary
        val accent = if (config.dynamicColor) themePrimary else parseChargingAccent(config.accentHex, themePrimary)

        // Animates in once composed, and back out when the host sets visible to false.
        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { entered = true }
        val target = if (entered && visible.value) 1f else 0f
        val t by animateFloatAsState(
            targetValue = target,
            animationSpec = tween(if (target == 1f) 420 else 260, easing = FastOutSlowInEasing),
            label = "chargingOverlayEnter",
        )

        val compact = config.style.compact
        val animate = Modifier.graphicsLayer {
            alpha = t
            if (compact) {
                translationY = -(1f - t) * 80.dp.toPx()
            } else {
                val s = 0.94f + 0.06f * t
                scaleX = s
                scaleY = s
            }
        }
        val gestures = if (!compact && config.tapDismiss) {
            Modifier
                .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) }
                .pointerInput(Unit) {
                    detectVerticalDragGestures(onVerticalDrag = { change, dy ->
                        if (dy < -18f) {
                            change.consume()
                            onDismiss()
                        }
                    })
                }
        } else Modifier

        ChargingOverlayContent(
            style = config.style,
            accent = accent,
            state = uiState.value,
            showPercent = config.showPercent,
            showInfo = config.showInfo,
            modifier = animate.then(gestures),
        )
    }
}
