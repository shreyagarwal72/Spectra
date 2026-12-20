// SPDX-License-Identifier: GPL-3.0-or-later
//
// Adapted from Canta (https://github.com/samolego/Canta), packages/PackageOperations.kt,
// HiddenApis.kt and LocalIntentSender.kt, licensed under the GNU LGPL v3. Changes: the hidden
// framework classes are reached by reflection (no compile-time stubs), Shizuku is wired in directly
// and results are reported as Spectra's [OpResult].
package app.spectra.tweaker.features.debloater

import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Binder
import android.os.IBinder
import android.os.IInterface
import android.os.Parcel
import android.os.Process
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass
import rikka.shizuku.ShizukuBinderWrapper
import rikka.shizuku.SystemServiceHelper
import java.lang.reflect.InvocationTargetException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Uninstalls and restores apps by calling the framework's package installer through Shizuku, the way
 * Canta does. The installer reports a real status for each call, and the package is re-read afterwards
 * to confirm the result. Blocks until the installer answers; run off the main thread.
 */
internal class BinderPackageEngine(private val context: Context) : PackageEngine {
    override val label = "Shizuku (direct)"
    override val userId: Int = Process.myUserHandle().hashCode()

    private companion object {
        const val TAG = "BinderPackageEngine"

        // Hidden PackageManager constants.
        const val DELETE_SYSTEM_APP = 0x00000004
        const val INSTALL_ALL_WHITELIST_RESTRICTED_PERMISSIONS = 0x00400000

        /** How long to wait for the installer's status. */
        const val RESULT_TIMEOUT_MS = 30_000L

        /** Installer identity; `getMySessions` checks the installer's owner, which is shell under ADB. */
        const val INSTALLER_PACKAGE = "com.android.shell"

        val HIDDEN_API_PREFIXES = arrayOf(
            "Landroid/content/pm/",
            "Landroid/content/IIntentSender",
            "Landroid/content/IntentSender;",
        )

        val hiddenApisAllowed: Boolean by lazy { HiddenApiBypass.addHiddenApiExemptions(*HIDDEN_API_PREFIXES) }

        fun allowHiddenApis() = check(hiddenApisAllowed) { "Hidden API restrictions could not be lifted" }
    }

    private val pm: PackageManager get() = context.packageManager

    private val ipmClass: Class<*> by lazy { Class.forName("android.content.pm.IPackageManager") }
    private val ipiClass: Class<*> by lazy { Class.forName("android.content.pm.IPackageInstaller") }

    /** The package manager service, called with Shizuku's shell (or root) identity. */
    private val packageManagerService: Any by lazy {
        allowHiddenApis()
        val binder = ShizukuBinderWrapper(SystemServiceHelper.getSystemService("package"))
        Class.forName("android.content.pm.IPackageManager\$Stub")
            .getMethod("asInterface", IBinder::class.java)
            .invoke(null, binder)!!
    }

    private fun privilegedInstaller(): Any {
        val installer = ipmClass.getMethod("getPackageInstaller").invoke(packageManagerService) as IInterface
        return Class.forName("android.content.pm.IPackageInstaller\$Stub")
            .getMethod("asInterface", IBinder::class.java)
            .invoke(null, ShizukuBinderWrapper(installer.asBinder()))!!
    }

    /** A [PackageInstaller] backed by the privileged installer. */
    private fun packageInstaller(): PackageInstaller {
        // Built first: it lifts the hidden API restrictions the constructor lookup below needs.
        val installer = privilegedInstaller()
        return PackageInstaller::class.java
            .getConstructor(ipiClass, String::class.java, String::class.java, Int::class.javaPrimitiveType)
            .newInstance(installer, INSTALLER_PACKAGE, null, userId)
    }

    override fun uninstall(packageName: String, resetToFactory: Boolean): OpResult {
        return reportingFailure(packageName) {
            val info = PackageState.info(pm, packageName)
                ?: return OpResult(packageName, false, "Unknown package", PackageInstaller.STATUS_FAILURE_INVALID)
            // Acts on [userId] only: other users and profiles keep their copy.
            val flags = if (info.isSystemApp) DELETE_SYSTEM_APP else 0
            val installer = packageInstaller()
            Log.i(TAG, "Uninstalling '$packageName' [system: ${info.isSystemApp}, update: ${info.hasSystemUpdate}, reset: $resetToFactory]")

            if (resetToFactory && info.isSystemApp && info.hasSystemUpdate) {
                // For system apps the first DELETE_SYSTEM_APP uninstall only removes the update; the second
                // then uninstalls the factory version.
                val reset = awaitStatus(packageName) { sender -> invokeUninstall(installer, packageName, flags, sender) }
                if (!reset.success) Log.w(TAG, "Reset of '$packageName' failed (${reset.message}); uninstalling anyway")
            }
            val callback = awaitInstallerStatus(packageName) { sender -> invokeUninstall(installer, packageName, flags, sender) }
            if (callback != null && !callback.success) return callback

            val after = PackageState.info(pm, packageName)
            val result = callback ?: noResult(packageName)
            // Whatever the installer said, the package state decides.
            if (after == null || !PackageState.isInstalledForUser(pm, packageName)) return result.copy(success = true, message = "")
            if (callback == null) return result
            Log.w(TAG, "'$packageName': installer reported success but the package is still installed")
            result.copy(success = false, status = PackageInstaller.STATUS_FAILURE, message = "Installer reported success but the package is still installed")
        }
    }

