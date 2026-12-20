// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import android.view.Display
import app.spectra.tweaker.shizuku.ShizukuManager
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

/**
 * Drives the system brightness the same way SystemUI's own QS slider does on Android 12+:
 * talks straight to `IDisplayManager` through a Shizuku binder (runs as shell, which holds
 * CONTROL_DISPLAY_BRIGHTNESS).
 *
 *  - While dragging: `setTemporaryBrightness(display, float)` — instant, no settings write, no
 *    process spawn, so the screen follows the finger with no lag.
 *  - On release: `setBrightness(display, float)` — persists the value. DisplayManager syncs it to
 *    `screen_brightness` / `screen_brightness_float`, and in adaptive mode it becomes the user's
 *    adjustment to the auto-brightness curve (exactly what Pixel's slider does).
 *
 * All calls run on one background thread and are conflated: if the finger moves faster than the
 * binder answers, only the newest value is sent, and a release can never be overtaken by an
 * older drag value.
 */
object CcDisplayBrightness {
    private const val TAG = "CcDisplayBrightness"
    private const val INVALID = Float.NaN // PowerManager.BRIGHTNESS_INVALID_FLOAT clears the temporary value
    private const val MAX_FAILURES = 3
    private const val RETRY_AFTER_MS = 30_000L
    private const val READY_CACHE_MS = 1_500L

    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "cc-brightness").apply { isDaemon = true } }

    private sealed class Op {
        data class Temp(val linear: Float) : Op()
        data class Commit(val linear: Float, val done: ((Boolean) -> Unit)?) : Op()
    }

    private val pending = AtomicReference<Op?>(null)

    @Volatile private var cachedDm: Any? = null
    @Volatile private var cachedFor: IBinder? = null

    @Volatile private var failures = 0
    @Volatile private var disabledUntil = 0L
    @Volatile private var readyAt = 0L
    @Volatile private var readyValue = false

    /**
     * True when the fast Shizuku path can be used (Android 12+ and Shizuku granted).
     * Called for every touch event on the main thread, so it must stay cheap: the Shizuku check
     * is cached briefly and the binder itself is only resolved on the worker thread. After
     * repeated binder failures the path switches itself off for a while so the settings/shell
     * fallbacks take over instead of the slider silently doing nothing.
     */
    fun isAvailable(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val now = SystemClock.uptimeMillis()
        if (now < disabledUntil) return false
        if (now - readyAt > READY_CACHE_MS) {
            readyValue = ShizukuManager.isShizukuReady()
            readyAt = now
        }
        return readyValue
    }

    private fun report(ok: Boolean) {
        if (ok) {
            failures = 0
            return
        }
        readyAt = 0L // re-check Shizuku state on the next call
        if (++failures >= MAX_FAILURES) {
            failures = 0
            disabledUntil = SystemClock.uptimeMillis() + RETRY_AFTER_MS
        }
    }

    /** Drops the drag override so the system (or adaptive mode) controls brightness again. */
    fun clearTemporary() {
        worker.execute { call("setTemporaryBrightness", INVALID) }
    }

    fun setTemporary(linear: Float) = submit(Op.Temp(linear))

    fun commit(linear: Float, done: ((Boolean) -> Unit)? = null) = submit(Op.Commit(linear, done))

    private fun submit(op: Op) {
        // A newer value replaces an unsent one; a commit is never replaced by a later temp.
        val prev = pending.getAndSet(op)
        if (prev is Op.Commit && op is Op.Temp) pending.compareAndSet(op, prev)
        if (prev == null) worker.execute(::drain)
    }

    private fun drain() {
        while (true) {
            val op = pending.getAndSet(null) ?: return
            when (op) {
                is Op.Temp -> report(call("setTemporaryBrightness", op.linear))
                is Op.Commit -> {
                    val ok = call("setBrightness", op.linear)
                    // Clear the drag override so adaptive mode / later changes take over again.
                    // On failure it stays until the caller's fallback has written the value.
                    if (ok) call("setTemporaryBrightness", INVALID)
                    report(ok)
                    op.done?.invoke(ok)
                }
            }
        }
    }

    private fun displayManager(): Any? {
        return try {
            val raw = SystemServiceHelper.getSystemService("display") ?: return null
            if (raw === cachedFor && cachedDm != null) return cachedDm
            val stub = Class.forName("android.hardware.display.IDisplayManager\$Stub")
            val dm = HiddenApiBypass.invoke(stub, null, "asInterface", ShizukuBinderWrapper(raw))
            cachedFor = raw
            cachedDm = dm
            dm
        } catch (e: Throwable) {
            Log.w(TAG, "IDisplayManager unavailable", e)
            null
        }
    }

    private fun call(method: String, value: Float): Boolean {
        val dm = displayManager() ?: return false
        return try {
            // Android 12+: (int displayId, float brightness)
            HiddenApiBypass.invoke(dm.javaClass, dm, method, Display.DEFAULT_DISPLAY, value)
            true
        } catch (e: Throwable) {
            cachedDm = null // binder may have died (Shizuku restarted); rebuild next time
            Log.w(TAG, "$method failed", e)
            false
        }
    }
}
