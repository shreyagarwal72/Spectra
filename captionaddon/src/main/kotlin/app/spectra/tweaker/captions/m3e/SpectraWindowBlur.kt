// SPDX-License-Identifier: MIT
// Adapted from Petal Browser (PetalWindowBlur.kt)
package app.spectra.tweaker.captions.m3e

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.preference.PreferenceManager
import app.spectra.tweaker.captions.MainActivity
import java.util.function.Consumer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Universal live background blur: blurs whatever is visible BEHIND a window (bottom sheet, dialog,
 * menu). Supports two engines picked automatically per device ([PetalBlurMethod]):
 *  - SYSTEM: OS compositor blur (`blurBehindRadius`, Android 12+ when `isCrossWindowBlurEnabled == true`).
 *  - IN_APP: PixelCopy low-res capture + 3-pass box blur on a background thread (~20 fps),
 *    working even when the OEM disables cross-window blur.
 */
enum class PetalBlurSurface(val key: String) {
    OVERFLOW_MENU("spectra_blur_overflow_menu"),
    SHEETS("spectra_blur_sheets"),
    PREDICTIVE_BACK("spectra_blur_predictive_back"),
    DIALOGS("spectra_blur_dialogs"),
}

enum class PetalBlurMethod(val id: String, val label: String) {
    AUTO("auto", "Auto (Best)"),
    SYSTEM("system", "System"),
    IN_APP("inapp", "In-App");

    companion object {
        fun fromId(id: String?): PetalBlurMethod = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class PetalBlurMode { SYSTEM, IN_APP, NONE }

object PetalBlurPrefs {
    const val KEY_ENABLED = "spectra_blur_enabled"
    const val KEY_STRENGTH = "spectra_blur_strength"
    const val KEY_DIM = "spectra_blur_dim"
    const val KEY_METHOD = "spectra_blur_method"
    const val PREFIX = "spectra_blur_"

    const val DEFAULT_STRENGTH_DP = 24f
    const val DEFAULT_DIM = 0.14f
    const val MAX_STRENGTH_DP = 60f
    const val MAX_DIM = 0.5f
    private const val MAX_RADIUS_PX = 200

    @JvmStatic
    fun surfaceEnabled(sp: SharedPreferences, surface: PetalBlurSurface): Boolean {
        if (!sp.getBoolean(KEY_ENABLED, true)) return false
        return sp.getBoolean(surface.key, true)
    }

    @JvmStatic
    fun strengthDp(sp: SharedPreferences): Float =
        sp.getFloat(KEY_STRENGTH, DEFAULT_STRENGTH_DP).coerceIn(0f, MAX_STRENGTH_DP)

    @JvmStatic
    fun dim(sp: SharedPreferences): Float =
        sp.getFloat(KEY_DIM, DEFAULT_DIM).coerceIn(0f, MAX_DIM)

    @JvmStatic
    fun method(sp: SharedPreferences): PetalBlurMethod =
        PetalBlurMethod.fromId(sp.getString(KEY_METHOD, PetalBlurMethod.AUTO.id))

    @JvmStatic
    fun isOsBlurAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return try {
            context.getSystemService(WindowManager::class.java)?.isCrossWindowBlurEnabled == true
        } catch (_: Throwable) {
            false
        }
    }

    @JvmStatic
    fun resolveMode(method: PetalBlurMethod, osAvailable: Boolean): PetalBlurMode = when (method) {
        PetalBlurMethod.AUTO -> if (osAvailable) PetalBlurMode.SYSTEM else PetalBlurMode.IN_APP
        PetalBlurMethod.SYSTEM -> if (osAvailable) PetalBlurMode.SYSTEM else PetalBlurMode.NONE
        PetalBlurMethod.IN_APP -> PetalBlurMode.IN_APP
    }

    @JvmStatic
    fun radiusPx(strengthDp: Float, density: Float): Int =
        (strengthDp * density).toInt().coerceIn(0, MAX_RADIUS_PX)
}

@Immutable
data class PetalBlurState(
    val enabled: Boolean,
    val mode: PetalBlurMode,
    val strengthDp: Float,
    val dim: Float,
) {
    val active: Boolean get() = enabled && mode != PetalBlurMode.NONE
}

internal fun isTranslucentHost(context: Context): Boolean {
    return try {
        val a = context.theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowIsTranslucent))
        val v = a.getBoolean(0, false)
        a.recycle()
        v && findActivity(context) !is MainActivity
    } catch (_: Throwable) {
        false
    }
}