    override fun reinstall(packageName: String): OpResult = reportingFailure(packageName) {
        Log.i(TAG, "Restoring '$packageName'")
        val installer = privilegedInstaller()
        val result = awaitStatus(packageName) { sender ->
            ipiClass
                .getMethod(
                    "installExistingPackage",
                    String::class.java, // packageName
                    Int::class.javaPrimitiveType, // installFlags
                    Int::class.javaPrimitiveType, // installReason
                    IntentSender::class.java, // statusReceiver
                    Int::class.javaPrimitiveType, // userId
                    List::class.java, // whitelistedRestrictedPermissions
                )
                .invoke(
                    installer,
                    packageName,
                    INSTALL_ALL_WHITELIST_RESTRICTED_PERMISSIONS,
                    PackageManager.INSTALL_REASON_UNKNOWN,
                    sender,
                    userId,
                    null,
                )
        }
        if (PackageState.isInstalledForUser(pm, packageName)) result.copy(success = true, message = "") else result
    }

    /** Enabling and disabling go through `pm`: the framework call's signature differs on every release. */
    override fun setEnabled(packageName: String, enabled: Boolean): OpResult =
        ShellPackageEngine(context).setEnabled(packageName, enabled)

    private fun invokeUninstall(installer: PackageInstaller, packageName: String, flags: Int, sender: IntentSender) {
        PackageInstaller::class.java
            .getMethod("uninstall", String::class.java, Int::class.javaPrimitiveType, IntentSender::class.java)
            .invoke(installer, packageName, flags, sender)
    }

    private fun awaitStatus(packageName: String, operation: (IntentSender) -> Unit): OpResult =
        awaitInstallerStatus(packageName, operation) ?: noResult(packageName)

    private fun awaitInstallerStatus(packageName: String, operation: (IntentSender) -> Unit): OpResult? {
        val receiver = LocalIntentSender()
        operation(receiver.intentSender)
        val intent = receiver.await(RESULT_TIMEOUT_MS) ?: return null
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
        if (status != PackageInstaller.STATUS_SUCCESS) Log.w(TAG, "'$packageName': status $status ($message)")
        return OpResult(packageName, status == PackageInstaller.STATUS_SUCCESS, message, status)
    }

    private fun noResult(packageName: String) =
        OpResult(packageName, false, "The installer did not answer in time", OpResult.STATUS_NO_RESULT)

    /** Turns anything thrown (missing hidden APIs, dead binder, ...) into a failed result so one package never aborts a batch. */
    private inline fun reportingFailure(packageName: String, operation: () -> OpResult): OpResult =
        try {
            operation()
        } catch (e: Exception) {
            val cause = (e as? InvocationTargetException)?.targetException ?: e
            Log.e(TAG, "Operation on '$packageName' failed", cause)
            OpResult(packageName, false, cause.message ?: cause.toString(), OpResult.STATUS_EXCEPTION)
        }
}

/**
 * An [IntentSender] that delivers its intent in-process, for receiving `PackageInstaller` results
 * without a BroadcastReceiver. It is a plain [Binder] speaking the `IIntentSender` protocol: `send()`
 * is its first transaction and, on every supported Android version, starts with `int code, Intent intent`.
 */
internal class LocalIntentSender : Binder() {
    private companion object {
        const val DESCRIPTOR = "android.content.IIntentSender"
    }

    private val result = CompletableFuture<Intent>()

    val intentSender: IntentSender by lazy {
        val target = Class.forName("$DESCRIPTOR\$Stub").getMethod("asInterface", IBinder::class.java).invoke(null, this)
        IntentSender::class.java.getConstructor(Class.forName(DESCRIPTOR)).newInstance(target)
    }

    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean {
        if (code != FIRST_CALL_TRANSACTION) return super.onTransact(code, data, reply, flags)
        data.enforceInterface(DESCRIPTOR)
        data.readInt() // result code, unused by PackageInstaller
        if (data.readInt() != 0) result.complete(Intent.CREATOR.createFromParcel(data))
        return true
    }

    /** The delivered intent, or null if none arrived within [timeoutMs]. */
    fun await(timeoutMs: Long): Intent? =
        try {
            result.get(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            null
        }
}
