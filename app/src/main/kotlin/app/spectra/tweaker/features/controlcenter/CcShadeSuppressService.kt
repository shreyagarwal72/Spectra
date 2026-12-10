// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.controlcenter

import android.os.Binder
import android.os.IBinder
import android.os.Parcel
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass

/**
 * Shizuku UserService (runs in shell uid) that suppresses the stock system shade via
 * `IStatusBarService.disable()` / `disable2()` using its own [Binder] token.
 *
 * Because the disable flags are tied to [token], `StatusBarManagerService` automatically clears
 * them via `DeathRecipient` if this process or Spectra crashes or is killed.
 */
class CcShadeSuppressService : Binder() {

    private val token = Binder()
    private var currentlySuppressed = false
    private var linkedClient: IBinder? = null
    private val clientDeathRecipient = IBinder.DeathRecipient {
        applyFlags(false)
        System.exit(0)
    }

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        when (code) {
            TRANSACTION_SET_SUPPRESSED -> {
                data.enforceInterface(DESCRIPTOR)
                val suppress = data.readInt() == 1
                if (data.dataAvail() > 0) {
                    val client = data.readStrongBinder()
                    if (client != null && client !== linkedClient) {
                        runCatching { linkedClient?.unlinkToDeath(clientDeathRecipient, 0) }
                        linkedClient = client
                        runCatching { client.linkToDeath(clientDeathRecipient, 0) }
                    }
                }
                val (ok, detail) = applyFlags(suppress)
                reply?.writeNoException()
                reply?.writeInt(if (ok) 1 else 0)
                reply?.writeString(detail)
                return true
            }
            TRANSACTION_DESTROY -> {
                applyFlags(false)
                reply?.writeNoException()
                Thread {
                    runCatching { Thread.sleep(50) }
                    System.exit(0)
                }.start()
                return true
            }
        }
        return super.onTransact(code, data, reply, flags)
    }

    private fun applyFlags(suppress: Boolean): Pair<Boolean, String> {
        return try {
            HiddenApiBypass.addHiddenApiExemptions(
                "Landroid/os/ServiceManager;",
                "Lcom/android/internal/statusbar/",
            )
            val smClass = Class.forName("android.os.ServiceManager")
            val sbBinder = smClass.getMethod("getService", String::class.java)
                .invoke(null, "statusbar") as? IBinder
                ?: return false to "statusbar service unavailable"

            val stubClass = Class.forName("com.android.internal.statusbar.IStatusBarService\$Stub")
            val sbService = stubClass.getMethod("asInterface", IBinder::class.java)
                .invoke(null, sbBinder)
                ?: return false to "IStatusBarService.asInterface returned null"

            val what = if (suppress) DISABLE_EXPAND else 0
            val what2 = if (suppress) (DISABLE2_QUICK_SETTINGS or DISABLE2_NOTIFICATION_SHADE) else 0
            val pkg = "com.android.shell"

            invokeDisable(sbService, "disable", what, pkg)
            invokeDisable(sbService, "disable2", what2, pkg)
            currentlySuppressed = suppress
            val msg = if (suppress) "Active" else "Cleared"
            Log.i(TAG, "applyFlags($suppress) -> $msg")
            true to msg
        } catch (t: Throwable) {
            val cause = t.cause ?: t
            val msg = "${cause.javaClass.simpleName}: ${cause.message}"
            Log.w(TAG, "applyFlags($suppress) failed: $msg")
            false to msg
        }
    }

    private fun invokeDisable(service: Any, methodName: String, what: Int, pkg: String) {
        val cls = service.javaClass
        val direct = runCatching {
            cls.getMethod(methodName, Int::class.javaPrimitiveType, IBinder::class.java, String::class.java)
        }.getOrNull()
        if (direct != null) {
            direct.invoke(service, what, token, pkg)
            return
        }
        val forUser = cls.getMethod(
            "${methodName}ForUser",
            Int::class.javaPrimitiveType,
            IBinder::class.java,
            String::class.java,
            Int::class.javaPrimitiveType,
        )
        forUser.invoke(service, what, token, pkg, 0)
    }

    companion object {
        private const val TAG = "CcShadeSuppress"
        const val DESCRIPTOR = "app.spectra.tweaker.features.controlcenter.ICcShadeSuppress"
        const val TRANSACTION_SET_SUPPRESSED = FIRST_CALL_TRANSACTION + 1
        private const val TRANSACTION_DESTROY = 16777114

        private const val DISABLE_EXPAND = 0x00010000
        private const val DISABLE2_QUICK_SETTINGS = 1
        private const val DISABLE2_NOTIFICATION_SHADE = 1 shl 2
    }
}