private fun readState(
    sp: SharedPreferences,
    surface: PetalBlurSurface,
    osAvailable: Boolean,
    translucentHost: Boolean = false,
): PetalBlurState {
    val enabled = PetalBlurPrefs.surfaceEnabled(sp, surface)
    var resolved = if (enabled) PetalBlurPrefs.resolveMode(PetalBlurPrefs.method(sp), osAvailable) else PetalBlurMode.NONE
    if (translucentHost && resolved == PetalBlurMode.IN_APP) resolved = PetalBlurMode.NONE
    return PetalBlurState(
        enabled = enabled,
        mode = resolved,
        strengthDp = PetalBlurPrefs.strengthDp(sp),
        dim = PetalBlurPrefs.dim(sp),
    )
}

private fun findActivity(context: Context): Activity? {
    var c: Context? = context
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

internal interface PetalBlurTarget {
    fun set(radiusPx: Int, dim: Float?)
    fun reset()
}

private class WindowBlurTarget(private val window: Window) : PetalBlurTarget {
    override fun set(radiusPx: Int, dim: Float?) {
        try {
            if (!window.decorView.isAttachedToWindow) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (radiusPx > 0) window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                val lp = window.attributes
                lp.blurBehindRadius = radiusPx
                window.attributes = lp
            }
            if (dim != null) {
                if (dim > 0f) window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                window.setDimAmount(dim)
            }
        } catch (_: Throwable) {
        }
    }

    override fun reset() {
        try {
            if (!window.decorView.isAttachedToWindow) return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                val lp = window.attributes
                lp.blurBehindRadius = 0
                window.attributes = lp
            }
        } catch (_: Throwable) {
        }
    }
}

private class ViewBlurTarget(private val view: View) : PetalBlurTarget {
    private fun apply(radiusPx: Int, dim: Float?) {
        try {
            val root = view.rootView
            if (!root.isAttachedToWindow) return
            val lp = root.layoutParams as? WindowManager.LayoutParams ?: return
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                lp.blurBehindRadius = radiusPx
                lp.flags = if (radiusPx > 0) lp.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                else lp.flags and WindowManager.LayoutParams.FLAG_BLUR_BEHIND.inv()
            }
            if (dim != null) {
                lp.dimAmount = dim
                lp.flags = if (dim > 0f) lp.flags or WindowManager.LayoutParams.FLAG_DIM_BEHIND
                else lp.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND.inv()
            }
            root.context.getSystemService(WindowManager::class.java)?.updateViewLayout(root, lp)
        } catch (_: Throwable) {
        }
    }

    override fun set(radiusPx: Int, dim: Float?) = apply(radiusPx, dim)
    override fun reset() = apply(0, null)
}

class PetalBackdropDrawable : Drawable() {
    @Volatile
    var bitmap: Bitmap? = null
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var fade = 0

    override fun draw(canvas: Canvas) {
        val b = bitmap ?: return
        if (b.isRecycled || fade <= 0) return
        paint.alpha = fade
        canvas.drawBitmap(b, null, bounds, paint)
    }

    override fun setAlpha(alpha: Int) {
        if (fade != alpha) {
            fade = alpha
            invalidateSelf()
        }
    }

