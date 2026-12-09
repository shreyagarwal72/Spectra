// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.Settings
import android.view.SurfaceControl
import android.view.View
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.lang.reflect.Method

/**
 * Pixel-style direct SurfaceControl background blur (`SurfaceControl.Transaction.setBackgroundBlurRadius`),
 * bypassing `WindowManager.isCrossWindowBlurEnabled` false-negatives on OEM ROMs while still
 * respecting `Settings.Global.disable_window_blurs`.
 */
object CcSurfaceBlur {
    @Volatile private var setBlurMethod: Method? = null
    @Volatile private var getScMethod: Method? = null
    @Volatile private var getViewRootMethod: Method? = null
    @Volatile private var initAttempted = false
    @Volatile private var available = false

    fun isSystemBlurDisabled(context: Context): Boolean = runCatching {
        Settings.Global.getInt(context.contentResolver, "disable_window_blurs", 0) == 1
    }.getOrDefault(false)

    private fun ensureInit(): Boolean {
        if (initAttempted) return available
        initAttempted = true
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            available = false
            return false
        }
        available = runCatching {
            HiddenApiBypass.addHiddenApiExemptions(
                "Landroid/view/View;",
                "Landroid/view/ViewRootImpl;",
                "Landroid/view/SurfaceControl;",
                "Landroid/view/SurfaceControl\$Transaction;",
            )
            getViewRootMethod = View::class.java.getMethod("getViewRootImpl")
            val vriClass = Class.forName("android.view.ViewRootImpl")
            getScMethod = vriClass.getMethod("getSurfaceControl")
            setBlurMethod = SurfaceControl.Transaction::class.java.getMethod(
                "setBackgroundBlurRadius",
                SurfaceControl::class.java,
                Int::class.javaPrimitiveType,
            )
            true
        }.getOrDefault(false)
        return available
    }

    fun apply(anchorView: View, radiusPx: Int): Boolean {
        if (isSystemBlurDisabled(anchorView.context)) return false
        if (!ensureInit()) return false
        return try {
            val vri = getViewRootMethod?.invoke(anchorView) ?: return false
            val sc = getScMethod?.invoke(vri) as? SurfaceControl ?: return false
            if (!sc.isValid) return false
            val tx = SurfaceControl.Transaction()
            try {
                setBlurMethod?.invoke(tx, sc, radiusPx.coerceAtLeast(0))
                tx.apply()
            } finally {
                tx.close()
            }
            true
        } catch (_: Throwable) {
            false
        }
    }
}

/**
 * Blurs what is behind the Control Center on the render thread, with no WindowManager call per
 * frame: it draws the hidden ViewRootImpl background blur drawable (the one SystemUI's shade
 * uses) and only changes its radius.
 */
class CcBlurLayer(context: Context) : View(context) {
    private var drawable: Drawable? = null
    private var setRadiusMethod: Method? = null
    private var getRadiusMethod: Method? = null
    private var isVisibleMethod: Method? = null
    private var radius = 0
    private var verified = false
    private var drawCountWithRadius = 0

    /** Invoked on fallback when the hidden blur drawable fails or ignores a non-zero radius. */
    var onBlurUnavailable: (() -> Unit)? = null

    /** [UNKNOWN] until attached, then [READY] or [FAILED]. */
    var state = UNKNOWN
        private set

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (state == UNKNOWN) create()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        drawable = null
        setRadiusMethod = null
        getRadiusMethod = null
        isVisibleMethod = null
        verified = false
        drawCountWithRadius = 0
        if (state == READY) state = UNKNOWN
    }

    private fun create() {
        if (CcSurfaceBlur.isSystemBlurDisabled(context)) {
            state = FAILED
            onBlurUnavailable?.invoke()
            return
        }
        state = try {
            HiddenApiBypass.addHiddenApiExemptions(
                "Landroid/view/View;",
                "Landroid/view/ViewRootImpl;",
                "Lcom/android/internal/graphics/drawable/BackgroundBlurDrawable;",
            )
            val viewRoot = View::class.java.getMethod("getViewRootImpl").invoke(this)
                ?: error("no ViewRootImpl")
            val d = viewRoot.javaClass.getMethod("createBackgroundBlurDrawable").invoke(viewRoot) as? Drawable
                ?: error("no blur drawable")
            val m = d.javaClass.getMethod("setBlurRadius", Int::class.javaPrimitiveType)
            getRadiusMethod = runCatching { d.javaClass.getMethod("getBlurRadius") }.getOrNull()
            isVisibleMethod = runCatching { d.javaClass.getMethod("isVisible") }.getOrNull()
            drawable = d
            setRadiusMethod = m
            m.invoke(d, radius)
            READY
        } catch (_: Throwable) {
            FAILED
        }
        if (state == FAILED) onBlurUnavailable?.invoke()
    }

    /** Sets the blur radius in px. Safe before attach: the value is applied once the drawable exists. */
    fun setBlurRadius(px: Int) {
        if (px == radius && state != UNKNOWN) return
        radius = px
        val d = drawable ?: return
        val m = setRadiusMethod ?: return
        try {
            m.invoke(d, px)
            if (px > 0 && !verified) {
                val reported = getRadiusMethod?.let { runCatching { it.invoke(d) as? Int }.getOrNull() }
                if (reported != null && reported <= 0) {
                    state = FAILED
                    onBlurUnavailable?.invoke()
                    return
                }
            }
            invalidate()
        } catch (_: Throwable) {
            state = FAILED
            onBlurUnavailable?.invoke()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val d = drawable ?: return
        if (state != READY || radius <= 0) return
        d.setBounds(0, 0, width, height)
        try {
            d.draw(canvas)
            if (radius > 0 && !verified && width > 0 && height > 0) {
                drawCountWithRadius++
                if (drawCountWithRadius >= 2) {
                    val reported = getRadiusMethod?.let { runCatching { it.invoke(d) as? Int }.getOrNull() }
                    val vis = isVisibleMethod?.let { runCatching { it.invoke(d) as? Boolean }.getOrNull() }
                    if ((reported != null && reported <= 0) || vis == false) {
                        state = FAILED
                        onBlurUnavailable?.invoke()
                    } else {
                        verified = true
                    }
                }
            }
        } catch (_: Throwable) {
            state = FAILED
            onBlurUnavailable?.invoke()
        }
    }

    companion object {
        const val UNKNOWN = 0
        const val READY = 1
        const val FAILED = 2
    }
}
