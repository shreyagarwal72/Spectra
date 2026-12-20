// SPDX-License-Identifier: GPL-3.0-or-later
package app.spectra.tweaker.features.debloater

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import app.spectra.tweaker.shizuku.ShellInputValidator
import app.spectra.tweaker.shizuku.ShizukuManager
import app.spectra.tweaker.shizuku.ShizukuProcessHelper

/**
 * Applies [DebloatAction]s to packages for the current user. Every method reports what really
 * happened: it returns after the device has answered and the package's state has been re-read, not
 * when the command was merely sent.
 *
 * Blocking: call from a background dispatcher.
 */
interface PackageEngine {
    val label: String
    val userId: Int

    /** Removes the package for the user. [resetToFactory] first removes the update of an updated system app. */
    fun uninstall(packageName: String, resetToFactory: Boolean): OpResult

    /** Brings back a package that was removed for the user (it must still be on the device). */
    fun reinstall(packageName: String): OpResult

    fun setEnabled(packageName: String, enabled: Boolean): OpResult
}

object PackageEngines {
    /** The best engine available right now, or null when neither Shizuku nor Spectra's ADB is connected. */
    fun create(context: Context): PackageEngine? {
        val app = context.applicationContext
        val shell = ShellPackageEngine(app)
        return when {
            ShizukuManager.isShizukuReady() -> FallbackEngine(BinderPackageEngine(app), shell)
            ShizukuManager.isReady() -> shell
            else -> null
        }
    }
}

/** Uses [primary]; when it cannot run at all (hidden API missing, dead binder) the same call goes to [fallback]. */
internal class FallbackEngine(
    private val primary: PackageEngine,
    private val fallback: PackageEngine,
) : PackageEngine {
    override val label: String get() = primary.label
    override val userId: Int get() = primary.userId

    private inline fun run(call: (PackageEngine) -> OpResult): OpResult {
        val first = call(primary)
        return if (first.status == OpResult.STATUS_EXCEPTION) call(fallback) else first
    }

    override fun uninstall(packageName: String, resetToFactory: Boolean) = run { it.uninstall(packageName, resetToFactory) }
    override fun reinstall(packageName: String) = run { it.reinstall(packageName) }
    override fun setEnabled(packageName: String, enabled: Boolean) = run { it.setEnabled(packageName, enabled) }
}

/** `pm` commands through Shizuku's process API or Spectra's ADB connection. */
internal class ShellPackageEngine(private val context: Context) : PackageEngine {
    override val label = "Shell"
    override val userId: Int = Process.myUserHandle().hashCode()

    private val pm: PackageManager get() = context.packageManager

    override fun uninstall(packageName: String, resetToFactory: Boolean): OpResult {
        if (!ShellInputValidator.isValidPackageName(packageName)) return invalid(packageName)
        val info = PackageState.info(pm, packageName) ?: return OpResult(packageName, false, "Unknown package")
        val q = ShellInputValidator.quote(packageName)
        if (resetToFactory && info.isSystemApp && info.hasSystemUpdate) {
            // Without --user this removes the update and leaves the factory version.
            ShizukuProcessHelper.runCommandDetailed("pm uninstall $q")
        }
        val (_, out, err) = ShizukuProcessHelper.runCommandDetailed("pm uninstall --user $userId $q")
        return verified(packageName, out.ifBlank { err }) { !PackageState.isInstalledForUser(pm, packageName) }
    }

    override fun reinstall(packageName: String): OpResult {
        if (!ShellInputValidator.isValidPackageName(packageName)) return invalid(packageName)
        val q = ShellInputValidator.quote(packageName)
        val (_, out, err) = ShizukuProcessHelper.runCommandDetailed("cmd package install-existing --user $userId $q")
        return verified(packageName, out.ifBlank { err }) { PackageState.isInstalledForUser(pm, packageName) }
    }

    override fun setEnabled(packageName: String, enabled: Boolean): OpResult {
        if (!ShellInputValidator.isValidPackageName(packageName)) return invalid(packageName)
        val q = ShellInputValidator.quote(packageName)
        // `pm disable-user` is what UAD and Canta use; plain `pm disable` is refused for system apps.
        val cmd = if (enabled) "pm enable --user $userId $q" else "pm disable-user --user $userId $q"
        val (_, out, err) = ShizukuProcessHelper.runCommandDetailed(cmd)
        val message = out.ifBlank { err }
        val disabled = PackageState.isDisabled(pm, packageName)
        // Not readable (e.g. removed for the user): trust the command's own answer.
        val ok = disabled?.let { it != enabled }
            ?: (message.contains("new state", ignoreCase = true) || message.contains("Success", ignoreCase = true))
        return OpResult(packageName, ok, if (ok) "" else message.ifBlank { "Failed" })
    }

    private inline fun verified(pkg: String, message: String, stateIsAsWanted: () -> Boolean): OpResult {
        val ok = stateIsAsWanted()
        return OpResult(pkg, ok, if (ok) "" else message.ifBlank { "The package state did not change" })
    }

    private fun invalid(pkg: String) = OpResult(pkg, false, "Invalid package name")
}

/** Reads of the package state straight from the system, used to confirm what an operation did. */
internal object PackageState {
    @Suppress("DEPRECATION")
    fun info(pm: PackageManager, packageName: String): ApplicationInfo? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(PackageManager.MATCH_UNINSTALLED_PACKAGES.toLong()))
        } else {
            pm.getApplicationInfo(packageName, PackageManager.MATCH_UNINSTALLED_PACKAGES)
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    fun isInstalledForUser(pm: PackageManager, packageName: String): Boolean =
        info(pm, packageName)?.let { (it.flags and ApplicationInfo.FLAG_INSTALLED) != 0 } == true

    /** True/false, or null when the state cannot be read (unknown or removed package). */
    fun isDisabled(pm: PackageManager, packageName: String): Boolean? = try {
        when (pm.getApplicationEnabledSetting(packageName)) {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_USER,
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED_UNTIL_USED,
            -> true
            else -> false
        }
    } catch (_: IllegalArgumentException) {
        null
    }
}

internal val ApplicationInfo.isSystemApp: Boolean
    get() = (flags and ApplicationInfo.FLAG_SYSTEM) != 0

/** A system app with an update installed over its factory version. */
internal val ApplicationInfo.hasSystemUpdate: Boolean
    get() = (flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
