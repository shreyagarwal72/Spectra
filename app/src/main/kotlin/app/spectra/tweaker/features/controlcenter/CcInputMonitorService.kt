// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import android.view.Display
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * Shizuku UserService (runs in shell uid) for the Phase 9 pass-through touch feasibility spike.
 *
 * Tests whether the shell user can create a system-wide gesture [InputMonitor] via
 * `monitorGestureInput("spectra-cc", Display.DEFAULT_DISPLAY)` using [HiddenApiBypass], logs the
 * outcome, and reports the status back to the app process.
 */
class CcInputMonitorService : Binder() {

    private var monitor: Any? = null

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        when (code) {
            TRANSACTION_PROBE -> {
                data.enforceInterface(DESCRIPTOR)
                val callback = data.readStrongBinder()
                val (ok, detail) = probeMonitor()
                reply?.writeNoException()
                reply?.writeInt(if (ok) 1 else 0)
                reply?.writeString(detail)
                notifyStatus(callback, ok, detail)
                return true
            }
            TRANSACTION_STOP -> {
                data.enforceInterface(DESCRIPTOR)
                disposeMonitor()
                reply?.writeNoException()
                return true
            }
            TRANSACTION_DESTROY -> {
                disposeMonitor()
                return true
            }
        }
        return super.onTransact(code, data, reply, flags)
    }

    private fun probeMonitor(): Pair<Boolean, String> {
        disposeMonitor()
        return try {
            HiddenApiBypass.addHiddenApiExemptions(
                "Landroid/hardware/input/",
                "Landroid/view/InputMonitor;",
                "Landroid/view/InputChannel;",
                "Landroid/view/InputEventReceiver;",
            )
            val imGlobal = runCatching {
                Class.forName("android.hardware.input.InputManagerGlobal")
                    .getMethod("getInstance")
                    .invoke(null)
            }.getOrNull()
            val im = imGlobal ?: Class.forName("android.hardware.input.InputManager")
                .getMethod("getInstance")
                .invoke(null)
                ?: return false to "InputManager instance unavailable"

            val method = im.javaClass.getMethod(
                "monitorGestureInput",
                String::class.java,
                Int::class.javaPrimitiveType,
            )
            val created = method.invoke(im, "spectra-cc", Display.DEFAULT_DISPLAY)
                ?: return false to "monitorGestureInput returned null"
            monitor = created
            // Dispose immediately after the spike until an InputEventReceiver bridge is attached.
            disposeMonitor()
            val msg = "monitorGestureInput succeeded (shell uid)"
            Log.i(TAG, msg)
            true to msg
        } catch (t: Throwable) {
            val cause = t.cause ?: t
            val msg = "monitorGestureInput failed: ${cause.javaClass.simpleName}: ${cause.message}"
            Log.w(TAG, msg)
            false to msg
        }
    }

    private fun disposeMonitor() {
        val m = monitor ?: return
        monitor = null
        runCatching { m.javaClass.getMethod("dispose").invoke(m) }
    }

    private fun notifyStatus(callback: IBinder?, ok: Boolean, detail: String) {
        val cb = callback ?: return
        val p = Parcel.obtain()
        try {
            p.writeInterfaceToken(CALLBACK_DESCRIPTOR)
            p.writeInt(if (ok) 1 else 0)
            p.writeString(detail)
            cb.transact(CB_ON_STATUS, p, null, FLAG_ONEWAY)
        } catch (_: Throwable) {
        } finally {
            p.recycle()
        }
    }

    companion object {
        private const val TAG = "CcInputMonitor"
        const val DESCRIPTOR = "app.spectra.tweaker.features.controlcenter.ICcInputMonitor"
        const val CALLBACK_DESCRIPTOR = "app.spectra.tweaker.features.controlcenter.ICcInputCallback"
        const val TRANSACTION_PROBE = FIRST_CALL_TRANSACTION + 1
        const val TRANSACTION_STOP = FIRST_CALL_TRANSACTION + 2
        // Shizuku's UserService destroy transaction code.
        private const val TRANSACTION_DESTROY = 16777114
        const val CB_ON_STATUS = FIRST_CALL_TRANSACTION + 1
    }
}
