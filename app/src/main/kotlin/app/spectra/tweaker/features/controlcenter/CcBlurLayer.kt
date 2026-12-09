// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.view.View
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.lang.reflect.Method

/**
 * Blurs what is behind the Control Center on the render thread, with no WindowManager call per
 * frame: it draws the hidden ViewRootImpl background blur drawable (the one SystemUI's shade
 * uses) and only changes its radius.
 *
 * Everything goes through reflection behind [HiddenApiBypass]. If any step fails on this
 * Android or OEM build, [state] becomes [FAILED] and the controller falls back to the stepped
 * window blur. A call that succeeds but is ignored by the system cannot be detected from here.
 */
class CcBlurLayer(context: Context) : View(context) {
    private var drawable: Drawable? = null
    private var setRadiusMethod: Method? = null
    private var radius = 0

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
        if (state == READY) state = UNKNOWN
    }

    private fun create() {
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
            drawable = d
            setRadiusMethod = m
            m.invoke(d, radius)
            READY
        } catch (_: Throwable) {
            FAILED
        }
    }

    /** Sets the blur radius in px. Safe before attach: the value is applied once the drawable exists. */
    fun setBlurRadius(px: Int) {
        if (px == radius && state != UNKNOWN) return
        radius = px
        val d = drawable ?: return
        val m = setRadiusMethod ?: return
        try {
            m.invoke(d, px)
            invalidate()
        } catch (_: Throwable) {
            state = FAILED
        }
    }

    override fun onDraw(canvas: Canvas) {
        val d = drawable ?: return
        if (state != READY) return
        d.setBounds(0, 0, width, height)
        try {
            d.draw(canvas)
        } catch (_: Throwable) {
            state = FAILED
        }
    }

    companion object {
        const val UNKNOWN = 0
        const val READY = 1
        const val FAILED = 2
    }
}