    override fun getAlpha(): Int = fade
    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

private object PetalBackdropThread {
    val handler: Handler by lazy {
        val t = HandlerThread("SpectraBackdropBlur").apply { start() }
        Handler(t.looper)
    }
}

internal class PetalBackdropCapturer(
    private val hostWindow: () -> Window?,
    private val drawable: PetalBackdropDrawable,
) {
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var radiusPx = 0
    private var running = false
    @Volatile private var inFlight = false
    private var copy: Bitmap? = null
    private var svCopy: Bitmap? = null
    private var composed: Bitmap? = null
    private val outs = arrayOfNulls<Bitmap>(2)
    private var outIndex = 0
    private var pixelsA = IntArray(0)
    private var pixelsB = IntArray(0)

    private val inFlightWatchdog = Runnable { inFlight = false }

    private val tick = object : Runnable {
        override fun run() {
            if (!running) return
            capture()
            main.postDelayed(this, FRAME_INTERVAL_MS)
        }
    }

    fun setRadius(px: Int) {
        radiusPx = px
    }

    fun start() {
        if (running) return
        running = true
        capture()
        main.postDelayed(tick, FRAME_INTERVAL_MS)
    }

    fun stop() {
        running = false
        inFlight = false
        main.removeCallbacks(tick)
        main.removeCallbacks(inFlightWatchdog)
    }

    fun release() {
        stop()
        main.post { drawable.bitmap = null }
        PetalBackdropThread.handler.post {
            try { copy?.recycle() } catch (_: Throwable) {}
            try { svCopy?.recycle() } catch (_: Throwable) {}
            try { composed?.recycle() } catch (_: Throwable) {}
            outs[0]?.let { try { it.recycle() } catch (_: Throwable) {} }
            outs[1]?.let { try { it.recycle() } catch (_: Throwable) {} }
            copy = null
            svCopy = null
            composed = null
            outs[0] = null
            outs[1] = null
            pixelsA = IntArray(0)
            pixelsB = IntArray(0)
        }
    }

    private fun capture() {
        if (!running || inFlight) return
        val window = hostWindow() ?: return
        val decor = window.decorView
        if (!decor.isAttachedToWindow || decor.width <= 0 || decor.height <= 0) return
        val w = max(MIN_SIDE, decor.width / DOWNSCALE)
        val h = max(MIN_SIDE, decor.height / DOWNSCALE)
        var bmp = copy
        if (bmp == null || bmp.width != w || bmp.height != h) {
            try { bmp?.recycle() } catch (_: Throwable) {}
            bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            copy = bmp
        }
        val sv = findVisibleSurfaceView(decor)
        var svRect: Rect? = null
        if (sv != null) {
            val loc = IntArray(2)
            sv.getLocationInWindow(loc)
            val dl = IntArray(2)
            decor.getLocationInWindow(dl)
            val sx = w.toFloat() / decor.width
            val sy = h.toFloat() / decor.height
            val l = ((loc[0] - dl[0]) * sx).roundToInt()
            val t = ((loc[1] - dl[1]) * sy).roundToInt()
            svRect = Rect(l, t, l + max(1, (sv.width * sx).roundToInt()), t + max(1, (sv.height * sy).roundToInt()))
        }
        inFlight = true
        main.removeCallbacks(inFlightWatchdog)
        main.postDelayed(inFlightWatchdog, 250L)
        try {
            val target = bmp
            PixelCopy.request(window, target, { result ->
                if (result != PixelCopy.SUCCESS) {
                    main.removeCallbacks(inFlightWatchdog)
                    inFlight = false
                } else if (sv != null && svRect != null) {
                    copySurfaceView(sv, svRect, target)
                } else {
                    process(target)
                }
            }, PetalBackdropThread.handler)
        } catch (_: Throwable) {
            main.removeCallbacks(inFlightWatchdog)
            inFlight = false
        }
    }

    private fun copySurfaceView(sv: SurfaceView, rect: Rect, windowCopy: Bitmap) {
        try {
            val rw = max(1, rect.width())
            val rh = max(1, rect.height())
            var s = svCopy
            if (s == null || s.width != rw || s.height != rh) {
                s = Bitmap.createBitmap(rw, rh, Bitmap.Config.ARGB_8888)
                svCopy = s
            }
            val dst = s
            PixelCopy.request(sv, dst, { result ->
                try {
                    if (result == PixelCopy.SUCCESS) {
                        var c = composed
                        if (c == null || c.width != windowCopy.width || c.height != windowCopy.height) {
                            c = Bitmap.createBitmap(windowCopy.width, windowCopy.height, Bitmap.Config.ARGB_8888)
                            composed = c
                        }
                        val canvas = Canvas(c)
                        canvas.drawColor(0, PorterDuff.Mode.CLEAR)
                        canvas.drawBitmap(dst, null, rect, null)
                        canvas.drawBitmap(windowCopy, 0f, 0f, null)
                        process(c)
                    } else {
                        process(windowCopy)
                    }
                } catch (_: Throwable) {
                    inFlight = false
                }
            }, PetalBackdropThread.handler)
        } catch (_: Throwable) {
            process(windowCopy)
        }
    }

    private fun findVisibleSurfaceView(root: View): SurfaceView? {
        if (root.visibility != View.VISIBLE) return null
        if (root is SurfaceView) {
            return if (root.width > 0 && root.height > 0 && root.holder.surface?.isValid == true) root else null
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) findVisibleSurfaceView(root.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun process(src: Bitmap) {
        try {
            val w = src.width
            val h = src.height
            val n = w * h
            if (pixelsA.size != n) {
                pixelsA = IntArray(n)
                pixelsB = IntArray(n)
            }
            src.getPixels(pixelsA, 0, w, 0, 0, w, h)
            val r = (radiusPx * SIGMA_PER_RADIUS / DOWNSCALE).roundToInt()
            val blurred = if (r >= 1) boxBlur3(pixelsA, pixelsB, w, h, r) else pixelsA
            var out = outs[outIndex]
            if (out == null || out.width != w || out.height != h) {
                out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                outs[outIndex] = out
            }
            out.setPixels(blurred, 0, w, 0, 0, w, h)
            val ready = out
            outIndex = 1 - outIndex
            main.post {
                main.removeCallbacks(inFlightWatchdog)
                inFlight = false
                if (running) {
                    drawable.bitmap = ready
                    drawable.invalidateSelf()
                }
            }
        } catch (_: Throwable) {
            main.removeCallbacks(inFlightWatchdog)
            inFlight = false
        }
    }

    private companion object {
        const val FRAME_INTERVAL_MS = 50L
        const val DOWNSCALE = 6
        const val MIN_SIDE = 48
        const val SIGMA_PER_RADIUS = 0.6f
    }
}

private fun boxBlur3(a: IntArray, b: IntArray, w: Int, h: Int, r: Int): IntArray {
    var src = a
    var dst = b
    repeat(3) {
        for (y in 0 until h) blurLine(src, dst, y * w, 1, w, r)
        var t = src; src = dst; dst = t
        for (x in 0 until w) blurLine(src, dst, x, w, h, r)
        t = src; src = dst; dst = t
    }
    return src
}

private fun blurLine(src: IntArray, dst: IntArray, start: Int, stride: Int, len: Int, r: Int) {
    val div = 2 * r + 1
    var rs = 0
    var gs = 0
    var bs = 0
    for (i in -r..r) {
        val p = src[start + min(len - 1, max(0, i)) * stride]
        rs += (p shr 16) and 0xFF
        gs += (p shr 8) and 0xFF
        bs += p and 0xFF
    }
    for (i in 0 until len) {
        dst[start + i * stride] = (0xFF shl 24) or ((rs / div) shl 16) or ((gs / div) shl 8) or (bs / div)
        val add = src[start + min(len - 1, i + r + 1) * stride]
        val sub = src[start + max(0, i - r) * stride]
        rs += ((add shr 16) and 0xFF) - ((sub shr 16) and 0xFF)
        gs += ((add shr 8) and 0xFF) - ((sub shr 8) and 0xFF)
        bs += (add and 0xFF) - (sub and 0xFF)
    }
}

internal class PetalBlurController(
    private val target: PetalBlurTarget,
    private val setBackdrop: (Drawable?) -> Unit,
    private val hostWindow: () -> Window?,
    private val manageDim: Boolean = true,
) {
    private var animator: ValueAnimator? = null
    private var animGoal = -1f
    private var fraction = 0f
    private var mode = PetalBlurMode.NONE
    private var radiusPx = 0
    private var blurDim = 0f
    private var fallbackDim: Float? = 0f
    private var released = false
    private var drawable: PetalBackdropDrawable? = null
    private var capturer: PetalBackdropCapturer? = null

    fun update(mode: PetalBlurMode, visible: Boolean, radiusPx: Int, blurDim: Float, fallbackDim: Float?) {
        if (released) return
        switchMode(mode)
        this.radiusPx = radiusPx
        this.blurDim = blurDim
        this.fallbackDim = fallbackDim
        capturer?.setRadius(radiusPx)
        if (mode == PetalBlurMode.NONE) {
            animator?.cancel()
            animator = null
            animGoal = -1f
            fraction = 0f
            render()
            return
        }
        val goal = if (visible) 1f else 0f
        if (fraction == goal) {
            animator?.cancel()
            animator = null
            animGoal = -1f
            render()
            return
        }
        if (animator != null && animGoal == goal) {
            render()
            return
        }
        animator?.cancel()
        animGoal = goal
        animator = ValueAnimator.ofFloat(fraction, goal).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener {
                fraction = it.animatedValue as Float
                render()
            }
            start()
        }
    }

    private fun switchMode(newMode: PetalBlurMode) {
        if (newMode == mode) return
        when (mode) {
            PetalBlurMode.SYSTEM -> target.reset()
            PetalBlurMode.IN_APP -> stopBackdrop()
            PetalBlurMode.NONE -> {}
        }
        mode = newMode
        if (newMode == PetalBlurMode.IN_APP) startBackdrop()
    }

    private fun startBackdrop() {
        val d = PetalBackdropDrawable()
        drawable = d
        setBackdrop(d)
        capturer = PetalBackdropCapturer(hostWindow, d).also {
            it.setRadius(radiusPx)
            it.start()
        }
    }

    private fun stopBackdrop() {
        capturer?.release()
        capturer = null
        drawable = null
        setBackdrop(null)
    }

    private fun render() {
        val dim: Float? = if (!manageDim) null
        else if (mode != PetalBlurMode.NONE) blurDim * fraction
        else fallbackDim
        when (mode) {
            PetalBlurMode.SYSTEM -> target.set((radiusPx * fraction).toInt(), dim)
            PetalBlurMode.IN_APP -> {
                drawable?.alpha = (255 * fraction).roundToInt().coerceIn(0, 255)
                target.set(0, dim)
            }
            PetalBlurMode.NONE -> target.set(0, dim)
        }
    }

    fun release() {
        released = true
        animator?.cancel()
        animator = null
        if (mode == PetalBlurMode.IN_APP) stopBackdrop()
        target.reset()
    }
}

@Composable
fun rememberPetalBlurState(surface: PetalBlurSurface): PetalBlurState {
    val context = LocalContext.current
    val sp = remember(context) { PreferenceManager.getDefaultSharedPreferences(context) }
    var osAvailable by remember(context) { mutableStateOf(PetalBlurPrefs.isOsBlurAvailable(context)) }
    val translucent = remember(context) { isTranslucentHost(context) }
    var state by remember(sp, surface) { mutableStateOf(readState(sp, surface, osAvailable, translucent)) }
    DisposableEffect(sp, surface, context) {
        val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key.startsWith(PetalBlurPrefs.PREFIX)) {
                state = readState(sp, surface, osAvailable, translucent)
            }
        }
        sp.registerOnSharedPreferenceChangeListener(prefListener)
        var wm: WindowManager? = null
        var osListener: Consumer<Boolean>? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                wm = context.getSystemService(WindowManager::class.java)
                osListener = Consumer { enabled ->
                    osAvailable = enabled
                    state = readState(sp, surface, enabled, translucent)
                }
                wm?.addCrossWindowBlurEnabledListener(ContextCompat.getMainExecutor(context), osListener)
            } catch (_: Throwable) {
                osListener = null
            }
        }
        osAvailable = PetalBlurPrefs.isOsBlurAvailable(context)
        state = readState(sp, surface, osAvailable, translucent)
        onDispose {
            sp.unregisterOnSharedPreferenceChangeListener(prefListener)
            val l = osListener
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && l != null) {
                try {
                    wm?.removeCrossWindowBlurEnabledListener(l)
                } catch (_: Throwable) {
                }
            }
        }
    }
    return state
}

@Composable
fun PetalWindowBlurEffect(
    state: PetalBlurState,
    fallbackDim: Float,
    visible: Boolean = true,
    manageDim: Boolean = true,
) {
    val view = LocalView.current
    val context = LocalContext.current
    val density = LocalDensity.current.density
    val controller = remember(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        val host = findActivity(context)?.window
        if (window != null) {
            PetalBlurController(
                target = WindowBlurTarget(window),
                setBackdrop = { d -> window.setBackgroundDrawable(d ?: ColorDrawable(android.graphics.Color.TRANSPARENT)) },
                hostWindow = { host },
                manageDim = manageDim,
            )
        } else {
            PetalBlurController(
                target = ViewBlurTarget(view),
                setBackdrop = { d -> view.rootView.background = d },
                hostWindow = { host },
                manageDim = manageDim,
            )
        }
    }
    DisposableEffect(controller) { onDispose { controller.release() } }
    DisposableEffect(controller, state, fallbackDim, visible, density) {
        controller.update(
            mode = if (state.enabled) state.mode else PetalBlurMode.NONE,
            visible = visible,
            radiusPx = PetalBlurPrefs.radiusPx(state.strengthDp, density),
            blurDim = state.dim,
            fallbackDim = fallbackDim,
        )
        onDispose { }
    }
}

@Composable
fun rememberPetalSheetScrim(surface: PetalBlurSurface): Color {
    val state = rememberPetalBlurState(surface)
    return if (state.active) Color.Black.copy(alpha = state.dim)
    else BottomSheetDefaults.ScrimColor
}

@Composable
fun PetalSheetBlur(surface: PetalBlurSurface) {
    PetalWindowBlurEffect(
        state = rememberPetalBlurState(surface),
        fallbackDim = 0f,
        visible = true,
        manageDim = false,
    )
}
